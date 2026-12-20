package dev.sagor.mika.youtube.data.newpipe

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.schabi.newpipe.extractor.services.youtube.PoTokenProvider
import org.schabi.newpipe.extractor.services.youtube.PoTokenResult
import java.io.IOException
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Thrown when BotGuard Proof-of-Origin (poToken) generation fails.
 */
class PoTokenGenerationException(
    message: String,
    cause: Throwable? = null
) : IOException(message, cause)

/**
 * Parsed descriptor from YouTube's `/youtubei/v1/att/get` BotGuard challenge endpoint.
 */
data class BotGuardChallenge(
    val interpreterUrl: String,
    val program: String,
    val globalName: String,
    val visitorData: String
)

/**
 * Pure-Kotlin cache with TTL + proactive refresh window for [PoTokenResult] instances.
 * Separated from Android WebView so it can be thoroughly unit-tested on JVM/Robolectric.
 */
class PoTokenMemoryCache(
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val refreshAheadMs: Long = DEFAULT_REFRESH_AHEAD_MS,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private data class Entry(
        val result: PoTokenResult,
        val createdAtMs: Long,
        val cacheKey: String
    )

    private val lock = Any()
    private var entry: Entry? = null

    fun getUsable(cacheKey: String): PoTokenResult? = synchronized(lock) {
        val current = entry ?: return null
        if (current.cacheKey != cacheKey) return null
        val ageMs = clockMs() - current.createdAtMs
        val maxUsableAge = (ttlMs - refreshAheadMs).coerceAtLeast(0L)
        return if (ageMs in 0L..maxUsableAge) current.result else null
    }

    fun getStaleIfNotExpired(cacheKey: String): PoTokenResult? = synchronized(lock) {
        val current = entry ?: return null
        if (current.cacheKey != cacheKey) return null
        val ageMs = clockMs() - current.createdAtMs
        return if (ageMs in 0L..ttlMs) current.result else null
    }

    fun put(cacheKey: String, result: PoTokenResult) = synchronized(lock) {
        entry = Entry(result = result, createdAtMs = clockMs(), cacheKey = cacheKey)
    }

    fun invalidate() = synchronized(lock) {
        entry = null
    }

    companion object {
        const val DEFAULT_TTL_MS = 45L * 60L * 1000L
        const val DEFAULT_REFRESH_AHEAD_MS = 5L * 60L * 1000L
    }
}

/**
 * Helper for validating and parsing BotGuard challenges safely.
 */
object BotGuardChallengeParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(rawJson: String): BotGuardChallenge? {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
        val bg = root["bgChallenge"]?.jsonObjectOrNull() ?: return null
        val rawUrl = bg["interpreterUrl"]?.jsonObjectOrNull()
            ?.str("privateDoNotAccessOrElseTrustedResourceUrlWrappedValue")
            ?: bg.str("interpreterUrl")
            ?: return null
        val normalizedUrl = normalizeAndValidateInterpreterUrl(rawUrl) ?: return null
        val program = bg.str("program")?.takeIf { it.isNotBlank() } ?: return null
        val globalName = bg.str("globalName")?.takeIf { GLOBAL_NAME_REGEX.matches(it) } ?: return null
        val visitorData = root["responseContext"]?.jsonObjectOrNull()
            ?.str("visitorData")
            .orEmpty()
        return BotGuardChallenge(
            interpreterUrl = normalizedUrl,
            program = program,
            globalName = globalName,
            visitorData = visitorData
        )
    }

    fun normalizeAndValidateInterpreterUrl(raw: String): String? {
        val trimmed = raw.trim()
        val withScheme = when {
            trimmed.startsWith("//") -> "https:$trimmed"
            else -> trimmed
        }
        if (!withScheme.startsWith("https://", ignoreCase = true)) return null
        val host = extractHost(withScheme) ?: return null
        val allowed = host == "youtube.com" ||
            host == "google.com" ||
            host.endsWith(".youtube.com") ||
            host.endsWith(".google.com") ||
            host.endsWith(".gstatic.com")
        return if (allowed) withScheme else null
    }

    fun isValidPoToken(token: String?): Boolean {
        if (token.isNullOrBlank()) return false
        return token.length >= 16 && PO_TOKEN_REGEX.matches(token)
    }

    private fun extractHost(url: String): String? {
        val withoutScheme = url.substringAfter("://", missingDelimiterValue = "")
        if (withoutScheme.isEmpty()) return null
        return withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#').lowercase()
            .takeIf { it.isNotBlank() }
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun kotlinx.serialization.json.JsonElement.jsonObjectOrNull(): JsonObject? =
        this as? JsonObject

    private val GLOBAL_NAME_REGEX = Regex("^[A-Za-z_$][A-Za-z0-9_$]{0,63}$")
    private val PO_TOKEN_REGEX = Regex("^[A-Za-z0-9_\\-+/=]+$")
}

