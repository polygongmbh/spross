package net.spross.kern.sync

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * A signed-in device: the server, the account's email address and this device's token.
 * The platform keeps [token] in its secure storage (Keychain, Keystore-backed preferences)
 * and the other two beside its settings; signing out forgets all three and keeps the box.
 */
data class SyncAccount(val baseUrl: String, val email: String, val token: String)

/**
 * Signing a device in, by the code mailed to the learner's address or by a link code
 * another signed-in device shows ([SyncClient.linkCode]). The first sign-in with an address
 * creates its account; there is no password.
 *
 * Blocking, as [SyncTransport] is: call it off the main thread.
 */
class SyncSignIn(private val transport: SyncTransport, private val baseUrl: String) {

    /**
     * Mails a code to [email] (already [SyncInput.email]); [language] is the app's chrome language,
     * which the mail is written in. Null once the server took the request.
     */
    fun requestCode(email: String, language: String): SyncError? {
        val response = post(baseUrl + SyncProtocol.CODE_PATH, CodeRequest(email, language), CodeRequest.serializer())
            ?: return SyncError.Offline
        return if (response.status in 200..299) null else syncFailure(response.status)
    }

    /** The mailed [code] (already [SyncInput.code]) traded for this device's token. */
    fun verify(email: String, code: String): SignInOutcome =
        signedIn(baseUrl, post(baseUrl + SyncProtocol.VERIFY_PATH, VerifyRequest(email, code), VerifyRequest.serializer()))

    private fun <T> post(url: String, body: T, serializer: KSerializer<T>): SyncResponse? =
        transport.send(jsonPost(url, Json.encodeToString(serializer, body), emptyMap()))

    companion object {
        /** A second device signing in with what it scanned or typed ([SyncInput.link]), on the server it names. */
        fun redeem(link: LinkInput, transport: SyncTransport): SignInOutcome = signedIn(
            link.baseUrl,
            transport.send(
                jsonPost(link.baseUrl + SyncProtocol.REDEEM_PATH, Json.encodeToString(RedeemRequest.serializer(), RedeemRequest(link.code)), emptyMap()),
            ),
        )

        private fun signedIn(baseUrl: String, response: SyncResponse?): SignInOutcome {
            if (response == null) return SignInOutcome.Failed(SyncError.Offline)
            if (response.status !in 200..299) {
                return SignInOutcome.Failed(if (response.status == 401) SyncError.WrongCode else syncFailure(response.status))
            }
            val answer = runCatching { lenient.decodeFromString(SignedIn.serializer(), response.body.decodeToString()) }
                .getOrNull() ?: return SignInOutcome.Failed(SyncError.Server)
            return SignInOutcome.SignedIn(SyncAccount(baseUrl, answer.email, answer.token))
        }
    }
}

sealed class SignInOutcome {
    /** Keep [account] ([SyncAccount] says where), then run the first [SyncClient.sync] with no mark. */
    data class SignedIn(val account: SyncAccount) : SignInOutcome()

    data class Failed(val error: SyncError) : SignInOutcome()
}

/** A server that grows a field an older app does not know still answers that app. */
internal val lenient = Json { ignoreUnknownKeys = true }

internal fun jsonPost(url: String, json: String, headers: Map<String, String>): SyncRequest =
    SyncRequest("POST", url, headers + ("Content-Type" to "application/json"), json.encodeToByteArray())

/** What a status the caller has no more specific reading for means. */
internal fun syncFailure(status: Int): SyncError = when (status) {
    401 -> SyncError.SignedOut
    413 -> SyncError.TooLarge
    429 -> SyncError.Busy
    else -> SyncError.Server
}
