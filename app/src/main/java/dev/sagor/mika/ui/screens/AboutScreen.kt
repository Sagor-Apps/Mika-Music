package dev.sagor.mika.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import dev.sagor.mika.media.MediaScanner
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.model.AppIconPreset
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LibraryStats
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.MikaLogManager

private const val MIKA_TELEGRAM_URL = "https://t.me/sagorxzx"
private const val MIKA_DISCORD_URL = "https://discord.gg"
private const val MIKA_FACEBOOK_URL = "https://www.facebook.com"
private const val MIKA_BUY_ME_A_COFFEE_URL = "https://www.buymeacoffee.com"
private const val MIKA_GITHUB_URL = "https://github.com/sagorxzx/Mika-"
private const val MIKA_DEVELOPER_GITHUB_URL = "https://github.com/sagorxzx"
private const val MIKA_SUPPORT_EMAIL = "s1.sagor.main@gmail.com"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    stats: LibraryStats,
    appIconPreset: AppIconPreset = AppIconPreset.DEFAULT,
    settings: AppSettings = AppSettings(),
    onBack: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit = {}
) {
    val accent = MaterialTheme.colorScheme.primary
    val secondaryAccent = LocalMikaColors.current.accentSecondary
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var showGuideDialog by remember { mutableStateOf(false) }
    var showChangelogDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showDonateDialog by remember { mutableStateOf(false) }
    var showAppInfoDialog by remember { mutableStateOf(false) }
    var showDeveloperDialog by remember { mutableStateOf(false) }
    var fallbackEmailSubject by remember { mutableStateOf<String?>(null) }

    fun sendFeedbackEmail(subjectPrefix: String) {
        val fullSubject = "[Mika Player v${BuildConfig.VERSION_NAME}] $subjectPrefix"
        val body = "\n\n---\nApp: v${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})\nAndroid: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})\nDevice: ${Build.MANUFACTURER} ${Build.MODEL}\n"
        val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(MIKA_SUPPORT_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, fullSubject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val launched = runCatching {
            context.startActivity(Intent.createChooser(mailIntent, subjectPrefix))
        }.isSuccess
        if (!launched) {
            fallbackEmailSubject = subjectPrefix
        }
    }

    if (fallbackEmailSubject != null) {
        AlertDialog(
            onDismissRequest = { fallbackEmailSubject = null },
            title = { Text(fallbackEmailSubject.orEmpty(), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "No email app was found on this device. You can copy $MIKA_SUPPORT_EMAIL and send your ${fallbackEmailSubject?.lowercase()} from your preferred mail client."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Mika Support Email", MIKA_SUPPORT_EMAIL))
                        Toast.makeText(context, "Email copied to clipboard", Toast.LENGTH_SHORT).show()
                        fallbackEmailSubject = null
                    }
                ) {
                    Text("Copy Email", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { fallbackEmailSubject = null }) {
                    Text("Close")
                }
            }
        )
    }

    if (showGuideDialog) {
        AlertDialog(
            onDismissRequest = { showGuideDialog = false },
            title = { Text("Quick Guide", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GuideBullet("Swipe Mini-Player Up/Down", "Drag the Mini-Player upward to expand Full Player, or swipe left/right to skip tracks.")
                    GuideBullet("Artwork Gestures & Swipes", "Tap artwork for details or lyrics, swipe horizontally to skip tracks, or customize swipe actions in Settings.")
                    GuideBullet("Smart DSP & Auto Coloring", "Customize 5-band Equalizer, Speed & Pitch, and Auto Coloring in Settings.")
                    GuideBullet("Offline Backup", "Back up playlists, favorites, play history, and settings locally to Internal Storage/Mika Player/Backups.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showGuideDialog = false }) {
                    Text("Got it", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showChangelogDialog) {
        AlertDialog(
            onDismissRequest = { showChangelogDialog = false },
            title = { Text("Changelog · v${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuideBullet("Audio & Video Home", "Unified Home hub across audio mixes, recent listens, playlists, and videos.")
                    GuideBullet("Real Waveform & Player Styles", "Added real waveform seek bars, capsule/broken playback icon sets, and floating PiP video window.")
                    GuideBullet("Mood, Rating & History", "Track rating stars, mood tags, dedicated History tab, and customizable tab actions.")
                    GuideBullet("Smart Indexing & Backups", "Auto media discovery, .nomedia support, duplicate finder, and Internal Storage/Mika Player/Backups snapshots.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showChangelogDialog = false }) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text("Open-Source Licenses", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuideBullet("Jetpack Compose & Material 3", "Apache License 2.0 · UI Toolkit")
                    GuideBullet("AndroidX Media3 (ExoPlayer & MediaSession)", "Apache License 2.0 · Local audio & video playback")
                    GuideBullet("Room Database & DataStore", "Apache License 2.0 · Offline library persistence")
                    GuideBullet("AndroidX Palette & Kotlinx Serialization", "Apache License 2.0 · Color sampling & JSON backup")
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showDonateDialog) {
        AlertDialog(
            onDismissRequest = { showDonateDialog = false },
            title = { Text("Support Mika Player", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Thank you for using Mika Player! Every bit of support helps keep the app fast, ad-free, and offline-first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GuideBullet("Telegram Community", "Message @sagorxzx for direct support or sponsorship options.")
                    GuideBullet("Spread the Word", "Share playlists, rate tracks, and invite friends to our community.")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDonateDialog = false
                        runCatching { uriHandler.openUri(MIKA_TELEGRAM_URL) }
                    }
                ) {
                    Text("Open Telegram", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDonateDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showAppInfoDialog) {
        val supportedAudioFormats = remember {
            MediaScanner.supportedExtensions.sorted().joinToString(", ") { it.uppercase() }
        }
        val supportedVideoFormats = remember {
            VideoScanner.videoExtensions.sorted().joinToString(", ") { it.uppercase() }
        }
        val deviceAbis = remember {
            Build.SUPPORTED_ABIS.joinToString(", ").ifBlank { "arm64-v8a" }
        }
        val aboutIconRes = dev.sagor.mika.util.AppIconManager.previewDrawableRes(appIconPreset)
        Dialog(
            onDismissRequest = { showAppInfoDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 8.dp,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("about_app_info_dialog")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        accent.copy(alpha = 0.18f),
                                        secondaryAccent.copy(alpha = 0.08f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = aboutIconRes),
                                    contentDescription = "Mika Player icon",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Mika Player",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = LocalMikaHeadingFontFamily.current,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "App Information · Offline Hi-Fi Engine",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = accent.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = "v${BuildConfig.VERSION_NAME}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                    ) {
                                        Text(
                                            text = "Build ${BuildConfig.VERSION_CODE}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppInfoBadgeChip("Min API 24", Modifier.weight(1f))
                        AppInfoBadgeChip("Target 36", Modifier.weight(1f))
                        AppInfoBadgeChip("Media3", Modifier.weight(1f))
                        AppInfoBadgeChip("Offline", Modifier.weight(1f))
                    }

                    Spacer(Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppInfoSection(title = "Application") {
                            AppInfoRow("App Name", "Mika Player")
                            AppInfoRow("Version", "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
                            AppInfoRow("Developer", "Sagor Islam")
                            AppInfoRow("Package ID", BuildConfig.APPLICATION_ID)
                        }
                        AppInfoSection(title = "Architecture & Stack") {
                            AppInfoRow("Architecture", "MVVM · Reactive StateFlow & Clean Data Layer")
                            AppInfoRow("Framework", "Android · Kotlin · Jetpack Compose (Material 3)")
                            AppInfoRow("Media Engine", "AndroidX Media3 (ExoPlayer, MediaSession & Custom DSP)")
                            AppInfoRow("Local Storage", "Room SQLite · Jetpack DataStore")
                        }
                        AppInfoSection(title = "Supported Formats") {
                            AppInfoRow("Audio Formats", supportedAudioFormats)
                            AppInfoRow("Video Formats", supportedVideoFormats)
                        }
                        AppInfoSection(title = "Technical Specs") {
                            AppInfoRow(
                                "Android SDK",
                                "Min API 24 · Target API 36 · Device Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                            )
                            AppInfoRow("CPU ABIs", deviceAbis)
                            AppInfoRow("Privacy & Storage", "100% Offline · Zero internet permission")
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(top = 10.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { showAppInfoDialog = false },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Close", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showDeveloperDialog) {
        Dialog(onDismissRequest = { showDeveloperDialog = false }) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 8.dp,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("about_developer_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    accent.copy(alpha = 0.14f),
                                    secondaryAccent.copy(alpha = 0.05f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .border(
                                width = 2.5.dp,
                                brush = Brush.linearGradient(listOf(accent, secondaryAccent)),
                                shape = CircleShape
                            )
                            .padding(3.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_developer_avatar),
                            contentDescription = "Sagor Islam",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Sagor Islam",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = LocalMikaHeadingFontFamily.current,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "@sagorxzx · Android Developer",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Text(
                        text = "Independent Android developer from Bangladesh passionate about Kotlin, clean interfaces, and building thoughtful everyday software.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DeveloperSocialChip(
                            icon = MikaIcons.Facebook,
                            label = "Facebook",
                            tint = Color(0xFF1877F2),
                            onClick = { runCatching { uriHandler.openUri(MIKA_FACEBOOK_URL) } },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dev_social_facebook")
                        )
                        DeveloperSocialChip(
                            icon = MikaIcons.Code,
                            label = "GitHub",
                            tint = accent,
                            onClick = { runCatching { uriHandler.openUri(MIKA_DEVELOPER_GITHUB_URL) } },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dev_social_github")
                        )
                        DeveloperSocialChip(
                            icon = MikaIcons.Email,
                            label = "Email",
                            tint = Color(0xFFEA4335),
                            onClick = {
                                showDeveloperDialog = false
                                sendFeedbackEmail("Developer Inquiry")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dev_social_email")
                        )
                    }

                    TextButton(
                        onClick = { showDeveloperDialog = false },
                        modifier = Modifier
                            .align(Alignment.End)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Close", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MikaScreenHeader(
                title = "About",
                onNavigationClick = onBack
            )
        }
    ) { padding ->
        MikaVerticalFastScroller(
            listState = listState,
            totalItems = 6,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("about_screen"),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Card with Overlapping Centered Circular Icon + Inline Developer Row
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        MikaGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            tintColor = accent,
                            tintStrength = 0.12f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 44.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                accent.copy(alpha = 0.14f),
                                                secondaryAccent.copy(alpha = 0.06f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                    .padding(top = 54.dp, start = 18.dp, end = 18.dp, bottom = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Mika Player",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = LocalMikaHeadingFontFamily.current,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                
                                Spacer(Modifier.height(16.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                Spacer(Modifier.height(14.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showDeveloperDialog = true }
                                        .padding(horizontal = 6.dp, vertical = 6.dp)
                                        .testTag("about_developer_row"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_developer_avatar),
                                        contentDescription = "Sagor Islam avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, accent.copy(alpha = 0.55f), CircleShape)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Sagor Islam",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Developer · Tap to view profile",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = MikaIcons.ArrowRight,
                                        contentDescription = "Open developer profile",
                                        tint = accent,
                                        modifier = Modifier.size(mikaScaledIcon(18.dp))
                                    )
                                }

                                Spacer(Modifier.height(8.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                Spacer(Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onOpenProfile)
                                        .padding(horizontal = 6.dp, vertical = 6.dp)
                                        .testTag("about_user_profile_row"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = accent.copy(alpha = 0.16f),
                                        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f)),
                                        modifier = Modifier.size(46.dp)
                                    ) {
                                        if (settings.userProfileAvatarUri.isNotBlank()) {
                                            coil.compose.AsyncImage(
                                                model = settings.userProfileAvatarUri,
                                                contentDescription = "User profile avatar",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = MikaIcons.User,
                                                    contentDescription = "User profile",
                                                    tint = accent,
                                                    modifier = Modifier.size(mikaScaledIcon(22.dp))
                                                )
                                            }
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = settings.userProfileName.ifBlank { "Music Lover" },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Profile & Dashboard · Tap to open",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = MikaIcons.ArrowRight,
                                        contentDescription = "Open user profile",
                                        tint = accent,
                                        modifier = Modifier.size(mikaScaledIcon(18.dp))
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(3.dp, MaterialTheme.colorScheme.background),
                            modifier = Modifier.size(88.dp)
                        ) {
                            val aboutIconRes = dev.sagor.mika.util.AppIconManager.previewDrawableRes(appIconPreset)
                            Image(
                                painter = painterResource(id = aboutIconRes),
                                contentDescription = "Mika Player icon",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Socials Card
                item {
                    MikaGlassSurface(
                        shape = RoundedCornerShape(12.dp),
                        tintColor = accent,
                        tintStrength = 0.08f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("about_socials_card")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(mikaScaledIcon(22.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Join Us",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                AboutActionRow(
                                    icon = MikaIcons.Telegram,
                                    title = "Telegram",
                                    subtitle = "Updates & channel announcements",
                                    onClick = { runCatching { uriHandler.openUri(MIKA_TELEGRAM_URL) } }
                                )
                                AboutActionRow(
                                    icon = MikaIcons.Facebook,
                                    title = "Facebook",
                                    subtitle = "News, posts & community updates",
                                    onClick = { runCatching { uriHandler.openUri(MIKA_FACEBOOK_URL) } }
                                )
                                AboutActionRow(
                                    icon = MikaIcons.Discord,
                                    title = "Discord",
                                    subtitle = "Community chat & feature ideas",
                                    onClick = { runCatching { uriHandler.openUri(MIKA_DISCORD_URL) } }
                                )
                            }
                        }
                    }
                }

                // Support Section Card
                item {
                    AboutGroupedCard(
                        headerIcon = MikaIcons.Donate,
                        headerTitle = "Support Mika"
                    ) {
                        AboutActionRow(
                            icon = MikaIcons.Donate,
                            title = "Donation",
                            subtitle = "Support independent app development",
                            onClick = { showDonateDialog = true }
                        )
                        AboutActionRow(
                            icon = MikaIcons.Star,
                            title = "Buy Me a Coffee",
                            subtitle = "Fuel updates & new audio/video features",
                            onClick = { runCatching { uriHandler.openUri(MIKA_BUY_ME_A_COFFEE_URL) } }
                        )
                        AboutActionRow(
                            icon = MikaIcons.Code,
                            title = "GitHub Star",
                            subtitle = "Star the repository and follow releases",
                            onClick = { runCatching { uriHandler.openUri(MIKA_GITHUB_URL) } }
                        )
                        AboutActionRow(
                            icon = MikaIcons.Share,
                            title = "Share",
                            subtitle = "Share Mika Player with friends",
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Check out Mika Player — a fast offline Hi-Fi audio & video player: $MIKA_GITHUB_URL"
                                    )
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Mika Player"))
                                }
                            }
                        )
                    }
                }

                // Development Section Card
                item {
                    AboutGroupedCard(
                        headerIcon = MikaIcons.Code,
                        headerTitle = "Development"
                    ) {
                        AboutActionRow(
                            icon = MikaIcons.Guide,
                            title = "Guide",
                            subtitle = "Gestures, lyrics sync & DSP tips",
                            onClick = { showGuideDialog = true }
                        )
                        AboutActionRow(
                            icon = MikaIcons.Changelog,
                            title = "Changelog",
                            subtitle = "What's new in v${BuildConfig.VERSION_NAME}",
                            onClick = { showChangelogDialog = true }
                        )
                        AboutActionRow(
                            icon = MikaIcons.MagicPen,
                            title = "Feature Request",
                            subtitle = "Propose new ideas & improvements",
                            onClick = { sendFeedbackEmail("Feature Request") }
                        )
                        AboutActionRow(
                            icon = MikaIcons.Security,
                            title = "Bug Report",
                            subtitle = "Report crashes or playback glitches",
                            onClick = { sendFeedbackEmail("Bug Report") }
                        )
                    }
                }

                // Library Snapshot & Others Card
                item {
                    AboutGroupedCard(
                        headerIcon = MikaIcons.InfoCircle,
                        headerTitle = "App & Library"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AboutMetricBox("Tracks", "${stats.totalSongs}", Modifier.weight(1f))
                            AboutMetricBox("Albums", "${stats.albumsCount}", Modifier.weight(1f))
                            AboutMetricBox("Artists", "${stats.artistsCount}", Modifier.weight(1f))
                            AboutMetricBox("Genres", "${stats.genresCount}", Modifier.weight(1f))
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        AboutActionRow(
                            icon = MikaIcons.InfoCircle,
                            title = "App Info",
                            subtitle = "Technical information about the app",
                            modifier = Modifier.testTag("about_app_info_row"),
                            trailing = {
                                Icon(
                                    imageVector = MikaIcons.ArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = { showAppInfoDialog = true }
                        )

                        AboutActionRow(
                            icon = MikaIcons.DocumentText,
                            title = "License",
                            subtitle = "Open-source libraries & agreements",
                            onClick = { showLicensesDialog = true }
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Cpu,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Version",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} (Alpha)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Shield,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Offline Privacy",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "No internet required · Every information is on your device",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        AboutActionRow(
                            icon = MikaIcons.DocumentText,
                            title = "Share App Logs",
                            subtitle = "Export diagnostic info & playback state for troubleshooting",
                            modifier = Modifier.testTag("about_share_logs"),
                            trailing = {
                                Icon(
                                    imageVector = MikaIcons.Share,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                MikaLogManager.shareLogs(context, stats, settings).onFailure {
                                    if (MikaLogManager.copyLogsToClipboard(context, stats, settings)) {
                                        Toast.makeText(context, "Logs copied to clipboard", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )

                        AboutActionRow(
                            icon = MikaIcons.BackupUpload,
                            title = "Backup & Restore",
                            subtitle = "Export or restore playlists, favorites & preferences",
                            trailing = {
                                Icon(
                                    imageVector = MikaIcons.ArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = onOpenBackup
                        )

                        AboutActionRow(
                            icon = MikaIcons.Settings,
                            title = "Settings",
                            subtitle = "Customize theme, navigation tabs & more",
                            trailing = {
                                Icon(
                                    imageVector = MikaIcons.ArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = onOpenSettings
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutGroupedCard(
    headerIcon: ImageVector,
    headerTitle: String,
    content: @Composable () -> Unit
) {
    MikaGlassSurface(
        shape = RoundedCornerShape(12.dp),
        tintStrength = 0.07f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = headerIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(mikaScaledIcon(22.dp))
                )
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            content()
        }
    }
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(mikaScaledIcon(22.dp))
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun AboutMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GuideBullet(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AppInfoSection(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun AppInfoBadgeChip(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun AppInfoRow(
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DeveloperSocialChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.30f)),
        modifier = modifier.defaultMinSize(minHeight = 52.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(mikaScaledIcon(18.dp))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
