package dev.sagor.mika.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.media.LyricsParser
import dev.sagor.mika.model.LyricsAnimationEffect
import dev.sagor.mika.model.LyricsBaseStyle
import dev.sagor.mika.model.LyricsData
import dev.sagor.mika.model.LyricsViewStyleConfig
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.ui.components.KaraokeLyricsText
import dev.sagor.mika.ui.components.LyricsInterludeDots
import dev.sagor.mika.ui.components.MikaIconTooltip
import dev.sagor.mika.ui.components.MikaSleekSlider
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.components.lyricsSoftEdge
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.flow.StateFlow

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LyricsScreen(
    playbackState: PlaybackUiState,
    lyrics: LyricsData?,
    progressFlow: StateFlow<PlaybackProgressState>,
    artworkAccentPair: Pair<Color, Color>?,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onImportLyrics: () -> Unit,
    onSaveCustomLyrics: (String) -> Unit,
    onClearCustomLyrics: () -> Unit,
    onOpenPlayer: () -> Unit,
    lyricsViewConfig: LyricsViewStyleConfig = LyricsViewStyleConfig()
) {
    val song = playbackState.currentSong
    val progress by progressFlow.collectAsStateWithLifecycle()
    val accent = MaterialTheme.colorScheme.primary
    val secondaryAccent = LocalMikaColors.current.accentSecondary
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current

    var fontSizeSp by remember { mutableFloatStateOf(20f) }
    var centeredAlign by remember { mutableStateOf(true) }
    var autoScrollEnabled by remember { mutableStateOf(true) }
    var karaokeEnabled by remember { mutableStateOf(true) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var showRevertConfirm by remember { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val currentLineIndex by remember(lyrics, progress.positionMs) {
        derivedStateOf {
            if (lyrics == null || !lyrics.isSynced || lyrics.lines.isEmpty()) -1
            else lyrics.lines.indexOfLast { it.timestampMs <= progress.positionMs }
        }
    }

    val useSeekGlide = lyricsViewConfig.isEffectActive(LyricsAnimationEffect.SEEK_GLIDE)
    LaunchedEffect(currentLineIndex, autoScrollEnabled, useSeekGlide) {
        if (autoScrollEnabled && currentLineIndex >= 0) {
            val targetIdx = (currentLineIndex - 2).coerceAtLeast(0)
            if (useSeekGlide) {
                listState.animateScrollToItem(targetIdx)
            } else {
                listState.scrollToItem(targetIdx)
            }
        }
    }

    if (showEditorDialog && song != null) {
        val initialText = remember(lyrics, song.id) {
            lyrics?.lines?.joinToString("\n") { line ->
                if (lyrics.isSynced && line.timestampMs > 0L) {
                    "${LyricsParser.formatLrcTimestamp(line.timestampMs)}${line.text}"
                } else {
                    line.text
                }
            }.orEmpty()
        }
        dev.sagor.mika.ui.components.LyricsEditorDialog(
            song = song,
            initialText = initialText,
            currentPositionMs = progress.positionMs,
            isPlaying = playbackState.isPlaying,
            onTogglePlayPause = onTogglePlayPause,
            onSeekTo = onSeekTo,
            onSave = onSaveCustomLyrics,
            onDismiss = { showEditorDialog = false }
        )
    }

    if (showRevertConfirm) {
        AlertDialog(
            onDismissRequest = { showRevertConfirm = false },
            title = { Text("Revert Saved Lyrics?", fontWeight = FontWeight.Bold) },
            text = { Text("Remove custom saved lyrics for this track and fall back to embedded audio tags or local .lrc file.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRevertConfirm = false
                        onClearCustomLyrics()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Revert", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevertConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val bgStart = (artworkAccentPair?.first ?: accent).copy(alpha = 0.22f)
    val bgEnd = (artworkAccentPair?.second ?: secondaryAccent).copy(alpha = 0.10f)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            bgStart,
                            bgEnd,
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("lyrics_screen")
        ) {
            // Enhanced Frosted Glass Top Track Header
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = LocalMikaColors.current.glassSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, LocalMikaColors.current.glassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MikaTooltipIconButton(
                        description = "Back",
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("lyrics_back_button")
                    ) {
                        Icon(MikaIcons.ArrowLeft, contentDescription = "Back", modifier = Modifier.size(22.dp))
                    }
                    if (song != null) {
                        TrackArtwork(
                            song = song,
                            cornerRadius = 12.dp,
                            bitmapSizePx = 144,
                            modifier = Modifier.size(46.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = song.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (lyrics != null && lyrics.sourceLabel.isNotBlank()) {
                                val hasEnhancedWords = remember(lyrics) {
                                    lyrics.lines.any { it.words.isNotEmpty() }
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = accent.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = if (hasEnhancedWords) "${lyrics.sourceLabel} · Word Sync" else lyrics.sourceLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                        MikaTooltipIconButton(
                            description = "Open player",
                            onClick = onOpenPlayer,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(MikaIcons.Disc, contentDescription = "Open player", modifier = Modifier.size(22.dp))
                        }
                    } else {
                        Text(
                            text = "Lyrics Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Studio Controls Toolbar
            if (song != null) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            ) {
                                MikaTooltipIconButton(
                                    description = "Decrease font size",
                                    onClick = { fontSizeSp = (fontSizeSp - 2f).coerceAtLeast(15f) },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(MikaIcons.Remove, contentDescription = "Decrease font size", modifier = Modifier.size(18.dp))
                                }
                                Text(
                                    text = "${fontSizeSp.toInt()}sp",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                MikaTooltipIconButton(
                                    description = "Increase font size",
                                    onClick = { fontSizeSp = (fontSizeSp + 2f).coerceAtMost(28f) },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(MikaIcons.Add, contentDescription = "Increase font size", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    item {
                        FilterChip(
                            selected = centeredAlign,
                            onClick = { centeredAlign = !centeredAlign },
                            label = { Text(if (centeredAlign) "Centered" else "Left Align", fontWeight = FontWeight.Bold) }
                        )
                    }

                    if (lyrics?.isSynced == true) {
                        item {
                            FilterChip(
                                selected = karaokeEnabled,
                                onClick = { karaokeEnabled = !karaokeEnabled },
                                label = { Text("Karaoke", fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("lyrics_karaoke_toggle")
                            )
                        }
                        item {
                            FilterChip(
                                selected = autoScrollEnabled,
                                onClick = { autoScrollEnabled = !autoScrollEnabled },
                                label = { Text("Auto-Sync", fontWeight = FontWeight.Bold) }
                            )
                        }
                    }

                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showEditorDialog = true },
                            leadingIcon = { Icon(MikaIcons.Edit, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Edit Lyrics", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("lyrics_edit_button")
                        )
                    }

                    item {
                        FilterChip(
                            selected = false,
                            onClick = onImportLyrics,
                            leadingIcon = { Icon(MikaIcons.BackupDownload, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Import .lrc", fontWeight = FontWeight.Bold) }
                        )
                    }

                    if (lyrics != null && lyrics.lines.isNotEmpty()) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    val allText = lyrics.lines.joinToString("\n") { it.text }
                                    clipboard.setText(AnnotatedString(allText))
                                    copiedNotice = "Copied all lyrics"
                                },
                                leadingIcon = { Icon(MikaIcons.Copy, null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Copy All", fontWeight = FontWeight.Bold) }
                            )
                        }
                    }

                    if (lyrics?.sourceLabel == "Saved Lyrics") {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showRevertConfirm = true },
                                leadingIcon = { Icon(MikaIcons.Restore, null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Revert", fontWeight = FontWeight.Bold) }
                            )
                        }
                    }
                }
            }

            copiedNotice?.let { msg ->
                LaunchedEffect(msg) {
                    kotlinx.coroutines.delay(1800)
                    copiedNotice = null
                }
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                )
            }

            // Main Lyrics Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    song == null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(MikaIcons.Lyrics, null, tint = accent, modifier = Modifier.size(54.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("No Track Playing", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Play a track to open Lyrics Studio.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    lyrics == null || lyrics.lines.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(MikaIcons.Lyrics, null, tint = accent, modifier = Modifier.size(36.dp))
                            }
                            Spacer(Modifier.height(16.dp))
                            Text("No Lyrics Yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Write, sync, or import a .lrc file.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { showEditorDialog = true }) {
                                    Icon(MikaIcons.Edit, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Write / Paste", fontWeight = FontWeight.Bold)
                                }
                                FilledTonalButton(onClick = onImportLyrics) {
                                    Icon(MikaIcons.BackupDownload, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Import .lrc", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    else -> {
                        val intensity = lyricsViewConfig.intensityFactor()
                        val useLineReveal = lyricsViewConfig.isEffectActive(LyricsAnimationEffect.LINE_REVEAL)
                        val useAccentTint = lyricsViewConfig.isEffectActive(LyricsAnimationEffect.ACCENT_TINT)
                        val useGlow = lyricsViewConfig.isEffectActive(LyricsAnimationEffect.GLOW)
                        val useWordBump = lyricsViewConfig.isEffectActive(LyricsAnimationEffect.WORD_BUMP)
                        val useShimmer = lyricsViewConfig.isEffectActive(LyricsAnimationEffect.SHIMMER)
                        val useSoftEdge = lyricsViewConfig.isEffectActive(LyricsAnimationEffect.SOFT_EDGE)
                        val useFullLineSweep = lyricsViewConfig.isEffectActive(LyricsAnimationEffect.FULL_LINE_SWEEP)
                        val useFocalScale = lyricsViewConfig.isEffectActive(LyricsAnimationEffect.FOCAL_SCALE)
                        val useDepthBlur = lyricsViewConfig.isEffectActive(LyricsAnimationEffect.DEPTH_BLUR)
                        val useSpringPop = lyricsViewConfig.isEffectActive(LyricsAnimationEffect.SPRING_POP)
                        val useInterludeDots = lyricsViewConfig.isEffectActive(LyricsAnimationEffect.INTERLUDE_DOTS)
                        val isStatic = lyricsViewConfig.baseStyle == LyricsBaseStyle.OFF
                        val activeTextColor = if (useAccentTint) accent else MaterialTheme.colorScheme.onBackground

                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(lyrics.lines, key = { idx, line -> "${idx}_${line.timestampMs}" }) { index, line ->
                                val isActive = lyrics.isSynced && index == currentLineIndex
                                val distance = if (lyrics.isSynced && currentLineIndex >= 0) {
                                    kotlin.math.abs(index - currentLineIndex)
                                } else 0
                                val targetColor by animateColorAsState(
                                    targetValue = when {
                                        isActive -> activeTextColor
                                        lyrics.isSynced -> MaterialTheme.colorScheme.onBackground.copy(
                                            alpha = (0.52f - distance.coerceAtMost(4) * 0.06f).coerceAtLeast(0.24f)
                                        )
                                        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f)
                                    },
                                    animationSpec = tween(if (isStatic) 0 else if (useLineReveal) 240 else 100),
                                    label = "lyrics_line_color"
                                )
                                val targetScale = when {
                                    !lyrics.isSynced || !useFocalScale -> 1f
                                    isActive -> 1f + 0.055f * intensity
                                    else -> (1f - (distance.coerceAtMost(3) * 0.025f)).coerceAtLeast(0.90f)
                                }
                                val animatedScale by animateFloatAsState(
                                    targetValue = targetScale,
                                    animationSpec = if (useSpringPop && !isStatic) {
                                        spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
                                    } else {
                                        tween(if (isStatic) 0 else 180)
                                    },
                                    label = "lyrics_line_scale"
                                )
                                val blurDp = if (useDepthBlur && lyrics.isSynced && !isActive && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                    ((distance.coerceAtMost(4) * 0.9f) * intensity).dp
                                } else 0.dp
                                val isInstrumentalGap = isActive && line.text.trim().isEmpty()

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            scaleX = animatedScale
                                            scaleY = animatedScale
                                            alpha = if (useLineReveal && !isActive && lyrics.isSynced) {
                                                (0.92f - distance.coerceAtMost(4) * 0.08f).coerceAtLeast(0.45f)
                                            } else 1f
                                        }
                                        .then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isActive && useAccentTint) accent.copy(alpha = 0.14f) else Color.Transparent
                                        )
                                        .combinedClickable(
                                            onClick = {
                                                if (lyrics.isSynced && line.timestampMs >= 0L) {
                                                    onSeekTo(line.timestampMs)
                                                }
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                clipboard.setText(AnnotatedString(line.text))
                                                copiedNotice = "Copied line to clipboard"
                                            }
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .then(if (isActive && useSoftEdge) Modifier.lyricsSoftEdge(true) else Modifier)
                                ) {
                                    val lineStyle = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = if (isActive) (fontSizeSp + 2f).sp else fontSizeSp.sp,
                                        lineHeight = ((if (isActive) fontSizeSp + 2f else fontSizeSp) * 1.38f).sp,
                                        fontWeight = if (isActive || !lyrics.isSynced) FontWeight.Bold else FontWeight.Medium
                                    )
                                    val align = if (centeredAlign) TextAlign.Center else TextAlign.Start
                                    if (isInstrumentalGap && useInterludeDots) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                            contentAlignment = if (centeredAlign) Alignment.Center else Alignment.CenterStart
                                        ) {
                                            LyricsInterludeDots(color = activeTextColor)
                                        }
                                    } else if (isActive && karaokeEnabled && !isStatic) {
                                        val nextTs = lyrics.lines.getOrNull(index + 1)?.timestampMs
                                        KaraokeLyricsText(
                                            line = line,
                                            nextLineTimestampMs = nextTs,
                                            positionMs = progress.positionMs,
                                            activeColor = activeTextColor,
                                            upcomingColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.50f),
                                            style = lineStyle,
                                            textAlign = align,
                                            enableGlow = useGlow,
                                            enableWordBump = useWordBump,
                                            enableShimmer = useShimmer,
                                            enableFullLineSweep = useFullLineSweep,
                                            intensity = intensity,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("lyrics_active_karaoke_line")
                                        )
                                    } else {
                                        Text(
                                            text = line.text,
                                            style = lineStyle,
                                            color = targetColor,
                                            textAlign = align,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                                // Show interlude dots between active line and a long gap to the next line.
                                if (isActive && useInterludeDots && lyrics.isSynced) {
                                    val nextTs = lyrics.lines.getOrNull(index + 1)?.timestampMs
                                    if (nextTs != null && nextTs - progress.positionMs > 4_000L && progress.positionMs - line.timestampMs > 2_500L) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                            contentAlignment = if (centeredAlign) Alignment.Center else Alignment.CenterStart
                                        ) {
                                            LyricsInterludeDots(color = activeTextColor)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Docked Frosted Glass Player Transport (never covered by MiniPlayer)
            if (song != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LocalMikaColors.current.surfaceElevated.copy(alpha = 0.94f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LocalMikaColors.current.glassBorder),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    val safeDuration = progress.durationMs.coerceAtLeast(1L)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MikaSleekSlider(
                            value = progress.positionMs.toFloat().coerceIn(0f, safeDuration.toFloat()),
                            onValueChange = { onSeekTo(it.toLong()) },
                            valueRange = 0f..safeDuration.toFloat(),
                            accentColor = accent,
                            secondaryColor = secondaryAccent,
                            trackHeight = 5.dp,
                            thumbRadius = 7.dp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = Formatters.formatDuration(progress.positionMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                MikaTooltipIconButton(description = "Previous", onClick = onSkipPrevious, modifier = Modifier.size(48.dp)) {
                                    Icon(MikaIcons.PreviousBold, contentDescription = "Previous", modifier = Modifier.size(24.dp))
                                }
                                MikaIconTooltip(description = if (playbackState.isPlaying) "Pause" else "Play") {
                                    Surface(
                                        onClick = onTogglePlayPause,
                                        shape = CircleShape,
                                        color = accent,
                                        modifier = Modifier.size(50.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (playbackState.isPlaying) MikaIcons.PauseBold else MikaIcons.PlayBold,
                                                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                                tint = Color.White,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                                MikaTooltipIconButton(description = "Next", onClick = onSkipNext, modifier = Modifier.size(48.dp)) {
                                    Icon(MikaIcons.NextBold, contentDescription = "Next", modifier = Modifier.size(24.dp))
                                }
                            }
                            Text(
                                text = Formatters.formatDuration(progress.durationMs),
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
