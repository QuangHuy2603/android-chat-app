package vn.edu.hcmute.androidchat.feature.auth.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SessionStore {
    fun accessToken(): String?
    fun refreshToken(): String?
    fun currentSession(): StoredAuthSession?
    fun save(session: StoredAuthSession)
    fun updateTokens(newAccessToken: String, newRefreshToken: String)
    fun clear()
}

/**
 * Encrypts session material with a non-exportable Android Keystore AES-GCM key.
 * Stores ciphertext in app-private SharedPreferences.
 */
class AuthSessionStore(context: Context) : SessionStore {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Volatile
    private var cachedSession: StoredAuthSession? = null

    @Synchronized
    override fun save(session: StoredAuthSession) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(encode(session).toByteArray(Charsets.UTF_8))
        val blob = cipher.iv + encrypted
        // Synchronous commit guarantees persistence across potential process kills or crashes
        check(preferences.edit()
            .putString(SESSION_KEY, Base64.encodeToString(blob, Base64.NO_WRAP))
            .commit()
        ) { "Failed to commit encrypted session to SharedPreferences" }
        cachedSession = session
    }

    @Synchronized
    override fun updateTokens(newAccessToken: String, newRefreshToken: String) {
        val current = readSession() ?: return
        // Must synchronously commit rotated tokens to prevent stale refresh token state on process death
        save(current.copy(accessToken = newAccessToken, refreshToken = newRefreshToken))
    }

    override fun accessToken(): String? = readSession()?.accessToken

    override fun refreshToken(): String? = readSession()?.refreshToken

    override fun currentSession(): StoredAuthSession? = readSession()

    @Synchronized
    override fun clear() {
        val committed = preferences.edit().remove(SESSION_KEY).commit()
        cachedSession = null
        // Master key in AndroidKeyStore is retained to avoid expensive re-generation
        check(committed) { "Failed to clear encrypted session from SharedPreferences" }
    }

    @Synchronized
    private fun readSession(): StoredAuthSession? {
        cachedSession?.let { return it }
        val encoded = preferences.getString(SESSION_KEY, null) ?: return null
        val session = runCatching {
            val blob = Base64.decode(encoded, Base64.NO_WRAP)
            require(blob.size > IV_BYTES)
            val iv = blob.copyOfRange(0, IV_BYTES)
            val ciphertext = blob.copyOfRange(IV_BYTES, blob.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
            decode(cipher.doFinal(ciphertext).toString(Charsets.UTF_8))
        }.getOrElse {
            preferences.edit().remove(SESSION_KEY).commit()
            null
        }
        cachedSession = session
        return session
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private fun encode(session: StoredAuthSession): String = JSONObject().apply {
        put("at", session.accessToken)
        put("rt", session.refreshToken)
        put("uid", session.userId)
        put("em", session.email)
        put("dn", session.displayName)
    }.toString()

    private fun decode(value: String): StoredAuthSession {
        val obj = JSONObject(value)
        return StoredAuthSession(
            accessToken = obj.getString("at"),
            refreshToken = obj.getString("rt"),
            userId = obj.getLong("uid"),
            email = obj.getString("em"),
            displayName = obj.getString("dn")
        )
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "android-chat.auth.session.v1"
        private const val PREFERENCES = "android-chat-session"
        private const val SESSION_KEY = "encrypted_session"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128
    }
}

data class StoredAuthSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: Long,
    val email: String,
    val displayName: String
)
