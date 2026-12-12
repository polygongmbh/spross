package net.spross.server

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Clock
import kotlin.time.Duration
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The accounts on disk: per account, its email address, its devices' token hashes and its one box document.
 * The document is stored as the devices send it and only ever sent back; the server never merges.
 *
 * An account's id is a hash of its address, so a sign-in finds it without an index, and a device
 * token starts with the id it belongs to, so a request finds its account the same way.
 * Every call on one account runs under that account's lock; writes land through a rename,
 * so a crash leaves the old version or the new one, never half of either.
 */
class AccountStore(
    private val root: File,
    private val clock: Clock = Clock.System,
    private val random: SecureRandom = SecureRandom(),
) {

    @Serializable
    private data class Device(val tokenHash: String, val createdAt: Long, val seenAt: Long)

    @Serializable
    private data class BoxMeta(val etag: String, val size: Int)

    @Serializable
    private data class Account(
        val email: String,
        val createdAt: Long,
        /** The day a device of this account last came — retention needs no finer clock. */
        val seenAt: Long,
        val devices: List<Device> = emptyList(),
        val box: BoxMeta? = null,
        /** What a subscription attaches to once there is one; null while sync is free. */
        val entitlement: String? = null,
    )

    sealed interface Outcome {
        data class Found(val etag: String, val document: ByteArray) : Outcome
        data class Unchanged(val etag: String) : Outcome
        data class Written(val etag: String, val created: Boolean) : Outcome
        data object Missing : Outcome
        data object Stale : Outcome
        data object Full : Outcome
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val locks = ConcurrentHashMap<String, Any>()
    private val used = AtomicLong(0)

    init {
        root.mkdirs()
        used.set(root.walkTopDown().filter { it.isFile && it.name == BOX }.sumOf { it.length() })
    }

    /** Bytes every stored document takes together. */
    val usedBytes: Long get() = used.get()

    /** The id [email]'s account has, or will have once it signs in. */
    fun idOf(email: String): String = sha256("spross-sync account:$email".encodeToByteArray()).take(32)

    /** A new device token for [email]'s account, which the first sign-in creates. */
    fun signIn(email: String): String {
        val id = idOf(email)
        return locked(id) {
            val account = load(id) ?: Account(email = email, createdAt = now(), seenAt = now())
            addDevice(id, account)
        }
    }

    /** A new device token for the account [id] — a link code redeemed; null where the account is gone. */
    fun signInTo(id: String): String? = locked(id) { load(id)?.let { addDevice(id, it) } }

    /** The account a device token belongs to, or null where it is no token of a live account. */
    fun accountOf(token: String): String? {
        val id = token.substringBefore('.', "").takeIf { ACCOUNT_ID.matches(it) } ?: return null
        val hash = sha256(token.encodeToByteArray())
        return locked(id) {
            val account = load(id) ?: return@locked null
            val device = account.devices.firstOrNull { MessageDigest.isEqual(it.tokenHash.encodeToByteArray(), hash.encodeToByteArray()) }
                ?: return@locked null
            if (now() - account.seenAt >= DAY || now() - device.seenAt >= DAY) {
                save(id, account.copy(seenAt = now(), devices = account.devices.map { if (it === device) it.copy(seenAt = now()) else it }))
            }
            id
        }
    }

    fun emailOf(id: String): String? = locked(id) { load(id)?.email }

    /** Revokes [token]; its account and the other devices stay. */
    fun signOut(id: String, token: String) = locked(id) {
        val account = load(id) ?: return@locked
        val hash = sha256(token.encodeToByteArray())
        save(id, account.copy(devices = account.devices.filterNot { it.tokenHash == hash }))
    }

    fun read(id: String, ifNoneMatch: String?): Outcome = locked(id) {
        val box = load(id)?.box ?: return@locked Outcome.Missing
        if (ifNoneMatch == box.etag) Outcome.Unchanged(box.etag) else Outcome.Found(box.etag, File(dir(id), BOX).readBytes())
    }

    /**
     * A write under one of the two conditions a client may name: [ifMatch] the version it read,
     * or [create] where it expects no document yet. A first document is refused once the
     * store holds [capacityBytes].
     */
    fun write(id: String, document: ByteArray, ifMatch: String?, create: Boolean, capacityBytes: Long): Outcome = locked(id) {
        val account = load(id) ?: return@locked Outcome.Missing
        val box = account.box
        when {
            box == null && !create -> return@locked Outcome.Stale
            box == null && used.get() + document.size > capacityBytes -> return@locked Outcome.Full
            box != null && (create || ifMatch != box.etag) -> return@locked Outcome.Stale
        }
        val etag = "\"" + sha256(document).take(32) + "\""
        replace(File(dir(id), BOX), document)
        save(id, account.copy(box = BoxMeta(etag, document.size)))
        used.addAndGet(document.size.toLong() - (box?.size ?: 0))
        Outcome.Written(etag, created = box == null)
    }

    /** The account, its document and every device token, gone. */
    fun delete(id: String) = locked(id) { load(id)?.let { remove(id, it) } }

    /** Deletes every account no device has come from for [idle]; returns how many. */
    fun expire(idle: Duration): Int {
        val cutoff = now() - idle.inWholeSeconds
        var removed = 0
        root.walkTopDown().filter { it.isFile && it.name == ACCOUNT }.forEach { file ->
            val id = file.parentFile.name
            locked(id) {
                val account = load(id) ?: return@locked
                if (account.seenAt < cutoff) {
                    remove(id, account)
                    removed++
                }
            }
        }
        return removed
    }

    private fun addDevice(id: String, account: Account): String {
        val token = id + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
        // why: a device signed in again and again leaves its old tokens behind; the least recently seen go first.
        val kept = account.devices.sortedByDescending { it.seenAt }.take(MAX_DEVICES - 1)
        save(id, account.copy(seenAt = now(), devices = kept + Device(sha256(token.encodeToByteArray()), now(), now())))
        return token
    }

    private fun remove(id: String, account: Account) {
        File(dir(id), BOX).delete()
        File(dir(id), ACCOUNT).delete()
        dir(id).delete()
        used.addAndGet(-(account.box?.size ?: 0).toLong())
    }

    private fun <T> locked(id: String, block: () -> T): T =
        synchronized(locks.computeIfAbsent(id) { Any() }) { block() }

    private fun load(id: String): Account? =
        File(dir(id), ACCOUNT).takeIf { it.exists() }?.let { json.decodeFromString<Account>(it.readText()) }

    private fun save(id: String, account: Account) =
        replace(File(dir(id), ACCOUNT), Json.encodeToString(account).encodeToByteArray())

    private fun dir(id: String) = File(File(root, id.take(2)), id)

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
        const val ACCOUNT = "account.json"
        const val BOX = "box.json"
        const val DAY = 86_400L
        /** Far above one learner's phones and tablets; a bound on what a signed-in loop could pile up. */
        const val MAX_DEVICES = 20
        val ACCOUNT_ID = Regex("[0-9a-f]{32}")

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
