package dev.sagor.mika.youtube.data.auth

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.sagor.mika.ui.icons.MikaIcons
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages the user's real Google/YouTube browser session cookies stored in [EncryptedCookieJar].
 *
 * Unlike an official OAuth client, this captures a live web session so that signed-in InnerTube
 * requests (personalized home feed, subscriptions, playlists, likes) can run directly.
 * Anonymous stream extraction via NewPipeExtractor never reads these cookies.
 */
class GoogleSessionWebViewLogin(
    val cookieJar: EncryptedCookieJar
) {
    private val _sessionActive = MutableStateFlow(cookieJar.hasRequiredSessionCookies())
    val sessionActive: StateFlow<Boolean> = _sessionActive.asStateFlow()

    fun hasActiveSession(): Boolean {
        val active = cookieJar.hasRequiredSessionCookies()
        if (_sessionActive.value != active) {
            Log.d(AUTH_LOG_TAG, "sessionActive updated: ${_sessionActive.value} -> $active")
            _sessionActive.value = active
        }
        return active
    }

    /**
     * Merges raw `Cookie` headers in ascending priority order (later headers overwrite earlier
     * headers when the same cookie name appears on multiple domains). Always pass `youtube.com`
     * last so YouTube-scoped session cookies take precedence over Google account domains.
     */
    fun captureRawCookies(vararg rawCookieHeaders: String?): Boolean {
        val merged = linkedMapOf<String, String>()
        rawCookieHeaders.forEach { header ->
            merged.putAll(EncryptedCookieJar.parseCookieHeader(header))
        }
        Log.d(
            AUTH_LOG_TAG,
            "captureRawCookies mergedCount=${merged.size} names=${merged.keys.sorted()}"
        )
        if (merged.isEmpty()) return false
        cookieJar.mergeCookies(merged)
        val active = cookieJar.hasRequiredSessionCookies()
        Log.d(AUTH_LOG_TAG, "captureRawCookies hasActiveSession=$active")
        _sessionActive.value = active
        return active
    }

    fun signOut(clearWebViewCookies: Boolean = true) {
        Log.d(AUTH_LOG_TAG, "GoogleSessionWebViewLogin.signOut clearWebViewCookies=$clearWebViewCookies")
        cookieJar.clear()
        _sessionActive.value = false
        if (clearWebViewCookies) {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
            }
        }
    }

    companion object {
        const val AUTH_LOG_TAG = "YouTubeAuth"
        const val GOOGLE_SIGN_IN_URL =
            "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fwww.youtube.com%2F"

        const val ACCOUNT_RISK_DISCLOSURE =
            "Signs in using your live YouTube web session inside Mika Player, not official Google OAuth. " +
                "Session cookies are stored encrypted on this device and never used for stream extraction. " +
                "Google may expire or invalidate the session at any time, and automated access carries YouTube Terms of Service risk."

        fun isAllowedAuthHost(host: String?): Boolean {
            if (host.isNullOrBlank()) return false
            val h = host.lowercase()
            return h == "accounts.google.com" ||
                h == "myaccount.google.com" ||
                h == "youtube.com" ||
                h.endsWith(".youtube.com") ||
                h.endsWith(".google.com") ||
                h.endsWith(".gstatic.com") ||
                h.endsWith(".googleusercontent.com")
        }

        fun isPostLoginDestination(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            val host = uri.host?.lowercase().orEmpty()
            return host == "www.youtube.com" ||
                host == "m.youtube.com" ||
                host == "youtube.com" ||
                host == "myaccount.google.com"
        }
    }
}

