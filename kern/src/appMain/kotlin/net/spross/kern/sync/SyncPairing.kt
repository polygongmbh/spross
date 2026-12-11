package net.spross.kern.sync

import dev.whyoleg.cryptography.random.CryptographyRandom

/**
 * What makes two devices one learner's: a server and a secret, and nothing that names the learner.
 *
 * The [secret] alone derives the document id, the write token and the key ([SyncKeys]),
 * so it is the whole of what a second device needs, and the server never sees it.
 * It travels as one [link] — the QR's content and what a copy carries — or as the bare [code]
 * typed by hand, which pairs against [SyncProtocol.DEFAULT_BASE_URL].
 * A paired device keeps the server its pairing names, so moving the default strands no one.
 *
 * The platform keeps [link] in its secure storage (Keychain, Keystore-backed preferences) and
 * rebuilds the pairing with [parse].
 */
class SyncPairing private constructor(val baseUrl: String, private val secret: ByteArray) {

    /** The secret grouped for reading aloud or typing: Crockford base32, a check symbol last. */
    val code: String get() = codeOf(secret).chunked(GROUP).joinToString("-")

    /** `<server>/pair#<code>` — the fragment never reaches a server, not even the one named. */
    val link: String get() = baseUrl + SyncProtocol.PAIR_PATH + "#" + codeOf(secret)

    internal val keys: SyncKeys by lazy { SyncKeys(secret) }

    override fun equals(other: Any?): Boolean =
        other is SyncPairing && other.baseUrl == baseUrl && other.secret.contentEquals(secret)

    override fun hashCode(): Int = baseUrl.hashCode() * 31 + secret.contentHashCode()

    companion object {
        internal const val SECRET_BYTES = 16
        private const val GROUP = 4

        /** A new learner's pairing on [baseUrl]. */
        fun fresh(baseUrl: String = SyncProtocol.DEFAULT_BASE_URL): SyncPairing =
            SyncPairing(server(baseUrl) ?: throw IllegalArgumentException("not a sync server: $baseUrl"),
                CryptographyRandom.nextBytes(SECRET_BYTES))

        /**
         * A pairing from what the learner scanned, pasted or typed: a whole [link], or a bare
         * [code] with any case, spacing and dashes. Null where it is neither, or where a symbol
         * was mistyped — the check symbol catches any one wrong symbol and most swapped pairs.
         */
        fun parse(text: String): SyncPairing? {
            val trimmed = text.trim()
            val hash = trimmed.indexOf('#')
            val base = if (hash < 0) SyncProtocol.DEFAULT_BASE_URL
            else server(trimmed.substring(0, hash).removeSuffix(SyncProtocol.PAIR_PATH)) ?: return null
            val secret = secretOf(if (hash < 0) trimmed else trimmed.substring(hash + 1)) ?: return null
            return SyncPairing(base, secret)
        }

        internal fun of(baseUrl: String, secret: ByteArray): SyncPairing = SyncPairing(baseUrl, secret.copyOf())

        /** https anywhere; plain http only to this machine or an emulator's host, for tests. */
        private fun server(url: String): String? {
            val base = url.trim().trimEnd('/')
            val host = base.substringAfter("://").substringBefore('/').substringBefore(':')
            return when {
                base.startsWith("https://") && host.isNotEmpty() -> base
                base.startsWith("http://") && host in setOf("localhost", "127.0.0.1", "10.0.2.2") -> base
                else -> null
            }
        }
    }
}

private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

private fun codeOf(secret: ByteArray): String {
    val symbols = StringBuilder()
    var buffer = 0
    var bits = 0
    for (byte in secret) {
        buffer = (buffer shl 8) or (byte.toInt() and 0xff)
        bits += 8
        while (bits >= 5) {
            symbols.append(ALPHABET[(buffer shr (bits - 5)) and 31])
            bits -= 5
        }
    }
    if (bits > 0) symbols.append(ALPHABET[(buffer shl (5 - bits)) and 31])
    return symbols.append(ALPHABET[checkOf(symbols.map { ALPHABET.indexOf(it) })]).toString()
}

private fun secretOf(code: String): ByteArray? {
    val values = code.uppercase().filterNot { it == '-' || it.isWhitespace() }.map { symbol ->
        when (symbol) {
            'O' -> 0
            'I', 'L' -> 1
            else -> ALPHABET.indexOf(symbol).takeIf { it >= 0 } ?: return null
        }
    }
    val length = (SyncPairing.SECRET_BYTES * 8 + 4) / 5
    if (values.size != length + 1 || checkOf(values.dropLast(1)) != values.last()) return null
    val secret = ByteArray(SyncPairing.SECRET_BYTES)
    var buffer = 0
    var bits = 0
    var at = 0
    for (value in values.dropLast(1)) {
        buffer = (buffer shl 5) or value
        bits += 5
        if (bits >= 8 && at < secret.size) {
            secret[at++] = (buffer shr (bits - 8)).toByte()
            bits -= 8
        }
    }
    return secret
}

/** Luhn mod 32: catches every single wrong symbol and most adjacent swaps. */
private fun checkOf(values: List<Int>): Int {
    var factor = 2
    var sum = 0
    for (value in values.asReversed()) {
        val addend = factor * value
        sum += addend / 32 + addend % 32
        factor = 3 - factor
    }
    return (32 - sum % 32) % 32
}
