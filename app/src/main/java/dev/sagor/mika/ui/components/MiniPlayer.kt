package dev.sagor.mika.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.model.MicroMiniPlayerPosition
import dev.sagor.mika.model.MicroMiniPlayerStyle
import dev.sagor.mika.model.MiniPlayerConfig
import dev.sagor.mika.model.MiniPlayerStyle
import dev.sagor.mika.model.PlaybackIconStyle
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.ui.theme.rememberIsAppForeground
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

@Composable
fun MiniPlayer(
    playbackState: PlaybackUiState,
    progressFlow: StateFlow<PlaybackProgressState>,
    artworkAccentPair: Pair<Color, Color>?,
    onOpenFullPlayer: () -> Unit,
    onDragExpansionDelta: (Float) -> Unit,
    onDragExpansionEnd: (Float) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit = {},
    onToggleFavorite: (Long) -> Unit = {},
    miniPlayerConfig: MiniPlayerConfig = MiniPlayerConfig(),
    playbackIconStyle: PlaybackIconStyle = PlaybackIconStyle.NORMAL,
    applyNavigationBarsPadding: Boolean = true,
    forceTrackColors: Boolean = false,
    modifier: Modifier = Modifier
) {
    val song = playbackState.currentSong ?: return
    val mikaColors = LocalMikaColors.current

    if (miniPlayerConfig.enableMicroMiniPlayer) {
        MicroMiniPlayer(
            song = song,
            isPlaying = playbackState.isPlaying,
            progressFlow = progressFlow,
            microStyle = miniPlayerConfig.microStyle,
            microPosition = miniPlayerConfig.microPosition,
            showProgressIndicator = miniPlayerConfig.showProgressIndicator,
            swipeToChangeTrack = miniPlayerConfig.swipeToChangeTrack,
            playbackIconStyle = playbackIconStyle,
            artworkAccentPair = artworkAccentPair,
            applyNavigationBarsPadding = applyNavigationBarsPadding,
            forceTrackColors = forceTrackColors,
            onOpenFullPlayer = onOpenFullPlayer,
            onDragExpansionDelta = onDragExpansionDelta,
            onDragExpansionEnd = onDragExpansionEnd,
            onTogglePlayPause = onTogglePlayPause,
            onSkipNext = onSkipNext,
            onSkipPrevious = onSkipPrevious,
            onSeekTo = onSeekTo,
            modifier = modifier
        )
        return
    }

    val accent = if (forceTrackColors && artworkAccentPair != null) {
        artworkAccentPair.first
    } else {
        mikaColors.playerAccent
    }
    val secondaryAccent = if (forceTrackColors && artworkAccentPair != null) {
        artworkAccentPair.second
    } else {
        mikaColors.playerAccentSecondary
    }
    val transportIcons = MikaIcons.transportIcons(playbackIconStyle)
    val haptic = LocalHapticFeedback.current

    val latestDragDelta by rememberUpdatedState(onDragExpansionDelta)
    val latestDragEnd by rememberUpdatedState(onDragExpansionEnd)
    val latestNext by rememberUpdatedState(onSkipNext)
    val latestPrev by rememberUpdatedState(onSkipPrevious)
    val latestSeekTo by rememberUpdatedState(onSeekTo)
    val latestSwipeToSkip by rememberUpdatedState(miniPlayerConfig.swipeToChangeTrack)
    val latestProgressFlow by rememberUpdatedState(progressFlow)
    val latestFallbackDurationMs by rememberUpdatedState(song.durationMs)

    var isScrubbing by remember(song.id) { mutableStateOf(false) }
    var scrubFraction by remember(song.id) { mutableFloatStateOf(0f) }
    var scrubTotalDurationMs by remember(song.id) { mutableLongStateOf(song.durationMs) }

    val backgroundBrush = remember(
        forceTrackColors,
        artworkAccentPair,
        mikaColors.surfaceElevated,
        mikaColors.applyGradientToMiniPlayer,
        miniPlayerConfig.style,
        accent,
        secondaryAccent
    ) {
        when {
            forceTrackColors && artworkAccentPair != null -> {
                Brush.linearGradient(
                    colors = listOf(
                        lerp(mikaColors.surfaceElevated, artworkAccentPair.first, 0.34f),
                        lerp(mikaColors.surfaceElevated, artworkAccentPair.second, 0.26f)
                    )
                )
            }
            mikaColors.applyGradientToMiniPlayer || miniPlayerConfig.style == MiniPlayerStyle.FLOATING_PILL || miniPlayerConfig.style == MiniPlayerStyle.VINYL_SPIN -> {
                mikaColors.surfaceBrush(
                    baseColor = mikaColors.surfaceElevated,
                    overrideStart = artworkAccentPair?.first ?: accent.copy(alpha = 0.28f),
                    overrideEnd = artworkAccentPair?.second ?: secondaryAccent.copy(alpha = 0.20f),
                    alphaScale = if (miniPlayerConfig.style == MiniPlayerStyle.MINIMAL) 0.55f else 0.88f
                )
            }
            else -> {
                Brush.linearGradient(listOf(mikaColors.surfaceElevated, mikaColors.surfaceElevated))
            }
        }
    }

    val bannerOverlayBrush = remember(mikaColors.surfaceElevated) {
        Brush.horizontalGradient(
            listOf(
                mikaColors.surfaceElevated.copy(alpha = 0.72f),
                mikaColors.surfaceElevated.copy(alpha = 0.52f),
                mikaColors.surfaceElevated.copy(alpha = 0.80f)
            )
        )
    }

    val floatingProgressBrush = remember(accent, secondaryAccent) {
        Brush.horizontalGradient(listOf(accent, secondaryAccent))
    }

    val outerShape = remember(miniPlayerConfig.style, miniPlayerConfig.cornerRadiusDp) {
        when (miniPlayerConfig.style) {
            MiniPlayerStyle.FLOATING_PILL -> RoundedCornerShape(32.dp)
            MiniPlayerStyle.MINIMAL -> RoundedCornerShape(14.dp)
            else -> RoundedCornerShape(
                topStart = miniPlayerConfig.cornerRadiusDp.dp,
                topEnd = miniPlayerConfig.cornerRadiusDp.dp,
                bottomStart = if (miniPlayerConfig.style == MiniPlayerStyle.CLASSIC) 0.dp else 18.dp,
                bottomEnd = if (miniPlayerConfig.style == MiniPlayerStyle.CLASSIC) 0.dp else 18.dp
            )
        }
    }

    val outerHorizontalPadding = when (miniPlayerConfig.style) {
        MiniPlayerStyle.FLOATING_PILL,
        MiniPlayerStyle.ARTWORK_BANNER,
        MiniPlayerStyle.VINYL_SPIN -> 10.dp
        MiniPlayerStyle.MINIMAL -> 12.dp
        MiniPlayerStyle.CLASSIC -> 0.dp
    }

    val isForeground = rememberIsAppForeground()
    val isVinylStyle = miniPlayerConfig.style == MiniPlayerStyle.VINYL_SPIN
    val vinylSpinAngle = if (isVinylStyle && playbackState.isPlaying && isForeground) {
        val infinite = rememberInfiniteTransition(label = "mini_vinyl_spin")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "mini_vinyl_angle"
        ).value
    } else 0f

    val artworkSize = (miniPlayerConfig.artworkSizeDp + if (miniPlayerConfig.compactHeight) -6 else 4)
        .coerceIn(46, 68).dp
    val artworkRadius = if (isVinylStyle) artworkSize / 2 else miniPlayerConfig.artworkCornerDp.dp
    val verticalPad = if (miniPlayerConfig.compactHeight) 7.dp else 12.dp

    val borderStroke = when {
        isScrubbing -> BorderStroke(1.5.dp, accent)
        forceTrackColors && artworkAccentPair != null -> BorderStroke(1.dp, artworkAccentPair.first.copy(alpha = 0.45f))
        miniPlayerConfig.style == MiniPlayerStyle.FLOATING_PILL -> BorderStroke(1.dp, accent.copy(alpha = 0.30f))
        else -> BorderStroke(1.dp, mikaColors.glassBorder)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (outerHorizontalPadding > 0.dp) {
                    Modifier.padding(horizontal = outerHorizontalPadding, vertical = 4.dp)
                } else Modifier
            )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(outerShape)
                .pointerInput(song.id) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val touchSlop = viewConfiguration.touchSlop
                        var totalX = 0f
                        var totalY = 0f
                        var axisLocked = 0 // 1 = horizontal, 2 = vertical
                        var scrubMode = false
                        val currentProgress = latestProgressFlow.value
                        val totalDurMs = currentProgress.durationMs.takeIf { it > 0L } ?: latestFallbackDurationMs
                        val startFraction = if (totalDurMs > 0L) {
                            (currentProgress.positionMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)

                        var currentPos = down.position
                        var releasedEarly = false
                        try {
                            val timedOut = withTimeoutOrNull(300L) {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                                    if (!change.pressed) {
                                        releasedEarly = true
                                        break
                                    }
                                    val d = change.position - down.position
                                    if (abs(d.x) > touchSlop || abs(d.y) > touchSlop) {
                                        currentPos = change.position
                                        totalX = d.x
                                        totalY = d.y
                                        axisLocked = if (abs(totalX) > abs(totalY) * 1.25f) 1 else 2
                                        break
                                    }
                                }
                            } == null

                            if (releasedEarly) return@awaitEachGesture

                            if (timedOut && totalDurMs > 0L) {
                                scrubMode = true
                                scrubTotalDurationMs = totalDurMs
                                isScrubbing = true
                                scrubFraction = startFraction
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                                if (!change.pressed) {
                                    if (scrubMode) {
                                        change.consume()
                                        if (abs(totalX) > 3f && totalDurMs > 0L) {
                                            val seekMs = (scrubFraction * totalDurMs).toLong()
                                                .coerceIn(0L, totalDurMs)
                                            latestSeekTo(seekMs)
                                        }
                                    } else if (axisLocked == 1 && latestSwipeToSkip) {
                                        if (totalX < -72f) latestNext()
                                        else if (totalX > 72f) latestPrev()
                                    } else if (axisLocked == 2) {
                                        val rawVy = velocityTracker.calculateVelocity().y
                                        val effectiveVy = when {
                                            totalY < -24f && rawVy > -320f -> -320f
                                            totalY > 24f && rawVy < 320f -> 320f
                                            else -> rawVy
                                        }
                                        latestDragEnd(effectiveVy)
                                    }
                                    break
                                }

                                val delta = change.position - currentPos
                                currentPos = change.position
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                totalX += delta.x
                                totalY += delta.y

                                if (scrubMode) {
                                    change.consume()
                                    val widthPx = size.width.toFloat().coerceAtLeast(200f)
                                    scrubFraction = (startFraction + totalX / widthPx).coerceIn(0f, 1f)
                                } else {
                                    if (axisLocked == 0 && (abs(totalX) > touchSlop || abs(totalY) > touchSlop)) {
                                        axisLocked = if (abs(totalX) > abs(totalY) * 1.3f) 1 else 2
                                    }
                                    if (axisLocked == 2) {
                                        change.consume()
                                        latestDragDelta(delta.y * 2.4f)
                                    } else if (axisLocked == 1 && latestSwipeToSkip) {
                                        change.consume()
                                    }
                                }
                            }
                        } finally {
                            isScrubbing = false
                        }
                    }
                }
                .clickable(onClick = onOpenFullPlayer)
                .testTag("mini_player"),
            shape = outerShape,
            border = borderStroke,
            tonalElevation = 8.dp,
            shadowElevation = 14.dp,
            color = Color.Transparent
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(backgroundBrush)
            ) {
                if (miniPlayerConfig.style == MiniPlayerStyle.ARTWORK_BANNER) {
                    TrackArtwork(
                        song = song,
                        cornerRadius = 0.dp,
                        bitmapSizePx = 256,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.28f)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(bannerOverlayBrush)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (applyNavigationBarsPadding) Modifier.navigationBarsPadding() else Modifier)
                ) {
                    if (miniPlayerConfig.style == MiniPlayerStyle.MINIMAL && (miniPlayerConfig.showProgressIndicator || isScrubbing)) {
                        MiniPlayerMinimalLinearProgress(
                            progressFlow = progressFlow,
                            fallbackDurationMs = song.durationMs,
                            isScrubbing = isScrubbing,
                            scrubFraction = scrubFraction,
                            accent = accent
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 10.dp, top = verticalPad, bottom = verticalPad),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedContent(
                            targetState = song,
                            contentKey = { it.id },
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "mini_art"
                        ) { activeSong ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(artworkSize)
                                    .then(
                                        if (isVinylStyle) {
                                            Modifier
                                                .clip(CircleShape)
                                                .border(2.dp, accent.copy(alpha = 0.65f), CircleShape)
                                                .graphicsLayer { rotationZ = vinylSpinAngle }
                                        } else {
                                            Modifier
                                                .clip(RoundedCornerShape(artworkRadius))
                                                .border(1.dp, mikaColors.glassBorder, RoundedCornerShape(artworkRadius))
                                        }
                                    )
                            ) {
                                TrackArtwork(
                                    song = activeSong,
                                    cornerRadius = artworkRadius,
                                    bitmapSizePx = 192,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isVinylStyle) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(mikaColors.surfaceElevated)
                                            .border(1.5.dp, accent, CircleShape)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isScrubbing && scrubTotalDurationMs > 0L) {
                                val scrubPosMs = (scrubFraction * scrubTotalDurationMs).toLong()
                                Text(
                                    text = "Seek · ${Formatters.formatDuration(scrubPosMs)} / ${Formatters.formatDuration(scrubTotalDurationMs)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("mini_player_scrub_indicator")
                                )
                            } else if (miniPlayerConfig.showArtist) {
                                Text(
                                    text = song.artist.ifBlank { "Unknown Artist" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        if (miniPlayerConfig.showFavorite || miniPlayerConfig.style == MiniPlayerStyle.MINIMAL) {
                            MikaTooltipIconButton(
                                description = if (song.isFavorite) "Remove favorite" else "Add favorite",
                                onClick = { onToggleFavorite(song.id) },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("mini_player_favorite")
                            ) {
                                Icon(
                                    imageVector = if (song.isFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                                    contentDescription = if (song.isFavorite) "Remove favorite" else "Add favorite",
                                    tint = if (song.isFavorite) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(mikaScaledIcon(22.dp))
                                )
                            }
                        }

                        if (miniPlayerConfig.showPrevNext && miniPlayerConfig.style != MiniPlayerStyle.MINIMAL) {
                            MikaTooltipIconButton(
                                description = "Previous track",
                                onClick = onSkipPrevious,
                                modifier = Modifier
                                    .size(46.dp)
                                    .testTag("mini_player_prev")
                            ) {
                                Icon(
                                    imageVector = transportIcons.previous,
                                    contentDescription = "Previous track",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(mikaScaledIcon(24.dp))
                                )
                            }
                        }

                        MiniPlayerPlayButton(
                            isPlaying = playbackState.isPlaying,
                            progressFlow = progressFlow,
                            fallbackDurationMs = song.durationMs,
                            isScrubbing = isScrubbing,
                            scrubFraction = scrubFraction,
                            showRing = (miniPlayerConfig.showProgressIndicator || isScrubbing) &&
                                miniPlayerConfig.style != MiniPlayerStyle.MINIMAL &&
                                miniPlayerConfig.style != MiniPlayerStyle.FLOATING_PILL,
                            accentColor = accent,
                            playIcon = transportIcons.play,
                            pauseIcon = transportIcons.pause,
                            onTogglePlayPause = onTogglePlayPause
                        )

                        if (miniPlayerConfig.showPrevNext && miniPlayerConfig.style != MiniPlayerStyle.MINIMAL) {
                            MikaTooltipIconButton(
                                description = "Next track",
                                onClick = onSkipNext,
                                modifier = Modifier
                                    .size(46.dp)
                                    .testTag("mini_player_next")
                            ) {
                                Icon(
                                    imageVector = transportIcons.next,
                                    contentDescription = "Next track",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(mikaScaledIcon(24.dp))
                                )
                            }
                        }
                    }

                    if ((miniPlayerConfig.style == MiniPlayerStyle.FLOATING_PILL && miniPlayerConfig.showProgressIndicator) ||
                        (isScrubbing && miniPlayerConfig.style != MiniPlayerStyle.MINIMAL)
                    ) {
                        MiniPlayerFloatingBarProgress(
                            progressFlow = progressFlow,
                            fallbackDurationMs = song.durationMs,
                            isScrubbing = isScrubbing,
                            scrubFraction = scrubFraction,
                            progressBrush = floatingProgressBrush
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberLiveProgressFraction(
    progressFlow: StateFlow<PlaybackProgressState>,
    fallbackDurationMs: Long,
    isScrubbing: Boolean,
    scrubFraction: Float
): Float {
    if (isScrubbing) return scrubFraction
    val progressState by progressFlow.collectAsStateWithLifecycle()
    val totalDur = progressState.durationMs.takeIf { it > 0L } ?: fallbackDurationMs
    return if (totalDur > 0L) {
        (progressState.positionMs.toFloat() / totalDur.toFloat()).coerceIn(0f, 1f)
    } else 0f
}

@Composable
private fun MiniPlayerMinimalLinearProgress(
    progressFlow: StateFlow<PlaybackProgressState>,
    fallbackDurationMs: Long,
    isScrubbing: Boolean,
    scrubFraction: Float,
    accent: Color
) {
    val displayedProgress = rememberLiveProgressFraction(progressFlow, fallbackDurationMs, isScrubbing, scrubFraction)
    LinearProgressIndicator(
        progress = { displayedProgress },
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp),
        color = accent,
        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    )
}

@Composable
private fun MiniPlayerFloatingBarProgress(
    progressFlow: StateFlow<PlaybackProgressState>,
    fallbackDurationMs: Long,
    isScrubbing: Boolean,
    scrubFraction: Float,
    progressBrush: Brush
) {
    val displayedProgress = rememberLiveProgressFraction(progressFlow, fallbackDurationMs, isScrubbing, scrubFraction)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 5.dp)
            .height(3.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(displayedProgress)
                .height(3.dp)
                .clip(CircleShape)
                .background(progressBrush)
        )
    }
}

@Composable
private fun MiniPlayerCircularRing(
    progressFlow: StateFlow<PlaybackProgressState>,
    fallbackDurationMs: Long,
    isScrubbing: Boolean,
    scrubFraction: Float,
    size: androidx.compose.ui.unit.Dp,
    color: Color,
    trackColor: Color,
    strokeWidth: androidx.compose.ui.unit.Dp
) {
    val displayedProgress = rememberLiveProgressFraction(progressFlow, fallbackDurationMs, isScrubbing, scrubFraction)
    CircularProgressIndicator(
        progress = { displayedProgress },
        modifier = Modifier.size(size),
        color = color,
        trackColor = trackColor,
        strokeWidth = strokeWidth
    )
}

@Composable
private fun MiniPlayerPlayButton(
    isPlaying: Boolean,
    progressFlow: StateFlow<PlaybackProgressState>,
    fallbackDurationMs: Long,
    isScrubbing: Boolean,
    scrubFraction: Float,
    showRing: Boolean,
    accentColor: Color,
    playIcon: androidx.compose.ui.graphics.vector.ImageVector,
    pauseIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onTogglePlayPause: () -> Unit
) {
    MikaIconTooltip(description = if (isPlaying) "Pause" else "Play") {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .clickable(onClick = onTogglePlayPause)
                .testTag("mini_player_play_pause")
        ) {
            if (showRing) {
                MiniPlayerCircularRing(
                    progressFlow = progressFlow,
                    fallbackDurationMs = fallbackDurationMs,
                    isScrubbing = isScrubbing,
                    scrubFraction = scrubFraction,
                    size = 50.dp,
                    color = accentColor,
                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                    strokeWidth = 2.8.dp
                )
            }
            Icon(
                imageVector = if (isPlaying) pauseIcon else playIcon,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(mikaScaledIcon(30.dp))
            )
        }
    }
}

@Composable
fun MicroMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    progressFlow: StateFlow<PlaybackProgressState>,
    microStyle: MicroMiniPlayerStyle,
    microPosition: MicroMiniPlayerPosition = MicroMiniPlayerPosition.RIGHT,
    showProgressIndicator: Boolean,
    swipeToChangeTrack: Boolean,
    playbackIconStyle: PlaybackIconStyle,
    artworkAccentPair: Pair<Color, Color>?,
    applyNavigationBarsPadding: Boolean,
    forceTrackColors: Boolean,
    onOpenFullPlayer: () -> Unit,
    onDragExpansionDelta: (Float) -> Unit,
    onDragExpansionEnd: (Float) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val mikaColors = LocalMikaColors.current
    val accent = if (forceTrackColors && artworkAccentPair != null) {
        artworkAccentPair.first
    } else {
        mikaColors.playerAccent
    }
    val secondaryAccent = if (forceTrackColors && artworkAccentPair != null) {
        artworkAccentPair.second
    } else {
        mikaColors.playerAccentSecondary
    }
    val transportIcons = MikaIcons.transportIcons(playbackIconStyle)
    val haptic = LocalHapticFeedback.current

    val latestDragDelta by rememberUpdatedState(onDragExpansionDelta)
    val latestDragEnd by rememberUpdatedState(onDragExpansionEnd)
    val latestNext by rememberUpdatedState(onSkipNext)
    val latestPrev by rememberUpdatedState(onSkipPrevious)
    val latestSeekTo by rememberUpdatedState(onSeekTo)
    val latestSwipeToSkip by rememberUpdatedState(swipeToChangeTrack)
    val latestProgressFlow by rememberUpdatedState(progressFlow)
    val latestFallbackDurationMs by rememberUpdatedState(song.durationMs)

    var isScrubbing by remember(song.id) { mutableStateOf(false) }
    var scrubFraction by remember(song.id) { mutableFloatStateOf(0f) }
    var scrubTotalDurationMs by remember(song.id) { mutableLongStateOf(song.durationMs) }

    val isForeground = rememberIsAppForeground()
    val isVinyl = microStyle == MicroMiniPlayerStyle.VINYL_DISC
    val vinylSpinAngle = if (isVinyl && isPlaying && isForeground) {
        val infinite = rememberInfiniteTransition(label = "micro_vinyl_spin")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "micro_vinyl_angle"
        ).value
    } else 0f

    val gestureModifier = Modifier.pointerInput(song.id) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val touchSlop = viewConfiguration.touchSlop
            var totalX = 0f
            var totalY = 0f
            var axisLocked = 0
            var scrubMode = false
            val currentProgress = latestProgressFlow.value
            val totalDurMs = currentProgress.durationMs.takeIf { it > 0L } ?: latestFallbackDurationMs
            val startFraction = if (totalDurMs > 0L) {
                (currentProgress.positionMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            val velocityTracker = VelocityTracker()
            velocityTracker.addPosition(down.uptimeMillis, down.position)

            var currentPos = down.position
            var releasedEarly = false
            try {
                val timedOut = withTimeoutOrNull(300L) {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                        if (!change.pressed) {
                            releasedEarly = true
                            break
                        }
                        val d = change.position - down.position
                        if (abs(d.x) > touchSlop || abs(d.y) > touchSlop) {
                            currentPos = change.position
                            totalX = d.x
                            totalY = d.y
                            axisLocked = if (abs(totalX) > abs(totalY) * 1.25f) 1 else 2
                            break
                        }
                    }
                } == null

                if (releasedEarly) return@awaitEachGesture

                if (timedOut && totalDurMs > 0L) {
                    scrubMode = true
                    scrubTotalDurationMs = totalDurMs
                    isScrubbing = true
                    scrubFraction = startFraction
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                    if (!change.pressed) {
                        if (scrubMode) {
                            change.consume()
                            if (abs(totalX) > 3f && totalDurMs > 0L) {
                                val seekMs = (scrubFraction * totalDurMs).toLong()
                                    .coerceIn(0L, totalDurMs)
                                latestSeekTo(seekMs)
                            }
                        } else if (axisLocked == 1 && latestSwipeToSkip) {
                            if (totalX < -72f) latestNext()
                            else if (totalX > 72f) latestPrev()
                        } else if (axisLocked == 2) {
                            val rawVy = velocityTracker.calculateVelocity().y
                            val effectiveVy = when {
                                totalY < -24f && rawVy > -320f -> -320f
                                totalY > 24f && rawVy < 320f -> 320f
                                else -> rawVy
                            }
                            latestDragEnd(effectiveVy)
                        }
                        break
                    }

                    val delta = change.position - currentPos
                    currentPos = change.position
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    totalX += delta.x
                    totalY += delta.y

                    if (scrubMode) {
                        change.consume()
                        val dragRangePx = size.width.toFloat().coerceAtLeast(180f)
                        scrubFraction = (startFraction + totalX / dragRangePx).coerceIn(0f, 1f)
                    } else {
                        if (axisLocked == 0 && (abs(totalX) > touchSlop || abs(totalY) > touchSlop)) {
                            axisLocked = if (abs(totalX) > abs(totalY) * 1.3f) 1 else 2
                        }
                        if (axisLocked == 2) {
                            change.consume()
                            latestDragDelta(delta.y * 2.4f)
                        } else if (axisLocked == 1 && latestSwipeToSkip) {
                            change.consume()
                        }
                    }
                }
            } finally {
                isScrubbing = false
            }
        }
    }

    val containerBg = remember(
        forceTrackColors,
        artworkAccentPair,
        mikaColors.surfaceElevated,
        microStyle,
        accent,
        secondaryAccent
    ) {
        when {
            forceTrackColors && artworkAccentPair != null -> Brush.horizontalGradient(
                listOf(
                    lerp(mikaColors.surfaceElevated, artworkAccentPair.first, 0.34f),
                    lerp(mikaColors.surfaceElevated, artworkAccentPair.second, 0.28f)
                )
            )
            microStyle == MicroMiniPlayerStyle.AURORA_PILL -> Brush.horizontalGradient(
                listOf(
                    lerp(mikaColors.surfaceElevated, accent, 0.28f),
                    lerp(mikaColors.surfaceElevated, secondaryAccent, 0.24f)
                )
            )
            else -> Brush.linearGradient(listOf(mikaColors.surfaceElevated, mikaColors.surfaceElevated))
        }
    }

    val dockAlignment = when (microPosition) {
        MicroMiniPlayerPosition.LEFT -> Alignment.CenterStart
        MicroMiniPlayerPosition.CENTER -> Alignment.Center
        MicroMiniPlayerPosition.RIGHT -> Alignment.CenterEnd
    }

    val columnHorizontalAlignment = when (microPosition) {
        MicroMiniPlayerPosition.LEFT -> Alignment.Start
        MicroMiniPlayerPosition.CENTER -> Alignment.CenterHorizontally
        MicroMiniPlayerPosition.RIGHT -> Alignment.End
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyNavigationBarsPadding) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = dockAlignment
    ) {
        Column(
            horizontalAlignment = columnHorizontalAlignment,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimatedVisibility(visible = isScrubbing && scrubTotalDurationMs > 0L) {
                val scrubMs = (scrubFraction * scrubTotalDurationMs).toLong()
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier.testTag("micro_mini_player_scrub_badge")
                ) {
                    Text(
                        text = "${Formatters.formatDuration(scrubMs)} / ${Formatters.formatDuration(scrubTotalDurationMs)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (microStyle == MicroMiniPlayerStyle.ORB_DOCK) {
                Row(
                    modifier = gestureModifier
                        .clickable(onClick = onOpenFullPlayer)
                        .testTag("micro_mini_player"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedContent(
                        targetState = song,
                        contentKey = { it.id },
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "micro_orb_art"
                    ) { activeSong ->
                        Surface(
                            shape = CircleShape,
                            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.60f)),
                            shadowElevation = 10.dp,
                            tonalElevation = 6.dp,
                            color = mikaColors.surfaceElevated,
                            modifier = Modifier.size(48.dp)
                        ) {
                            TrackArtwork(
                                song = activeSong,
                                cornerRadius = 24.dp,
                                bitmapSizePx = 144,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = accent,
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("mini_player_play_pause")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (showProgressIndicator || isScrubbing) {
                                MiniPlayerCircularRing(
                                    progressFlow = progressFlow,
                                    fallbackDurationMs = song.durationMs,
                                    isScrubbing = isScrubbing,
                                    scrubFraction = scrubFraction,
                                    size = 42.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.24f),
                                    strokeWidth = 2.4.dp
                                )
                            }
                            Icon(
                                imageVector = if (isPlaying) transportIcons.pause else transportIcons.play,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(mikaScaledIcon(22.dp))
                            )
                        }
                    }
                }
            } else {
                val dockShape = remember(microStyle) {
                    when (microStyle) {
                        MicroMiniPlayerStyle.MINIMAL_TAG -> RoundedCornerShape(16.dp)
                        else -> RoundedCornerShape(50)
                    }
                }
                val auroraBrush = remember(accent, secondaryAccent) {
                    Brush.horizontalGradient(listOf(accent, secondaryAccent))
                }
                val borderStroke = when (microStyle) {
                    MicroMiniPlayerStyle.AURORA_PILL -> BorderStroke(
                        width = 1.6.dp,
                        brush = auroraBrush
                    )
                    else -> BorderStroke(1.dp, accent.copy(alpha = if (isScrubbing) 0.75f else 0.36f))
                }

                Surface(
                    modifier = gestureModifier
                        .clip(dockShape)
                        .clickable(onClick = onOpenFullPlayer)
                        .testTag("micro_mini_player"),
                    shape = dockShape,
                    border = borderStroke,
                    tonalElevation = 8.dp,
                    shadowElevation = 12.dp,
                    color = Color.Transparent
                ) {
                    Column(
                        modifier = Modifier.background(containerBg),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val artSize = when (microStyle) {
                            MicroMiniPlayerStyle.MINIMAL_TAG -> 38.dp
                            MicroMiniPlayerStyle.VINYL_DISC -> 44.dp
                            else -> 42.dp
                        }
                        val artRadius = when (microStyle) {
                            MicroMiniPlayerStyle.MINIMAL_TAG -> 11.dp
                            else -> artSize / 2
                        }
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnimatedContent(
                                targetState = song,
                                contentKey = { it.id },
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "micro_dock_art"
                            ) { activeSong ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(artSize)
                                        .then(
                                            if (isVinyl) {
                                                Modifier
                                                    .clip(CircleShape)
                                                    .border(1.8.dp, accent.copy(alpha = 0.65f), CircleShape)
                                                    .graphicsLayer { rotationZ = vinylSpinAngle }
                                            } else {
                                                Modifier
                                                    .clip(RoundedCornerShape(artRadius))
                                                    .border(1.dp, mikaColors.glassBorder, RoundedCornerShape(artRadius))
                                            }
                                        )
                                ) {
                                    TrackArtwork(
                                        song = activeSong,
                                        cornerRadius = artRadius,
                                        bitmapSizePx = 144,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (isVinyl) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(mikaColors.surfaceElevated)
                                                .border(1.2.dp, accent, CircleShape)
                                        )
                                    }
                                }
                            }

                            MikaIconTooltip(description = if (isPlaying) "Pause" else "Play") {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (microStyle == MicroMiniPlayerStyle.AURORA_PILL || isVinyl) {
                                                accent.copy(alpha = 0.16f)
                                            } else Color.Transparent
                                        )
                                        .clickable(onClick = onTogglePlayPause)
                                        .testTag("mini_player_play_pause")
                                ) {
                                    if ((showProgressIndicator || isScrubbing) && microStyle != MicroMiniPlayerStyle.MINIMAL_TAG) {
                                        MiniPlayerCircularRing(
                                            progressFlow = progressFlow,
                                            fallbackDurationMs = song.durationMs,
                                            isScrubbing = isScrubbing,
                                            scrubFraction = scrubFraction,
                                            size = 40.dp,
                                            color = accent,
                                            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
                                            strokeWidth = 2.4.dp
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isPlaying) transportIcons.pause else transportIcons.play,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = if (microStyle == MicroMiniPlayerStyle.AURORA_PILL) accent else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(mikaScaledIcon(22.dp))
                                    )
                                }
                            }
                        }

                        if (microStyle == MicroMiniPlayerStyle.MINIMAL_TAG && (showProgressIndicator || isScrubbing)) {
                            MicroMiniPlayerTagLinearProgress(
                                progressFlow = progressFlow,
                                fallbackDurationMs = song.durationMs,
                                isScrubbing = isScrubbing,
                                scrubFraction = scrubFraction,
                                accent = accent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MicroMiniPlayerTagLinearProgress(
    progressFlow: StateFlow<PlaybackProgressState>,
    fallbackDurationMs: Long,
    isScrubbing: Boolean,
    scrubFraction: Float,
    accent: Color
) {
    val displayedProgress = rememberLiveProgressFraction(progressFlow, fallbackDurationMs, isScrubbing, scrubFraction)
    LinearProgressIndicator(
        progress = { displayedProgress },
        modifier = Modifier
            .width(92.dp)
            .height(2.5.dp),
        color = accent,
        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    )
}
