package dev.sagor.mika.youtube.data.auth

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Persists YouTube/Google session cookies encrypted with an Android Keystore AES-256-GCM key.
 * Session cookies are never written to plain DataStore, Room, or logs.
 *
 * When AndroidKeyStore is unavailable (for example in JVM/Robolectric unit tests),
 * cookies fall back strictly to process memory unless a custom [StorageBackend] is supplied.
 */
class EncryptedCookieJar(
    context: Context? = null,
    private val backend: StorageBackend? = context?.let { SharedPrefsBackend(it) }
) {
    interface StorageBackend {
        fun read(): String?
        fun write(value: String)
        fun clear()
    }

    private val lock = Any()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private var memoryCache: Map<String, String>? = null

    fun saveCookies(cookies: Map<String, String>) {
        val sanitized = cookies.entries
            .filter { (k, v) -> k.isNotBlank() && v.isNotBlank() && k in ALLOWED_SESSION_COOKIES }
            .associate { it.key.trim() to it.value.trim() }
        synchronized(lock) {
            memoryCache = sanitized
            Log.d(
                LOG_TAG,
                "EncryptedCookieJar.saveCookies count=${sanitized.size} names=${sanitized.keys.sorted()} backendPresent=${backend != null}"
            )
            val store = backend
            if (store != null) {
                if (sanitized.isEmpty()) {
                    runCatching { store.clear() }
                        .onFailure { Log.w(LOG_TAG, "CookieJar backend.clear failed: ${it.javaClass.simpleName}: ${it.message}") }
                } else {
                    val payload = json.encodeToString(sanitized)
                    runCatching { store.write(payload) }
                        .onFailure { Log.w(LOG_TAG, "CookieJar backend.write failed: ${it.javaClass.simpleName}: ${it.message}") }
                }
            }
        }
    }

    fun mergeCookies(newCookies: Map<String, String>) {
        synchronized(lock) {
            val merged = loadCookiesLocked().toMutableMap()
            val accepted = mutableListOf<String>()
            newCookies.forEach { (k, v) ->
                if (k.isNotBlank() && v.isNotBlank() && k in ALLOWED_SESSION_COOKIES) {
                    val name = k.trim()
                    merged[name] = v.trim()
                    accepted.add(name)
                }
            }
            Log.d(
                LOG_TAG,
                "EncryptedCookieJar.mergeCookies incomingCount=${newCookies.size} acceptedNames=${accepted.sorted()}"
            )
            saveCookies(merged)
        }
    }

    fun loadCookies(): Map<String, String> = synchronized(lock) { loadCookiesLocked() }

    fun getCookieNames(): Set<String> = synchronized(lock) { loadCookiesLocked().keys }

    private fun loadCookiesLocked(): Map<String, String> {
        memoryCache?.let { return it }
        val loaded = backend?.let { store ->
            runCatching {
                val raw = store.read() ?: return@runCatching emptyMap<String, String>()
                json.decodeFromString<Map<String, String>>(raw)
            }.onFailure {
                Log.w(LOG_TAG, "CookieJar loadCookiesLocked failed: ${it.javaClass.simpleName}: ${it.message}")
            }.getOrDefault(emptyMap())
        } ?: emptyMap()
        Log.d(LOG_TAG, "EncryptedCookieJar.loadCookiesLocked fromDisk count=${loaded.size} names=${loaded.keys.sorted()}")
        memoryCache = loaded
        return loaded
    }

    fun getCookieHeader(): String {
        val cookies = loadCookies()
        if (cookies.isEmpty()) return ""
        return cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    fun getSapisid(): String? {
        val cookies = loadCookies()
        return cookies["SAPISID"]
            ?: cookies["__Secure-3PAPISID"]
            ?: cookies["__Secure-1PAPISID"]
            ?: cookies["APISID"]
    }

    fun hasRequiredSessionCookies(): Boolean {
        val cookies = loadCookies()
        val hasApiSid = !getSapisid().isNullOrBlank()
        val hasSid = !cookies["SID"].isNullOrBlank() ||
            !cookies["__Secure-3PSID"].isNullOrBlank() ||
            !cookies["__Secure-1PSID"].isNullOrBlank()
        return hasApiSid && hasSid
    }

    fun clear() {
        synchronized(lock) {
            memoryCache = emptyMap()
            Log.d(LOG_TAG, "EncryptedCookieJar.clear()")
            runCatching { backend?.clear() }
                .onFailure { Log.w(LOG_TAG, "CookieJar clear failed: ${it.javaClass.simpleName}: ${it.message}") }
        }
    }

    /**
     * Encrypts and stores serialized cookies in app-private SharedPreferences using an
     * Android Keystore AES/GCM/NoPadding secret key. If Keystore operations fail (e.g. under
     * Robolectric), ciphertext is intentionally not stored in plaintext.
     */
    private class SharedPrefsBackend(context: Context) : StorageBackend {
        private val prefs: SharedPreferences = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        override fun read(): String? {
            val encodedIv = prefs.getString(KEY_IV, null)
            val encodedCipher = prefs.getString(KEY_CIPHER, null)
            if (encodedIv == null || encodedCipher == null) {
                Log.d(LOG_TAG, "SharedPrefsBackend.read: no persisted ciphertext present")
                return null
            }
            val key = getExistingKey()
            if (key == null) {
                Log.w(LOG_TAG, "SharedPrefsBackend.read: keystore key missing")
                return null
            }
            return try {
                val iv = Base64.decode(encodedIv, Base64.NO_WRAP)
                val cipherBytes = Base64.decode(encodedCipher, Base64.NO_WRAP)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            } catch (t: Throwable) {
                Log.w(LOG_TAG, "SharedPrefsBackend.read decrypt failed: ${t.javaClass.simpleName}: ${t.message}")
                null
            }
        }

        override fun write(value: String) {
            val key = getOrCreateKey()
            if (key == null) {
                Log.w(LOG_TAG, "SharedPrefsBackend.write skipped: AndroidKeyStore key unavailable (memory-only fallback)")
                return
            }
            try {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val cipherBytes = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
                val iv = cipher.iv
                prefs.edit()
                    .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                    .putString(KEY_CIPHER, Base64.encodeToString(cipherBytes, Base64.NO_WRAP))
                    .apply()
                Log.d(LOG_TAG, "SharedPrefsBackend.write succeeded cipherBytes=${cipherBytes.size}")
            } catch (t: Throwable) {
                Log.w(LOG_TAG, "SharedPrefsBackend.write encrypt failed: ${t.javaClass.simpleName}: ${t.message}")
            }
        }

        override fun clear() {
            prefs.edit().remove(KEY_IV).remove(KEY_CIPHER).apply()
        }

        private fun getExistingKey(): SecretKey? = runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            ks.getKey(KEY_ALIAS, null) as? SecretKey
        }.onFailure {
            Log.w(LOG_TAG, "AndroidKeyStore getExistingKey failed: ${it.javaClass.simpleName}: ${it.message}")
        }.getOrNull()

        private fun getOrCreateKey(): SecretKey? {
            getExistingKey()?.let { return it }
            return runCatching {
                val generator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    ANDROID_KEYSTORE
                )
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                generator.init(spec)
                generator.generateKey()
            }.onFailure {
                Log.w(LOG_TAG, "AndroidKeyStore getOrCreateKey failed: ${it.javaClass.simpleName}: ${it.message}")
            }.getOrNull()
        }
    }

    companion object {
        private const val LOG_TAG = "YouTubeAuth"
        private const val PREFS_NAME = "mika_yt_session_encrypted"
        private const val KEY_IV = "iv"
        private const val KEY_CIPHER = "ciphertext"
        private const val KEY_ALIAS = "mika_youtube_cookie_key_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128

        val ALLOWED_SESSION_COOKIES: Set<String> = setOf(
            "SAPISID",
            "APISID",
            "SSID",
            "HSID",
            "SID",
            "SIDCC",
            "LOGIN_INFO",
            "PREF",
            "VISITOR_INFO1_LIVE",
            "__Secure-1PAPISID",
            "__Secure-3PAPISID",
            "__Secure-1PSID",
            "__Secure-3PSID",
            "__Secure-1PSIDCC",
            "__Secure-3PSIDCC",
            "__Secure-1PSIDTS",
            "__Secure-3PSIDTS"
        )

        fun parseCookieHeader(rawHeader: String?): Map<String, String> {
            if (rawHeader.isNullOrBlank()) return emptyMap()
            return rawHeader.split(";")
                .mapNotNull { segment ->
                    val idx = segment.indexOf('=')
                    if (idx <= 0) return@mapNotNull null
                    val name = segment.substring(0, idx).trim()
                    val value = segment.substring(idx + 1).trim()
                    if (name.isEmpty() || value.isEmpty()) null else name to value
                }
                .toMap()
        }
    }
}
