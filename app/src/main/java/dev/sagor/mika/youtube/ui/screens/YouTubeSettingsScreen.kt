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
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsActionRow
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.screens.settings.SettingsSwitchRowWithSubtitle
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.util.Formatters
import dev.sagor.mika.youtube.model.YouTubeVideoQuality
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
    val breakdown by viewModel.storageBreakdown.collectAsStateWithLifecycle()

    var showAccountSheet by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageBreakdown()
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (showAccountSheet) {
        YouTubeAccountSheet(
            account = account,
            onSignInWithGoogle = viewModel::signInWithGoogle,
            onSignOut = viewModel::signOut,
            onOpenSettings = {},
            onDismiss = { showAccountSheet = false }
        )
    }

    confirmAction?.let { action ->
        val isWatch = action == "watch"
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(if (isWatch) "Clear Watch History?" else "Clear Search History?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (isWatch) "All recorded YouTube watch history entries and resume positions will be deleted."
                    else "All saved YouTube search queries will be deleted."
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (isWatch) viewModel.clearWatchHistory() else viewModel.clearSearchHistory()
                    confirmAction = null
                }) { Text("Clear", fontWeight = FontWeight.Bold) }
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
                onNavigationClick = onBack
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
                        } else {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Guest mode", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    "Sign in with Google to sync playlists & history",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(onClick = { showAccountSheet = true }) {
                                Text("Sign in", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item(key = "yt_set_premium") {
                SettingsSectionCard(title = "YouTube Premium") {
                    SettingsSwitchRowWithSubtitle(
                        title = "Ad-free playback",
                        subtitle = "Block pre-roll, mid-roll, and overlay ads on YouTube videos",
                        checked = settings.adFreeEnabled,
                        onCheckedChange = viewModel::setAdFreeEnabled,
                        modifier = Modifier.testTag("yt_ad_free_switch")
                    )
                    SettingsSwitchRowWithSubtitle(
                        title = "SponsorBlock auto-skip",
                        subtitle = "Automatically skip sponsored segments and paid promotions",
                        checked = settings.sponsorBlockEnabled,
                        onCheckedChange = viewModel::setSponsorBlockEnabled,
                        modifier = Modifier.testTag("yt_sponsor_block_switch")
                    )
                    SettingsSwitchRowWithSubtitle(
                        title = "Background audio play",
                        subtitle = "Keep YouTube audio playing in the mini player when leaving Watch",
                        checked = settings.backgroundAudioEnabled,
                        onCheckedChange = viewModel::setBackgroundAudioEnabled,
                        modifier = Modifier.testTag("yt_background_audio_switch")
                    )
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
