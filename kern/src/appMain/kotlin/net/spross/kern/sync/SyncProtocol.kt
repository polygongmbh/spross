package net.spross.kern.sync

/**
 * What the app and the sync server (`server/`) agree on — one home for both, since the
 * server builds against kern's JVM target. The wire and the blob are written out for a
 * client in another language in `docs/sync.md`.
 */
object SyncProtocol {
    /** Where a fresh pairing points; a paired device keeps the server its pairing names. */
    const val DEFAULT_BASE_URL: String = "https://spross-sync.polygon.gmbh"

    /** The blob's first byte, and the `v1` in every path. */
    const val FORMAT_VERSION: Int = 1

    /** The largest blob the server stores — far above a heavy learner's box, far below what fills its disk. */
    const val MAX_DOCUMENT_BYTES: Int = 4 * 1024 * 1024

    /** A document id is this many lowercase hex characters. */
    const val DOCUMENT_ID_LENGTH: Int = 32

    /** The path of one learner's document under a server's base URL. */
    fun documentPath(documentId: String): String = "/v$FORMAT_VERSION/boxes/$documentId"

    /** The page a scanned pairing link opens in a browser that is not the app. */
    const val PAIR_PATH: String = "/pair"
}
