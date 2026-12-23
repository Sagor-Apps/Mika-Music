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
import org.json.JSONArray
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
 * Parsed BotGuard challenge descriptor extracted from YouTube's anonymous homepage HTML.
 */
data class BotGuardChallenge(
    val interpreterUrl: String,
    val program: String,
    val globalName: String,
    val visitorData: String,
    val eventId: String = ""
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
        return parseChallengeObject(
            bg = bg,
            visitorData = root["responseContext"]?.jsonObjectOrNull()?.str("visitorData").orEmpty(),
            eventId = root.str("eventId").orEmpty()
        )
    }

    /**
     * Parses both the initial BotGuard challenge blob and page `EVENT_ID` from YouTube's
     * anonymous homepage HTML. Returns `null` if either required value is missing or invalid
     * so callers fail closed instead of minting without page context.
     */
    fun parseHomepageHtml(html: String): BotGuardChallenge? {
        if (html.isBlank()) return null
        val eventId = extractEventId(html)?.takeIf { it.isNotBlank() } ?: return null
        val bg = extractBalancedJsonObjectAfterKey(html, "bgChallenge")
            ?: extractBalancedJsonObjectAfterKey(html, "botguardData")
            ?: return null
        val visitorData = extractVisitorData(html).orEmpty()
        return parseChallengeObject(bg = bg, visitorData = visitorData, eventId = eventId)
    }

    fun extractEventId(html: String): String? {
        if (html.isBlank()) return null
        for (pattern in EVENT_ID_PATTERNS) {
            val match = pattern.find(html)?.groupValues?.getOrNull(1)?.trim()
            if (!match.isNullOrBlank()) {
                val decoded = decodeJsonStringLiteral(match).trim()
                if (decoded.isNotEmpty() && EVENT_ID_SAFE_REGEX.matches(decoded)) {
                    return decoded
                }
            }
        }
        return null
    }

    fun extractVisitorData(html: String): String? {
        if (html.isBlank()) return null
        for (pattern in VISITOR_DATA_PATTERNS) {
            val match = pattern.find(html)?.groupValues?.getOrNull(1)?.trim()
            if (!match.isNullOrBlank()) {
                val decoded = decodeJsonStringLiteral(match).trim()
                if (decoded.isNotEmpty()) return decoded
            }
        }
        return null
    }

    private fun parseChallengeObject(
        bg: JsonObject,
        visitorData: String,
        eventId: String
    ): BotGuardChallenge? {
        val rawUrl = bg["interpreterUrl"]?.jsonObjectOrNull()
            ?.str("privateDoNotAccessOrElseTrustedResourceUrlWrappedValue")
            ?: bg.str("interpreterUrl")
            ?: return null
        val normalizedUrl = normalizeAndValidateInterpreterUrl(rawUrl) ?: return null
        val program = bg.str("program")?.takeIf { it.isNotBlank() } ?: return null
        val globalName = bg.str("globalName")?.takeIf { GLOBAL_NAME_REGEX.matches(it) } ?: return null
        return BotGuardChallenge(
            interpreterUrl = normalizedUrl,
            program = program,
            globalName = globalName,
            visitorData = visitorData,
            eventId = eventId
        )
    }

    private fun extractBalancedJsonObjectAfterKey(html: String, key: String): JsonObject? {
        val keyRegex = Regex("""["']$key["']\s*:\s*\{""")
        var searchStart = 0
        while (searchStart < html.length) {
            val match = keyRegex.find(html, searchStart) ?: return null
            val openBraceIdx = match.range.last
            val slice = extractBalancedObjectSlice(html, openBraceIdx)
            if (slice != null) {
                val parsed = runCatching { json.parseToJsonElement(slice).jsonObject }.getOrNull()
                if (parsed != null && parsed.containsKey("program") && parsed.containsKey("globalName")) {
                    return parsed
                }
            }
            searchStart = openBraceIdx + 1
        }
        return null
    }

    private fun extractBalancedObjectSlice(text: String, openIndex: Int): String? {
        if (openIndex !in text.indices || text[openIndex] != '{') return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in openIndex until text.length) {
            val ch = text[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
                continue
            }
            when (ch) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return text.substring(openIndex, i + 1)
                }
            }
        }
        return null
    }

    private fun decodeJsonStringLiteral(raw: String): String {
        if (!raw.contains('\\')) return raw
        return runCatching {
            val elem = json.parseToJsonElement("\"$raw\"")
            (elem as? JsonPrimitive)?.contentOrNull ?: raw
        }.getOrDefault(raw)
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
    private val EVENT_ID_SAFE_REGEX = Regex("^[A-Za-z0-9_\\-+=.]{4,128}$")
    private val EVENT_ID_PATTERNS = listOf(
        Regex("""window\.yt\.config_\.EVENT_ID\s*=\s*["']([^"']+)["']"""),
        Regex("""ytcfg\.get\(\s*["']EVENT_ID["']\s*\)\s*===?\s*["']([^"']+)["']"""),
        Regex("""["']EVENT_ID["']\s*:\s*["']([^"']+)["']""")
    )
    private val VISITOR_DATA_PATTERNS = listOf(
        Regex("""["']VISITOR_DATA["']\s*:\s*["']([^"']+)["']"""),
        Regex("""["']visitorData["']\s*:\s*["']([^"']+)["']""")
    )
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
    private var lastFailureAtMs: Long = 0L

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
            lastFailureAtMs = 0L
            return cached
        }

        // Avoid hammering headless WebView repeatedly after a recent failure so fallback clients respond fast.
        if (lastFailureAtMs > 0L && (System.currentTimeMillis() - lastFailureAtMs) < FAILURE_COOLDOWN_MS) {
            return cache.getStaleIfNotExpired(cacheKey)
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
                lastFailureAtMs = 0L
                return@synchronized cached
            }

            if (lastFailureAtMs > 0L && (System.currentTimeMillis() - lastFailureAtMs) < FAILURE_COOLDOWN_MS) {
                return@synchronized cache.getStaleIfNotExpired(cacheKey)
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
                lastFailureAtMs = 0L
                Log.d(
                    LOG_TAG,
                    "getWebClientPoToken generated mode=$cacheKey tokenLen=${token.length} elapsedMs=${System.currentTimeMillis() - startMs}"
                )
                result
            } catch (t: Throwable) {
                val ex = t as? PoTokenGenerationException
                    ?: PoTokenGenerationException(t.message ?: "BotGuard poToken generation failed", t)
                lastFailure = ex
                lastFailureAtMs = System.currentTimeMillis()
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
        lastFailureAtMs = 0L
        mainHandler.post { destroyWebViewOnMain() }
    }

    fun release() {
        cache.invalidate()
        mainHandler.post { destroyWebViewOnMain() }
    }

    private fun fetchBotGuardChallenge(): BotGuardChallenge {
        val request = Request.Builder()
            .url(HOMEPAGE_URL)
            .get()
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("User-Agent", NewPipeDownloader.DEFAULT_USER_AGENT)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val html = response.body?.string()
            if (!response.isSuccessful || html.isNullOrBlank()) {
                throw PoTokenGenerationException("YouTube homepage request failed (HTTP ${response.code}).")
            }
            val eventId = BotGuardChallengeParser.extractEventId(html)
                ?: throw PoTokenGenerationException("YouTube homepage response did not include EVENT_ID.")
            val challenge = BotGuardChallengeParser.parseHomepageHtml(html)
                ?: throw PoTokenGenerationException("YouTube homepage response did not include a parseable BotGuard challenge.")
            Log.d(
                LOG_TAG,
                "Fetched homepage BotGuard challenge eventIdLen=${eventId.length} visitorDataLen=${challenge.visitorData.length}"
            )
            return challenge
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

        try {
            // Phase 1: run the BotGuard VM to produce the attestation ("botguardResponse"). This
            // is NOT the final poToken yet — it must be exchanged for an integrity token
            // (phase 2) before the real, content-bound poToken can be minted (phase 3).
            val botguardResponse = pollForJsonResult(
                firstScript = buildAttestationJs(identifier),
                pollScript = "JSON.stringify(window.__mikaPoState || {status:'pending'})",
                tokenField = "token",
                timeoutMessage = "Timed out generating YouTube playback attestation."
            )

            // Phase 2: exchange the attestation for an integrity token via Google's WAA backend.
            // This is a plain network call, not WebView JS, and is the step that was previously
            // missing entirely — without it, the value from phase 1 is not a usable poToken.
            val integrityToken = exchangeForIntegrityToken(botguardResponse)

            // Phase 3: use webPoSignalOutput (captured during phase 1) plus the integrity token
            // to mint the final, content-bound poToken.
            val finalToken = pollForJsonResult(
                firstScript = buildFinalMintJs(integrityToken, identifier),
                pollScript = "JSON.stringify(window.__mikaFinalState || {status:'pending'})",
                tokenField = "token",
                timeoutMessage = "Timed out minting YouTube playback verification token."
            )

            if (!BotGuardChallengeParser.isValidPoToken(finalToken)) {
                throw PoTokenGenerationException("Generated poToken failed format validation.")
            }
            return finalToken
        } finally {
            mainHandler.post { destroyWebViewOnMain() }
        }
    }

    /**
     * Repeatedly evaluates [firstScript] once and then [pollScript] in the live WebView until a
     * `{"status":"done","token":"..."}` or `{"status":"error","error":"..."}` JSON object appears,
     * or [WEBVIEW_TIMEOUT_SEC] elapses.
     */
    private fun pollForJsonResult(
        firstScript: String,
        pollScript: String,
        tokenField: String,
        timeoutMessage: String
    ): String {
        val deadlineMs = System.currentTimeMillis() + (WEBVIEW_TIMEOUT_SEC * 1000L)
        var started = false
        while (System.currentTimeMillis() < deadlineMs) {
            val pollResult = evalJsSync(if (!started) { started = true; firstScript } else pollScript)
            if (!pollResult.isNullOrBlank() && pollResult != "null") {
                val unwrapped = runCatching {
                    Json.decodeFromString<String>(pollResult)
                }.getOrDefault(pollResult)
                val obj = runCatching { JSONObject(unwrapped) }.getOrNull()
                if (obj != null) {
                    when (obj.optString("status")) {
                        "done" -> return obj.optString(tokenField)
                        "error" -> throw PoTokenGenerationException(
                            obj.optString("error", "BotGuard script error")
                        )
                    }
                }
            }
            Thread.sleep(POLL_INTERVAL_MS)
        }
        throw PoTokenGenerationException(timeoutMessage)
    }

    /**
     * Exchanges a BotGuard attestation (`botguardResponse`) for an integrity token via Google's
     * Web Anti-Abuse (WAA) backend. `WAA_REQUEST_KEY` and `WAA_API_KEY` are fixed, public
     * constants baked into Google's own web client bundle — the same values are published
     * identically across multiple independent open-source re-implementations of this protocol
     * (e.g. LuanRT/BgUtils) — not secrets tied to any account or device.
     */
    private fun exchangeForIntegrityToken(botguardResponseBase64: String): String {
        val payload = JSONArray().apply {
            put(WAA_REQUEST_KEY)
            put(botguardResponseBase64)
        }.toString().toRequestBody("application/json+protobuf".toMediaType())

        val request = Request.Builder()
            .url(GENERATE_IT_URL)
            .post(payload)
            .header("Content-Type", "application/json+protobuf")
            .header("x-goog-api-key", WAA_API_KEY)
            .header("x-user-agent", "grpc-web-javascript/0.1")
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/")
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string()
            if (!response.isSuccessful || raw.isNullOrBlank()) {
                throw PoTokenGenerationException("GenerateIT request failed (HTTP ${response.code}).")
            }
            val arr = runCatching { JSONArray(raw) }.getOrNull()
                ?: throw PoTokenGenerationException("GenerateIT response could not be parsed.")
            val token = arr.optString(0, "")
            if (token.isBlank()) {
                throw PoTokenGenerationException("GenerateIT response missing integrity token.")
            }
            Log.d(LOG_TAG, "exchangeForIntegrityToken success tokenLen=${token.length}")
            return token
        }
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

    private fun buildBotGuardHtml(challenge: BotGuardChallenge): String =
        buildBotGuardRuntimeHtml(challenge)

    /** Phase 1: produces the BotGuard attestation (`botguardResponse`), NOT the final poToken. */
    private fun buildAttestationJs(identifier: String): String {
        val quotedId = JSONObject.quote(identifier)
        return """
            (function() {
              var st = window.__mikaPoState || { status: 'loading' };
              if (st.status === 'error' || st.status === 'done') return JSON.stringify(st);
              if (st.status !== 'ready') return JSON.stringify({ status: 'pending' });
              if (window.__mikaAttestStarted) return JSON.stringify(st);
              if (!window.__mikaAttest || typeof window.__mikaAttest !== 'function') {
                return JSON.stringify({ status: 'pending' });
              }
              window.__mikaAttestStarted = true;
              try {
                var enc = new TextEncoder().encode($quotedId);
                Promise.resolve(window.__mikaAttest(enc)).then(function(out) {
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

    /**
     * Phase 3: combines `webPoSignalOutput` (captured in phase 1, as `window.__mikaSignalOut`)
     * with the integrity token from [exchangeForIntegrityToken] to mint the final, content-bound
     * poToken. The exact shape `signalOut[0]` returns (a ready-made minter object exposing
     * `mintAsWebsafeString`, vs. a plain function taking raw bytes) is handled defensively since
     * it is reverse-engineered, undocumented API surface that can vary.
     */
    private fun buildFinalMintJs(integrityToken: String, identifier: String): String {
        val quotedToken = JSONObject.quote(integrityToken)
        val quotedId = JSONObject.quote(identifier)
        return """
            (function() {
              if (window.__mikaFinalStarted) {
                return JSON.stringify(window.__mikaFinalState || { status: 'pending' });
              }
              window.__mikaFinalStarted = true;
              try {
                var signalOut = window.__mikaSignalOut;
                if (!signalOut || !signalOut[0] || typeof signalOut[0] !== 'function') {
                  window.__mikaFinalState = { status: 'error', error: 'webPoSignalOutput missing or empty' };
                  return JSON.stringify(window.__mikaFinalState);
                }
                var minter = signalOut[0]($quotedToken);
                var toB64Url = function(bytes) {
                  var arr = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
                  var bin = '';
                  for (var i = 0; i < arr.length; i++) bin += String.fromCharCode(arr[i]);
                  return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
                };
                if (minter && typeof minter.mintAsWebsafeString === 'function') {
                  Promise.resolve(minter.mintAsWebsafeString($quotedId)).then(function(websafe) {
                    window.__mikaFinalState = { status: 'done', token: String(websafe) };
                  }).catch(function(e) {
                    window.__mikaFinalState = { status: 'error', error: String(e) };
                  });
                } else if (typeof minter === 'function') {
                  var enc = new TextEncoder().encode($quotedId);
                  Promise.resolve(minter(enc)).then(function(out) {
                    window.__mikaFinalState = { status: 'done', token: toB64Url(out) };
                  }).catch(function(e) {
                    window.__mikaFinalState = { status: 'error', error: String(e) };
                  });
                } else {
                  window.__mikaFinalState = { status: 'error', error: 'Unexpected minter shape from webPoSignalOutput' };
                  return JSON.stringify(window.__mikaFinalState);
                }
              } catch (e) {
                window.__mikaFinalState = { status: 'error', error: String(e) };
                return JSON.stringify(window.__mikaFinalState);
              }
              return JSON.stringify({ status: 'minting' });
            })()
        """.trimIndent()
    }

    companion object {
        private const val LOG_TAG = "YouTubePoToken"
        private const val ORIGIN = "https://www.youtube.com"
        private const val HOMEPAGE_URL = "https://www.youtube.com/"
        private const val WEBVIEW_TIMEOUT_SEC = 10L
        private const val FAILURE_COOLDOWN_MS = 60_000L
        private const val POLL_INTERVAL_MS = 180L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        // Fixed, public constants from Google's own web client bundle — required to exchange a
        // BotGuard attestation for an integrity token. Not secrets; identical across multiple
        // independent open-source implementations of this protocol (e.g. LuanRT/BgUtils).
        private const val WAA_REQUEST_KEY = "O43z0dpjhgX20SCx4KAo"
        private const val WAA_API_KEY = "AIzaSyDyT5W0Jh49F30Pqqtyfdf7pDLFKLJoAnw"
        private const val GENERATE_IT_URL =
            "https://jnn-pa.googleapis.com/\$rpc/google.internal.waa.v1.Waa/GenerateIT"

        internal fun buildBotGuardRuntimeHtml(challenge: BotGuardChallenge): String {
            val safeUrl = Uri.parse(challenge.interpreterUrl).toString()
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
            val quotedProgram = JSONObject.quote(challenge.program)
            val quotedGlobal = JSONObject.quote(challenge.globalName)
            val quotedEventId = JSONObject.quote(challenge.eventId)
            return """
                <!doctype html>
                <html>
                <head><meta charset="utf-8"></head>
                <body>
                <script>
                  window.__mikaPoState = { status: 'loading' };
                  window.__mikaAttest = null;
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
                          sync(function(attestFn) {
                            // Despite the name used elsewhere, this function produces the BotGuard
                            // *attestation* (botguardResponse) when called with an identifier — it is
                            // NOT the final poToken minter. The real per-content minter comes from
                            // signalOut[0] once combined with an integrity token (phase 3).
                            window.__mikaAttest = attestFn;
                          }, [signalOut]);
                        }
                      };
                      window.yt = window.yt || {};
                      window.yt.config_ = window.yt.config_ || {};
                      window.yt.config_.EVENT_ID = $quotedEventId;
                      vm.a($quotedProgram, asyncFn, true, undefined, function() {}, undefined, signalOut);
                      window.__mikaSignalOut = signalOut;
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
    }
}
