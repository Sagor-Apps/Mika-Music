package dev.sagor.mika.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LibraryStats
import dev.sagor.mika.model.ListeningAnalyticsData
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ProfileDashboardScreen(
    settings: AppSettings,
    stats: LibraryStats,
    analytics: ListeningAnalyticsData,
    videosCount: Int,
    onBack: () -> Unit,
    onUpdateProfile: (name: String, bio: String, avatarUri: String) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHidden: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val mikaColors = LocalMikaColors.current
    val cornerDp = mikaColors.cornerRadiusDp.coerceIn(8, 28).dp
    val miniInset = LocalMikaMiniPlayerBottomInset.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showEditDialog by remember { mutableStateOf(false) }

    val avatarUri = settings.userProfileAvatarUri.takeIf { it.isNotBlank() }
    val displayName = settings.userProfileName.ifBlank { "Music Lover" }
    val bio = settings.userProfileBio.ifBlank { "Personal listening dashboard" }

    if (showEditDialog) {
        EditProfileDialog(
            initialName = displayName,
            initialBio = bio,
            initialAvatarUri = settings.userProfileAvatarUri,
            onDismiss = { showEditDialog = false },
            onSave = { name, newBio, newAvatarUri ->
                onUpdateProfile(name, newBio, newAvatarUri)
                showEditDialog = false
            },
            onImportAvatar = { pickedUri, onDone ->
                scope.launch {
                    val savedPath = withContext(Dispatchers.IO) {
                        runCatching {
                            val dir = File(context.filesDir, "profile").apply { mkdirs() }
                            val dest = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
                            // Clean older avatar copies
                            dir.listFiles()?.forEach { old ->
                                if (old.name != dest.name) old.delete()
                            }
                            context.contentResolver.openInputStream(pickedUri)?.use { input ->
                                dest.outputStream().use { output ->
                                    input.copyTo(output)
                                }
                            }
                            if (dest.exists() && dest.length() > 0L) Uri.fromFile(dest).toString() else ""
                        }.getOrDefault("")
                    }
                    onDone(savedPath)
                }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            MikaScreenHeader(
                title = "Profile & Dashboard",
                onNavigationClick = onBack,
                actions = {
                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("profile_edit_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Edit,
                            contentDescription = "Edit profile",
                            tint = accent,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("profile_dashboard_screen"),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = 28.dp + miniInset
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Profile Card
                item(key = "hero") {
                    Surface(
                        shape = RoundedCornerShape(cornerDp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_hero_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            accent.copy(alpha = if (mikaColors.isDark) 0.24f else 0.14f),
                                            mikaColors.accentSecondary.copy(alpha = if (mikaColors.isDark) 0.18f else 0.09f),
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        )
                                    )
                                )
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.20f))
                                        .clickable { showEditDialog = true }
                                        .testTag("profile_avatar_box"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (avatarUri != null) {
                                        AsyncImage(
                                            model = avatarUri,
                                            contentDescription = "Profile avatar",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontFamily = LocalMikaHeadingFontFamily.current,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = accent
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = LocalMikaHeadingFontFamily.current,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = bio,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                ProfileMetricPill(
                                    icon = MikaIcons.MusicPlay,
                                    label = "${analytics.currentStreakDays}d streak",
                                    accent = accent
                                )
                                ProfileMetricPill(
                                    icon = MikaIcons.Chart,
                                    label = "${analytics.activeDaysLast7}/7 active days",
                                    accent = mikaColors.accentSecondary
                                )
                                ProfileMetricPill(
                                    icon = MikaIcons.HeartBold,
                                    label = "${stats.favoritesCount} liked",
                                    accent = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }

                // Dashboard Stats Grid
                item(key = "stats_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Library Overview",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        val hours = stats.estimatedListeningMs / 3_600_000L
                        val mins = (stats.estimatedListeningMs % 3_600_000L) / 60_000L
                        val listeningLabel = if (hours > 0L) "${hours}h ${mins}m" else "${mins}m"

                        val rows = listOf(
                            listOf(
                                Triple("Tracks", stats.totalSongs.toString(), MikaIcons.MusicNote),
                                Triple("Listening", listeningLabel, MikaIcons.Clock)
                            ),
                            listOf(
                                Triple("Favorites", stats.favoritesCount.toString(), MikaIcons.HeartBold),
                                Triple("Playlists", stats.playlistsCount.toString(), MikaIcons.Playlist)
                            ),
                            listOf(
                                Triple("Albums", stats.albumsCount.toString(), MikaIcons.Disc),
                                Triple("Artists", stats.artistsCount.toString(), MikaIcons.User)
                            ),
                            listOf(
                                Triple("Videos", videosCount.toString(), MikaIcons.VideoLinear),
                                Triple("Rated", analytics.ratedTracksCount.toString(), MikaIcons.Star)
                            )
                        )
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { (label, value, icon) ->
                                    DashboardStatCard(
                                        label = label,
                                        value = value,
                                        icon = icon,
                                        accent = accent,
                                        cornerDp = cornerDp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Access Actions
                item(key = "quick_actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Quick Access",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickActionTile(
                                label = "Statistics",
                                icon = MikaIcons.Chart,
                                accent = accent,
                                cornerDp = cornerDp,
                                onClick = onOpenStatistics,
                                modifier = Modifier.weight(1f),
                                testTag = "profile_action_stats"
                            )
                            QuickActionTile(
                                label = "Playlists",
                                icon = MikaIcons.Playlist,
                                accent = accent,
                                cornerDp = cornerDp,
                                onClick = onOpenPlaylists,
                                modifier = Modifier.weight(1f),
                                testTag = "profile_action_playlists"
                            )
                            QuickActionTile(
                                label = "Favorites",
                                icon = MikaIcons.HeartBold,
                                accent = accent,
                                cornerDp = cornerDp,
                                onClick = onOpenFavorites,
                                modifier = Modifier.weight(1f),
                                testTag = "profile_action_favorites"
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickActionTile(
                                label = "Hidden",
                                icon = MikaIcons.EyeSlash,
                                accent = accent,
                                cornerDp = cornerDp,
                                onClick = onOpenHidden,
                                modifier = Modifier.weight(1f),
                                testTag = "profile_action_hidden"
                            )
                            QuickActionTile(
                                label = "Trash Bin",
                                icon = MikaIcons.Trash,
                                accent = accent,
                                cornerDp = cornerDp,
                                onClick = onOpenTrash,
                                modifier = Modifier.weight(1f),
                                testTag = "profile_action_trash"
                            )
                            QuickActionTile(
                                label = "Settings",
                                icon = MikaIcons.Settings,
                                accent = accent,
                                cornerDp = cornerDp,
                                onClick = onOpenSettings,
                                modifier = Modifier.weight(1f),
                                testTag = "profile_action_settings"
                            )
                        }
                    }
                }

                // Top Artists
                if (stats.topArtists.isNotEmpty()) {
                    item(key = "top_artists") {
                        MikaGlassSurface(
                            shape = RoundedCornerShape(cornerDp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Top Artists",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    TextButton(onClick = onOpenStatistics) {
                                        Text("See All", fontWeight = FontWeight.Bold)
                                    }
                                }
                                stats.topArtists.take(4).forEachIndexed { idx, artist ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = accent.copy(alpha = 0.14f),
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "${idx + 1}",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = accent
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = artist.artist.ifBlank { "Unknown Artist" },
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${artist.trackCount} tracks · ${artist.playCount} plays",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Top Played Tracks
                if (stats.topPlayedSongs.isNotEmpty()) {
                    item(key = "top_tracks") {
                        val topList = remember(stats.topPlayedSongs) { stats.topPlayedSongs.take(5) }
                        MikaGlassSurface(
                            shape = RoundedCornerShape(cornerDp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Most Played Tracks",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                topList.forEach { song ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onPlaySong(song, topList) }
                                            .padding(vertical = 6.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        TrackArtwork(
                                            song = song,
                                            cornerRadius = 10.dp,
                                            bitmapSizePx = 120,
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = song.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${song.artist.ifBlank { "Unknown Artist" }} · ${Formatters.formatDuration(song.durationMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "${song.playCount}x",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileMetricPill(
    icon: ImageVector,
    label: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DashboardStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    cornerDp: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    MikaGlassSurface(
        shape = RoundedCornerShape(cornerDp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    cornerDp: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(cornerDp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)),
        modifier = modifier
            .height(74.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(5.dp))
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

@Composable
private fun EditProfileDialog(
    initialName: String,
    initialBio: String,
    initialAvatarUri: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
    onImportAvatar: (Uri, (String) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var bio by remember { mutableStateOf(initialBio) }
    var avatarUri by remember { mutableStateOf(initialAvatarUri) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportAvatar(uri) { saved ->
                if (saved.isNotBlank()) avatarUri = saved
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarUri.isNotBlank()) {
                            AsyncImage(
                                model = avatarUri,
                                contentDescription = "Selected avatar preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = MikaIcons.User,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("profile_pick_photo_button")
                        ) {
                            Text("Photo")
                        }
                        if (avatarUri.isNotBlank()) {
                            OutlinedButton(
                                onClick = { avatarUri = "" },
                                modifier = Modifier.testTag("profile_clear_photo_button")
                            ) {
                                Text("Clear")
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 120) bio = it },
                    label = { Text("Bio / Status") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_bio_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim().ifBlank { "Music Lover" }, bio.trim(), avatarUri) },
                modifier = Modifier.testTag("profile_save_button")
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
