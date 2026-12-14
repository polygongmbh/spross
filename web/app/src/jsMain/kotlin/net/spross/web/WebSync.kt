@file:OptIn(ExperimentalJsExport::class)

package net.spross.web

import net.spross.kern.store.StoreCodec
import net.spross.kern.sync.SyncInput
import net.spross.kern.sync.SyncProtocol

/**
 * The sync wire as the page needs it (`docs/sync.md`): where to send what, and what the learner typed, read as the apps read it.
 * The page runs the requests itself, since kern's client blocks on its transport and a page cannot;
 * the merge is [WebApp.merge] and the document [WebApp.document], the ones every sync carries.
 */
@JsExport
object WebSyncWire {
    val defaultBaseUrl: String? = SyncProtocol.DEFAULT_BASE_URL
    val codePath: String = SyncProtocol.CODE_PATH
    val verifyPath: String = SyncProtocol.VERIFY_PATH
    val linkPath: String = SyncProtocol.LINK_PATH
    val redeemPath: String = SyncProtocol.REDEEM_PATH
    val signOutPath: String = SyncProtocol.SIGN_OUT_PATH
    val boxPath: String = SyncProtocol.BOX_PATH
    val accountPath: String = SyncProtocol.ACCOUNT_PATH
    val maxDocumentBytes: Int = SyncProtocol.MAX_DOCUMENT_BYTES

    /** The document version this page writes; a document above it came from a newer app. */
    val schemaVersion: Int = StoreCodec.SCHEMA_VERSION

    /** The address as the account's name, or null where it is not one yet. */
    fun email(text: String): String? = SyncInput.email(text)

    /** The mailed code's digits, or null where they are not a code yet. */
    fun code(text: String): String? = SyncInput.code(text)

    /** A link or a bare link code another device shows: `[server, code]`, or null where it is not one. */
    fun link(text: String): Array<String>? = SyncInput.link(text)?.let { arrayOf(it.baseUrl, it.code) }

    /** A link code grouped for reading: `ABCD-EFGH`. */
    fun grouped(code: String): String = SyncInput.grouped(code)

    /** The link another device opens: [code] on [baseUrl]. */
    fun linkOf(baseUrl: String, code: String): String = SyncInput.linkOf(baseUrl, code)
}
