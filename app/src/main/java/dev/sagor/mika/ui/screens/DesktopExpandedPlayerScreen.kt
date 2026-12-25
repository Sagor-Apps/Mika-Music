package dev.sagor.mika.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LyricsData
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.SeekBarStyle
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.components.MikaSeekBar
import dev.sagor.mika.ui.components.PartyModeEdgeOverlay
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.flow.StateFlow

private enum class DesktopRightTab(val label: String) {
    LYRICS("Lyrics"),
    QUEUE("Queue")
}

@Composable
fun DesktopExpandedPlayerScreen(
    playbackState: PlaybackUiState,
    isFavorite: Boolean,
    isEqualizerEnabled: Boolean,
    progressFlow: StateFlow<PlaybackProgressState>,
    lyrics: LyricsData?,
    artworkAccentPair: Pair<Color, Color>?,
    sleepTimerState: SleepTimerState,
    trackWaveform: FloatArray,
    settings: AppSettings,
    onMinimize: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCyclePlayMode: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onOpenSoundControl: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenSpectrumAnalyser: () -> Unit,
    onOpenPlayerSettings: () -> Unit,
    onOpenPlayerBackground: () -> Unit,
    onImportLyrics: () -> Unit,
    onSkipToQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onMoreClick: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    val song = playbackState.currentSong ?: return
    val progress by progressFlow.collectAsStateWithLifecycle()

    val mikaColors = LocalMikaColors.current
    val baseBg = MaterialTheme.colorScheme.background
    val surfacePane = MaterialTheme.colorScheme.surfaceContainerLow
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val fgPrimary = MaterialTheme.colorScheme.onBackground
    val fgSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = artworkAccentPair?.first ?: mikaColors.playerAccent
    val accentSecondary = artworkAccentPair?.second ?: mikaColors.accentSecondary
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)

    val bgBrush = Brush.linearGradient(
        colors = listOf(
            lerp(baseBg, mikaColors.gradientStart, if (mikaColors.isDark) 0.42f else 0.14f),
            baseBg,
            lerp(baseBg, mikaColors.gradientEnd, if (mikaColors.isDark) 0.30f else 0.10f)
        )
    )

    var selectedTab by remember { mutableStateOf(DesktopRightTab.QUEUE) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .testTag("desktop_expanded_player_screen")
    ) {
        if (settings.partyModeEnabled) {
            PartyModeEdgeOverlay(
                enabled = true,
                isPlaying = playbackState.isPlaying,
                edgeColorsSwitching = settings.partyModeEdgeColorsSwitching,
                pulseEnabled = settings.partyModePulseEnabled,
                colorPreset = settings.partyModeColorPreset,
                thicknessDp = settings.partyModeThicknessDp,
                rotationEnabled = settings.partyModeRotationEnabled,
                rotationSpeed = settings.partyModeRotationSpeed
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // LEFT PANE: Back + Track Info + Large Artwork + Waveform Seekbar + Transport
            Column(
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Row: Back arrow + Title & Artist + Favorite
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier.testTag("desktop_expanded_back_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.ArrowLeft,
                            contentDescription = "Collapse Player",
                            tint = fgPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = fgPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOfNotNull(
                                song.artist.takeIf { it.isNotBlank() },
                                song.album.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                            ).joinToString(" · ").ifBlank { "Unknown Artist" },
                            style = MaterialTheme.typography.bodySmall,
                            color = fgSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onToggleFavorite(song.id) },
                        modifier = Modifier.testTag("desktop_expanded_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                            contentDescription = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                            tint = if (isFavorite) accent else fgSecondary
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Centered Artwork sized cleanly to available height/width
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val cornerDp = settings.fullPlayerConfig.artworkCornerDp.coerceIn(0, 48).dp
                    val artSide = minOf(maxWidth * 0.84f, maxHeight * 0.90f).coerceIn(140.dp, 420.dp)
                    val borderDp = settings.fullPlayerConfig.artworkBorderDp.coerceIn(0, 14).dp
                    Surface(
                        shape = RoundedCornerShape(cornerDp),
                        color = cardColor,
                        border = if (borderDp > 0.dp) BorderStroke(borderDp, accent.copy(alpha = 0.45f)) else null,
                        modifier = Modifier
                            .size(artSide)
                            .shadow(
                                elevation = 18.dp,
                                shape = RoundedCornerShape(cornerDp),
                                ambientColor = accent.copy(alpha = 0.30f),
                                spotColor = accent.copy(alpha = 0.25f)
                            )
                    ) {
                        TrackArtwork(
                            song = song,
                            cornerRadius = cornerDp,
                            isCurrentTrack = true,
                            isPlaying = playbackState.isPlaying,
                            bitmapSizePx = 768,
                            modifier = Modifier
                                .fillMaxSize()
                                .aspectRatio(1f)
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Waveform Seek Bar with elapsed / remaining labels
                val totalMs = progress.durationMs.coerceAtLeast(song.durationMs).coerceAtLeast(1L)
                var isDragging by remember(song.id) { mutableStateOf(false) }
                var draftFrac by remember(song.id) { mutableFloatStateOf(0f) }
                val shownFrac = if (isDragging) draftFrac else (progress.positionMs.toFloat() / totalMs).coerceIn(0f, 1f)
                val shownPosMs = if (isDragging) (draftFrac * totalMs).toLong() else progress.positionMs
                val remainMs = (totalMs - shownPosMs).coerceAtLeast(0L)

                MikaSeekBar(
                    value = shownFrac,
                    onValueChange = {
                        isDragging = true
                        draftFrac = it.coerceIn(0f, 1f)
                    },
                    onValueChangeFinished = {
                        val target = (draftFrac * totalMs).toLong().coerceIn(0L, totalMs)
                        isDragging = false
                        onSeekTo(target)
                    },
                    seekBarStyle = if (trackWaveform.size >= 8) {
                        SeekBarStyle.REAL_WAVEFORM
                    } else {
                        SeekBarStyle.WAVEFORM_BARS
                    },
                    isPlaying = playbackState.isPlaying,
                    trackKey = song.id,
                    trackWaveform = trackWaveform,
                    waveformBarCount = settings.fullPlayerConfig.waveformBarCount,
                    accentColor = accent,
                    secondaryColor = accentSecondary,
                    inactiveTrackColor = fgPrimary.copy(alpha = 0.16f),
                    touchHeight = 46.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("desktop_expanded_seekbar")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Formatters.formatDuration(shownPosMs),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = fgSecondary
                    )
                    Text(
                        text = "-${Formatters.formatDuration(remainMs)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = fgSecondary
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Transport Controls Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onCyclePlayMode,
                        modifier = Modifier.testTag("desktop_expanded_play_mode")
                    ) {
                        val modeIcon = when {
                            playbackState.repeatMode == RepeatMode.ONE -> MikaIcons.RepeatOne
                            playbackState.shuffleEnabled -> MikaIcons.Shuffle
                            else -> MikaIcons.Repeat
                        }
                        val active = playbackState.shuffleEnabled || playbackState.repeatMode != RepeatMode.OFF
                        Icon(
                            imageVector = modeIcon,
                            contentDescription = "Cycle play mode",
                            tint = if (active) accent else fgSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("desktop_expanded_prev")
                    ) {
                        Icon(
                            imageVector = MikaIcons.PrevLinear,
                            contentDescription = "Previous track",
                            tint = fgPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = accent,
                        modifier = Modifier
                            .size(64.dp)
                            .testTag("desktop_expanded_play_pause")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) MikaIcons.PauseBold else MikaIcons.PlayBold,
                                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("desktop_expanded_next")
                    ) {
                        Icon(
                            imageVector = MikaIcons.NextLinear,
                            contentDescription = "Next track",
                            tint = fgPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenSpectrumAnalyser,
                        modifier = Modifier.testTag("desktop_expanded_spectrum_quick")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Waveform,
                            contentDescription = "Spectrum Analyser",
                            tint = fgSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            VerticalDivider(thickness = 1.dp, color = dividerColor, modifier = Modifier.fillMaxHeight())

            // RIGHT PANE: "Audio" header + icon controls + Lyrics / Queue tab switch
            Column(
                modifier = Modifier
                    .weight(0.54f)
                    .fillMaxHeight()
                    .background(surfacePane.copy(alpha = 0.55f))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Audio",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = fgPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onOpenSoundControl,
                        modifier = Modifier.testTag("desktop_expanded_sound_control")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Equalizer,
                            contentDescription = "Sound Control",
                            tint = if (isEqualizerEnabled) accent else fgSecondary
                        )
                    }
                    IconButton(
                        onClick = onOpenSleepTimer,
                        modifier = Modifier.testTag("desktop_expanded_sleep_timer")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Moon,
                            contentDescription = "Sleep Timer",
                            tint = if (sleepTimerState.isActive) accent else fgSecondary
                        )
                    }
                    IconButton(
                        onClick = onOpenSpectrumAnalyser,
                        modifier = Modifier.testTag("desktop_expanded_spectrum_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Waveform,
                            contentDescription = "Spectrum Analyser",
                            tint = fgSecondary
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("desktop_expanded_more_button")
                        ) {
                            Icon(
                                imageVector = MikaIcons.MoreVert,
                                contentDescription = "More options",
                                tint = fgSecondary
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Player Settings") },
                                leadingIcon = { Icon(MikaIcons.Settings, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenPlayerSettings()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Player Background") },
                                leadingIcon = { Icon(MikaIcons.Palette, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenPlayerBackground()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Spectrum Analyser") },
                                leadingIcon = { Icon(MikaIcons.Waveform, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenSpectrumAnalyser()
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Segmented Lyrics / Queue tab switcher
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardColor.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, dividerColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DesktopRightTab.entries.forEach { tab ->
                            val selected = tab == selectedTab
                            val label = if (tab == DesktopRightTab.QUEUE) {
                                "${tab.label} (${playbackState.queue.size})"
                            } else {
                                tab.label
                            }
                            Surface(
                                onClick = { selectedTab = tab },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
                                border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.45f)) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("desktop_expanded_tab_${tab.name.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (tab == DesktopRightTab.LYRICS) MikaIcons.Lyrics else MikaIcons.Queue,
                                        contentDescription = null,
                                        tint = if (selected) accent else fgSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) accent else fgSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                when (selectedTab) {
                    DesktopRightTab.LYRICS -> DesktopLyricsPane(
                        lyrics = lyrics,
                        positionMs = progress.positionMs,
                        accent = accent,
                        fgPrimary = fgPrimary,
                        fgSecondary = fgSecondary,
                        onSeekTo = onSeekTo,
                        onImportLyrics = onImportLyrics,
                        modifier = Modifier.weight(1f)
                    )

                    DesktopRightTab.QUEUE -> DesktopQueuePane(
                        queue = playbackState.queue,
                        currentIndex = playbackState.currentIndex,
                        accent = accent,
                        fgPrimary = fgPrimary,
                        fgSecondary = fgSecondary,
                        onSkipToIndex = onSkipToQueueIndex,
                        onMoveItem = onMoveQueueItem,
                        onRemoveItem = onRemoveFromQueue,
                        onMoreClick = onMoreClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopLyricsPane(
    lyrics: LyricsData?,
    positionMs: Long,
    accent: Color,
    fgPrimary: Color,
    fgSecondary: Color,
    onSeekTo: (Long) -> Unit,
    onImportLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lines = lyrics?.lines.orEmpty()
    if (lines.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Icon(
                    imageVector = MikaIcons.Lyrics,
                    contentDescription = null,
                    tint = fgSecondary.copy(alpha = 0.6f),
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = "No lyrics found for this track",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = fgPrimary,
                    textAlign = TextAlign.Center
                )
                Surface(
                    onClick = onImportLyrics,
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("desktop_expanded_import_lyrics")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Import .LRC Lyrics",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                    }
                }
            }
        }
        return
    }

    val isSynced = lyrics?.isSynced == true
    val activeIdx = remember(lines, positionMs, isSynced) {
        if (!isSynced) -1 else lines.indexOfLast { it.timestampMs <= positionMs + 120L }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && activeIdx < lines.size) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .testTag("desktop_expanded_lyrics_list"),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(lines) { index, line ->
            val isActive = index == activeIdx
            val textColor = when {
                !isSynced -> fgPrimary.copy(alpha = 0.90f)
                isActive -> accent
                index < activeIdx -> fgSecondary.copy(alpha = 0.60f)
                else -> fgPrimary.copy(alpha = 0.72f)
            }
            Text(
                text = line.text.ifBlank { "♪" },
                style = if (isActive) {
                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp)
                } else {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, fontSize = 18.sp)
                },
                color = textColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = isSynced) { onSeekTo(line.timestampMs) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun DesktopQueuePane(
    queue: List<Song>,
    currentIndex: Int,
    accent: Color,
    fgPrimary: Color,
    fgSecondary: Color,
    onSkipToIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onMoreClick: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex) {
        if (currentIndex in queue.indices) {
            listState.animateScrollToItem((currentIndex - 1).coerceAtLeast(0))
        }
    }

    if (queue.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = "Queue is empty",
                style = MaterialTheme.typography.bodyMedium,
                color = fgSecondary
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .testTag("desktop_expanded_queue_list"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        itemsIndexed(
            items = queue,
            key = { index, s -> "${s.id}_${index}" }
        ) { index, item ->
            val isCurrent = index == currentIndex
            var rowMenuOpen by remember { mutableStateOf(false) }
            val tagText = item.genre.takeIf { it.isNotBlank() }
                ?: item.folderName.takeIf { it.isNotBlank() }
                ?: "Track"

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isCurrent) {
                    accent.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f)
                },
                border = if (isCurrent) {
                    BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                } else {
                    BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSkipToIndex(index) }
                    .testTag("desktop_queue_item_$index")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TrackArtwork(
                        song = item,
                        cornerRadius = 10.dp,
                        isCurrentTrack = isCurrent,
                        bitmapSizePx = 128,
                        modifier = Modifier.size(44.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (isCurrent) accent else fgPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isCurrent) accent.copy(alpha = 0.18f) else fgSecondary.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "# $tagText",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (isCurrent) accent else fgSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = Formatters.formatDuration(item.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = fgSecondary,
                                maxLines = 1
                            )
                        }
                    }

                    // Reorder handle (tap cycles up / overflow lets precise move or remove)
                    IconButton(
                        onClick = {
                            if (index > 0) {
                                onMoveItem(index, index - 1)
                            } else if (index + 1 < queue.size) {
                                onMoveItem(index, index + 1)
                            }
                        },
                        modifier = Modifier.testTag("desktop_queue_reorder_$index")
                    ) {
                        Icon(
                            imageVector = MikaIcons.DragHandle,
                            contentDescription = "Reorder track in queue",
                            tint = fgSecondary.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { rowMenuOpen = true },
                            modifier = Modifier.testTag("desktop_queue_more_$index")
                        ) {
                            Icon(
                                imageVector = MikaIcons.MoreVert,
                                contentDescription = "Queue track options",
                                tint = fgSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = rowMenuOpen,
                            onDismissRequest = { rowMenuOpen = false }
                        ) {
                            if (index > 0) {
                                DropdownMenuItem(
                                    text = { Text("Move Up") },
                                    onClick = {
                                        rowMenuOpen = false
                                        onMoveItem(index, index - 1)
                                    }
                                )
                            }
                            if (index + 1 < queue.size) {
                                DropdownMenuItem(
                                    text = { Text("Move Down") },
                                    onClick = {
                                        rowMenuOpen = false
                                        onMoveItem(index, index + 1)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Track Actions") },
                                leadingIcon = { Icon(MikaIcons.InfoCircle, contentDescription = null) },
                                onClick = {
                                    rowMenuOpen = false
                                    onMoreClick(item)
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Remove from Queue") },
                                leadingIcon = { Icon(MikaIcons.Trash, contentDescription = null) },
                                onClick = {
                                    rowMenuOpen = false
                                    onRemoveItem(index)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
