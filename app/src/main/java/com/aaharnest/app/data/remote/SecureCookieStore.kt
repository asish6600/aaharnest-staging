package com.aaharnest.app.data.remote

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
private data class StoredCookie(
    val name: String,
    val value: String,
    val expiresAt: Long,
    val domain: String,
    val path: String,
    val secure: Boolean,
    val httpOnly: Boolean,
    val hostOnly: Boolean,
    val persistent: Boolean
) {
    fun toOkHttpCookie(): Cookie? {
        val builder = Cookie.Builder()
            .name(name)
            .value(value)
            .expiresAt(expiresAt)
            .path(path)
        if (hostOnly) builder.hostOnlyDomain(domain) else builder.domain(domain)
        if (secure) builder.secure()
        if (httpOnly) builder.httpOnly()
        return runCatching { builder.build() }.getOrNull()
    }

    companion object {
        fun fromOkHttpCookie(cookie: Cookie): StoredCookie = StoredCookie(
            name = cookie.name,
            value = cookie.value,
            expiresAt = cookie.expiresAt,
            domain = cookie.domain,
            path = cookie.path,
            secure = cookie.secure,
            httpOnly = cookie.httpOnly,
            hostOnly = cookie.hostOnly,
            persistent = cookie.persistent
        )
    }
}

/**
 * Persistent OkHttp [CookieJar] backed by Android Keystore AES/GCM/NoPadding encryption.
 * Session cookies and the double-submit CSRF cookie (`an_csrf`) are encrypted at rest
 * and never stored in plaintext SharedPreferences or logged.
 */
class SecureCookieStore(context: Context) : CookieJar {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()
    private var cookies: MutableList<Cookie> = loadCookiesLocked()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        synchronized(lock) {
            val now = System.currentTimeMillis()
            for (incoming in cookies) {
                this.cookies.removeAll { existing ->
                    existing.name == incoming.name &&
                        existing.domain == incoming.domain &&
                        existing.path == incoming.path
                }
                if (incoming.expiresAt > now && incoming.value.isNotEmpty()) {
                    this.cookies.add(incoming)
                }
            }
            pruneExpiredLocked(now)
            persistCookiesLocked()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val changed = pruneExpiredLocked(now)
            if (changed) {
                persistCookiesLocked()
            }
            return cookies.filter { it.matches(url) }
        }
    }

    fun getCookieValue(url: HttpUrl, cookieName: String): String? {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            if (pruneExpiredLocked(now)) {
                persistCookiesLocked()
            }
            return cookies.firstOrNull { it.name == cookieName && it.matches(url) }?.value
        }
    }

    fun hasAnyCookieFor(url: HttpUrl): Boolean {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            if (pruneExpiredLocked(now)) {
                persistCookiesLocked()
            }
            return cookies.any { it.matches(url) }
        }
    }

    fun clearAll() {
        synchronized(lock) {
            cookies.clear()
            prefs.edit().remove(KEY_ENCRYPTED_COOKIES).apply()
        }
    }

    private fun pruneExpiredLocked(now: Long): Boolean =
        cookies.removeAll { it.expiresAt <= now }

    private fun loadCookiesLocked(): MutableList<Cookie> {
        val encoded = prefs.getString(KEY_ENCRYPTED_COOKIES, null) ?: return mutableListOf()
        val decryptedJson = runCatching { decrypt(encoded) }.getOrNull() ?: run {
            prefs.edit().remove(KEY_ENCRYPTED_COOKIES).apply()
            return mutableListOf()
        }
        val now = System.currentTimeMillis()
        val stored = runCatching {
            json.decodeFromString<List<StoredCookie>>(decryptedJson)
        }.getOrDefault(emptyList())
        return stored
            .filter { it.expiresAt > now && it.value.isNotEmpty() }
            .mapNotNull { it.toOkHttpCookie() }
            .toMutableList()
    }

    private fun persistCookiesLocked() {
        runCatching {
            val serialized = json.encodeToString(cookies.map { StoredCookie.fromOkHttpCookie(it) })
            val encrypted = encrypt(serialized)
            prefs.edit().putString(KEY_ENCRYPTED_COOKIES, encrypted).apply()
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(payload: String): String {
        val combined = Base64.decode(payload, Base64.NO_WRAP)
        require(combined.size > 2)
        val ivLen = combined[0].toInt() and 0xFF
        require(ivLen in 12..16 && combined.size > 1 + ivLen)
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "aaharnest_session_cookie_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "aaharnest_secure_cookies_prefs"
        private const val KEY_ENCRYPTED_COOKIES = "encrypted_cookies_v1"
    }
}
