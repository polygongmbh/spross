package net.spross.kern.sync

/**
 * The one thing a sync asks of its platform: send this request and hand back what came.
 *
 * Every decision — which request, which headers, what a status means, when to retry — is
 * [SyncClient]'s; the platform only moves bytes over its own HTTP stack (URLSession,
 * HttpURLConnection). Blocking rather than suspending: a sync is two or three requests,
 * the caller already runs it off the main thread as it does every heavy kern call,
 * and kern stays free of a coroutine runtime and the HTTP client a shared one would bring.
 */
fun interface SyncTransport {
    /**
     * The server's answer, whatever its status — or null where none came:
     * no connection, a timeout, a name that does not resolve.
     */
    fun send(request: SyncRequest): SyncResponse?
}

/** [headers] are sent as given; [body] is null for a GET and a DELETE. */
class SyncRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String>,
    val body: ByteArray?,
)

/** [etag] is the `ETag` header as sent, quotes included; [body] is empty where there was none. */
class SyncResponse(
    val status: Int,
    val etag: String?,
    val body: ByteArray,
)
