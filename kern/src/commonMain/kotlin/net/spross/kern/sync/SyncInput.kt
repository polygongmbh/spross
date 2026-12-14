package net.spross.kern.sync

/**
 * What the learner types or scans on the way to signing in, read the one way both apps and
 * the server read it: each answer is the normalized value, or null where the input is not one yet,
 * which is also when the screen's button stays off.
 */
object SyncInput {

    /**
     * An email address, trimmed and lowercased — the account's name on the server.
     * Only the shape is checked (one `@`, a dot in the domain, no spaces); the mailed code proves the rest.
     */
    fun email(text: String): String? {
        val address = text.trim().lowercase()
        val at = address.indexOf('@')
        if (at <= 0 || at != address.lastIndexOf('@') || address.length > 254) return null
        val domain = address.substring(at + 1)
        if (domain.length < 3 || '.' !in domain || domain.startsWith('.') || domain.endsWith('.')) return null
        return address.takeIf { it.none { c -> c.isWhitespace() || c.code < 0x21 } }
    }

    /** The mailed code as digits, spaces and dashes ignored. */
    fun code(text: String): String? {
        val digits = text.filterNot { it.isWhitespace() || it == '-' }
        return digits.takeIf { it.length == SyncProtocol.CODE_DIGITS && it.all { c -> c in '0'..'9' } }
    }

    /**
     * A second device's way in, scanned or typed: a whole link `<server>/signin#<code>`,
     * or the bare code with any case, spacing and dashes, which signs in on [SyncProtocol.DEFAULT_BASE_URL] where one is set.
     * A link to plain `http` is refused but for this machine and an emulator's host.
     */
    fun link(text: String): LinkInput? {
        val trimmed = text.trim()
        val hash = trimmed.indexOf('#')
        val server = if (hash < 0) SyncProtocol.DEFAULT_BASE_URL ?: return null
        else server(trimmed.substring(0, hash).removeSuffix(SyncProtocol.SIGN_IN_PATH)) ?: return null
        val code = linkCode(if (hash < 0) trimmed else trimmed.substring(hash + 1)) ?: return null
        return LinkInput(server, code)
    }

    /** A link code as the server keeps it: Crockford base32, upper case, `O` read as `0`, `I` and `L` as `1`. */
    fun linkCode(text: String): String? {
        val symbols = text.uppercase().filterNot { it == '-' || it.isWhitespace() }
            .map { symbol ->
                when (symbol) {
                    'O' -> '0'
                    'I', 'L' -> '1'
                    else -> symbol.takeIf { it in ALPHABET } ?: return null
                }
            }
        return symbols.takeIf { it.size == SyncProtocol.LINK_CODE_SYMBOLS }?.joinToString("")
    }

    /** A link code grouped for reading aloud or typing: `ABCD-EFGH`. */
    fun grouped(code: String): String = code.chunked(4).joinToString("-")

    /** The link a second device scans: [code] on [baseUrl]. */
    fun linkOf(baseUrl: String, code: String): String = baseUrl + SyncProtocol.SIGN_IN_PATH + "#" + code

    /** [SyncProtocol.LINK_CODE_SYMBOLS] symbols from five random bytes — the server's, whose randomness it is. */
    fun linkCodeOf(random: ByteArray): String {
        require(random.size == 5) { "a link code takes 5 bytes" }
        val bits = random.fold(0L) { acc, byte -> (acc shl 8) or (byte.toLong() and 0xff) }
        return (SyncProtocol.LINK_CODE_SYMBOLS - 1 downTo 0)
            .map { ALPHABET[((bits shr (it * 5)) and 31).toInt()] }
            .joinToString("")
    }

    /** https anywhere; plain http only to this machine or an emulator's host, for tests. */
    internal fun server(url: String): String? {
        val base = url.trim().trimEnd('/')
        val host = base.substringAfter("://").substringBefore('/').substringBefore(':')
        return when {
            base.startsWith("https://") && host.isNotEmpty() -> base
            base.startsWith("http://") && host in setOf("localhost", "127.0.0.1", "10.0.2.2") -> base
            else -> null
        }
    }

    private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
}

/** A link code and the server it signs in on. */
data class LinkInput(val baseUrl: String, val code: String)