/**
 * Generates YouTube BotGuard Proof-of-Origin tokens (`poToken`) using a hardened off-screen
 * Android [WebView] and supplies them to NewPipeExtractor via [PoTokenProvider].
 *
 * Security & privacy boundaries:
 * - Never attaches user session cookies to anonymous `NewPipeDownloader` requests.
 * - Strictly allowlists HTTPS Google/YouTube/Gstatic hosts inside the headless WebView.
 * - Disables file/content access, mixed content, popups, and JS bridges.
 * - Never logs raw tokens, cookies, or auth headers.
 */
class BotGuardPoTokenProvider(
    context: Context,
    private val httpClient: OkHttpClient,
    private val sessionIdentifierProvider: () -> String? = { null },
    private val cache: PoTokenMemoryCache = PoTokenMemoryCache()
) : PoTokenProvider {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val generationLock = Any()

    @Volatile
    private var webView: WebView? = null

    @Volatile
    var lastFailure: PoTokenGenerationException? = null
        private set

    override fun getWebClientPoToken(videoId: String?): PoTokenResult? {
        val sessionId = runCatching { sessionIdentifierProvider()?.takeIf { it.isNotBlank() } }.getOrNull()
        val isSessionBound = sessionId != null
        val cacheKey = if (isSessionBound) "session" else "anonymous"

        cache.getUsable(cacheKey)?.let { cached ->
            Log.d(LOG_TAG, "getWebClientPoToken cache=HIT mode=$cacheKey tokenLen=${cached.streamingDataPoToken?.length ?: 0}")
            lastFailure = null
            return cached
        }

        // Never block the main thread waiting for a WebView callback.
        if (Looper.myLooper() == Looper.getMainLooper()) {
            val stale = cache.getStaleIfNotExpired(cacheKey)
            if (stale != null) {
                Log.d(LOG_TAG, "getWebClientPoToken on main thread -> serving stale token mode=$cacheKey")
                return stale
            }
            val ex = PoTokenGenerationException("Cannot generate poToken on main thread")
            lastFailure = ex
            Log.w(LOG_TAG, ex.message.orEmpty())
            return null
        }

        return synchronized(generationLock) {
            cache.getUsable(cacheKey)?.let { cached ->
                Log.d(LOG_TAG, "getWebClientPoToken cache=HIT_AFTER_LOCK mode=$cacheKey")
                lastFailure = null
                return@synchronized cached
            }

            val startMs = System.currentTimeMillis()
            try {
                val challenge = fetchBotGuardChallenge()
                val visitorData = challenge.visitorData.ifBlank {
                    throw PoTokenGenerationException("YouTube did not return visitorData for playback verification.")
                }
                val identifier = sessionId ?: visitorData
                val token = mintPoTokenInWebView(challenge, identifier)
                val result = PoTokenResult(visitorData, token, token)
                cache.put(cacheKey, result)
                lastFailure = null
                Log.d(
                    LOG_TAG,
                    "getWebClientPoToken generated mode=$cacheKey tokenLen=${token.length} elapsedMs=${System.currentTimeMillis() - startMs}"
                )
                result
            } catch (t: Throwable) {
                val ex = t as? PoTokenGenerationException
                    ?: PoTokenGenerationException(t.message ?: "BotGuard poToken generation failed", t)
                lastFailure = ex
                Log.w(
                    LOG_TAG,
                    "getWebClientPoToken failed mode=$cacheKey elapsedMs=${System.currentTimeMillis() - startMs} reason=${ex.message}"
                )
                val stale = cache.getStaleIfNotExpired(cacheKey)
                if (stale != null) {
                    Log.d(LOG_TAG, "Falling back to non-expired cached poToken mode=$cacheKey")
                    stale
                } else {
                    null
                }
            }
        }
    }

    override fun getWebEmbedClientPoToken(videoId: String?): PoTokenResult? = null
    override fun getAndroidClientPoToken(videoId: String?): PoTokenResult? = null
    override fun getIosClientPoToken(videoId: String?): PoTokenResult? = null

    fun invalidate(reason: String) {
        Log.d(LOG_TAG, "Invalidating cached poToken reason=$reason")
        cache.invalidate()
        lastFailure = null
        mainHandler.post { destroyWebViewOnMain() }
    }

    fun release() {
        cache.invalidate()
        mainHandler.post { destroyWebViewOnMain() }
    }

    private fun fetchBotGuardChallenge(): BotGuardChallenge {
        val body = buildJsonObject {
            put("context", buildJsonObject {
                put("client", buildJsonObject {
                    put("clientName", "WEB")
                    put("clientVersion", CLIENT_VERSION)
                    put("hl", "en")
                    put("gl", Locale.getDefault().country.ifBlank { "US" })
                })
            })
            put("engagementType", "ENGAGEMENT_TYPE_UNBOUND")
        }.toString().toRequestBody(JSON_MEDIA_TYPE)

        val request = Request.Builder()
            .url(ATT_GET_URL)
            .post(body)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/")
            .header("User-Agent", NewPipeDownloader.DEFAULT_USER_AGENT)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string()
            if (!response.isSuccessful || raw.isNullOrBlank()) {
                throw PoTokenGenerationException("BotGuard challenge request failed (HTTP ${response.code}).")
            }
            return BotGuardChallengeParser.parse(raw)
                ?: throw PoTokenGenerationException("BotGuard challenge response could not be parsed.")
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun mintPoTokenInWebView(challenge: BotGuardChallenge, identifier: String): String {
        val html = buildBotGuardHtml(challenge)
        val loadLatch = CountDownLatch(1)
        val initErrorRef = AtomicReference<String?>(null)

        mainHandler.post {
            try {
                destroyWebViewOnMain()
                val view = WebView(appContext).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        allowFileAccess = false
                        allowContentAccess = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        javaScriptCanOpenWindowsAutomatically = false
                        setSupportMultipleWindows(false)
                        databaseEnabled = false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val uri = request?.url ?: return true
                            if (!uri.scheme.equals("https", ignoreCase = true)) return true
                            val host = uri.host?.lowercase().orEmpty()
                            val allowed = host == "youtube.com" ||
                                host == "google.com" ||
                                host.endsWith(".youtube.com") ||
                                host.endsWith(".google.com") ||
                                host.endsWith(".gstatic.com")
                            return !allowed
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            loadLatch.countDown()
                        }
                    }
                }
                webView = view
                view.loadDataWithBaseURL(ORIGIN, html, "text/html", "UTF-8", null)
            } catch (t: Throwable) {
                initErrorRef.set(t.message ?: t.javaClass.simpleName)
                loadLatch.countDown()
            }
        }

        if (!loadLatch.await(WEBVIEW_TIMEOUT_SEC, TimeUnit.SECONDS)) {
            mainHandler.post { destroyWebViewOnMain() }
            throw PoTokenGenerationException("Timed out loading YouTube playback verification.")
        }
        initErrorRef.get()?.let { err ->
            mainHandler.post { destroyWebViewOnMain() }
            throw PoTokenGenerationException("WebView unavailable for playback verification: $err")
        }

        val mintScript = buildMintJs(identifier)
        val deadlineMs = System.currentTimeMillis() + (WEBVIEW_TIMEOUT_SEC * 1000L)
        var startedMint = false

        while (System.currentTimeMillis() < deadlineMs) {
            val pollResult = evalJsSync(
                if (!startedMint) {
                    startedMint = true
                    mintScript
                } else {
                    "JSON.stringify(window.__mikaPoState || {status:'pending'})"
                }
            )
            if (!pollResult.isNullOrBlank() && pollResult != "null") {
                val unwrapped = runCatching {
                    Json.decodeFromString<String>(pollResult)
                }.getOrDefault(pollResult)
                val obj = runCatching { JSONObject(unwrapped) }.getOrNull()
                if (obj != null) {
                    val status = obj.optString("status")
                    if (status == "done") {
                        val token = obj.optString("token")
                        if (BotGuardChallengeParser.isValidPoToken(token)) {
                            return token
                        }
                        throw PoTokenGenerationException("Generated poToken failed format validation.")
                    } else if (status == "error") {
                        val msg = obj.optString("error", "BotGuard script error")
                        mainHandler.post { destroyWebViewOnMain() }
                        throw PoTokenGenerationException(msg)
                    }
                }
            }
            Thread.sleep(POLL_INTERVAL_MS)
        }

        mainHandler.post { destroyWebViewOnMain() }
        throw PoTokenGenerationException("Timed out minting YouTube playback verification token.")
    }

    private fun evalJsSync(script: String): String? {
        val latch = CountDownLatch(1)
        val ref = AtomicReference<String?>(null)
        mainHandler.post {
            val active = webView
            if (active == null) {
                latch.countDown()
                return@post
            }
            runCatching {
                active.evaluateJavascript(script) { value ->
                    ref.set(value)
                    latch.countDown()
                }
            }.onFailure {
                latch.countDown()
            }
        }
        latch.await(4, TimeUnit.SECONDS)
        return ref.get()
    }

    private fun destroyWebViewOnMain() {
        runCatching {
            webView?.stopLoading()
            webView?.destroy()
        }
        webView = null
    }

    private fun buildBotGuardHtml(challenge: BotGuardChallenge): String {
        val safeUrl = Uri.parse(challenge.interpreterUrl).toString()
            .replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val quotedProgram = JSONObject.quote(challenge.program)
        val quotedGlobal = JSONObject.quote(challenge.globalName)
        return """
            <!doctype html>
            <html>
            <head><meta charset="utf-8"></head>
            <body>
            <script>
              window.__mikaPoState = { status: 'loading' };
              window.__mikaMint = null;
              window.__mikaOnBgLoaded = function() {
                try {
                  var vm = window[$quotedGlobal];
                  if (!vm || typeof vm.a !== 'function') {
                    window.__mikaPoState = { status: 'error', error: 'BotGuard VM missing' };
                    return;
                  }
                  var signalOut = [];
                  var asyncFn = function(sync) {
                    if (typeof sync === 'function') {
                      sync(function(mintFn) {
                        window.__mikaMint = mintFn;
                      }, [signalOut]);
                    }
                  };
                  vm.a($quotedProgram, asyncFn, true, undefined, function() {}, undefined, signalOut);
                  window.__mikaPoState = { status: 'ready' };
                } catch (e) {
                  window.__mikaPoState = { status: 'error', error: String(e) };
                }
              };
              window.__mikaOnBgError = function() {
                window.__mikaPoState = { status: 'error', error: 'Interpreter failed to load' };
              };
            </script>
            <script src="$safeUrl" onload="window.__mikaOnBgLoaded()" onerror="window.__mikaOnBgError()"></script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun buildMintJs(identifier: String): String {
        val quotedId = JSONObject.quote(identifier)
        return """
            (function() {
              var st = window.__mikaPoState || { status: 'loading' };
              if (st.status === 'error' || st.status === 'done') return JSON.stringify(st);
              if (st.status !== 'ready') return JSON.stringify({ status: 'pending' });
              if (window.__mikaMintStarted) return JSON.stringify(st);
              if (!window.__mikaMint || typeof window.__mikaMint !== 'function') {
                return JSON.stringify({ status: 'pending' });
              }
              window.__mikaMintStarted = true;
              try {
                var enc = new TextEncoder().encode($quotedId);
                Promise.resolve(window.__mikaMint(enc)).then(function(out) {
                  var arr = out instanceof Uint8Array ? out : new Uint8Array(out);
                  var bin = '';
                  for (var i = 0; i < arr.length; i++) bin += String.fromCharCode(arr[i]);
                  var b64 = btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
                  window.__mikaPoState = { status: 'done', token: b64 };
                }).catch(function(e) {
                  window.__mikaPoState = { status: 'error', error: String(e) };
                });
              } catch (e) {
                window.__mikaPoState = { status: 'error', error: String(e) };
              }
              return JSON.stringify({ status: 'minting' });
            })()
        """.trimIndent()
    }

    companion object {
        private const val LOG_TAG = "YouTubePoToken"
        private const val ORIGIN = "https://www.youtube.com"
        private const val ATT_GET_URL = "https://www.youtube.com/youtubei/v1/att/get?prettyPrint=false"
        private const val CLIENT_VERSION = "2.20260101.01.00"
        private const val WEBVIEW_TIMEOUT_SEC = 15L
        private const val POLL_INTERVAL_MS = 180L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
