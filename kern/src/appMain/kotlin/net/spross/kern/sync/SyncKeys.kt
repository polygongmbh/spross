package net.spross.kern.sync

import dev.whyoleg.cryptography.BinarySize.Companion.bytes
import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.AES
import dev.whyoleg.cryptography.algorithms.HKDF
import dev.whyoleg.cryptography.algorithms.SHA256
import kotlin.io.encoding.Base64

/**
 * Everything a pairing's secret derives, each by HKDF-SHA256 with an empty salt and its own label,
 * so the server can be handed [documentId] and [authToken] without being able to read a word:
 * the AES-256-GCM key is a third derivation it never sees.
 *
 * Chosen for what a browser's WebCrypto also has — HKDF, SHA-256 and AES-GCM —
 * so a web reader of the same box needs no library; the layout is `docs/sync.md`.
 * cryptography-kotlin carries it to every app target on the platform's own primitives
 * (the JDK's on Android and the JVM, CryptoKit on iOS).
 */
internal class SyncKeys(secret: ByteArray) {

    /** The server's name for the document: 16 derived bytes, lowercase hex. */
    val documentId: String = derive(secret, "spross-sync/1 id", 16).toHex()

    /** What proves a write: 32 derived bytes, base64url without padding. The server keeps only its hash. */
    val authToken: String = derive(secret, "spross-sync/1 auth", 32).toBase64Url()

    private val cipher = provider.get(AES.GCM).keyDecoder()
        .decodeFromByteArrayBlocking(AES.Key.Format.RAW, derive(secret, "spross-sync/1 key", 32))
        .cipher()

    /** `version byte ‖ 12-byte nonce ‖ ciphertext ‖ 16-byte tag`, the document id as associated data. */
    fun seal(plain: ByteArray): ByteArray =
        byteArrayOf(SyncProtocol.FORMAT_VERSION.toByte()) + cipher.encryptBlocking(plain, associated())

    /** The plaintext, or null where the blob is another format or another key's — or was altered. */
    fun open(blob: ByteArray): ByteArray? {
        if (blob.isEmpty() || blob[0].toInt() != SyncProtocol.FORMAT_VERSION) return null
        return try {
            cipher.decryptBlocking(blob.copyOfRange(1, blob.size), associated())
        } catch (e: Exception) {
            null
        }
    }

    private fun associated(): ByteArray = documentId.encodeToByteArray()

    companion object {
        private val provider = CryptographyProvider.Default

        private fun derive(secret: ByteArray, label: String, size: Int): ByteArray =
            provider.get(HKDF)
                .secretDerivation(SHA256, size.bytes, ByteArray(0), label.encodeToByteArray())
                .deriveSecretToByteArrayBlocking(secret)

        /** The digest a sync remembers to tell an unchanged box from a changed one. */
        fun digest(bytes: ByteArray): String = provider.get(SHA256).hasher().hashBlocking(bytes).toHex()
    }
}

private fun ByteArray.toHex(): String = toHexString()

private fun ByteArray.toBase64Url(): String = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(this)
