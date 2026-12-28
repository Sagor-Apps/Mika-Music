package dev.sagor.mika.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.widget.Toast
import dev.sagor.mika.media.ArtworkManager
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Size
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.media.toArtworkRequest
import dev.sagor.mika.model.MoodPresets
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.SortField
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.toLibrarySong
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.util.Formatters
import dev.sagor.mika.util.MediaPathFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongActionsSheet(
    song: Song,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEditTags: () -> Unit,
    onShowInfo: () -> Unit,
    onShare: () -> Unit,
    onMoveToTrash: () -> Unit,
    onHideSong: () -> Unit = {},
    onRateAndMood: (() -> Unit)? = null,
    onRenameFile: (() -> Unit)? = null,
    onCopyToFolder: (() -> Unit)? = null,
    onMoveToFolder: (() -> Unit)? = null
) {

    val accent = MaterialTheme.colorScheme.primary
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .widthIn(max = 336.dp)
                .testTag("song_actions_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtwork(
                        song = song,
                        cornerRadius = 10.dp,
                        bitmapSizePx = 140,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = Formatters.formatArtistAndAlbum(song.artist, song.album),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.Close,
                            contentDescription = "Close dialog",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Quick 4-pill playback action strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SongDialogQuickTile(
                        icon = MikaIcons.PlayBold,
                        label = "Play",
                        tint = accent,
                        modifier = Modifier.weight(1f),
                        onClick = { onPlayNow(); onDismiss() }
                    )
                    SongDialogQuickTile(
                        icon = MikaIcons.PlayNext,
                        label = "Next",
                        tint = accent,
                        modifier = Modifier.weight(1f),
                        onClick = { onPlayNext(); onDismiss() }
                    )
                    SongDialogQuickTile(
                        icon = MikaIcons.Queue,
                        label = "Queue",
                        tint = accent,
                        modifier = Modifier.weight(1f),
                        onClick = { onAddToQueue(); onDismiss() }
                    )
                    SongDialogQuickTile(
                        icon = if (song.isFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                        label = if (song.isFavorite) "Liked" else "Like",
                        tint = if (song.isFavorite) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        onClick = { onToggleFavorite(); onDismiss() }
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 276.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (onRateAndMood != null) {
                        ActionDialogRow(MikaIcons.Mood, "Mark mood & rating") {
                            onDismiss()
                            onRateAndMood()
                        }
                    }
                    ActionDialogRow(MikaIcons.PlaylistAdd, "Add to playlist") {
                        onDismiss()
                        onAddToPlaylist()
                    }
                    ActionDialogRow(MikaIcons.TagEdit, "Edit tags & cover") {
                        onDismiss()
                        onEditTags()
                    }
                    if (onRenameFile != null) {
                        ActionDialogRow(
                            icon = MikaIcons.Edit,
                            label = "Rename track file",
                            modifier = Modifier.testTag("song_action_rename_file")
                        ) {
                            onDismiss()
                            onRenameFile()
                        }
                    }
                    if (onCopyToFolder != null) {
                        ActionDialogRow(
                            icon = MikaIcons.Copy,
                            label = "Copy to folder",
                            modifier = Modifier.testTag("song_action_copy_folder")
                        ) {
                            onDismiss()
                            onCopyToFolder()
                        }
                    }
                    if (onMoveToFolder != null) {
                        ActionDialogRow(
                            icon = MikaIcons.FolderAdd,
                            label = "Move to folder",
                            modifier = Modifier.testTag("song_action_move_folder")
                        ) {
                            onDismiss()
                            onMoveToFolder()
                        }
                    }
                    ActionDialogRow(MikaIcons.InfoCircle, "Song information") {
                        onDismiss()
                        onShowInfo()
                    }
                    ActionDialogRow(MikaIcons.Share, "Share audio") {
                        onDismiss()
                        onShare()
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                    ActionDialogRow(MikaIcons.EyeSlash, "Hide song") {
                        onDismiss()
                        onHideSong()
                    }
                    ActionDialogRow(MikaIcons.Trash, "Delete") {
                        onDismiss()
                        onMoveToTrash()
                    }
                }
            }
        }
    }
}

@Composable
private fun SongDialogQuickTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.11f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(17.dp)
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

@Composable
private fun ActionDialogRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 7.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (tint == MaterialTheme.colorScheme.error) tint else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

sealed interface MediaInfoTarget {
    data class Audio(val song: Song) : MediaInfoTarget
    data class Video(val video: VideoItem) : MediaInfoTarget
}

