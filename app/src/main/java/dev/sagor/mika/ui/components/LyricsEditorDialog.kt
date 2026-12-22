package dev.sagor.mika.ui.components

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.icons.MikaIcons

private val SpeedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f)

@Composable
fun LyricsEditorDialog(
    song: Song,
    initialText: String,
    isLoading: Boolean = false,
    currentPositionMs: Long = 0L,
    isPlaying: Boolean = false,
    onTogglePlayPause: (() -> Unit)? = null,
    onSeekTo: ((Long) -> Unit)? = null,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    playbackSpeed: Float = 1.0f,
    onSetPlaybackSpeed: ((Float) -> Unit)? = null
) {
    val accent = MaterialTheme.colorScheme.primary
    val hasPlayback = onTogglePlayPause != null && onSeekTo != null

    var lines by remember(song.id, initialText) { mutableStateOf(parseEditableLyrics(initialText)) }
    var nextLineId by remember(song.id, initialText) {
        mutableLongStateOf((lines.maxOfOrNull { it.id } ?: 0L) + 1L)
    }
    var undoStack by remember(song.id, initialText) { mutableStateOf<List<List<EditableLyricLine>>>(emptyList()) }
    var redoStack by remember(song.id, initialText) { mutableStateOf<List<List<EditableLyricLine>>>(emptyList()) }

    var selectedIndex by remember(song.id, initialText) { mutableIntStateOf(0) }
    var localSpeed by remember(playbackSpeed) { mutableStateOf(playbackSpeed) }
    var latencyMs by remember { mutableLongStateOf(120L) }
    var fontScalePercent by remember { mutableIntStateOf(100) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    var showRawTextDialog by remember { mutableStateOf(false) }
    var showPreviewDialog by remember { mutableStateOf(false) }
    var showOffsetDialog by remember { mutableStateOf(false) }
    var showStretchDialog by remember { mutableStateOf(false) }
    var showLatencyDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var editingLineIndex by remember { mutableStateOf<Int?>(null) }
    var showAddLineDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    fun commitLines(updated: List<EditableLyricLine>) {
        if (updated == lines) return
        undoStack = (undoStack + listOf(lines)).takeLast(40)
        redoStack = emptyList()
        lines = updated
        if (updated.isNotEmpty()) {
            selectedIndex = selectedIndex.coerceIn(0, updated.lastIndex)
        } else {
            selectedIndex = 0
        }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val previous = undoStack.last()
        redoStack = (redoStack + listOf(lines)).takeLast(40)
        undoStack = undoStack.dropLast(1)
        lines = previous
        selectedIndex = if (previous.isEmpty()) 0 else selectedIndex.coerceIn(0, previous.lastIndex)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.last()
        undoStack = (undoStack + listOf(lines)).takeLast(40)
        redoStack = redoStack.dropLast(1)
        lines = next
        selectedIndex = if (next.isEmpty()) 0 else selectedIndex.coerceIn(0, next.lastIndex)
    }

    val safeSelectedIndex = if (lines.isEmpty()) -1 else selectedIndex.coerceIn(0, lines.lastIndex)
    val selectedLine = if (safeSelectedIndex in lines.indices) lines[safeSelectedIndex] else null
    val activePlayIndex = remember(lines, currentPositionMs) {
        activeLineIndexForPosition(lines, currentPositionMs)
    }

    LaunchedEffect(safeSelectedIndex) {
        if (safeSelectedIndex >= 0 && lines.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(safeSelectedIndex.coerceAtLeast(0)) }
        }
    }

    fun stampLineAt(idx: Int) {
        if (idx !in lines.indices) return
        val stampedMs = (currentPositionMs - latencyMs).coerceAtLeast(0L)
        val updated = lines.toMutableList().apply {
            this[idx] = this[idx].copy(timestampMs = stampedMs)
        }
        commitLines(updated)
        if (idx + 1 <= updated.lastIndex) {
            selectedIndex = idx + 1
        }
    }

    fun nudgeSelectedLine(deltaMs: Long) {
        if (safeSelectedIndex !in lines.indices) return
        val target = lines[safeSelectedIndex]
        val baseMs = target.timestampMs ?: currentPositionMs
        val updated = lines.toMutableList().apply {
            this[safeSelectedIndex] = target.copy(timestampMs = (baseMs + deltaMs).coerceAtLeast(0L))
        }
        commitLines(updated)
    }

    fun cycleSpeed() {
        val currentIdx = SpeedOptions.indexOfFirst { kotlin.math.abs(it - localSpeed) < 0.05f }
        val nextSpeed = SpeedOptions[(currentIdx + 1) % SpeedOptions.size]
        localSpeed = nextSpeed
        onSetPlaybackSpeed?.invoke(nextSpeed)
    }

    val subtitleText = remember(song.artist, song.title) {
        if (song.artist.isNotBlank() && !song.artist.equals("<unknown>", ignoreCase = true)) {
            "${song.artist} · ${song.title}"
        } else {
            song.title
        }
    }
    val fontScale = fontScalePercent / 100f

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("lyrics_studio_dialog")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("lyrics_editor_back")
                        ) {
                            Icon(
                                imageVector = MikaIcons.ArrowLeft,
                                contentDescription = "Close lyrics editor",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = "Lyrics",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = ::undo,
                            enabled = undoStack.isNotEmpty(),
                            modifier = Modifier.testTag("lyrics_editor_undo")
                        ) {
                            Icon(
                                imageVector = MikaIcons.UndoBroken,
                                contentDescription = "Undo",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = ::redo,
                            enabled = redoStack.isNotEmpty(),
                            modifier = Modifier.testTag("lyrics_editor_redo")
                        ) {
                            Icon(
                                imageVector = MikaIcons.RedoBroken,
                                contentDescription = "Redo",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Button(
                            onClick = {
                                val serialized = serializeEditableLyrics(lines)
                                onDismiss()
                                onSave(serialized)
                            },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .padding(start = 2.dp)
                                .testTag("lyrics_editor_save")
                        ) {
                            Icon(
                                imageVector = MikaIcons.ArtworkDownload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Save",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("lyrics_editor_more")
                        ) {
                            Icon(
                                imageVector = MikaIcons.MoreVert,
                                contentDescription = "More lyrics options",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Live Sync Status Strip
                    val syncedCount = remember(lines) { lines.count { it.timestampMs != null } }
                    val syncRatio = if (lines.isEmpty()) 0f else syncedCount.toFloat() / lines.size.toFloat()
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = accent.copy(alpha = 0.13f),
                                    border = BorderStroke(0.75.dp, accent.copy(alpha = 0.28f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.TickCircle,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "$syncedCount/${lines.size} synced",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            color = accent
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { showLatencyDialog = true },
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.TimerBroken,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (latencyMs == 0L) "0 ms" else "${if (latencyMs > 0L) "+" else ""}${latencyMs} ms",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = "${lines.size} lines",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (lines.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.5.dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(syncRatio.coerceIn(0f, 1f))
                                            .height(2.5.dp)
                                            .background(accent)
                                    )
                                }
                            } else {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                )
                            }
                        }
                    }

                    // Center scrollable lyrics list
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        when {
                            isLoading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }

                            lines.isEmpty() -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = accent.copy(alpha = 0.13f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                                        modifier = Modifier.size(68.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = MikaIcons.Lyrics,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Text(
                                        text = "No lyric lines yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Paste full lyrics in the Text editor or add lines one by one to begin syncing.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(18.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = { showRawTextDialog = true },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(
                                                MikaIcons.TextT,
                                                contentDescription = null,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Paste Text", fontWeight = FontWeight.Bold)
                                        }
                                        TextButton(
                                            onClick = { showAddLineDialog = true },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(
                                                MikaIcons.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text("Add Line", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            else -> {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    itemsIndexed(
                                        items = lines,
                                        key = { idx, line -> "${line.id}_$idx" }
                                    ) { idx, line ->
                                        val isSelected = idx == safeSelectedIndex
                                        val isPlayingLine = idx == activePlayIndex
                                        val rowShape = RoundedCornerShape(14.dp)

                                        Surface(
                                            shape = rowShape,
                                            color = when {
                                                isSelected -> accent.copy(alpha = 0.13f)
                                                isPlayingLine -> MaterialTheme.colorScheme.surfaceContainerHigh
                                                line.timestampMs != null -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f)
                                                else -> Color.Transparent
                                            },
                                            border = when {
                                                isSelected -> BorderStroke(1.25.dp, accent.copy(alpha = 0.65f))
                                                isPlayingLine -> BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                                                else -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(rowShape)
                                                .clickable {
                                                    selectedIndex = idx
                                                    if (hasPlayback && line.timestampMs != null) {
                                                        onSeekTo?.invoke(line.timestampMs)
                                                    }
                                                }
                                                .testTag("lyrics_stamp_line_$idx")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 6.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(3.dp)
                                                        .height(26.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when {
                                                                isSelected -> accent
                                                                isPlayingLine -> accent.copy(alpha = 0.65f)
                                                                line.timestampMs != null -> accent.copy(alpha = 0.25f)
                                                                else -> Color.Transparent
                                                            }
                                                        )
                                                )
                                                Text(
                                                    text = "${idx + 1}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.End,
                                                    modifier = Modifier.width(20.dp)
                                                )
                                                Icon(
                                                    imageVector = MikaIcons.LyricsGrip,
                                                    contentDescription = "Reorder handle",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (line.timestampMs != null) {
                                                        accent.copy(alpha = if (isSelected) 0.22f else 0.12f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                                    }
                                                ) {
                                                    Text(
                                                        text = line.timestampMs?.let(::formatCentiseconds) ?: "--:--.--",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = FontFamily.Monospace,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = 11.sp
                                                        ),
                                                        color = if (line.timestampMs != null) {
                                                            accent
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                    )
                                                }
                                                Text(
                                                    text = line.text.ifBlank { "(blank line)" },
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontSize = (14.5f * fontScale).sp,
                                                        fontWeight = if (isSelected || isPlayingLine) {
                                                            FontWeight.SemiBold
                                                        } else {
                                                            FontWeight.Normal
                                                        }
                                                    ),
                                                    color = if (line.text.isBlank()) {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clickable {
                                                            selectedIndex = idx
                                                            editingLineIndex = idx
                                                        }
                                                )
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = MikaIcons.Edit,
                                                        contentDescription = "Tap line text to edit",
                                                        tint = accent.copy(alpha = 0.78f),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    item(key = "add_line_footer") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            TextButton(
                                                onClick = { showAddLineDialog = true },
                                                modifier = Modifier.testTag("lyrics_add_line_button")
                                            ) {
                                                Icon(
                                                    imageVector = MikaIcons.Add,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Add Line", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom sync dock
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                        tonalElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {

                            // Interactive waveform timeline
                            LyricsWaveformTimeline(
                                songSeed = song.id,
                                currentPositionMs = currentPositionMs,
                                durationMs = song.durationMs,
                                lines = lines,
                                selectedIndex = safeSelectedIndex,
                                onSeekTo = { ms -> onSeekTo?.invoke(ms) }
                            )

                            // Selected line fine-tune bar (#N MM:SS.cc  - / + / Play / Edit)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (safeSelectedIndex >= 0) "#${safeSelectedIndex + 1}" else "#-",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = accent
                                    )
                                    Text(
                                        text = selectedLine?.timestampMs?.let(::formatCentiseconds)
                                            ?: formatCentiseconds(currentPositionMs),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { nudgeSelectedLine(-100L) },
                                        enabled = selectedLine != null,
                                        modifier = Modifier.testTag("lyrics_nudge_minus")
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.MinusCircle,
                                            contentDescription = "Shift selected line -100ms",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { nudgeSelectedLine(100L) },
                                        enabled = selectedLine != null,
                                        modifier = Modifier.testTag("lyrics_nudge_plus")
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.AddCircle,
                                            contentDescription = "Shift selected line +100ms",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            selectedLine?.timestampMs?.let { ts -> onSeekTo?.invoke(ts) }
                                        },
                                        enabled = hasPlayback && selectedLine?.timestampMs != null,
                                        modifier = Modifier.testTag("lyrics_play_from_line")
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.PlayCircleBroken,
                                            contentDescription = "Play from selected line",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (safeSelectedIndex >= 0) editingLineIndex = safeSelectedIndex
                                        },
                                        enabled = selectedLine != null,
                                        modifier = Modifier.testTag("lyrics_edit_selected_line")
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.Edit,
                                            contentDescription = "Edit selected line",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            // Transport row: T / << / Play-Pause / >> / 1.00x
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = { showRawTextDialog = true },
                                    modifier = Modifier.testTag("lyrics_open_text_editor")
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.TextT,
                                        contentDescription = "Open raw text editor",
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        onSeekTo?.invoke((currentPositionMs - 2_000L).coerceAtLeast(0L))
                                    },
                                    enabled = hasPlayback,
                                    modifier = Modifier.testTag("lyrics_seek_back_2s")
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.RewindBroken,
                                        contentDescription = "Seek back 2 seconds",
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                Surface(
                                    onClick = { onTogglePlayPause?.invoke() },
                                    enabled = hasPlayback,
                                    shape = CircleShape,
                                    color = if (hasPlayback) accent else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .testTag("lyrics_play_pause")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPlaying) MikaIcons.PauseLinear else MikaIcons.PlayLinear,
                                            contentDescription = if (isPlaying) "Pause" else "Play",
                                            tint = if (hasPlayback) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        val maxDur = song.durationMs.coerceAtLeast(currentPositionMs + 2_000L)
                                        onSeekTo?.invoke((currentPositionMs + 2_000L).coerceAtMost(maxDur))
                                    },
                                    enabled = hasPlayback,
                                    modifier = Modifier.testTag("lyrics_seek_forward_2s")
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.FastForwardBroken,
                                        contentDescription = "Seek forward 2 seconds",
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(width = 52.dp, height = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = ::cycleSpeed)
                                        .testTag("lyrics_speed_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "%.2fx".format(localSpeed),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            // Full-width pill Sync #N CTA
                            Button(
                                onClick = {
                                    if (safeSelectedIndex >= 0) {
                                        stampLineAt(safeSelectedIndex)
                                    }
                                },
                                enabled = safeSelectedIndex >= 0,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("lyrics_sync_cta")
                            ) {
                                Text(
                                    text = if (safeSelectedIndex >= 0) "Sync #${safeSelectedIndex + 1}" else "Sync",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Anchored overflow menu with pointer triangle
                LyricsEditorOverflowMenu(
                    expanded = showOverflowMenu,
                    latencyMs = latencyMs,
                    fontScalePercent = fontScalePercent,
                    onDismiss = { showOverflowMenu = false },
                    onOpenRawText = { showRawTextDialog = true },
                    onOpenPreview = { showPreviewDialog = true },
                    onOpenOffset = { showOffsetDialog = true },
                    onOpenStretch = { showStretchDialog = true },
                    onClearAll = { showClearConfirm = true },
                    onOpenLatency = { showLatencyDialog = true },
                    onFontScaleChange = { fontScalePercent = it }
                )
            }
        }
    }

    if (showRawTextDialog) {
        LyricsRawTextDialog(
            initialRaw = serializeEditableLyrics(lines),
            onApply = { raw ->
                val parsed = parseEditableLyrics(raw)
                commitLines(parsed)
            },
            onDismiss = { showRawTextDialog = false }
        )
    }

    if (showPreviewDialog) {
        LyricsPreviewDialog(
            lines = lines,
            currentPositionMs = currentPositionMs,
            fontScalePercent = fontScalePercent,
            onSeekTo = { ms -> onSeekTo?.invoke(ms) },
            onDismiss = { showPreviewDialog = false }
        )
    }

    if (showOffsetDialog) {
        LyricsOffsetDialog(
            onApply = { deltaMs ->
                if (deltaMs != 0L) {
                    commitLines(nudgeLyricTimestamps(lines, deltaMs))
                }
            },
            onDismiss = { showOffsetDialog = false }
        )
    }

    if (showStretchDialog) {
        LyricsStretchDialog(
            onApply = { factor ->
                commitLines(stretchLyricTimestamps(lines, factor))
            },
            onDismiss = { showStretchDialog = false }
        )
    }

    if (showLatencyDialog) {
        LyricsLatencyDialog(
            initialLatencyMs = latencyMs,
            onApply = { latencyMs = it },
            onDismiss = { showLatencyDialog = false }
        )
    }

    if (showClearConfirm) {
        LyricsClearConfirmDialog(
            onConfirm = { commitLines(emptyList()) },
            onDismiss = { showClearConfirm = false }
        )
    }

    editingLineIndex?.let { idx ->
        if (idx in lines.indices) {
            LyricsEditLineDialog(
                title = "Edit Line #${idx + 1}",
                initialText = lines[idx].text,
                showDelete = true,
                onSave = { newText ->
                    val updated = lines.toMutableList().apply {
                        this[idx] = this[idx].copy(text = newText)
                    }
                    commitLines(updated)
                },
                onDelete = {
                    val updated = lines.toMutableList().apply { removeAt(idx) }
                    commitLines(updated)
                },
                onDismiss = { editingLineIndex = null }
            )
        }
    }

    if (showAddLineDialog) {
        LyricsEditLineDialog(
            title = "Add Lyric Line",
            initialText = "",
            showDelete = false,
            onSave = { newText ->
                val newItem = EditableLyricLine(
                    id = nextLineId++,
                    timestampMs = null,
                    text = newText
                )
                commitLines(lines + newItem)
                selectedIndex = lines.lastIndex.coerceAtLeast(0)
            },
            onDismiss = { showAddLineDialog = false }
        )
    }
}