/**
 * Full-screen in-app WebView dialog for real Google/YouTube sign-in.
 * Enforces HTTPS-only navigation across allowlisted Google/YouTube hosts, disables file/content
 * access, disallows mixed content, and never exposes a JavaScript bridge.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GoogleSessionWebViewLoginDialog(
    sessionLogin: GoogleSessionWebViewLogin,
    onSignedIn: () -> Unit,
    onDismiss: () -> Unit
) {
    var progress by remember { mutableIntStateOf(0) }
    var currentHost by remember { mutableStateOf("accounts.google.com") }
    var sessionCaptured by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("yt_google_login_webview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 4.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("yt_login_webview_close")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Close,
                            contentDescription = "Cancel sign in"
                        )
                    }
                    Icon(
                        imageVector = MikaIcons.Lock,
                        contentDescription = "Encrypted connection",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sign in to YouTube",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentHost,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Live web session (not official OAuth). Cookies are encrypted locally and never used for video streams.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                if (progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                var webViewRef by remember { mutableStateOf<WebView?>(null) }
                DisposableEffect(Unit) {
                    onDispose {
                        runCatching {
                            webViewRef?.stopLoading()
                            webViewRef?.destroy()
                        }
                        webViewRef = null
                    }
                }

                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            webViewRef = this

                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)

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

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }

                            fun safeUrlSummary(url: String?): String {
                                if (url.isNullOrBlank()) return "null"
                                val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return "invalid"
                                return "${uri.scheme.orEmpty()}://${uri.host.orEmpty()}${uri.path.orEmpty()}"
                            }

                            fun tryCaptureSession(reason: String, url: String?) {
                                if (sessionCaptured) return
                                val isPostLogin = GoogleSessionWebViewLogin.isPostLoginDestination(url)
                                Log.d(
                                    GoogleSessionWebViewLogin.AUTH_LOG_TAG,
                                    "WebView[$reason] url=${safeUrlSummary(url)} isPostLogin=$isPostLogin"
                                )
                                if (!isPostLogin) return
                                val cm = CookieManager.getInstance()
                                cm.flush()
                                // Order matters: lowest priority first, www.youtube.com last so YouTube cookies win.
                                val myAccountRaw = cm.getCookie("https://myaccount.google.com")
                                val accountsRaw = cm.getCookie("https://accounts.google.com")
                                val mobileYtRaw = cm.getCookie("https://m.youtube.com")
                                val rootYtRaw = cm.getCookie("https://youtube.com")
                                val wwwYtRaw = cm.getCookie("https://www.youtube.com")
                                Log.d(
                                    GoogleSessionWebViewLogin.AUTH_LOG_TAG,
                                    "WebView[$reason] cookieNames " +
                                        "myaccount=${EncryptedCookieJar.parseCookieHeader(myAccountRaw).keys.sorted()} " +
                                        "accounts=${EncryptedCookieJar.parseCookieHeader(accountsRaw).keys.sorted()} " +
                                        "m.yt=${EncryptedCookieJar.parseCookieHeader(mobileYtRaw).keys.sorted()} " +
                                        "yt=${EncryptedCookieJar.parseCookieHeader(rootYtRaw).keys.sorted()} " +
                                        "www.yt=${EncryptedCookieJar.parseCookieHeader(wwwYtRaw).keys.sorted()}"
                                )
                                val ok = sessionLogin.captureRawCookies(
                                    myAccountRaw,
                                    accountsRaw,
                                    mobileYtRaw,
                                    rootYtRaw,
                                    wwwYtRaw
                                )
                                if (ok) {
                                    sessionCaptured = true
                                    Log.d(GoogleSessionWebViewLogin.AUTH_LOG_TAG, "WebView[$reason] session captured -> invoking onSignedIn()")
                                    onSignedIn()
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val uri = request?.url ?: return true
                                    if (!uri.scheme.equals("https", ignoreCase = true)) {
                                        return true
                                    }
                                    val allowed = GoogleSessionWebViewLogin.isAllowedAuthHost(uri.host)
                                    if (!allowed) {
                                        Log.d(
                                            GoogleSessionWebViewLogin.AUTH_LOG_TAG,
                                            "Blocked navigation to host=${uri.host}"
                                        )
                                    }
                                    return !allowed
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    val uri = url?.let { runCatching { Uri.parse(it) }.getOrNull() }
                                    if (uri?.host != null) {
                                        currentHost = uri.host!!
                                    }
                                    Log.d(
                                        GoogleSessionWebViewLogin.AUTH_LOG_TAG,
                                        "WebView[onPageStarted] url=${safeUrlSummary(url)}"
                                    )
                                }

                                override fun onPageCommitVisible(view: WebView?, url: String?) {
                                    tryCaptureSession("onPageCommitVisible", url)
                                }

                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    tryCaptureSession("doUpdateVisitedHistory", url)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    tryCaptureSession("onPageFinished", url)
                                    if (!sessionCaptured && GoogleSessionWebViewLogin.isPostLoginDestination(url)) {
                                        postDelayed({ tryCaptureSession("retry_400ms", view?.url ?: url) }, 400L)
                                        postDelayed({ tryCaptureSession("retry_1200ms", view?.url ?: url) }, 1200L)
                                    }
                                }
                            }

                            loadUrl(GoogleSessionWebViewLogin.GOOGLE_SIGN_IN_URL)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
