package net.spross.app

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import net.spross.kern.sync.SyncAccount
import net.spross.kern.sync.SyncMark

/**
 * The signed-in sync account and what the last sync left behind, beside the other settings:
 * the server, the address, the [SyncMark] and the time of the last sync in plain preferences,
 * the device token sealed by [vault].
 */
class SyncStore(private val prefs: SharedPreferences, private val vault: TokenVault) {

    /** The account, or null where this device is signed out — also where the token no longer opens. */
    fun account(): SyncAccount? {
        val baseUrl = prefs.getString(KEY_BASE_URL, null) ?: return null
        val email = prefs.getString(KEY_EMAIL, null) ?: return null
        val token = prefs.getString(KEY_TOKEN, null)?.let(vault::open) ?: return null
        return SyncAccount(baseUrl, email, token)
    }

    /** A fresh sign-in: nothing of an earlier account's mark or time carries over. */
    fun signIn(account: SyncAccount) {
        forget()
        prefs.edit()
            .putString(KEY_BASE_URL, account.baseUrl)
            .putString(KEY_EMAIL, account.email)
            .putString(KEY_TOKEN, vault.seal(account.token))
            .apply()
    }

    /** Signed out here; the box is not this store's. */
    fun forget() {
        val editor = prefs.edit()
        KEYS.forEach(editor::remove)
        editor.apply()
    }

    val mark: SyncMark?
        get() {
            val etag = prefs.getString(KEY_ETAG, null) ?: return null
            val digest = prefs.getString(KEY_DIGEST, null) ?: return null
            return SyncMark(etag, digest)
        }

    /** Epoch millis of the last sync that ended agreed, or null before the first. */
    val lastSynced: Long? get() = prefs.getLong(KEY_LAST_SYNCED, 0L).takeIf { it > 0L }

    fun synced(mark: SyncMark, at: Long) {
        prefs.edit()
            .putString(KEY_ETAG, mark.etag)
            .putString(KEY_DIGEST, mark.digest)
            .putLong(KEY_LAST_SYNCED, at)
            .apply()
    }

    private companion object {
        const val KEY_BASE_URL = "syncBaseUrl"
        const val KEY_EMAIL = "syncEmail"
        const val KEY_TOKEN = "syncToken"
        const val KEY_ETAG = "syncEtag"
        const val KEY_DIGEST = "syncDigest"
        const val KEY_LAST_SYNCED = "syncLastSynced"
        val KEYS = listOf(KEY_BASE_URL, KEY_EMAIL, KEY_TOKEN, KEY_ETAG, KEY_DIGEST, KEY_LAST_SYNCED)
    }
}

/** Seals the device token for plain preferences and opens it again; null where it no longer opens. */
interface TokenVault {
    fun seal(token: String): String
    fun open(sealed: String): String?
}

/**
 * AES-GCM under a key the Android Keystore holds and never hands out.
 * A token restored onto another phone from a backup does not open there, which reads as signed out.
 */
class KeystoreTokenVault : TokenVault {

    override fun seal(token: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(token.encodeToByteArray()))
    }

    override fun open(sealed: String): String? = runCatching {
        val bytes = Base64.getDecoder().decode(sealed)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
        cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
    }.getOrNull()

    private fun key(): SecretKey {
        val keys = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keys.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "spross.sync.token"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
