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
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.routing
import io.ktor.utils.io.readRemaining
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.readByteArray
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import net.spross.kern.sync.CodeRequest
import net.spross.kern.sync.LinkCode
import net.spross.kern.sync.RedeemRequest
import net.spross.kern.sync.SignedIn
import net.spross.kern.sync.SyncInput
import net.spross.kern.sync.SyncProtocol
import net.spross.kern.sync.VerifyRequest

/**
 * The sync server: accounts named by an email address, signed in by a mailed code or by a code
 * another of the account's devices shows, each holding one box document and the version it is at.
 * It never merges and never reads the document — the devices merge (`docs/sync.md`).
 */
fun Application.syncServer(
    store: AccountStore,
    limits: Limits,
    mailer: Mailer,
    codes: SignInCodes = SignInCodes(),
    sweeps: Boolean = true,
) {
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
                if (expired > 0) log.info("expired $expired accounts idle past ${limits.retention}")
                limits.prune()
                codes.prune()
                delay(6.hours)
            }
        }
    }
    routing {
        get("/healthz") { call.respondText("ok") }
        get(SyncProtocol.SIGN_IN_PATH) { call.respondText(SIGN_IN_PAGE, ContentType.Text.Html) }

        post(SyncProtocol.CODE_PATH) {
            if (!call.allowed(limits.perAddress, call.address())) return@post
            val ask = call.body(CodeRequest.serializer()) ?: return@post
            val email = SyncInput.email(ask.email) ?: return@post call.respond(HttpStatusCode.BadRequest)
            if (!call.allowed(limits.codesPerAddress, call.address()) || !call.allowed(limits.codesPerEmail, email)) return@post
            val code = codes.issue(email)
            val sent = withContext(Dispatchers.IO) {
                runCatching {
                    mailer.send(email, SignInMail.subject(code, ask.language), SignInMail.text(code, ask.language, codes.ttl.inWholeMinutes))
                }
            }
            sent.exceptionOrNull()?.let { call.application.log.warn("sign-in mail failed: ${it.message}") }
            call.respond(if (sent.isSuccess) HttpStatusCode.NoContent else HttpStatusCode.ServiceUnavailable)
        }
        post(SyncProtocol.VERIFY_PATH) {
            if (!call.allowed(limits.perAddress, call.address())) return@post
            val ask = call.body(VerifyRequest.serializer()) ?: return@post
            val email = SyncInput.email(ask.email) ?: return@post call.respond(HttpStatusCode.BadRequest)
            when (codes.check(email, ask.code)) {
                SignInCodes.Check.Wrong -> call.respond(HttpStatusCode.Unauthorized)
                SignInCodes.Check.Exhausted -> call.respond(HttpStatusCode.TooManyRequests)
                SignInCodes.Check.Accepted -> call.signedIn(withContext(Dispatchers.IO) { store.signIn(email) }, email)
            }
        }
        post(SyncProtocol.REDEEM_PATH) {
            if (!call.allowed(limits.perAddress, call.address()) || !call.allowed(limits.redeemsPerAddress, call.address())) return@post
            val ask = call.body(RedeemRequest.serializer()) ?: return@post
            val account = SyncInput.linkCode(ask.code)?.let { codes.redeem(it) } ?: return@post call.respond(HttpStatusCode.Unauthorized)
            val token = withContext(Dispatchers.IO) { store.signInTo(account) } ?: return@post call.respond(HttpStatusCode.Unauthorized)
            call.signedIn(token, store.emailOf(account).orEmpty())
        }
        post(SyncProtocol.LINK_PATH) {
            val (account, _) = call.admitted(store, limits) ?: return@post
            if (!call.allowed(limits.linksPerAccount, account)) return@post
            val body = Json.encodeToString(LinkCode.serializer(), LinkCode(codes.link(account), codes.ttl.inWholeSeconds.toInt()))
            call.respondText(body, ContentType.Application.Json)
        }
        post(SyncProtocol.SIGN_OUT_PATH) {
            val (account, token) = call.admitted(store, limits) ?: return@post
            withContext(Dispatchers.IO) { store.signOut(account, token) }
            call.respond(HttpStatusCode.NoContent)
        }
        delete(SyncProtocol.ACCOUNT_PATH) {
            val (account, _) = call.admitted(store, limits) ?: return@delete
            withContext(Dispatchers.IO) { store.delete(account) }
            call.respond(HttpStatusCode.NoContent)
        }

        get(SyncProtocol.BOX_PATH) {
            val (account, _) = call.admitted(store, limits) ?: return@get
            call.answer(withContext(Dispatchers.IO) { store.read(account, call.request.headers[HttpHeaders.IfNoneMatch]) })
        }
        put(SyncProtocol.BOX_PATH) {
            val (account, _) = call.admitted(store, limits) ?: return@put
            val ifMatch = call.request.headers[HttpHeaders.IfMatch]
            val create = call.request.headers[HttpHeaders.IfNoneMatch] == "*"
            if (ifMatch == null && !create) return@put call.respond(HttpStatusCode(428, "Precondition Required"))
            if (!call.allowed(limits.writesPerAccount, account)) return@put
            val document = call.receiveAtMost(SyncProtocol.MAX_DOCUMENT_BYTES) ?: return@put
            if (document.isEmpty()) return@put call.respond(HttpStatusCode.BadRequest)
            call.answer(withContext(Dispatchers.IO) { store.write(account, document, ifMatch, create, limits.capacityBytes) })
        }
    }
}

