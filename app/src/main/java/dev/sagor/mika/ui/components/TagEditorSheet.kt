package dev.sagor.mika.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil.compose.AsyncImage
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.media.AudioTagWriter
import dev.sagor.mika.model.MoodPresets
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.mikaScaledIcon
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagEditorSheet(
    songs: List<Song>,
    onSave: (
        title: String?,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?,
        trackNumber: Int?,
        artworkUri: Uri?,
        clearArtwork: Boolean
    ) -> Unit,
    onRenameFile: (() -> Unit)? = null,
    onSaveWithExtras: ((
        title: String?,
        artist: String?,
        album: String?,
        genre: String?,
        year: Int?,
        trackNumber: Int?,
        artworkUri: Uri?,
        clearArtwork: Boolean,
        preserveDateModified: Boolean,
        mood: String?,
        rating: Int?
    ) -> Unit)? = null,
    isVideoMode: Boolean = false,
    videoThumbnailModel: Any? = null,
    onExtraTagsSave: ((AudioTagWriter.ExtendedTagMetadata) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    if (songs.isEmpty()) return
    val isBatch = songs.size > 1
    val itemNoun = if (isVideoMode) "Video" else "Track"
    val itemNounPlural = if (isVideoMode) "Videos" else "Tracks"
    val singleSong = songs.first()
    val accent = MaterialTheme.colorScheme.primary
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun commonValue(selector: (Song) -> String): String {
        val values = songs.map { selector(it).trim() }.distinct()
        return if (values.size == 1) values.first() else ""
    }

    var title by remember(songs) { mutableStateOf(if (isBatch) "" else singleSong.title) }
    var artist by remember(songs) { mutableStateOf(if (isBatch) commonValue { it.artist } else singleSong.artist) }
    var album by remember(songs) { mutableStateOf(if (isBatch) commonValue { it.album } else singleSong.album) }
    var genre by remember(songs) { mutableStateOf(if (isBatch) commonValue { it.genre } else singleSong.genre) }
    var yearText by remember(songs) {
        mutableStateOf(
            if (isBatch) {
                val distinctYears = songs.map { it.year }.distinct()
                if (distinctYears.size == 1 && distinctYears.first() > 0) distinctYears.first().toString() else ""
            } else {
                if (singleSong.year > 0) singleSong.year.toString() else ""
            }
        )
    }
    var trackNumberText by remember(songs) {
        mutableStateOf(if (!isBatch && singleSong.trackNumber > 0) singleSong.trackNumber.toString() else "")
    }

    val initialMood = remember(songs) { if (isBatch) commonValue { it.mood } else singleSong.mood }
    var mood by remember(songs) { mutableStateOf(initialMood) }
    var moodModified by remember(songs) { mutableStateOf(false) }

    val initialRating = remember(songs) {
        if (isBatch) {
            val distinct = songs.map { it.rating }.distinct()
            if (distinct.size == 1) distinct.first() else null
        } else {
            singleSong.rating
        }
    }
    var rating by remember(songs) { mutableStateOf(initialRating) }
    var ratingModified by remember(songs) { mutableStateOf(false) }

    var albumArtist by remember(songs) { mutableStateOf(if (isBatch) commonValue { it.albumArtist } else singleSong.albumArtist) }
    var composer by remember(songs) { mutableStateOf("") }
    var discNumberText by remember(songs) { mutableStateOf("") }
    var bpmText by remember(songs) { mutableStateOf("") }
    var publisher by remember(songs) { mutableStateOf("") }
    var copyright by remember(songs) { mutableStateOf("") }
    var comment by remember(songs) { mutableStateOf("") }
    var extraTagsModified by remember(songs) { mutableStateOf(false) }

    LaunchedEffect(singleSong.id, isBatch) {
        if (!isBatch) {
            val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                AudioTagWriter.readExtendedTags(
                    context = context,
                    filePath = singleSong.filePath,
                    contentUri = singleSong.contentUri,
                    mimeType = singleSong.mimeType
                )
            }
            if (!extraTagsModified) {
                if (albumArtist.isBlank() && loaded.albumArtist.isNotBlank()) albumArtist = loaded.albumArtist
                if (composer.isBlank() && loaded.composer.isNotBlank()) composer = loaded.composer
                if (discNumberText.isBlank() && loaded.discNumber > 0) discNumberText = loaded.discNumber.toString()
                if (bpmText.isBlank() && loaded.bpm > 0) bpmText = loaded.bpm.toString()
                if (publisher.isBlank() && loaded.publisher.isNotBlank()) publisher = loaded.publisher
                if (copyright.isBlank() && loaded.copyright.isNotBlank()) copyright = loaded.copyright
                if (comment.isBlank() && loaded.comment.isNotBlank()) comment = loaded.comment
            }
        }
    }

    var preserveDateModified by remember(songs) { mutableStateOf(true) }
    var pickedArtworkUri by remember(songs) { mutableStateOf<Uri?>(null) }
    var clearCustomArtwork by remember(songs) { mutableStateOf(false) }
    var resetPreviewBitmap by remember(singleSong.id) { mutableStateOf<Bitmap?>(null) }

    var showArtworkMenu by remember { mutableStateOf(false) }
    var showMoodMenu by remember { mutableStateOf(false) }
    var showRatingMenu by remember { mutableStateOf(false) }
    var cropBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(singleSong.id, clearCustomArtwork) {
        if (clearCustomArtwork && resetPreviewBitmap == null) {
            resetPreviewBitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                ArtworkManager.loadOriginalEmbeddedOrFallbackBitmap(
                    context = context,
                    song = singleSong,
                    maxSafeDimension = 320
                )
            }
        }
    }

    val artworkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedArtworkUri = uri
            clearCustomArtwork = false
        }
    }

    cropBitmap?.let { bmp ->
        ArtworkCropDialog(
            bitmap = bmp,
            onConfirm = { croppedUri ->
                pickedArtworkUri = croppedUri
                clearCustomArtwork = false
                cropBitmap = null
            },
            onDismiss = { cropBitmap = null }
        )
    }

    val fieldShape = remember { RoundedCornerShape(14.dp) }
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val cardBorder = remember(outlineVariant) {
        BorderStroke(1.dp, outlineVariant.copy(alpha = 0.35f))
    }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accent,
        unfocusedBorderColor = outlineVariant.copy(alpha = 0.65f),
        focusedLabelColor = accent,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.25f)
    )
    val extBadge = remember(singleSong.filePath) {
        singleSong.filePath.substringAfterLast('.', "").uppercase().takeIf { it.length in 2..5 }
    }
    val supportsEmbeddedWrite = remember(singleSong.filePath, singleSong.mimeType) {
        AudioTagWriter.isSupportedForTagEditing(singleSong.filePath, singleSong.mimeType)
    }
    val modifiedCount by remember(
        songs, isBatch, singleSong, title, artist, album, genre,
        yearText, trackNumberText, moodModified, ratingModified,
        pickedArtworkUri, clearCustomArtwork
    ) {
        androidx.compose.runtime.derivedStateOf {
            var count = 0
            if (isBatch) {
                if (artist.isNotBlank()) count++
                if (album.isNotBlank()) count++
                if (genre.isNotBlank()) count++
                if (yearText.isNotBlank()) count++
            } else {
                if (title.trim() != singleSong.title.trim()) count++
                if (artist.trim() != singleSong.artist.trim()) count++
                if (album.trim() != singleSong.album.trim()) count++
                if (genre.trim() != singleSong.genre.trim()) count++
                val origYear = if (singleSong.year > 0) singleSong.year.toString() else ""
                if (yearText.trim() != origYear) count++
                val origTrack = if (singleSong.trackNumber > 0) singleSong.trackNumber.toString() else ""
                if (trackNumberText.trim() != origTrack) count++
            }
            if (moodModified) count++
            if (ratingModified) count++
            if (extraTagsModified) count++
            if (pickedArtworkUri != null || clearCustomArtwork) count++
            count
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .testTag("tag_editor_sheet")
        ) {
            // Sticky Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.14f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = MikaIcons.TagEdit,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(mikaScaledIcon(21.dp))
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isBatch -> "Edit ${songs.size} $itemNounPlural"
                                isVideoMode -> "Edit Video Tags"
                                else -> "Edit Tags"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isBatch) {
                                "Writes directly to ${songs.size} files"
                            } else {
                                buildString {
                                    if (extBadge != null) append("$extBadge · ")
                                    append(if (supportsEmbeddedWrite) "Embedded tags supported" else "Saved to Mika library")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!isBatch && !supportsEmbeddedWrite) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (modifiedCount > 0) {
                        IconButton(
                            onClick = {
                                title = if (isBatch) "" else singleSong.title
                                artist = if (isBatch) commonValue { it.artist } else singleSong.artist
                                album = if (isBatch) commonValue { it.album } else singleSong.album
                                genre = if (isBatch) commonValue { it.genre } else singleSong.genre
                                yearText = if (isBatch) {
                                    val distinctYears = songs.map { it.year }.distinct()
                                    if (distinctYears.size == 1 && distinctYears.first() > 0) distinctYears.first().toString() else ""
                                } else {
                                    if (singleSong.year > 0) singleSong.year.toString() else ""
                                }
                                trackNumberText = if (!isBatch && singleSong.trackNumber > 0) singleSong.trackNumber.toString() else ""
                                mood = initialMood
                                moodModified = false
                                rating = initialRating
                                ratingModified = false
                                pickedArtworkUri = null
                                clearCustomArtwork = false
                            },
                            modifier = Modifier.testTag("tag_editor_reset_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Refresh,
                                    contentDescription = "Reset changes",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(mikaScaledIcon(19.dp))
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { preserveDateModified = !preserveDateModified },
                        modifier = Modifier.testTag("tag_editor_preserve_date")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (preserveDateModified) accent.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MikaIcons.CalendarTick,
                                contentDescription = if (preserveDateModified) {
                                    "Preserve date modified enabled"
                                } else {
                                    "Preserve date modified disabled"
                                },
                                tint = if (preserveDateModified) {
                                    accent
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(mikaScaledIcon(20.dp))
                            )
                        }
                    }
                    if (!isBatch && onRenameFile != null) {
                        IconButton(
                            onClick = {
                                onDismiss()
                                onRenameFile()
                            },
                            modifier = Modifier.testTag("tag_rename_file_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MikaIcons.EditTwo,
                                    contentDescription = "Rename file",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(mikaScaledIcon(19.dp))
                                )
                            }
                        }
                    }
                }
            }

            androidx.compose.material3.HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )

            // Scrollable Form Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isBatch) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.InfoCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Blank fields stay unchanged across all ${songs.size} selected ${itemNounPlural.lowercase()}.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = accent
                            )
                        }
                    }
                }

                // Hero Card: Artwork + Mood & Rating
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            Box(
                                modifier = Modifier
                                    .size(112.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { showArtworkMenu = true }
                            ) {
                                when {
                                    pickedArtworkUri != null -> {
                                        AsyncImage(
                                            model = pickedArtworkUri,
                                            contentDescription = "New cover preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    clearCustomArtwork -> {
                                        val bmp = resetPreviewBitmap
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "Original embedded artwork",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (isVideoMode) MikaIcons.VideoLinear else MikaIcons.MusicNote,
                                                    contentDescription = "Default artwork",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                            }
                                        }
                                    }
                                    isVideoMode && videoThumbnailModel != null -> {
                                        AsyncImage(
                                            model = videoThumbnailModel,
                                            contentDescription = "Video thumbnail",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    isVideoMode -> {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = MikaIcons.VideoLinear,
                                                contentDescription = "Video thumbnail",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    }
                                    else -> {
                                        TrackArtwork(
                                            song = singleSong,
                                            cornerRadius = 14.dp,
                                            bitmapSizePx = 280,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }

                                Surface(
                                    onClick = { showArtworkMenu = true },
                                    shape = RoundedCornerShape(topStart = 12.dp, bottomEnd = 14.dp),
                                    color = accent.copy(alpha = 0.92f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .testTag("tag_artwork_edit_badge")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.EditTwo,
                                            contentDescription = "Edit cover artwork",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            if (showArtworkMenu) {
                                val density = LocalDensity.current
                                val yOffsetPx = with(density) { 114.dp.roundToPx() }
                                Popup(
                                    alignment = Alignment.TopStart,
                                    offset = IntOffset(0, yOffsetPx),
                                    onDismissRequest = { showArtworkMenu = false },
                                    properties = PopupProperties(focusable = true)
                                ) {
                                    ArtworkActionCaretPopover(
                                        accent = accent,
                                        onPickFromStorage = {
                                            showArtworkMenu = false
                                            artworkPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onCrop = {
                                            showArtworkMenu = false
                                            val uriSnapshot = if (clearCustomArtwork) null else pickedArtworkUri
                                            scope.launch {
                                                cropBitmap = loadBitmapForCrop(context, singleSong, uriSnapshot)
                                            }
                                        },
                                        onRemove = {
                                            showArtworkMenu = false
                                            pickedArtworkUri = null
                                            clearCustomArtwork = true
                                        }
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = mood,
                                    onValueChange = {
                                        mood = it
                                        moodModified = true
                                    },
                                    label = { Text("Mood") },
                                    singleLine = true,
                                    shape = fieldShape,
                                    colors = fieldColors,
                                    trailingIcon = {
                                        IconButton(onClick = { showMoodMenu = true }) {
                                            Icon(
                                                imageVector = MikaIcons.Mood,
                                                contentDescription = "Pick mood preset",
                                                tint = accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tag_mood_input")
                                )
                                MikaDropdownMenu(
                                    expanded = showMoodMenu,
                                    onDismissRequest = { showMoodMenu = false },
                                    alignEnd = true,
                                    minWidth = 160.dp,
                                    maxWidth = 220.dp
                                ) {
                                    MoodPresets.entries.forEach { preset ->
                                        MikaDropdownMenuItem(
                                            selected = mood.equals(preset, ignoreCase = true),
                                            text = { Text(preset, maxLines = 1, softWrap = false) },
                                            trailingIcon = if (mood.equals(preset, ignoreCase = true)) {
                                                { Icon(MikaIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            onClick = {
                                                mood = preset
                                                moodModified = true
                                                showMoodMenu = false
                                            }
                                        )
                                    }
                                    if (mood.isNotEmpty()) {
                                        MikaDropdownDivider()
                                        MikaDropdownMenuItem(
                                            text = { Text("Clear mood", maxLines = 1, softWrap = false) },
                                            onClick = {
                                                mood = ""
                                                moodModified = true
                                                showMoodMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.fillMaxWidth()) {
                                val ratingLabel = when (val r = rating) {
                                    null, 0 -> ""
                                    else -> "$r / 5"
                                }
                                OutlinedTextField(
                                    value = ratingLabel,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Rating") },
                                    singleLine = true,
                                    shape = fieldShape,
                                    colors = fieldColors,
                                    trailingIcon = {
                                        IconButton(onClick = { showRatingMenu = true }) {
                                            Icon(
                                                imageVector = MikaIcons.SmileRating,
                                                contentDescription = "Select rating",
                                                tint = accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tag_rating_input")
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .padding(top = 8.dp)
                                        .clip(fieldShape)
                                        .clickable { showRatingMenu = true }
                                )
                                MikaDropdownMenu(
                                    expanded = showRatingMenu,
                                    onDismissRequest = { showRatingMenu = false },
                                    alignEnd = true,
                                    minWidth = 152.dp,
                                    maxWidth = 200.dp
                                ) {
                                    (1..5).forEach { value ->
                                        val selected = rating == value
                                        MikaDropdownMenuItem(
                                            selected = selected,
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = MikaIcons.Star,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            },
                                            text = { Text("$value / 5", maxLines = 1, softWrap = false) },
                                            trailingIcon = if (selected) {
                                                { Icon(MikaIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            onClick = {
                                                rating = value
                                                ratingModified = true
                                                showRatingMenu = false
                                            }
                                        )
                                    }
                                    if ((rating ?: 0) > 0) {
                                        MikaDropdownDivider()
                                        MikaDropdownMenuItem(
                                            text = { Text("Clear rating", maxLines = 1, softWrap = false) },
                                            onClick = {
                                                rating = 0
                                                ratingModified = true
                                                showRatingMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Core Metadata Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isVideoMode) "VIDEO INFO" else "TRACK INFO",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
                        )

                        if (!isBatch) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val fileStem = remember(singleSong.filePath, singleSong.title) {
                                    singleSong.filePath
                                        .substringAfterLast('/')
                                        .substringBeforeLast('.')
                                        .ifBlank { singleSong.title }
                                }
                                Surface(
                                    onClick = {
                                        val cleaned = fileStem.replace('_', ' ').trim()
                                        val trackPrefixRegex = Regex("""^(\d{1,3})\s*[.\-)]\s*(.+)$""")
                                        val match = trackPrefixRegex.find(cleaned)
                                        val body = if (match != null) {
                                            trackNumberText = match.groupValues[1].trimStart('0').ifBlank { "1" }
                                            match.groupValues[2].trim()
                                        } else cleaned
                                        val sep = listOf(" - ", " – ", " — ").firstOrNull { body.contains(it) }
                                        if (sep != null) {
                                            val parts = body.split(sep, limit = 2)
                                            artist = parts[0].trim()
                                            title = parts[1].trim()
                                        } else if (body.isNotBlank()) {
                                            title = body
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = accent.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("tag_tool_from_filename")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Text(
                                            text = "From filename",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = accent
                                        )
                                    }
                                }
                                Surface(
                                    onClick = {
                                        val prevTitle = title
                                        title = artist
                                        artist = prevTitle
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("tag_tool_swap_title_artist")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Text(
                                            text = "Swap title / artist",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Surface(
                                    onClick = {
                                        fun String.toTitleCaseClean(): String =
                                            trim().split(Regex("\\s+")).joinToString(" ") { word ->
                                                if (word.isEmpty()) word
                                                else word.lowercase().replaceFirstChar { it.uppercase() }
                                            }
                                        if (title.isNotBlank()) title = title.toTitleCaseClean()
                                        if (artist.isNotBlank()) artist = artist.toTitleCaseClean()
                                        if (album.isNotBlank()) album = album.toTitleCaseClean()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("tag_tool_title_case")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Text(
                                            text = "Title case",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        if (!isBatch) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Title") },
                                singleLine = true,
                                shape = fieldShape,
                                colors = fieldColors,
                                leadingIcon = {
                                    Icon(
                                        imageVector = MikaIcons.MusicNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                trailingIcon = if (title.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { title = "" }) {
                                            Icon(
                                                imageVector = MikaIcons.Close,
                                                contentDescription = "Clear title",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                } else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tag_title_input")
                            )
                        }

                        OutlinedTextField(
                            value = artist,
                            onValueChange = { artist = it },
                            label = { Text("Artist") },
                            placeholder = if (isBatch) { { Text("Keep existing") } } else null,
                            singleLine = true,
                            shape = fieldShape,
                            colors = fieldColors,
                            leadingIcon = {
                                Icon(
                                    imageVector = MikaIcons.User,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = if (artist.isNotEmpty()) {
                                {
                                    IconButton(onClick = { artist = "" }) {
                                        Icon(
                                            imageVector = MikaIcons.Close,
                                            contentDescription = "Clear artist",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tag_artist_input")
                        )

                        OutlinedTextField(
                            value = album,
                            onValueChange = { album = it },
                            label = { Text("Album") },
                            placeholder = if (isBatch) { { Text("Keep existing") } } else null,
                            singleLine = true,
                            shape = fieldShape,
                            colors = fieldColors,
                            leadingIcon = {
                                Icon(
                                    imageVector = MikaIcons.MusicPlay,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = if (album.isNotEmpty()) {
                                {
                                    IconButton(onClick = { album = "" }) {
                                        Icon(
                                            imageVector = MikaIcons.Close,
                                            contentDescription = "Clear album",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tag_album_input")
                        )

                        OutlinedTextField(
                            value = genre,
                            onValueChange = { genre = it },
                            label = { Text("Genre") },
                            placeholder = if (isBatch) { { Text("Keep existing") } } else null,
                            singleLine = true,
                            shape = fieldShape,
                            colors = fieldColors,
                            leadingIcon = {
                                Icon(
                                    imageVector = MikaIcons.Category,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = if (genre.isNotEmpty()) {
                                {
                                    IconButton(onClick = { genre = "" }) {
                                        Icon(
                                            imageVector = MikaIcons.Close,
                                            contentDescription = "Clear genre",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tag_genre_input")
                        )
                    }
                }

                // Release Details Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "RELEASE DETAILS",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = yearText,
                                onValueChange = { input ->
                                    yearText = input.filter { it.isDigit() }.take(4)
                                },
                                label = { Text("Year") },
                                singleLine = true,
                                shape = fieldShape,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                leadingIcon = {
                                    Icon(
                                        imageVector = MikaIcons.Calendar,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tag_year_input")
                            )

                            if (!isBatch) {
                                OutlinedTextField(
                                    value = trackNumberText,
                                    onValueChange = { input ->
                                        trackNumberText = input.filter { it.isDigit() }.take(3)
                                    },
                                    label = { Text("Track #") },
                                    singleLine = true,
                                    shape = fieldShape,
                                    colors = fieldColors,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = MikaIcons.Sort,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tag_track_input")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = discNumberText,
                                onValueChange = { input ->
                                    discNumberText = input.filter { it.isDigit() }.take(2)
                                    extraTagsModified = true
                                },
                                label = { Text("Disc #") },
                                singleLine = true,
                                shape = fieldShape,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tag_disc_input")
                            )
                            OutlinedTextField(
                                value = bpmText,
                                onValueChange = { input ->
                                    bpmText = input.filter { it.isDigit() }.take(3)
                                    extraTagsModified = true
                                },
                                label = { Text("BPM") },
                                singleLine = true,
                                shape = fieldShape,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tag_bpm_input")
                            )
                        }
                    }
                }

                // Extended Metadata Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "EXTENDED TAGS",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
                        )
                        OutlinedTextField(
                            value = albumArtist,
                            onValueChange = {
                                albumArtist = it
                                extraTagsModified = true
                            },
                            label = { Text("Album Artist") },
                            placeholder = if (isBatch) { { Text("Keep existing") } } else null,
                            singleLine = true,
                            shape = fieldShape,
                            colors = fieldColors,
                            leadingIcon = {
                                Icon(
                                    imageVector = MikaIcons.User,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tag_album_artist_input")
                        )
                        OutlinedTextField(
                            value = composer,
                            onValueChange = {
                                composer = it
                                extraTagsModified = true
                            },
                            label = { Text("Composer") },
                            placeholder = if (isBatch) { { Text("Keep existing") } } else null,
                            singleLine = true,
                            shape = fieldShape,
                            colors = fieldColors,
                            leadingIcon = {
                                Icon(
                                    imageVector = MikaIcons.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tag_composer_input")
                        )
                        OutlinedTextField(
                            value = publisher,
                            onValueChange = {
                                publisher = it
                                extraTagsModified = true
                            },
                            label = { Text("Publisher / Label") },
                            placeholder = if (isBatch) { { Text("Keep existing") } } else null,
                            singleLine = true,
                            shape = fieldShape,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tag_publisher_input")
                        )
                        OutlinedTextField(
                            value = copyright,
                            onValueChange = {
                                copyright = it
                                extraTagsModified = true
                            },
                            label = { Text("Copyright") },
                            placeholder = if (isBatch) { { Text("Keep existing") } } else null,
                            singleLine = true,
                            shape = fieldShape,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tag_copyright_input")
                        )
                        OutlinedTextField(
                            value = comment,
                            onValueChange = {
                                comment = it
                                extraTagsModified = true
                            },
                            label = { Text("Comment") },
                            placeholder = if (isBatch) { { Text("Keep existing") } } else null,
                            minLines = 2,
                            maxLines = 4,
                            shape = fieldShape,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tag_comment_input")
                        )
                    }
                }
            }

            // Sticky Footer
            androidx.compose.material3.HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        val safeTitle = if (!isBatch) title.trim().takeIf { it.isNotBlank() && it != singleSong.title.trim() } else null
                        val safeArtist = if (isBatch) {
                            artist.trim().ifBlank { null }
                        } else if (artist.trim() != singleSong.artist.trim()) {
                            artist.trim()
                        } else null
                        val safeAlbum = if (isBatch) {
                            album.trim().ifBlank { null }
                        } else if (album.trim() != singleSong.album.trim()) {
                            album.trim()
                        } else null
                        val safeGenre = if (isBatch) {
                            genre.trim().ifBlank { null }
                        } else if (genre.trim() != singleSong.genre.trim()) {
                            genre.trim()
                        } else null
                        val safeYear = if (isBatch) {
                            yearText.trim().toIntOrNull()?.takeIf { it > 0 }
                        } else {
                            val parsed = yearText.trim().toIntOrNull()?.takeIf { it > 0 } ?: 0
                            if (parsed != singleSong.year) parsed else null
                        }
                        val safeTrack = if (!isBatch) {
                            val parsed = trackNumberText.trim().toIntOrNull()?.takeIf { it > 0 } ?: 0
                            if (parsed != singleSong.trackNumber) parsed else null
                        } else null
                        val safeMood = if (moodModified) mood.trim() else null
                        val safeRating = if (ratingModified) rating else null
                        if (extraTagsModified && onExtraTagsSave != null) {
                            onExtraTagsSave(
                                AudioTagWriter.ExtendedTagMetadata(
                                    albumArtist = albumArtist.trim(),
                                    composer = composer.trim(),
                                    discNumber = discNumberText.trim().toIntOrNull() ?: 0,
                                    comment = comment.trim(),
                                    bpm = bpmText.trim().toIntOrNull() ?: 0,
                                    publisher = publisher.trim(),
                                    copyright = copyright.trim()
                                )
                            )
                        }
                        if (onSaveWithExtras != null) {
                            onSaveWithExtras(
                                safeTitle,
                                safeArtist,
                                safeAlbum,
                                safeGenre,
                                safeYear,
                                safeTrack,
                                pickedArtworkUri,
                                clearCustomArtwork,
                                preserveDateModified,
                                safeMood,
                                safeRating
                            )
                        } else {
                            onSave(
                                safeTitle,
                                safeArtist,
                                safeAlbum,
                                safeGenre,
                                safeYear,
                                safeTrack,
                                pickedArtworkUri,
                                clearCustomArtwork
                            )
                        }
                        onDismiss()
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1.45f)
                        .height(48.dp)
                        .testTag("tag_save_button")
                ) {
                    Icon(MikaIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            isBatch && modifiedCount > 0 -> "Apply ($modifiedCount) to ${songs.size}"
                            isBatch -> "Apply to ${songs.size} $itemNounPlural"
                            modifiedCount > 0 -> "Save Changes ($modifiedCount)"
                            else -> "Save Changes"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtworkActionCaretPopover(
    accent: Color,
    onPickFromStorage: () -> Unit,
    onCrop: () -> Unit,
    onRemove: () -> Unit
) {
    val outlineColor = accent.copy(alpha = 0.72f)
    val containerColor = lerp(
        MaterialTheme.colorScheme.surfaceContainerHigh,
        MaterialTheme.colorScheme.primaryContainer,
        0.24f
    )
    Column(
        modifier = Modifier
            .width(IntrinsicSize.Max)
            .widthIn(min = 200.dp, max = 248.dp)
            .testTag("tag_artwork_popover")
    ) {
        // Upward pointer caret aligned under the artwork's bottom-right edit badge
        Canvas(
            modifier = Modifier
                .padding(start = 94.dp)
                .size(width = 16.dp, height = 8.dp)
        ) {
            val path = Path().apply {
                moveTo(size.width / 2f, 0f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path = path, color = outlineColor)
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
            border = BorderStroke(1.2.dp, outlineColor),
            modifier = Modifier
                .offset(y = (-0.5).dp)
                .shadow(8.dp, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                ArtworkPopoverItem(
                    icon = MikaIcons.GalleryAdd,
                    label = "Pick from storage",
                    onClick = onPickFromStorage,
                    modifier = Modifier.testTag("tag_pick_artwork_button")
                )
                ArtworkPopoverItem(
                    icon = MikaIcons.Crop,
                    label = "Crop",
                    onClick = onCrop,
                    modifier = Modifier.testTag("tag_crop_artwork_button")
                )
                ArtworkPopoverItem(
                    icon = MikaIcons.GalleryRemove,
                    label = "Remove",
                    onClick = onRemove,
                    modifier = Modifier.testTag("tag_reset_artwork_button")
                )
            }
        }
    }
}

@Composable
private fun ArtworkPopoverItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(mikaScaledIcon(20.dp))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}