@Composable
fun SongInfoDialog(
    song: Song,
    onDismiss: () -> Unit
) {
    MediaInfoDialog(
        target = MediaInfoTarget.Audio(song),
        onDismiss = onDismiss
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaInfoDialog(
    target: MediaInfoTarget,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val mikaColors = LocalMikaColors.current
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copiedPath by remember(target) { mutableStateOf(false) }
    var techInfo by remember(target) { mutableStateOf<ExtractedMediaTechInfo?>(null) }
    var showFullscreenArtwork by remember(target) { mutableStateOf(false) }
    val artworkScope = rememberCoroutineScope()

    val isVideo = target is MediaInfoTarget.Video
    val dialogTag = if (isVideo) "video_info_dialog" else "song_info_dialog"
    val headerTitle = if (isVideo) "Video Information" else "Audio Information"
    val mediaBadge = if (isVideo) "VIDEO" else "AUDIO"

    val rawUri = when (target) {
        is MediaInfoTarget.Audio -> target.song.contentUri
        is MediaInfoTarget.Video -> target.video.contentUri
    }
    val rawFilePath = when (target) {
        is MediaInfoTarget.Audio -> target.song.filePath
        is MediaInfoTarget.Video -> ""
    }
    val rawPath = when (target) {
        is MediaInfoTarget.Audio -> target.song.filePath.ifBlank { target.song.contentUri }
        is MediaInfoTarget.Video -> target.video.contentUri.ifBlank { target.video.folderPath }
    }
    val rawFolder = when (target) {
        is MediaInfoTarget.Audio -> target.song.folderName.ifBlank { target.song.folderPath }
        is MediaInfoTarget.Video -> target.video.folderName.ifBlank { target.video.folderPath }
    }
    val mediaTitle = when (target) {
        is MediaInfoTarget.Audio -> target.song.title
        is MediaInfoTarget.Video -> target.video.title
    }
    val decodedPath = remember(rawPath, rawFolder, mediaTitle) {
        MediaPathFormatter.decodeMediaPath(
            rawPath = rawPath,
            folderName = rawFolder,
            fileNameFallback = mediaTitle
        )
    }
    val decodedFolder = remember(rawFolder, decodedPath) {
        MediaPathFormatter.formatFolderDisplay(rawFolder, decodedPath)
    }

    LaunchedEffect(rawUri, rawFilePath, isVideo) {
        techInfo = withContext(Dispatchers.IO) {
            extractMediaTechInfo(
                context = context,
                contentUri = rawUri,
                filePath = rawFilePath,
                isVideo = isVideo
            )
        }
    }

    val containerBg = when {
        mikaColors.isDark && mikaColors.usePitchBlack -> Color(0xFF0E1017)
        mikaColors.isDark -> mikaColors.surfaceElevated
        else -> MaterialTheme.colorScheme.surface
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 480.dp)
                .testTag(dialogTag),
            shape = RoundedCornerShape(26.dp),
            color = containerBg,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header with icon, title, media badge, close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isVideo) MikaIcons.VideoLinear else MikaIcons.MusicNote,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = headerTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accent.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = mediaBadge,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 0.7.sp
                                    ),
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Hero Media Preview Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, mikaColors.glassBorder.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (target) {
                            is MediaInfoTarget.Audio -> {
                                val song = target.song
                                val hasValidAlbum = song.album.isNotBlank() &&
                                    !song.album.equals("<unknown>", ignoreCase = true) &&
                                    !song.album.equals("unknown", ignoreCase = true) &&
                                    !song.album.equals("unknown album", ignoreCase = true) &&
                                    !song.album.equals(song.artist, ignoreCase = true)

                                TrackArtwork(
                                    song = song,
                                    cornerRadius = 14.dp,
                                    bitmapSizePx = 220,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { showFullscreenArtwork = true }
                                        .testTag("media_info_artwork_tap")
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = song.artist.ifBlank { "Unknown Artist" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = accent,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (hasValidAlbum) {
                                        Text(
                                            text = song.album,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            is MediaInfoTarget.Video -> {
                                val video = target.video
                                val thumbRequest = remember(video.contentUri, video.thumbnailPath, video.dateAddedSec) {
                                    val diskThumb = VideoScanner.getValidCachedThumbnailFile(context, video.contentUri)
                                    if (diskThumb != null) {
                                        ImageRequest.Builder(context)
                                            .data(diskThumb)
                                            .allowHardware(false)
                                            .memoryCachePolicy(CachePolicy.ENABLED)
                                            .diskCachePolicy(CachePolicy.DISABLED)
                                            .size(Size(420, 260))
                                            .build()
                                    } else {
                                        ImageRequest.Builder(context)
                                            .data(video.toLibrarySong().toArtworkRequest())
                                            .allowHardware(false)
                                            .memoryCachePolicy(CachePolicy.ENABLED)
                                            .diskCachePolicy(CachePolicy.DISABLED)
                                            .size(Size(420, 260))
                                            .build()
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .width(102.dp)
                                        .height(62.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.VideoLinear,
                                        contentDescription = null,
                                        tint = accent.copy(alpha = 0.65f),
                                        modifier = Modifier.size(26.dp)
                                    )
                                    AsyncImage(
                                        model = thumbRequest,
                                        contentDescription = video.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = video.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (decodedFolder.isNotBlank()) {
                                        Text(
                                            text = decodedFolder,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val w = techInfo?.width ?: video.width
                                    val h = techInfo?.height ?: video.height
                                    if (w > 0 && h > 0) {
                                        Text(
                                            text = "$w × $h",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2-Column Pastel Capsule Technical Cards (reference design)
                val techTiles = remember(target, techInfo) {
                    when (target) {
                        is MediaInfoTarget.Audio -> buildAudioTechTiles(target.song, techInfo)
                        is MediaInfoTarget.Video -> buildVideoTechTiles(target.video, techInfo)
                    }
                }
                MediaTechInfoGrid(tiles = techTiles)

                // Location & Decoded File Path Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, mikaColors.glassBorder.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (decodedFolder.isNotBlank()) {
                            InfoRow("Folder", decodedFolder)
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "File Path",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = decodedPath.ifBlank { "Unavailable" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("media_info_file_path")
                                )
                            }
                            if (decodedPath.isNotBlank()) {
                                Surface(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(decodedPath))
                                        copiedPath = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = accent.copy(alpha = if (copiedPath) 0.22f else 0.12f),
                                    modifier = Modifier.testTag("media_info_copy_path_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (copiedPath) MikaIcons.Check else MikaIcons.Copy,
                                            contentDescription = if (copiedPath) "Path copied" else "Copy path",
                                            tint = accent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (copiedPath) "Copied" else "Copy",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Extended Technical & Stream Details
                val technicalDetails = remember(target, techInfo) {
                    buildList {
                        when (target) {
                            is MediaInfoTarget.Audio -> {
                                val song = target.song
                                techInfo?.audioCodec?.let { add(Triple(MikaIcons.Cpu, "Audio Codec", it)) }
                                val mime = techInfo?.mimeType ?: song.mimeType
                                if (mime.isNotBlank()) add(Triple(MikaIcons.DocumentText, "MIME Type", mime))
                                if (techInfo?.hasEmbeddedArt == true || song.hasArtwork) {
                                    add(Triple(MikaIcons.ArtworkImage, "Artwork", if (techInfo?.hasEmbeddedArt == true) "Embedded" else "Cached"))
                                }
                            }
                            is MediaInfoTarget.Video -> {
                                val video = target.video
                                val w = techInfo?.width?.takeIf { it > 0 } ?: video.width
                                val h = techInfo?.height?.takeIf { it > 0 } ?: video.height
                                formatAspectRatio(w, h)?.let { add(Triple(MikaIcons.AspectRatio, "Aspect Ratio", it)) }
                                techInfo?.sampleRateHz?.let { add(Triple(MikaIcons.WaveSineBroken, "Sample Rate", formatSampleRate(it))) }
                                techInfo?.channelCount?.let { add(Triple(MikaIcons.StereoChannelsBroken, "Channels", formatChannels(it))) }
                                techInfo?.rotationDeg?.takeIf { it != 0 }?.let { add(Triple(MikaIcons.RotateScreen, "Rotation", "${it}°")) }
                                val mime = techInfo?.mimeType ?: video.mimeType
                                if (mime.isNotBlank()) add(Triple(MikaIcons.DocumentText, "MIME Type", mime))
                            }
                        }
                    }
                }
                MediaExtraDetailsSection(
                    title = "Stream & Container",
                    entries = technicalDetails
                )

                // Extended Library & Tag Metadata
                val libraryDetails = remember(target, techInfo) {
                    buildList {
                        when (target) {
                            is MediaInfoTarget.Audio -> {
                                val song = target.song
                                val albumArtistVal = song.albumArtist.ifBlank { techInfo?.albumArtist.orEmpty() }
                                if (albumArtistVal.isNotBlank()) add(Triple(MikaIcons.User, "Album Artist", albumArtistVal))
                                techInfo?.composer?.let { add(Triple(MikaIcons.Edit, "Composer", it)) }
                                if (song.genre.isNotBlank()) add(Triple(MikaIcons.Category, "Genre", song.genre))
                                if (song.year > 0) add(Triple(MikaIcons.Calendar, "Release Year", "${song.year}"))
                                val trackText = techInfo?.trackNumber ?: song.trackNumber.takeIf { it > 0 }?.toString()
                                val discText = techInfo?.discNumber
                                when {
                                    trackText != null && discText != null -> add(Triple(MikaIcons.Queue, "Track / Disc", "$trackText  •  Disc $discText"))
                                    trackText != null -> add(Triple(MikaIcons.Queue, "Track Number", trackText))
                                    discText != null -> add(Triple(MikaIcons.DiscSimpleBroken, "Disc Number", discText))
                                }
                                techInfo?.bpm?.let { add(Triple(MikaIcons.SoundControl, "BPM", it)) }
                                add(Triple(MikaIcons.PlayCircleBroken, "Play Count", "${song.playCount}"))
                                if (song.rating > 0) add(Triple(MikaIcons.StarFilled, "Rating", "${song.rating} / 5"))
                                if (song.mood.isNotBlank()) add(Triple(MikaIcons.Mood, "Mood", song.mood))
                                add(Triple(MikaIcons.Lyrics, "Lyrics", if (song.hasLyrics) "Available" else "None"))
                                if (song.dateAddedSec > 0L) add(Triple(MikaIcons.CalendarTick, "Date Added", Formatters.formatTimestamp(song.dateAddedSec * 1000L)))
                                val modifiedMs = techInfo?.fileLastModifiedMs ?: song.dateModifiedSec.takeIf { it > 0L }?.times(1000L)
                                if (modifiedMs != null && modifiedMs > 0L) {
                                    add(Triple(MikaIcons.Clock, "Last Modified", Formatters.formatTimestamp(modifiedMs)))
                                }
                                if (song.lastPlayedAt > 0L) add(Triple(MikaIcons.TimerBroken, "Last Played", Formatters.formatTimestamp(song.lastPlayedAt)))
                            }
                            is MediaInfoTarget.Video -> {
                                val video = target.video
                                if (video.lastPositionMs > 0L) add(Triple(MikaIcons.TimerBroken, "Resume At", Formatters.formatDuration(video.lastPositionMs)))
                                if (video.rating > 0) add(Triple(MikaIcons.StarFilled, "Rating", "${video.rating} / 5"))
                                if (video.mood.isNotBlank()) add(Triple(MikaIcons.Mood, "Mood", video.mood))
                                if (video.dateAddedSec > 0L) add(Triple(MikaIcons.CalendarTick, "Date Added", Formatters.formatTimestamp(video.dateAddedSec * 1000L)))
                                techInfo?.fileLastModifiedMs?.let { add(Triple(MikaIcons.Clock, "Last Modified", Formatters.formatTimestamp(it))) }
                            }
                        }
                    }
                }
                MediaExtraDetailsSection(
                    title = "Metadata & Activity",
                    entries = libraryDetails
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Done", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 18.dp))
                    }
                }
            }
        }
    }

    if (showFullscreenArtwork && target is MediaInfoTarget.Audio) {
        FullscreenArtworkViewer(
            song = target.song,
            onSaveArtwork = { song ->
                artworkScope.launch {
                    val res = ArtworkManager.saveArtworkToMikaFolder(context, song)
                    val msg = res.fold(
                        onSuccess = { "Saved artwork to $it" },
                        onFailure = { it.message ?: "Could not save artwork" }
                    )
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            },
            onInspectArtworkDetails = { song ->
                runCatching { ArtworkManager.inspectArtworkDetails(context, song) }.getOrNull()
            },
            onDismiss = { showFullscreenArtwork = false }
        )
    }
}

@Composable
private fun MediaMetricChip(label: String, value: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> TypedSortBottomSheet(
    title: String,
    fields: List<T>,
    currentField: T,
    currentDirection: SortDirection,
    labelProvider: (T) -> String,
    iconProvider: ((T) -> ImageVector)? = null,
    onSelect: (T, SortDirection) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp)
                .testTag("sort_bottom_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = MikaIcons.Sort,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${labelProvider(currentField)} · ${currentDirection.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                MikaTooltipIconButton(
                    description = "Close sort options",
                    onClick = onDismiss,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.Close,
                        contentDescription = "Close sort options",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Compact segmented direction pill switcher
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SortDirection.entries.forEach { dir ->
                        val selected = dir == currentDirection
                        Surface(
                            onClick = { onSelect(currentField, dir) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accent else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sort_direction_${dir.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (dir == SortDirection.ASCENDING) {
                                        MikaIcons.ArrowUp
                                    } else {
                                        MikaIcons.ArrowDown
                                    },
                                    contentDescription = dir.label,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = dir.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Compact 2-column sort field grid
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                fields.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        pair.forEach { field ->
                            val selected = field == currentField
                            val fieldLabel = labelProvider(field)
                            val fieldTag = "sort_option_${fieldLabel.lowercase().replace(" ", "_")}"
                            Surface(
                                onClick = {
                                    onSelect(field, currentDirection)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = androidx.compose.foundation.BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(fieldTag)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 11.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val leadingIcon = iconProvider?.invoke(field)
                                    if (leadingIcon != null) {
                                        Icon(
                                            imageVector = leadingIcon,
                                            contentDescription = null,
                                            tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = fieldLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = MikaIcons.Check,
                                            contentDescription = "Selected",
                                            tint = accent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SortBottomSheet(
    currentField: SortField,
    currentDirection: SortDirection,
    onSelect: (SortField, SortDirection) -> Unit,
    onDismiss: () -> Unit
) {
    TypedSortBottomSheet(
        title = "Sort Tracks",
        fields = SortField.entries,
        currentField = currentField,
        currentDirection = currentDirection,
        labelProvider = { it.label },
        iconProvider = { field ->
            when (field) {
                SortField.TITLE -> MikaIcons.MusicNote
                SortField.ARTIST -> MikaIcons.User
                SortField.ALBUM -> MikaIcons.Disc
                SortField.GENRE -> MikaIcons.Category
                SortField.DURATION -> MikaIcons.Clock
                SortField.YEAR -> MikaIcons.Calendar
                SortField.TRACK_NUMBER -> MikaIcons.Sort
                SortField.FILE_SIZE -> MikaIcons.AudioSquare
                SortField.DATE_ADDED -> MikaIcons.AddCircle
                SortField.DATE_MODIFIED -> MikaIcons.Edit
                SortField.RATING -> MikaIcons.Star
                SortField.RECENTLY_PLAYED -> MikaIcons.Clock
                SortField.MOST_PLAYED -> MikaIcons.StatusUp
            }
        },
        onSelect = onSelect,
        onDismiss = onDismiss
    )
}

@Composable
fun RenameTrackDialog(
    song: Song,
    existingFileNamesInFolder: Set<String> = emptySet(),
    onConfirmRename: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val rawFileName = remember(song) {
        if (song.filePath.isNotBlank()) java.io.File(song.filePath).name
        else song.title
    }
    val extension = remember(rawFileName, song.mimeType) {
        val dotExt = rawFileName.substringAfterLast('.', "")
            .takeIf { it.isNotEmpty() && rawFileName.contains('.') }
        dotExt ?: when {
            song.mimeType.contains("mpeg", ignoreCase = true) || song.mimeType.contains("mp3", ignoreCase = true) -> "mp3"
            song.mimeType.contains("flac", ignoreCase = true) -> "flac"
            song.mimeType.contains("mp4", ignoreCase = true) || song.mimeType.contains("m4a", ignoreCase = true) -> "m4a"
            song.mimeType.contains("ogg", ignoreCase = true) -> "ogg"
            song.mimeType.contains("opus", ignoreCase = true) -> "opus"
            song.mimeType.contains("wav", ignoreCase = true) -> "wav"
            else -> ""
        }
    }
    val initialBase = remember(rawFileName) {
        if (rawFileName.contains('.')) rawFileName.substringBeforeLast('.') else rawFileName
    }
    var baseName by remember(song.id) { mutableStateOf(initialBase) }
    val illegalCharsRegex = remember { Regex("[/\\\\:*?\"<>|]") }
    val trimmed = baseName.trim()
    val candidateFullName = if (extension.isNotEmpty()) "$trimmed.$extension" else trimmed
    val isDuplicate = trimmed.isNotEmpty() &&
        !trimmed.equals(initialBase, ignoreCase = true) &&
        candidateFullName.lowercase() in existingFileNamesInFolder
    val errorText = when {
        trimmed.isEmpty() -> "File name cannot be empty"
        illegalCharsRegex.containsMatchIn(trimmed) -> "Avoid / \\ : * ? \" < > |"
        isDuplicate -> "A file named \"$candidateFullName\" already exists"
        else -> null
    }
    val canSave = errorText == null && trimmed != initialBase

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 390.dp)
                .testTag("rename_track_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = MikaIcons.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Rename Track File",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = rawFileName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedTextField(
                    value = baseName,
                    onValueChange = { baseName = it },
                    label = { Text("File name") },
                    singleLine = true,
                    isError = errorText != null,
                    suffix = if (extension.isNotEmpty()) {
                        {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = ".$extension",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    } else null,
                    supportingText = {
                        Text(
                            text = errorText ?: "Original extension stays preserved",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_track_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = {
                            if (canSave) {
                                onConfirmRename(trimmed)
                                onDismiss()
                            }
                        },
                        enabled = canSave,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("rename_track_confirm")
                    ) {
                        Text("Rename", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun CreateOrRenamePlaylistDialog(
    title: String,
    initialName: String = "",
    confirmLabel: String = "Save",
    existingNamesLowercase: Set<String> = emptySet(),
    excludeOriginalName: String? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    val trimmed = name.trim()
    val originalNorm = excludeOriginalName?.trim()?.lowercase()
    val isDuplicate = trimmed.isNotEmpty() &&
        trimmed.lowercase() in existingNamesLowercase &&
        trimmed.lowercase() != originalNorm
    val canConfirm = trimmed.isNotEmpty() && !isDuplicate

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Playlist name") },
                singleLine = true,
                isError = isDuplicate,
                supportingText = if (isDuplicate) {
                    {
                        Text(
                            text = "এই নামে প্লেলিস্ট আগেই আছে",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.testTag("playlist_duplicate_error")
                        )
                    }
                } else null,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_name_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (canConfirm) {
                        onConfirm(trimmed)
                        onDismiss()
                    }
                },
                enabled = canConfirm,
                modifier = Modifier.testTag("playlist_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    playlists: List<Playlist>,
    songIdsToAdd: List<Long>,
    onSelectPlaylist: (Long) -> Unit,
    onCreateNewPlaylist: (String) -> Unit,
    onDismiss: () -> Unit,
    existingNamesLowercase: Set<String> = emptySet()
) {
    var showCreate by remember { mutableStateOf(false) }
    val effectiveNames = remember(playlists, existingNamesLowercase) {
        existingNamesLowercase + playlists.map { it.name.trim().lowercase() }
    }

    if (showCreate) {
        CreateOrRenamePlaylistDialog(
            title = "New Playlist",
            confirmLabel = "Create & Add",
            existingNamesLowercase = effectiveNames,
            onConfirm = { name ->
                onCreateNewPlaylist(name)
                onDismiss()
            },
            onDismiss = { showCreate = false }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (songIdsToAdd.size == 1) "Add 1 track to Playlist" else "Add ${songIdsToAdd.size} tracks to Playlist",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = { showCreate = true }) {
                    Icon(MikaIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (playlists.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No playlists yet",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { showCreate = true }) {
                        Text("Create your first playlist")
                    }
                }
            } else {
                LazyColumn {
                    items(playlists, key = { it.id }) { pl ->
                        ListItem(
                            headlineContent = { Text(pl.name, fontWeight = FontWeight.Medium) },
                            supportingContent = { Text("${pl.songCount} tracks") },
                            leadingContent = {
                                PlaylistCollageArtwork(
                                    songs = pl.songs,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.size(46.dp)
                                )
                            },
                            trailingContent = {
                                if (pl.songs.any { it.id in songIdsToAdd }) {
                                    Icon(
                                        imageVector = MikaIcons.Check,
                                        contentDescription = "Already contains track",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable {
                                onSelectPlaylist(pl.id)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RateAndMoodDialog(
    titleLabel: String,
    initialRating: Int,
    initialMood: String,
    isFavorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onSave: (rating: Int, mood: String) -> Unit,
    onDismiss: () -> Unit
) {
    var rating by remember(initialRating) { mutableStateOf(initialRating.coerceIn(0, 5)) }
    var mood by remember(initialMood) { mutableStateOf(initialMood) }
    val accent = MaterialTheme.colorScheme.primary
    val gold = Color(0xFFF59E0B)
    val ratingLabel = when (rating) {
        1 -> "Skip it"
        2 -> "Okay"
        3 -> "Good track"
        4 -> "Really love it"
        5 -> "Masterpiece"
        else -> "Tap a star to rate"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 10.dp,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 384.dp)
                .testTag("rate_and_mood_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Gradient header strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    accent.copy(alpha = 0.16f),
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.22f)
                                )
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = accent.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (rating > 0) MikaIcons.StarFilled else MikaIcons.Mood,
                                    contentDescription = null,
                                    tint = if (rating > 0) gold else accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Mood & Rating",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = titleLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isFavorite != null && onToggleFavorite != null) {
                            Surface(
                                shape = CircleShape,
                                color = if (isFavorite) Color(0xFFF43F5E).copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isFavorite) Color(0xFFF43F5E).copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            ) {
                                MikaTooltipIconButton(
                                    description = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                                    onClick = onToggleFavorite
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                                        contentDescription = "Toggle Favorite",
                                        tint = if (isFavorite) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Star Rating Card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(
                            1.dp,
                            if (rating > 0) gold.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                (1..5).forEach { star ->
                                    val filled = star <= rating
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(if (filled) gold.copy(alpha = 0.14f) else Color.Transparent)
                                            .clickable { rating = if (rating == star) 0 else star }
                                            .testTag("rate_star_$star")
                                    ) {
                                        Icon(
                                            imageVector = if (filled) MikaIcons.StarFilled else MikaIcons.Star,
                                            contentDescription = "Rate $star stars",
                                            tint = if (filled) gold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (rating > 0) gold.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                Text(
                                    text = if (rating > 0) "$rating/5 · $ratingLabel" else ratingLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (rating > 0) gold else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Mood Vibe Section
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Mood Vibe",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (mood.isNotBlank()) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { mood = "" }
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MoodPresets.entries.forEach { preset ->
                                val selected = mood.equals(preset, ignoreCase = true)
                                Surface(
                                    onClick = { mood = if (selected) "" else preset },
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) accent else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    )
                                ) {
                                    Text(
                                        text = preset,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = mood,
                        onValueChange = { mood = it },
                        label = { Text("Custom mood tag") },
                        placeholder = { Text("e.g. Late Night Drive", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = {
                            Icon(
                                imageVector = MikaIcons.Mood,
                                contentDescription = null,
                                tint = if (mood.isNotBlank()) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        trailingIcon = {
                            if (mood.isNotEmpty()) {
                                MikaTooltipIconButton(description = "Clear mood", onClick = { mood = "" }) {
                                    Icon(MikaIcons.Close, contentDescription = "Clear mood", modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mood_custom_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Cancel", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                onSave(rating, mood.trim())
                                onDismiss()
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = 48.dp)
                                .testTag("rate_mood_save")
                        ) {
                            Text("Save", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FolderTransferDialog(
    songs: List<Song>,
    availableFolders: List<dev.sagor.mika.media.MediaScanner.DeviceFolderSummary>,
    initialMoveMode: Boolean,
    customTreeUri: String?,
    customTreeLabel: String?,
    onPickCustomFolder: () -> Unit,
    onConfirmTransfer: (target: dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget, move: Boolean, subfolder: String?, conflictPolicy: dev.sagor.mika.data.repository.MusicRepository.TransferConflictPolicy) -> Unit,
    onDismiss: () -> Unit
) {
    var moveMode by remember(initialMoveMode) { mutableStateOf(initialMoveMode) }
    var subfolderName by remember { mutableStateOf("") }
    var conflictPolicy by remember { mutableStateOf(dev.sagor.mika.data.repository.MusicRepository.TransferConflictPolicy.RENAME) }
    var selectedTarget by remember(availableFolders, customTreeUri) {
        mutableStateOf<dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget?>(
            when {
                !customTreeUri.isNullOrBlank() -> dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.SafTree(
                    treeUri = customTreeUri,
                    displayName = customTreeLabel?.ifBlank { "Selected Folder" } ?: "Selected Folder"
                )
                availableFolders.isNotEmpty() -> dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.MediaFolder(
                    folderPath = availableFolders.first().path,
                    displayName = availableFolders.first().name
                )
                else -> null
            }
        )
    }

    val accent = MaterialTheme.colorScheme.primary
    val countLabel = if (songs.size == 1) songs.first().title else "${songs.size} tracks"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 420.dp)
                .testTag("folder_transfer_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (moveMode) MikaIcons.FolderAdd else MikaIcons.Copy,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (moveMode) "Move to Folder" else "Copy to Folder",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    MikaTooltipIconButton(
                        description = "Close transfer dialog",
                        onClick = onDismiss,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(MikaIcons.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                    }
                }

                // Copy / Move Mode Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !moveMode,
                        onClick = { moveMode = false },
                        leadingIcon = { Icon(MikaIcons.Copy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Copy", fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("transfer_mode_copy")
                    )
                    FilterChip(
                        selected = moveMode,
                        onClick = { moveMode = true },
                        leadingIcon = { Icon(MikaIcons.FolderAdd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Move", fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("transfer_mode_move")
                    )
                }

                // Destination Folders List
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!customTreeUri.isNullOrBlank()) {
                            item(key = "saf_custom_folder") {
                                val label = customTreeLabel?.ifBlank { "Selected Storage Folder" } ?: "Selected Storage Folder"
                                val safTarget = dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.SafTree(
                                    treeUri = customTreeUri,
                                    displayName = label
                                )
                                val selected = selectedTarget is dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.SafTree &&
                                    (selectedTarget as dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.SafTree).treeUri == customTreeUri
                                ListItem(
                                    headlineContent = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
                                    supportingContent = { Text("Custom device folder", style = MaterialTheme.typography.bodySmall) },
                                    leadingContent = {
                                        RadioButton(selected = selected, onClick = { selectedTarget = safTarget })
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    modifier = Modifier.clickable { selectedTarget = safTarget }
                                )
                            }
                        }

                        items(
                            items = availableFolders,
                            key = { it.path }
                        ) { folder ->
                            val folderTarget = dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.MediaFolder(
                                folderPath = folder.path,
                                displayName = folder.name
                            )
                            val selected = selectedTarget is dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.MediaFolder &&
                                (selectedTarget as dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.MediaFolder).folderPath == folder.path
                            ListItem(
                                headlineContent = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text("${folder.trackCount} tracks · ${folder.path}", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall) },
                                leadingContent = {
                                    RadioButton(selected = selected, onClick = { selectedTarget = folderTarget })
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clickable { selectedTarget = folderTarget }
                            )
                        }

                        if (availableFolders.isEmpty() && customTreeUri.isNullOrBlank()) {
                            item(key = "no_folders_hint") {
                                Text(
                                    text = "Pick any storage folder below to choose a destination.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                // Pick Another Folder + Optional Subfolder
                TextButton(
                    onClick = onPickCustomFolder,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .testTag("pick_custom_transfer_folder")
                ) {
                    Icon(MikaIcons.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Choose another device folder", fontWeight = FontWeight.SemiBold)
                }

                OutlinedTextField(
                    value = subfolderName,
                    onValueChange = { subfolderName = it },
                    label = { Text("New subfolder (optional)") },
                    placeholder = { Text("e.g. Favorites Mix") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfer_subfolder_input")
                )

                Text(
                    text = "If a file already exists",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        dev.sagor.mika.data.repository.MusicRepository.TransferConflictPolicy.RENAME to "Keep Both",
                        dev.sagor.mika.data.repository.MusicRepository.TransferConflictPolicy.SKIP to "Skip",
                        dev.sagor.mika.data.repository.MusicRepository.TransferConflictPolicy.REPLACE to "Replace"
                    ).forEach { (policy, label) ->
                        FilterChip(
                            selected = conflictPolicy == policy,
                            onClick = { conflictPolicy = policy },
                            label = { Text(label, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("transfer_conflict_${policy.name.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val target = selectedTarget ?: return@Button
                            onConfirmTransfer(target, moveMode, subfolderName.trim().ifBlank { null }, conflictPolicy)
                            onDismiss()
                        },
                        enabled = selectedTarget != null,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("confirm_folder_transfer")
                    ) {
                        Text(if (moveMode) "Move Here" else "Copy Here", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun VideoFolderTransferDialog(
    videos: List<dev.sagor.mika.model.VideoItem>,
    availableFolders: List<dev.sagor.mika.media.MediaScanner.DeviceFolderSummary>,
    initialMoveMode: Boolean,
    customTreeUri: String?,
    customTreeLabel: String?,
    onPickCustomFolder: () -> Unit,
    onConfirmTransfer: (target: dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget, move: Boolean, subfolder: String?, conflictPolicy: dev.sagor.mika.data.repository.MusicRepository.TransferConflictPolicy) -> Unit,
    onDismiss: () -> Unit
) {
    var moveMode by remember(initialMoveMode) { mutableStateOf(initialMoveMode) }
    var subfolderName by remember { mutableStateOf("") }
    var conflictPolicy by remember { mutableStateOf(dev.sagor.mika.data.repository.MusicRepository.TransferConflictPolicy.RENAME) }
    var selectedTarget by remember(availableFolders, customTreeUri) {
        mutableStateOf<dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget?>(
            when {
                !customTreeUri.isNullOrBlank() -> dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.SafTree(
                    treeUri = customTreeUri,
                    displayName = customTreeLabel?.ifBlank { "Selected Folder" } ?: "Selected Folder"
                )
                availableFolders.isNotEmpty() -> dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.MediaFolder(
                    folderPath = availableFolders.first().path,
                    displayName = availableFolders.first().name
                )
                else -> null
            }
        )
    }

    val accent = MaterialTheme.colorScheme.primary
    val countLabel = if (videos.size == 1) videos.first().title else "${videos.size} videos"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 420.dp)
                .testTag("video_folder_transfer_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (moveMode) MikaIcons.FolderMove else MikaIcons.Copy,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (moveMode) "Move Videos to Folder" else "Copy Videos to Folder",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    MikaTooltipIconButton(
                        description = "Close video transfer dialog",
                        onClick = onDismiss,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(MikaIcons.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !moveMode,
                        onClick = { moveMode = false },
                        leadingIcon = { Icon(MikaIcons.Copy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Copy", fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("video_transfer_mode_copy")
                    )
                    FilterChip(
                        selected = moveMode,
                        onClick = { moveMode = true },
                        leadingIcon = { Icon(MikaIcons.FolderMove, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Move", fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("video_transfer_mode_move")
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!customTreeUri.isNullOrBlank()) {
                            item(key = "saf_custom_video_folder") {
                                val label = customTreeLabel?.ifBlank { "Selected Storage Folder" } ?: "Selected Storage Folder"
                                val safTarget = dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.SafTree(
                                    treeUri = customTreeUri,
                                    displayName = label
                                )
                                val selected = selectedTarget is dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.SafTree &&
                                    (selectedTarget as dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.SafTree).treeUri == customTreeUri
                                ListItem(
                                    headlineContent = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
                                    supportingContent = { Text("Custom device folder", style = MaterialTheme.typography.bodySmall) },
                                    leadingContent = {
                                        RadioButton(selected = selected, onClick = { selectedTarget = safTarget })
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    modifier = Modifier.clickable { selectedTarget = safTarget }
                                )
                            }
                        }

                        items(
                            items = availableFolders,
                            key = { it.path }
                        ) { folder ->
                            val folderTarget = dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.MediaFolder(
                                folderPath = folder.path,
                                displayName = folder.name
                            )
                            val selected = selectedTarget is dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.MediaFolder &&
                                (selectedTarget as dev.sagor.mika.data.repository.MusicRepository.FolderTransferTarget.MediaFolder).folderPath == folder.path
                            ListItem(
                                headlineContent = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text(folder.path, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall) },
                                leadingContent = {
                                    RadioButton(selected = selected, onClick = { selectedTarget = folderTarget })
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clickable { selectedTarget = folderTarget }
                            )
                        }

                        if (availableFolders.isEmpty() && customTreeUri.isNullOrBlank()) {
                            item(key = "no_video_folders_hint") {
                                Text(
                                    text = "Pick any storage folder below to choose a destination.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                TextButton(
                    onClick = onPickCustomFolder,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .testTag("pick_custom_video_transfer_folder")
                ) {
                    Icon(MikaIcons.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Choose another device folder", fontWeight = FontWeight.SemiBold)
                }

                OutlinedTextField(
                    value = subfolderName,
                    onValueChange = { subfolderName = it },
                    label = { Text("New subfolder (optional)") },
                    placeholder = { Text("e.g. Clips") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_transfer_subfolder_input")
                )

                Text(
                    text = "If a file already exists",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        dev.sagor.mika.data.repository.MusicRepository.TransferConflictPolicy.RENAME to "Keep Both",
                        dev.sagor.mika.data.repository.MusicRepository.TransferConflictPolicy.SKIP to "Skip",
                        dev.sagor.mika.data.repository.MusicRepository.TransferConflictPolicy.REPLACE to "Replace"
                    ).forEach { (policy, label) ->
                        FilterChip(
                            selected = conflictPolicy == policy,
                            onClick = { conflictPolicy = policy },
                            label = { Text(label, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("video_transfer_conflict_${policy.name.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val target = selectedTarget ?: return@Button
                            onConfirmTransfer(target, moveMode, subfolderName.trim().ifBlank { null }, conflictPolicy)
                            onDismiss()
                        },
                        enabled = selectedTarget != null,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("confirm_video_folder_transfer")
                    ) {
                        Text(if (moveMode) "Move Here" else "Copy Here", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}


