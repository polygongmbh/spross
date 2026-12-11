package net.spross.kern.sync

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The blob as `docs/sync.md` writes it out, read back with nothing but the JDK's primitives —
 * what a web reader does with WebCrypto. A change here breaks every client written to that page.
 */
class SyncFormatTest {

    private val secret = ByteArray(16) { it.toByte() }
    private val keys = SyncPairing.of("https://sync.example.org", secret).keys

    @Test
    fun theIdTheTokenAndTheKeyAreHkdfLabelsOfTheSecret() {
        assertEquals(hkdf("spross-sync/1 id", 16).joinToString("") { "%02x".format(it) }, keys.documentId)
        assertEquals(Base64.getUrlEncoder().withoutPadding().encodeToString(hkdf("spross-sync/1 auth", 32)), keys.authToken)
    }

    @Test
    fun aBlobIsVersionNonceAndAesGcmUnderTheDocumentId() {
        val plain = """{"boxes":{},"schemaVersion":2}""".encodeToByteArray()
        val blob = keys.seal(plain)

        assertEquals(1, blob[0].toInt())
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(hkdf("spross-sync/1 key", 32), "AES"), GCMParameterSpec(128, blob, 1, 12))
        cipher.updateAAD(keys.documentId.encodeToByteArray())
        assertEquals(plain.decodeToString(), cipher.doFinal(blob, 13, blob.size - 13).decodeToString())
    }

    /** RFC 5869 with SHA-256 and an empty salt, which HKDF reads as 32 zero bytes. */
    private fun hkdf(label: String, size: Int): ByteArray {
        val extract = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(ByteArray(32), "HmacSHA256")) }
        val prk = extract.doFinal(secret)
        val expand = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(prk, "HmacSHA256")) }
        return expand.doFinal(label.encodeToByteArray() + byteArrayOf(1)).copyOf(size)
    }
}