private val bearer = Regex("Bearer ([0-9a-f]{32}\\.[A-Za-z0-9_-]{43})")
private val json = Json { ignoreUnknownKeys = true }

/** The account and token a request signs in with, or null once the call has been answered with why not. */
private suspend fun ApplicationCall.admitted(store: AccountStore, limits: Limits): Pair<String, String>? {
    if (!allowed(limits.perAddress, address())) return null
    val token = request.headers[HttpHeaders.Authorization]?.let { bearer.matchEntire(it)?.groupValues?.get(1) }
    val account = token?.let { withContext(Dispatchers.IO) { store.accountOf(it) } }
        ?: return null.also { respond(HttpStatusCode.Unauthorized) }
    return account to token
}

/** Whether [key] may make one more request on [limit]; a refusal is answered here. */
private suspend fun ApplicationCall.allowed(limit: RateLimit, key: String): Boolean =
    limit.allow(key).also { if (!it) respond(HttpStatusCode.TooManyRequests) }

/** A JSON body of at most a few KB, or null once the call has been answered with why not. */
private suspend fun <T> ApplicationCall.body(strategy: DeserializationStrategy<T>): T? {
    val bytes = receiveAtMost(4096) ?: return null
    return runCatching { json.decodeFromString(strategy, bytes.decodeToString()) }.getOrNull()
        ?: null.also { respond(HttpStatusCode.BadRequest) }
}

private suspend fun ApplicationCall.receiveAtMost(max: Int): ByteArray? {
    if ((request.contentLength() ?: 0) > max) return null.also { respond(HttpStatusCode.PayloadTooLarge) }
    val bytes = receiveChannel().readRemaining(max + 1L).readByteArray()
    return bytes.takeIf { it.size <= max } ?: null.also { respond(HttpStatusCode.PayloadTooLarge) }
}

private suspend fun ApplicationCall.signedIn(token: String, email: String) {
    response.header(HttpHeaders.CacheControl, "no-store")
    respondText(Json.encodeToString(SignedIn.serializer(), SignedIn(token, email)), ContentType.Application.Json)
}

/** Caddy, the only thing that reaches this port, names the client in X-Forwarded-For. */
private fun ApplicationCall.address(): String =
    request.headers["X-Forwarded-For"]?.substringBefore(',')?.trim() ?: request.origin.remoteHost

private suspend fun ApplicationCall.answer(outcome: AccountStore.Outcome) {
    response.header(HttpHeaders.CacheControl, "no-store")
    when (outcome) {
        is AccountStore.Outcome.Found -> {
            response.header(HttpHeaders.ETag, outcome.etag)
            respondBytes(outcome.document, ContentType.Application.Json)
        }
        is AccountStore.Outcome.Unchanged -> {
            response.header(HttpHeaders.ETag, outcome.etag)
            respond(HttpStatusCode.NotModified)
        }
        is AccountStore.Outcome.Written -> {
            response.header(HttpHeaders.ETag, outcome.etag)
            respond(if (outcome.created) HttpStatusCode.Created else HttpStatusCode.NoContent)
        }
        AccountStore.Outcome.Missing -> respond(HttpStatusCode.NotFound)
        AccountStore.Outcome.Stale -> respond(HttpStatusCode.PreconditionFailed)
        AccountStore.Outcome.Full -> respond(HttpStatusCode.InsufficientStorage)
    }
}

/** What a scanned sign-in link opens in a browser: the fragment carrying the code never left the phone. */
private val SIGN_IN_PAGE = """
    <!doctype html><html lang="en"><head><meta charset="utf-8">
    <meta name="viewport" content="width=device-width,initial-scale=1"><title>Spross sync</title></head>
    <body style="font-family:system-ui;max-width:32rem;margin:3rem auto;padding:0 1rem">
    <h1>Spross sync</h1>
    <p>This code signs a device in to your Spross account.
    Open Spross on that device and scan it under Settings, Sync.</p>
    <p lang="de">Dieser Code meldet ein Gerät bei deinem Spross-Konto an.
    Öffne Spross auf dem Gerät und scanne ihn in den Einstellungen unter Synchronisation.</p>
    </body></html>
""".trimIndent()
