package net.spross.server

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.origin
import io.ktor.server.request.contentLength
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.utils.io.readRemaining
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.readByteArray
import net.spross.kern.sync.SyncProtocol

/**
 * The sync server: it keeps one sealed blob per learner and the version it is at, and that is all.
 * It cannot open a blob, never merges two, and knows no name, address or device —
 * the devices merge, and only they hold the key (`docs/sync.md`).
 */
fun Application.syncServer(store: DocumentStore, limits: Limits, sweeps: Boolean = true) {
    install(CORS) {
        // why: a browser reader of the synced box would run on spross.net; no other page may ask.
        allowHost("spross.net", schemes = listOf("https"))
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.IfMatch)
        allowHeader(HttpHeaders.IfNoneMatch)
        allowHeader(HttpHeaders.ContentType)
        exposeHeader(HttpHeaders.ETag)
    }
    if (sweeps) {
        launch(Dispatchers.IO) {
            while (true) {
                val expired = store.expire(limits.retention)
                if (expired > 0) log.info("expired $expired documents idle past ${limits.retention}")
                limits.prune()
                delay(6.hours)
            }
        }
    }
    routing {
        get("/healthz") { call.respondText("ok") }
        get(SyncProtocol.PAIR_PATH) { call.respondText(PAIR_PAGE, ContentType.Text.Html) }
        route(SyncProtocol.documentPath("{id}")) {
            get {
                val (id, token) = call.admitted(limits) ?: return@get
                call.answer(withContext(Dispatchers.IO) { store.read(id, token, call.request.headers[HttpHeaders.IfNoneMatch]) })
            }
            put {
                val (id, token) = call.admitted(limits) ?: return@put
                val ifMatch = call.request.headers[HttpHeaders.IfMatch]
                val create = call.request.headers[HttpHeaders.IfNoneMatch] == "*"
                if (ifMatch == null && !create) return@put call.respond(HttpStatusCode(428, "Precondition Required"))
                if (!limits.writesPerDocument.allow(id)) return@put call.respond(HttpStatusCode.TooManyRequests)
                if (create && !limits.createsPerAddress.allow(call.address())) {
                    return@put call.respond(HttpStatusCode.TooManyRequests)
                }
                val max = SyncProtocol.MAX_DOCUMENT_BYTES
                if ((call.request.contentLength() ?: 0) > max) return@put call.respond(HttpStatusCode.PayloadTooLarge)
                val blob = call.receiveChannel().readRemaining(max + 1L).readByteArray()
                if (blob.size > max) return@put call.respond(HttpStatusCode.PayloadTooLarge)
                if (blob.isEmpty()) return@put call.respond(HttpStatusCode.BadRequest)
                call.answer(withContext(Dispatchers.IO) { store.write(id, token, blob, ifMatch, create, limits.capacityBytes) })
            }
            delete {
                val (id, token) = call.admitted(limits) ?: return@delete
                call.answer(withContext(Dispatchers.IO) { store.delete(id, token) })
            }
        }
    }
}

private val documentId = Regex("[0-9a-f]{${SyncProtocol.DOCUMENT_ID_LENGTH}}")
private val bearer = Regex("Bearer ([A-Za-z0-9_-]{43})")

/** The document id and write token, or null once the call has been answered with why not. */
private suspend fun ApplicationCall.admitted(limits: Limits): Pair<String, String>? {
    if (!limits.perAddress.allow(address())) return null.also { respond(HttpStatusCode.TooManyRequests) }
    val id = parameters["id"]?.takeIf { documentId.matches(it) }
        ?: return null.also { respond(HttpStatusCode.NotFound) }
    val token = request.headers[HttpHeaders.Authorization]?.let { bearer.matchEntire(it)?.groupValues?.get(1) }
        ?: return null.also { respond(HttpStatusCode.Unauthorized) }
    return id to token
}

/** Caddy, the only thing that reaches this port, names the client in X-Forwarded-For. */
private fun ApplicationCall.address(): String =
    request.headers["X-Forwarded-For"]?.substringBefore(',')?.trim() ?: request.origin.remoteHost

private suspend fun ApplicationCall.answer(outcome: DocumentStore.Outcome) {
    response.header(HttpHeaders.CacheControl, "no-store")
    when (outcome) {
        is DocumentStore.Outcome.Found -> {
            response.header(HttpHeaders.ETag, outcome.etag)
            respondBytes(outcome.blob, ContentType.Application.OctetStream)
        }
        is DocumentStore.Outcome.Unchanged -> {
            response.header(HttpHeaders.ETag, outcome.etag)
            respond(HttpStatusCode.NotModified)
        }
        is DocumentStore.Outcome.Written -> {
            response.header(HttpHeaders.ETag, outcome.etag)
            respond(if (outcome.created) HttpStatusCode.Created else HttpStatusCode.NoContent)
        }
        DocumentStore.Outcome.Deleted -> respond(HttpStatusCode.NoContent)
        DocumentStore.Outcome.Missing -> respond(HttpStatusCode.NotFound)
        DocumentStore.Outcome.Refused -> respond(HttpStatusCode.Forbidden)
        DocumentStore.Outcome.Stale -> respond(HttpStatusCode.PreconditionFailed)
        DocumentStore.Outcome.Full -> respond(HttpStatusCode.InsufficientStorage)
    }
}

/** What a pairing link opens in a browser: the fragment carrying the code never left the phone. */
private val PAIR_PAGE = """
    <!doctype html><html lang="en"><head><meta charset="utf-8">
    <meta name="viewport" content="width=device-width,initial-scale=1"><title>Spross sync</title></head>
    <body style="font-family:system-ui;max-width:32rem;margin:3rem auto;padding:0 1rem">
    <h1>Spross sync</h1>
    <p>This code pairs a device with your Spross box.
    Open Spross on the other device and scan it from the sync setting.</p>
    <p lang="de">Dieser Code verbindet ein Gerät mit Ihrer Spross-Box.
    Öffnen Sie Spross auf dem anderen Gerät und scannen Sie ihn in der Einstellung zur Synchronisation.</p>
    </body></html>
""".trimIndent()
