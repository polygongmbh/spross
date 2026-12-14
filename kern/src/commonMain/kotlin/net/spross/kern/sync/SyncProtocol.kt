package net.spross.kern.sync

import kotlinx.serialization.Serializable

/**
 * What the app and the sync server (`server/`) agree on — one home for both, since the
 * server builds against kern's JVM target. The wire is written out for a client in another
 * language in `docs/sync.md`, and `SyncWireTest` pins it.
 */
object SyncProtocol {
    /**
     * Where a sign-in goes unless a scanned link names another server;
     * null hides sign-in on the phones until sync has run end to end on real devices
     * (`https://spross-sync.polygon.gmbh` then, `docs/backlog.md`).
     */
    val DEFAULT_BASE_URL: String? = null

    /** The largest box document the server stores — far above a heavy learner's box, far below what fills its disk. */
    const val MAX_DOCUMENT_BYTES: Int = 4 * 1024 * 1024

    /** How many digits the mailed sign-in code has. */
    const val CODE_DIGITS: Int = 6

    /** How many symbols a second device's link code has (Crockford base32, 40 bits). */
    const val LINK_CODE_SYMBOLS: Int = 8

    /** Asks for a sign-in code by mail: [CodeRequest] → `204`. */
    const val CODE_PATH: String = "/v1/auth/code"

    /** Trades the mailed code for a device token: [VerifyRequest] → [SignedIn]. */
    const val VERIFY_PATH: String = "/v1/auth/verify"

    /** A signed-in device asks for a short-lived code another device can sign in with → [LinkCode]. */
    const val LINK_PATH: String = "/v1/auth/link"

    /** Trades a link code for a device token: [RedeemRequest] → [SignedIn]. */
    const val REDEEM_PATH: String = "/v1/auth/redeem"

    /** Revokes the token the request carries → `204`. */
    const val SIGN_OUT_PATH: String = "/v1/auth/signout"

    /** The account's one box document: `GET`, and `PUT` under `If-Match` or `If-None-Match: *`. */
    const val BOX_PATH: String = "/v1/box"

    /** `DELETE` removes the account, its box document and every device token. */
    const val ACCOUNT_PATH: String = "/v1/account"

    /** What a scanned link opens in a browser that is not the app: `<server>/signin#<link code>`. */
    const val SIGN_IN_PATH: String = "/signin"
}

/** `POST` [SyncProtocol.CODE_PATH]; [language] picks the mail's language (`de`, else English). */
@Serializable
data class CodeRequest(val email: String, val language: String? = null)

/** `POST` [SyncProtocol.VERIFY_PATH]. */
@Serializable
data class VerifyRequest(val email: String, val code: String)

/** `POST` [SyncProtocol.REDEEM_PATH]. */
@Serializable
data class RedeemRequest(val code: String)

/** What a sign-in answers: this device's token, and the account's address as the server keeps it. */
@Serializable
data class SignedIn(val token: String, val email: String)

/** What [SyncProtocol.LINK_PATH] answers: the code, ungrouped, and how many seconds it works. */
@Serializable
data class LinkCode(val code: String, val expiresIn: Int)
