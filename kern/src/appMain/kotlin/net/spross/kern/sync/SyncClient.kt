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
 * A signed-in device's dealings with its account: one sync, a link code for another device,
 * signing out, deleting the account.
 *
 * A sync reads the account's box document, merges it with the boxes held here
 * ([net.spross.kern.store.BoxMerge]) and pushes the result back; the server stores the document
 * and never merges. A push is conditional on the version just read (`If-Match`), so two devices
 * pushing at once cannot overwrite each other: the one refused reads again, merges again and pushes again.
 * A device that already holds the server's version asks with `If-None-Match` and is told so
 * without the document, which makes a sync with nothing new one small request.
 *
 * Blocking, as [SyncTransport] is: call it off the main thread.
 * What a sync returns to merge in is handed to the store's import path, which merges it with the
 * box as it stands by then — an answer given while the sync ran survives.
 */
class SyncClient(private val account: SyncAccount, private val transport: SyncTransport) {

    private val boxUrl get() = account.baseUrl + SyncProtocol.BOX_PATH

    /**
     * One sync; [mark] is what the last one left behind, null on the first after signing in.
     * An account with no document yet gets this device's boxes as its first.
     */
    fun sync(local: StoredBoxes, mark: SyncMark?): SyncOutcome {
        val held = encode(local)
        var known = mark
        repeat(ATTEMPTS) {
            val read = transport.send(SyncRequest("GET", boxUrl, auth() + listOfNotNull(known?.let { "If-None-Match" to it.etag }), null))
                ?: return SyncOutcome.Failed(SyncError.Offline)
            val push: Push = when (read.status) {
                304 -> {
                    val agreed = known ?: return SyncOutcome.Failed(SyncError.Server)
                    if (digest(held) == agreed.digest) return SyncOutcome.Synced(null, agreed)
                    Push(held, null, "If-Match" to agreed.etag)
                }
                200 -> {
                    val etag = read.etag ?: return SyncOutcome.Failed(SyncError.Server)
                    val merged = try {
                        local.merging(decode(read.body.decodeToString()))
                    } catch (e: SyncFailure) {
                        return SyncOutcome.Failed(e.error)
                    }
                    val bytes = encode(merged)
                    val changed = merged.takeUnless { bytes.contentEquals(held) }
                    if (bytes.contentEquals(read.body)) return SyncOutcome.Synced(changed, SyncMark(etag, digest(bytes)))
                    Push(bytes, changed, "If-Match" to etag)
                }
                404 -> Push(held, null, "If-None-Match" to "*")
                else -> return SyncOutcome.Failed(syncFailure(read.status))
            }
            if (push.document.size > SyncProtocol.MAX_DOCUMENT_BYTES) return SyncOutcome.Failed(SyncError.TooLarge)
            val wrote = transport.send(
                SyncRequest("PUT", boxUrl, auth() + push.condition + ("Content-Type" to "application/json"), push.document),
            ) ?: return SyncOutcome.Failed(SyncError.Offline)
            when (wrote.status) {
                in 200..299 -> {
                    val etag = wrote.etag ?: return SyncOutcome.Failed(SyncError.Server)
                    return SyncOutcome.Synced(push.merged, SyncMark(etag, digest(push.document)))
                }
                // why: another device pushed between this read and this write — read it in, try again.
                412 -> known = null
                else -> return SyncOutcome.Failed(syncFailure(wrote.status))
            }
        }
        return SyncOutcome.Failed(SyncError.Conflict)
    }

    /** A short-lived code another device signs in with — shown as [LinkOutcome.Linked.link]'s QR and as the grouped code. */
    fun linkCode(): LinkOutcome {
        val response = transport.send(jsonPost(account.baseUrl + SyncProtocol.LINK_PATH, "{}", auth()))
            ?: return LinkOutcome.Failed(SyncError.Offline)
        if (response.status !in 200..299) return LinkOutcome.Failed(syncFailure(response.status))
        val answer = runCatching { lenient.decodeFromString(LinkCode.serializer(), response.body.decodeToString()) }
            .getOrNull() ?: return LinkOutcome.Failed(SyncError.Server)
        return LinkOutcome.Linked(
            code = SyncInput.grouped(answer.code),
            link = SyncInput.linkOf(account.baseUrl, answer.code),
            expiresInSeconds = answer.expiresIn,
        )
    }

    /**
     * Revokes this device's token. The platform forgets the account whatever this answers —
     * a token the server still holds stops working once the account is deleted or idles out.
     */
    fun signOut(): SyncError? = simple(jsonPost(account.baseUrl + SyncProtocol.SIGN_OUT_PATH, "{}", auth()))

    /** The account, its box document and every device's token off the server; null once they are gone. */
    fun deleteAccount(): SyncError? = simple(SyncRequest("DELETE", account.baseUrl + SyncProtocol.ACCOUNT_PATH, auth(), null))

    private fun simple(request: SyncRequest): SyncError? {
        val response = transport.send(request) ?: return SyncError.Offline
        return if (response.status in 200..299 || response.status == 401) null else syncFailure(response.status)
    }

    private class Push(val document: ByteArray, val merged: StoredBoxes?, val condition: Pair<String, String>)

    private class SyncFailure(val error: SyncError) : Exception()

    private fun auth(): Map<String, String> = mapOf("Authorization" to "Bearer " + account.token)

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

    private companion object {
        /** Reads and pushes before a sync gives up to a device that keeps winning the race. */
        const val ATTEMPTS = 4

        /** FNV-1a 64 over the document: tells an unchanged box from a changed one, nothing more. */
        fun digest(bytes: ByteArray): String {
            var hash = 0xcbf29ce484222325uL
            for (byte in bytes) {
                hash = hash xor byte.toUByte().toULong()
                hash *= 0x100000001b3uL
            }
            return hash.toString(16)
        }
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

    /** Nothing was written here; what the server holds is unchanged. */
    data class Failed(val error: SyncError) : SyncOutcome()
}

sealed class LinkOutcome {
    /** [code] grouped for reading, [link] for the QR, both good for [expiresInSeconds]. */
    data class Linked(val code: String, val link: String, val expiresInSeconds: Int) : LinkOutcome()

    data class Failed(val error: SyncError) : LinkOutcome()
}

/**
 * Why a sync or a sign-in did not happen, and what the screen says: the [quiet] ones are retried
 * by the next trigger and show at most as the time of the last sync; the rest each have their line.
 */
enum class SyncError(val quiet: Boolean) {
    /** No answer from the server: offline, or it is down. */
    Offline(true),

    /** Too many requests from this device, network or address; later will do. */
    Busy(true),

    /** The server answered with something this app does not expect. */
    Server(true),

    /** Other devices kept pushing between every read and write. */
    Conflict(true),

    /** The token no longer counts — signed out elsewhere, or the account was deleted: forget the account, keep the box. */
    SignedOut(false),

    /** The mailed code or the link code is wrong, used or expired. */
    WrongCode(false),

    /** The box outgrew [SyncProtocol.MAX_DOCUMENT_BYTES]. */
    TooLarge(false),

    /** The account's document was written by a newer app whose box this one cannot read: update the app. */
    NewerApp(false),

    /** The account's document is not a box document. */
    Unreadable(false),
}
