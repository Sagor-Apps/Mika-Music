package dev.sagor.mika.youtube.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsActionRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.util.Formatters
import dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin
import dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLoginDialog
import dev.sagor.mika.youtube.model.YouTubeVideoQuality
import dev.sagor.mika.youtube.ui.components.LocalYouTubeSessionLogin
import dev.sagor.mika.youtube.ui.components.YouTubeAccountSheet
import dev.sagor.mika.youtube.ui.components.YouTubeImage
import dev.sagor.mika.youtube.viewmodel.YouTubeSettingsViewModel

@Composable
fun YouTubeSettingsScreen(
    viewModel: YouTubeSettingsViewModel,
    onBack: () -> Unit,
    onOpenCacheStorage: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val account by viewModel.accountState.collectAsStateWithLifecycle()
    val sessionActive by viewModel.sessionActive.collectAsStateWithLifecycle()
    val isSyncingAccount by viewModel.isSyncingAccount.collectAsStateWithLifecycle()
    val breakdown by viewModel.storageBreakdown.collectAsStateWithLifecycle()

    val sessionLogin = LocalYouTubeSessionLogin.current
    var showAccountSheet by remember { mutableStateOf(false) }
    var showGoogleLoginDialog by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageBreakdown()
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (showGoogleLoginDialog && sessionLogin != null) {
        GoogleSessionWebViewLoginDialog(
            sessionLogin = sessionLogin,
            onSignedIn = {
                showGoogleLoginDialog = false
                viewModel.signInWithGoogle()
            },
            onDismiss = { showGoogleLoginDialog = false }
        )
    }

    if (showAccountSheet) {
        YouTubeAccountSheet(
            account = account,
            onSignInWithGoogle = {
                if (sessionLogin != null) {
                    showGoogleLoginDialog = true
                } else {
                    viewModel.signInWithGoogle()
                }
            },
            onSignOut = viewModel::signOut,
            onOpenSettings = {},
            onDismiss = { showAccountSheet = false }
        )
    }

    confirmAction?.let { action ->
        val (title, body, btnLabel) = when (action) {
            "watch" -> Triple(
                "Clear Watch History?",
                "All recorded YouTube watch history entries and resume positions will be deleted.",
                "Clear"
            )
            "reset" -> Triple(
                "Reset YouTube Settings?",
                "All YouTube playback, privacy, and cache preferences will be restored to defaults.",
                "Reset"
            )
            else -> Triple(
                "Clear Search History?",
                "All saved YouTube search queries will be deleted.",
                "Clear"
            )
        }
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = { Text(body) },
            confirmButton = {
                Button(
                    onClick = {
                        when (action) {
                            "watch" -> viewModel.clearWatchHistory()
                            "reset" -> viewModel.resetToDefaults()
                            else -> viewModel.clearSearchHistory()
                        }
                        confirmAction = null
                    },
                    modifier = if (action == "reset") Modifier.testTag("youtube_settings_reset_confirm") else Modifier
                ) { Text(btnLabel, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MikaScreenHeader(
                title = "YouTube Settings",
                onNavigationClick = onBack,
                actions = {
                    MikaTooltipIconButton(
                        description = "Reset YouTube Settings",
                        onClick = { confirmAction = "reset" },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("youtube_settings_reset_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Refresh,
                            contentDescription = "Reset YouTube Settings",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("youtube_settings_screen")
    ) { padding ->
        val miniInset = LocalMikaMiniPlayerBottomInset.current
        LazyColumn(
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 8.dp,
                bottom = 28.dp + miniInset
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item(key = "yt_set_account") {
                SettingsSectionCard(title = "Account") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (account.isSignedIn) {
                            YouTubeImage(
                                url = account.avatarUrl,
                                contentDescription = account.name,
                                fallbackTitle = account.name,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(account.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(account.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(onClick = viewModel::signOut) { Text("Sign out") }
                        } else if (sessionActive) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (isSyncingAccount) "Syncing YouTube session..." else "Signed in (web session active)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    if (isSyncingAccount) {
                                        "Loading your account details and subscriptions."
                                    } else {
                                        "Session cookies are saved, but account details couldn't load yet."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = viewModel::refreshAccountProfile,
                                    enabled = !isSyncingAccount
                                ) { Text("Refresh") }
                                OutlinedButton(onClick = viewModel::signOut) { Text("Sign out") }
                            }
                        } else {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Guest mode (anonymous)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    "Public playback works without signing in. Sign in with a web session for subscriptions & playlists.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Button(onClick = { showAccountSheet = true }) {
                                Text("Sign in", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (!account.isSignedIn && !sessionActive) {
                        Text(
                            text = GoogleSessionWebViewLogin.ACCOUNT_RISK_DISCLOSURE,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }

            item(key = "yt_set_playback") {
                SettingsSectionCard(title = "Playback & Quality") {
                    SettingsDropdownRow(
                        title = "Default Video Quality",
                        selectedValue = settings.defaultQuality,
                        options = YouTubeVideoQuality.entries.map { quality ->
                            SettingsDropdownOption(
                                value = quality,
                                label = quality.label,
                                testTag = "yt_quality_${quality.name.lowercase()}"
                            )
                        },
                        onSelect = viewModel::setDefaultQuality,
                        rowTestTag = "yt_quality_dropdown",
                        popupTestTag = "yt_quality_popup"
                    )
                    SettingsSwitchRowWithSubtitle(
                        title = "Autoplay next video",
                        subtitle = "Automatically queue related videos after playback",
                        checked = settings.autoplayNext,
                        onCheckedChange = viewModel::setAutoplayNext
                    )
                    SettingsSwitchRowWithSubtitle(
                        title = "Picture-in-Picture",
                        subtitle = "Allow YouTube playback window when minimizing",
                        checked = settings.pipEnabled,
                        onCheckedChange = viewModel::setPipEnabled
                    )
                }
            }

            item(key = "yt_set_privacy") {
                SettingsSectionCard(title = "Privacy") {
                    SettingsSwitchRowWithSubtitle(
                        title = "Pause watch history",
                        subtitle = "Stop saving watched videos and resume positions",
                        checked = settings.pauseWatchHistory,
                        onCheckedChange = viewModel::setPauseWatchHistory,
                        modifier = Modifier.testTag("yt_pause_watch_history")
                    )
                    SettingsSwitchRowWithSubtitle(
                        title = "Pause search history",
                        subtitle = "Stop saving YouTube search queries locally",
                        checked = settings.pauseSearchHistory,
                        onCheckedChange = viewModel::setPauseSearchHistory,
                        modifier = Modifier.testTag("yt_pause_search_history")
                    )
                    SettingsActionRow(
                        icon = MikaIcons.Trash,
                        title = "Clear watch history",
                        subtitle = "Remove saved history videos & resume positions",
                        onClick = { confirmAction = "watch" }
                    )
                    SettingsActionRow(
                        icon = MikaIcons.Trash,
                        title = "Clear search history",
                        subtitle = "Remove recent YouTube search queries",
                        onClick = { confirmAction = "search" }
                    )
                }
            }

            item(key = "yt_set_storage") {
                SettingsSectionCard(title = "Cache & Storage") {
                    SettingsActionRow(
                        icon = MikaIcons.Database,
                        title = "Manage Cache & Offline Data",
                        subtitle = "${Formatters.formatFileSize(breakdown.totalBytes)} used · Max ${settings.maxCacheSize.label}",
                        onClick = onOpenCacheStorage,
                        modifier = Modifier.testTag("yt_open_cache_storage")
                    )
                }
            }

            item(key = "yt_set_simulation") {
                SettingsSectionCard(title = "Preview & Simulation (No Network)") {
                    SettingsSwitchRowWithSubtitle(
                        title = "Simulate offline mode",
                        subtitle = "Force offline banner, saved cache fallback & offline search",
                        checked = settings.simulateOffline,
                        onCheckedChange = viewModel::setSimulateOffline,
                        modifier = Modifier.testTag("yt_simulate_offline_switch")
                    )
                    SettingsSwitchRowWithSubtitle(
                        title = "Simulate slow & error responses",
                        subtitle = "Test loading skeletons and Retry error states",
                        checked = settings.simulateSlowOrError,
                        onCheckedChange = viewModel::setSimulateSlowOrError,
                        modifier = Modifier.testTag("yt_simulate_error_switch")
                    )
                }
            }
        }
    }
}
