package net.spross.server

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Clock
import kotlin.time.Duration
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * One sealed blob per document id on disk, beside what the server needs to guard it:
 * the hash of its write token, its version, and when a device last touched it.
 * The blob is never read for anything but sending it back.
 *
 * Every call on one id runs under that id's lock; writes land through a rename,
 * so a crash leaves the old version or the new one, never half of either.
 */
class DocumentStore(private val root: File, private val clock: Clock = Clock.System) {

    @Serializable
    private data class Meta(val tokenHash: String, val etag: String, val size: Int, val seenAt: Long)

    sealed interface Outcome {
        data class Found(val etag: String, val blob: ByteArray) : Outcome
        data class Unchanged(val etag: String) : Outcome
        data class Written(val etag: String, val created: Boolean) : Outcome
        data object Deleted : Outcome
        data object Missing : Outcome
        data object Refused : Outcome
        data object Stale : Outcome
        data object Full : Outcome
    }

    private val locks = ConcurrentHashMap<String, Any>()
    private val used = AtomicLong(0)

    init {
        root.mkdirs()
        used.set(root.walkTopDown().filter { it.isFile && it.name.endsWith(".blob") }.sumOf { it.length() })
    }

    /** Bytes every stored blob takes together. */
    val usedBytes: Long get() = used.get()

    fun read(id: String, token: String, ifNoneMatch: String?): Outcome = locked(id) {
        val meta = meta(id) ?: return@locked Outcome.Missing
        if (!owns(meta, token)) return@locked Outcome.Refused
        touch(id, meta)
        if (ifNoneMatch == meta.etag) Outcome.Unchanged(meta.etag) else Outcome.Found(meta.etag, blob(id).readBytes())
    }

    /**
     * A write under one of the two conditions a client may name: [ifMatch] the version it read,
     * or [create] where it expects no document at all. A new document is refused once the
     * store holds [capacityBytes].
     */
    fun write(id: String, token: String, blob: ByteArray, ifMatch: String?, create: Boolean, capacityBytes: Long): Outcome =
        locked(id) {
            val meta = meta(id)
            when {
                meta == null && !create -> return@locked Outcome.Stale
                meta == null && used.get() + blob.size > capacityBytes -> return@locked Outcome.Full
                meta != null && !owns(meta, token) -> return@locked Outcome.Refused
                meta != null && (create || ifMatch != meta.etag) -> return@locked Outcome.Stale
            }
            val etag = "\"" + sha256(blob).take(32) + "\""
            replace(blob(id), blob)
            replace(metaFile(id), Json.encodeToString(Meta(meta?.tokenHash ?: sha256(token.encodeToByteArray()), etag, blob.size, now())).encodeToByteArray())
            used.addAndGet(blob.size.toLong() - (meta?.size ?: 0))
            Outcome.Written(etag, created = meta == null)
        }

    fun delete(id: String, token: String): Outcome = locked(id) {
        val meta = meta(id) ?: return@locked Outcome.Missing
        if (!owns(meta, token)) return@locked Outcome.Refused
        remove(id, meta)
        Outcome.Deleted
    }

    /** Deletes every document no device has read or written for [idle]; returns how many. */
    fun expire(idle: Duration): Int {
        val cutoff = now() - idle.inWholeSeconds
        var removed = 0
        root.walkTopDown().filter { it.isFile && it.name.endsWith(".json") }.forEach { file ->
            val id = file.name.removeSuffix(".json")
            locked(id) {
                val meta = meta(id) ?: return@locked
                if (meta.seenAt < cutoff) {
                    remove(id, meta)
                    removed++
                }
            }
        }
        return removed
    }

    private fun <T> locked(id: String, block: () -> T): T =
        synchronized(locks.computeIfAbsent(id) { Any() }) { block() }

    private fun owns(meta: Meta, token: String): Boolean =
        MessageDigest.isEqual(meta.tokenHash.encodeToByteArray(), sha256(token.encodeToByteArray()).encodeToByteArray())

    /** The day a device last came, rewritten at most once a day — retention needs no finer clock. */
    private fun touch(id: String, meta: Meta) {
        if (now() - meta.seenAt < 86_400) return
        replace(metaFile(id), Json.encodeToString(meta.copy(seenAt = now())).encodeToByteArray())
    }

    private fun remove(id: String, meta: Meta) {
        blob(id).delete()
        metaFile(id).delete()
        used.addAndGet(-meta.size.toLong())
    }

    private fun meta(id: String): Meta? =
        metaFile(id).takeIf { it.exists() }?.let { Json.decodeFromString<Meta>(it.readText()) }

    private fun dir(id: String) = File(root, id.take(2))
    private fun blob(id: String) = File(dir(id), "$id.blob")
    private fun metaFile(id: String) = File(dir(id), "$id.json")

    private fun replace(target: File, bytes: ByteArray) {
        target.parentFile.mkdirs()
        val tmp = File(target.parentFile, ".${target.name}.tmp")
        tmp.writeBytes(bytes)
        try {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun now(): Long = clock.now().epochSeconds

    private companion object {
        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
