package dev.sagor.mika.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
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

internal fun shouldDismissMiniplayerOnRelease(
    dismissible: Boolean,
    dragOffsetPx: Float,
    thresholdPx: Float,
    velocityY: Float
): Boolean {
    if (!dismissible) return false
    return dragOffsetPx >= thresholdPx || (dragOffsetPx > 12f && velocityY >= 300f)
}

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
    dismissibleMiniplayer: Boolean = true,
    onDismissMiniplayer: () -> Unit = {},
    customThumbnailUrl: String? = null,
    showFavoriteButton: Boolean = true,
    isFavoriteOverride: Boolean? = null,
    liveStreamMetadata: String? = null,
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
            dismissibleMiniplayer = dismissibleMiniplayer,
            onDismissMiniplayer = onDismissMiniplayer,
            onOpenFullPlayer = onOpenFullPlayer,
            onDragExpansionDelta = onDragExpansionDelta,
            onDragExpansionEnd = onDragExpansionEnd,
            onTogglePlayPause = onTogglePlayPause,
            onSkipNext = onSkipNext,
            onSkipPrevious = onSkipPrevious,
            onSeekTo = onSeekTo,
            customThumbnailUrl = customThumbnailUrl,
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
    val density = LocalDensity.current

    val latestDragDelta by rememberUpdatedState(onDragExpansionDelta)
    val latestDragEnd by rememberUpdatedState(onDragExpansionEnd)
    val latestNext by rememberUpdatedState(onSkipNext)
    val latestPrev by rememberUpdatedState(onSkipPrevious)
    val latestSeekTo by rememberUpdatedState(onSeekTo)
    val latestSwipeToSkip by rememberUpdatedState(miniPlayerConfig.swipeToChangeTrack)
    val latestDismissible by rememberUpdatedState(dismissibleMiniplayer)
    val latestDismissMiniplayer by rememberUpdatedState(onDismissMiniplayer)
    val latestProgressFlow by rememberUpdatedState(progressFlow)
    val latestFallbackDurationMs by rememberUpdatedState(song.durationMs)

    val coroutineScope = rememberCoroutineScope()
    val dismissThresholdPx = with(density) { 48.dp.toPx() }
    val dismissExitPx = with(density) { 240.dp.toPx() }
    val dismissOffsetAnim = remember(song.id) { Animatable(0f) }
    var isDismissingOut by remember(song.id) { mutableStateOf(false) }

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
            mikaColors.applyGradientToMiniPlayer || miniPlayerConfig.style == MiniPlayerStyle.VINYL_SPIN -> {
                mikaColors.surfaceBrush(
                    baseColor = mikaColors.surfaceElevated,
                    overrideStart = artworkAccentPair?.first ?: lerp(mikaColors.surfaceElevated, accent, 0.28f),
                    overrideEnd = artworkAccentPair?.second ?: lerp(mikaColors.surfaceElevated, secondaryAccent, 0.20f),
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
        val r = miniPlayerConfig.cornerRadiusDp.dp
        if (miniPlayerConfig.style == MiniPlayerStyle.CLASSIC) {
            RoundedCornerShape(topStart = r, topEnd = r, bottomStart = 0.dp, bottomEnd = 0.dp)
        } else {
            RoundedCornerShape(r)
        }
    }

    val outerHorizontalPadding = when (miniPlayerConfig.style) {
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

    val effectiveHeightDp = if (miniPlayerConfig.compactHeight) {
        (miniPlayerConfig.heightDp - 12).coerceIn(52, 96)
    } else {
        miniPlayerConfig.heightDp.coerceIn(56, 112)
    }
    val artworkSize = miniPlayerConfig.artworkSizeDp
        .coerceAtMost((effectiveHeightDp - 10).coerceAtLeast(36))
        .coerceIn(36, 76).dp
    val artworkRadius = if (isVinylStyle) artworkSize / 2 else miniPlayerConfig.artworkCornerDp.dp
    val verticalPad = ((effectiveHeightDp - artworkSize.value) / 2f).coerceIn(3f, 14f).dp

    val borderStroke = when {
        isScrubbing -> BorderStroke(1.5.dp, accent)
        forceTrackColors && artworkAccentPair != null -> BorderStroke(1.dp, artworkAccentPair.first.copy(alpha = 0.45f))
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
            .graphicsLayer {
                val y = dismissOffsetAnim.value
                translationY = y
                val fadeDistance = if (isDismissingOut) dismissExitPx * 0.90f else dismissExitPx * 1.15f
                alpha = (1f - y / fadeDistance.coerceAtLeast(1f)).coerceIn(0f, 1f)
            }
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(song.id) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val touchSlop = viewConfiguration.touchSlop
                        var totalX = 0f
                        var totalY = 0f
                        var axisLocked = 0 // 1 = horizontal, 2 = vertical
                        var scrubMode = false
                        var dismissingDrag = false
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
                                    val verticalSlop = (touchSlop * 0.65f).coerceAtLeast(8f)
                                    if (abs(d.x) > touchSlop || abs(d.y) > verticalSlop) {
                                        currentPos = change.position
                                        totalX = d.x
                                        totalY = d.y
                                        axisLocked = if (abs(totalY) >= abs(totalX) * 0.9f && abs(totalY) > verticalSlop) 2 else 1
                                        if (axisLocked == 2 && totalY > 0f && latestDismissible) {
                                            dismissingDrag = true
                                            coroutineScope.launch {
                                                dismissOffsetAnim.snapTo(totalY.coerceAtLeast(0f))
                                            }
                                        }
                                        break
                                    }
                                }
                            } == null

                            if (releasedEarly) return@awaitEachGesture

                            if (timedOut && totalDurMs > 0L && !song.isLiveStream) {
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
                                        if (dismissingDrag) {
                                            val currentY = dismissOffsetAnim.value
                                            val shouldDismiss = shouldDismissMiniplayerOnRelease(
                                                dismissible = latestDismissible,
                                                dragOffsetPx = currentY,
                                                thresholdPx = dismissThresholdPx,
                                                velocityY = rawVy
                                            )
                                            dismissingDrag = false
                                            if (shouldDismiss) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                isDismissingOut = true
                                                coroutineScope.launch {
                                                    dismissOffsetAnim.animateTo(
                                                        targetValue = dismissExitPx,
                                                        animationSpec = tween(durationMillis = 220)
                                                    )
                                                    latestDismissMiniplayer()
                                                }
                                            } else {
                                                coroutineScope.launch {
                                                    dismissOffsetAnim.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = spring(
                                                            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                                            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                                                        )
                                                    )
                                                }
                                            }
                                        } else {
                                            latestDragEnd(rawVy)
                                        }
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
                                    if (axisLocked == 0 && (abs(totalX) > touchSlop || abs(totalY) > (touchSlop * 0.65f).coerceAtLeast(8f))) {
                                        axisLocked = if (abs(totalX) > abs(totalY) * 1.3f) 1 else 2
                                        if (axisLocked == 2 && totalY > 0f && latestDismissible) {
                                            dismissingDrag = true
                                            coroutineScope.launch {
                                                dismissOffsetAnim.snapTo(totalY.coerceAtLeast(0f))
                                            }
                                        }
                                    }
                                    if (axisLocked == 2) {
                                        change.consume()
                                        if (dismissingDrag) {
                                            val nextY = (dismissOffsetAnim.value + delta.y).coerceAtLeast(0f)
                                            coroutineScope.launch { dismissOffsetAnim.snapTo(nextY) }
                                            if (nextY <= 0f && delta.y < 0f) {
                                                dismissingDrag = false
                                                latestDragDelta(delta.y)
                                            }
                                        } else if (totalY < 0f || !latestDismissible) {
                                            if (delta.y < 0f || totalY < 0f) {
                                                latestDragDelta(delta.y)
                                            }
                                        }
                                    } else if (axisLocked == 1 && latestSwipeToSkip) {
                                        change.consume()
                                    }
                                }
                            }
                        } finally {
                            isScrubbing = false
                            if (!isDismissingOut && dismissOffsetAnim.value > 0f) {
                                coroutineScope.launch {
                                    dismissOffsetAnim.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                .clickable(onClick = onOpenFullPlayer)
                .testTag("mini_player"),
            shape = outerShape,
            border = borderStroke,
            tonalElevation = 8.dp,
            shadowElevation = 14.dp,
            color = mikaColors.surfaceElevated
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(outerShape)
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
                    if (!song.isLiveStream && miniPlayerConfig.style == MiniPlayerStyle.MINIMAL && (miniPlayerConfig.showProgressIndicator || isScrubbing)) {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (song.isLiveStream) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.9f),
                                        modifier = Modifier.testTag("mini_player_live_badge")
                                    ) {
                                        Text(
                                            text = "LIVE",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onError,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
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
                            } else if (miniPlayerConfig.showArtist || song.isLiveStream) {
                                val subtitleText = if (song.isLiveStream) {
                                    liveStreamMetadata?.takeIf { it.isNotBlank() }
                                        ?: song.artist.ifBlank { "Live Radio" }
                                } else {
                                    song.artist.ifBlank { "Unknown Artist" }
                                }
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (song.isLiveStream && !liveStreamMetadata.isNullOrBlank()) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        val displayFavorite = isFavoriteOverride ?: song.isFavorite
                        if (showFavoriteButton && (miniPlayerConfig.showFavorite || miniPlayerConfig.style == MiniPlayerStyle.MINIMAL)) {
                            MikaTooltipIconButton(
                                description = if (displayFavorite) "Remove favorite" else "Add favorite",
                                onClick = { onToggleFavorite(song.id) },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("mini_player_favorite")
                            ) {
                                Icon(
                                    imageVector = if (displayFavorite) MikaIcons.HeartBold else MikaIcons.HeartLinear,
                                    contentDescription = if (displayFavorite) "Remove favorite" else "Add favorite",
                                    tint = if (displayFavorite) accent else MaterialTheme.colorScheme.onSurfaceVariant,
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
                            isBuffering = playbackState.isBuffering && song.isLiveStream,
                            progressFlow = progressFlow,
                            fallbackDurationMs = song.durationMs,
                            isScrubbing = isScrubbing,
                            scrubFraction = scrubFraction,
                            showRing = !song.isLiveStream &&
                                (miniPlayerConfig.showProgressIndicator || isScrubbing) &&
                                miniPlayerConfig.style != MiniPlayerStyle.MINIMAL,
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

                    if (isScrubbing && miniPlayerConfig.style != MiniPlayerStyle.MINIMAL) {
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
internal fun rememberLiveProgressFraction(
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
internal fun MiniPlayerCircularRing(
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
    isBuffering: Boolean = false,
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
            if (isBuffering) {
                androidx.compose.material3.CircularProgressIndicator(
                    color = accentColor,
                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                    strokeWidth = 2.8.dp,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("mini_player_buffering_ring")
                )
            } else if (showRing) {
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

