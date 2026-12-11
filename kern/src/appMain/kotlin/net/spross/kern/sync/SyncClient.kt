package net.spross.kern.sync

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import net.spross.kern.store.BoxBackup
import net.spross.kern.store.STORE_SCHEMA_VERSION
import net.spross.kern.store.StoreFormatException
import net.spross.kern.store.StoreJson
import net.spross.kern.store.StoredBoxes

/**
 * One sync: read the learner's document off the server, merge it with the boxes held here
 * ([net.spross.kern.store.BoxMerge]), push the result back.
 * The server stores one sealed blob per pairing and never merges; the devices do.
 *
 * A push is conditional on the version just read (`If-Match`), so two devices pushing at once
 * cannot overwrite each other: the one refused reads again, merges again and pushes again.
 * A device that already holds the server's version asks with `If-None-Match` and is told so
 * without the blob, which makes a sync with nothing new one small request.
 *
 * Blocking, as [SyncTransport] is: call it off the main thread.
 * What it returns to merge in is handed to the store's import path, which merges it with the
 * box as it stands by then — an answer given while the sync ran survives.
 */
class SyncClient(private val pairing: SyncPairing, private val transport: SyncTransport) {

    private val keys get() = pairing.keys
    private val url get() = pairing.baseUrl + SyncProtocol.documentPath(keys.documentId)

    /** The first device: its boxes become the learner's document. */
    fun start(local: StoredBoxes): SyncOutcome = run(local, null, createIfMissing = true)

    /** A device pairing onto a document another one started — [SyncError.NotFound] where there is none. */
    fun join(local: StoredBoxes): SyncOutcome = run(local, null, createIfMissing = false)

    /** A paired device, [mark] what its last sync left behind. */
    fun sync(local: StoredBoxes, mark: SyncMark): SyncOutcome = run(local, mark, createIfMissing = false)

    /** The learner's document off the server, for every device paired to it; null once it is gone. */
    fun delete(): SyncError? {
        val response = transport.send(SyncRequest("DELETE", url, auth(), null)) ?: return SyncError.Offline
        return when (response.status) {
            in 200..299, 404 -> null
            else -> failure(response.status)
        }
    }

    private fun run(local: StoredBoxes, mark: SyncMark?, createIfMissing: Boolean): SyncOutcome {
        val held = encode(local)
        var known = mark
        repeat(ATTEMPTS) {
            val headers = auth() + listOfNotNull(known?.let { "If-None-Match" to it.etag })
            val read = transport.send(SyncRequest("GET", url, headers, null))
                ?: return SyncOutcome.Failed(SyncError.Offline)
            val push: Push = when (read.status) {
                304 -> {
                    val agreed = known ?: return SyncOutcome.Failed(SyncError.Server)
                    if (SyncKeys.digest(held) == agreed.digest) return SyncOutcome.Synced(null, agreed)
                    Push(held, null, "If-Match" to agreed.etag)
                }
                200 -> {
                    val etag = read.etag ?: return SyncOutcome.Failed(SyncError.Server)
                    val remote = keys.open(read.body) ?: return SyncOutcome.Failed(SyncError.Unreadable)
                    val merged = try {
                        local.merging(decode(remote.decodeToString()))
                    } catch (e: SyncFailure) {
                        return SyncOutcome.Failed(e.error)
                    }
                    val bytes = encode(merged)
                    val changed = merged.takeUnless { bytes.contentEquals(held) }
                    if (bytes.contentEquals(remote)) return SyncOutcome.Synced(changed, SyncMark(etag, SyncKeys.digest(bytes)))
                    Push(bytes, changed, "If-Match" to etag)
                }
                404 -> if (createIfMissing) Push(held, null, "If-None-Match" to "*")
                else return SyncOutcome.Failed(SyncError.NotFound)
                else -> return SyncOutcome.Failed(failure(read.status))
            }
            val sealed = keys.seal(push.plain)
            if (sealed.size > SyncProtocol.MAX_DOCUMENT_BYTES) return SyncOutcome.Failed(SyncError.TooLarge)
            val wrote = transport.send(
                SyncRequest("PUT", url, auth() + push.condition + ("Content-Type" to "application/octet-stream"), sealed),
            ) ?: return SyncOutcome.Failed(SyncError.Offline)
            when (wrote.status) {
                in 200..299 -> {
                    val etag = wrote.etag ?: return SyncOutcome.Failed(SyncError.Server)
                    return SyncOutcome.Synced(push.merged, SyncMark(etag, SyncKeys.digest(push.plain)))
                }
                // why: another device pushed between this read and this write — read it in, try again.
                412 -> known = null
                else -> return SyncOutcome.Failed(failure(wrote.status))
            }
        }
        return SyncOutcome.Failed(SyncError.Conflict)
    }

    private class Push(val plain: ByteArray, val merged: StoredBoxes?, val condition: Pair<String, String>)

    private class SyncFailure(val error: SyncError) : Exception()

    private fun auth(): Map<String, String> = mapOf("Authorization" to "Bearer " + keys.authToken)

    private fun encode(boxes: StoredBoxes): ByteArray = BoxBackup.encode(boxes).encodeToByteArray()

    /** The document's boxes — or a [SyncFailure] telling a newer app's document from a broken one. */
    private fun decode(json: String): StoredBoxes = try {
        BoxBackup.decode(json)
    } catch (e: StoreFormatException) {
        val version = runCatching {
            ((StoreJson.json.parseToJsonElement(json) as? JsonObject)?.get("schemaVersion") as? JsonPrimitive)?.intOrNull
        }.getOrNull()
        throw SyncFailure(if ((version ?: 0) > STORE_SCHEMA_VERSION) SyncError.NewerApp else SyncError.Unreadable)
    }

    private fun failure(status: Int): SyncError = when (status) {
        401, 403 -> SyncError.Refused
        404 -> SyncError.NotFound
        413 -> SyncError.TooLarge
        429 -> SyncError.Busy
        else -> SyncError.Server
    }

    private companion object {
        /** Reads and pushes before a sync gives up to a device that keeps winning the race. */
        const val ATTEMPTS = 4
    }
}

/**
 * What a sync leaves for the next one: the server's version it last agreed with, and the digest
 * of the document that version holds. Not secret — the platform keeps both beside its settings.
 */
data class SyncMark(val etag: String, val digest: String)

sealed class SyncOutcome {
    /**
     * The server and this device agree. [merged] is the boxes to hand the store's import path,
     * or null where the server held nothing this device lacked; keep [mark] for the next sync.
     */
    data class Synced(val merged: StoredBoxes?, val mark: SyncMark) : SyncOutcome()

    /** Nothing was written here; what the server holds is unchanged unless the error says otherwise. */
    data class Failed(val error: SyncError) : SyncOutcome()
}

enum class SyncError {
    /** No answer from the server: offline, or it is down. Try again on the next trigger. */
    Offline,

    /** No document under this pairing: a mistyped code, or one deleted or expired on the server. */
    NotFound,

    /** The server refused the pairing's token — the document belongs to another secret. */
    Refused,

    /** The box outgrew [SyncProtocol.MAX_DOCUMENT_BYTES]. */
    TooLarge,

    /** Too many requests from this device or network; the next trigger will do. */
    Busy,

    /** The document does not open with this pairing's key, or is not a box document. */
    Unreadable,

    /** The document was written by a newer app whose box this one cannot read: update the app. */
    NewerApp,

    /** The server answered with something this app does not expect. */
    Server,

    /** Other devices kept pushing between every read and write; the next trigger will do. */
    Conflict,
}
