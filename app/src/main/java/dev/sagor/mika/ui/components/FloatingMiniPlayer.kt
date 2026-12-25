package dev.sagor.mika.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val FLOATING_MINI_AUTO_DOCK_MS = 3_000L

@Composable
fun FloatingMiniPlayer(
    playbackState: PlaybackUiState,
    artworkAccentPair: Pair<Color, Color>?,
    onOpenFullPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier
) {
    val song = playbackState.currentSong ?: return
    val mikaColors = LocalMikaColors.current
    val accent = artworkAccentPair?.first ?: mikaColors.playerAccent
    val density = LocalDensity.current

    var isDocked by remember { mutableStateOf(false) }
    var dockToRight by remember { mutableStateOf(true) }
    var isDragging by remember { mutableStateOf(false) }
    var activityToken by remember { mutableIntStateOf(0) }

    var pillOffsetX by remember { mutableFloatStateOf(0f) }
    var pillOffsetY by remember { mutableFloatStateOf(0f) }
    var hasInitialPosition by remember { mutableStateOf(false) }
    var pillWidthPx by remember { mutableFloatStateOf(0f) }
    var pillHeightPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(activityToken, isDocked, isDragging) {
        if (!isDocked && !isDragging) {
            delay(FLOATING_MINI_AUTO_DOCK_MS)
            isDocked = true
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("floating_mini_player_container")
    ) {
        val parentW = with(density) { maxWidth.toPx() }
        val parentH = with(density) { maxHeight.toPx() }
        val marginPx = with(density) { 14.dp.toPx() }
        val peekVisiblePx = with(density) { 36.dp.toPx() }
        val peekSizeDp = 56.dp
        val peekSizePx = with(density) { peekSizeDp.toPx() }
        val minYPx = with(density) { 96.dp.toPx() }
        val maxYPx = (parentH - with(density) { 140.dp.toPx() } - peekSizePx).coerceAtLeast(minYPx)

        if (!hasInitialPosition && parentW > 0f && parentH > 0f) {
            pillOffsetX = (parentW - with(density) { 290.dp.toPx() }).coerceAtLeast(marginPx) / 2f
            pillOffsetY = (parentH - with(density) { 180.dp.toPx() }).coerceIn(minYPx, maxYPx)
            hasInitialPosition = true
        }

        val effectiveW = if (isDocked) peekSizePx else pillWidthPx.coerceAtLeast(with(density) { 240.dp.toPx() })
        val clampedX = pillOffsetX.coerceIn(marginPx, (parentW - effectiveW - marginPx).coerceAtLeast(marginPx))
        val clampedY = pillOffsetY.coerceIn(minYPx, maxYPx)

        val targetX = if (isDocked) {
            if (dockToRight) parentW - peekVisiblePx else -(peekSizePx - peekVisiblePx)
        } else {
            clampedX
        }

        val animX by animateFloatAsState(
            targetValue = targetX,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
            label = "floatingMiniX"
        )
        val animY by animateFloatAsState(
            targetValue = clampedY,
            animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
            label = "floatingMiniY"
        )

        val cornerShape = if (isDocked) {
            if (dockToRight) {
                RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 10.dp, bottomEnd = 10.dp)
            } else {
                RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 28.dp, bottomEnd = 28.dp)
            }
        } else {
            RoundedCornerShape(50)
        }

        val elev by animateDpAsState(
            targetValue = if (isDragging) 14.dp else 8.dp,
            label = "floatingMiniElev"
        )

        Surface(
            shape = cornerShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
            border = BorderStroke(1.2.dp, accent.copy(alpha = if (isDocked) 0.55f else 0.35f)),
            modifier = Modifier
                .offset { IntOffset(animX.roundToInt(), animY.roundToInt()) }
                .shadow(elevation = elev, shape = cornerShape)
                .onSizeChanged {
                    if (!isDocked) {
                        pillWidthPx = it.width.toFloat()
                        pillHeightPx = it.height.toFloat()
                    }
                }
                .pointerInput(isDocked, parentW, parentH) {
                    detectDragGestures(
                        onDragStart = {
                            isDragging = true
                            activityToken++
                        },
                        onDragEnd = {
                            isDragging = false
                            val center = pillOffsetX + (if (isDocked) peekSizePx else pillWidthPx) / 2f
                            dockToRight = center >= parentW / 2f
                            activityToken++
                        },
                        onDragCancel = {
                            isDragging = false
                            activityToken++
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (isDocked) {
                                // Pulling the peek sliver inward restores the full floating pill
                                isDocked = false
                                pillOffsetX = if (dockToRight) {
                                    (parentW - with(density) { 290.dp.toPx() } - marginPx).coerceAtLeast(marginPx)
                                } else {
                                    marginPx
                                }
                            } else {
                                val maxX = (parentW - pillWidthPx - marginPx).coerceAtLeast(marginPx)
                                pillOffsetX = (pillOffsetX + dragAmount.x).coerceIn(marginPx, maxX)
                            }
                            pillOffsetY = (pillOffsetY + dragAmount.y).coerceIn(minYPx, maxYPx)
                        }
                    )
                }
                .testTag(if (isDocked) "floating_mini_player_peek" else "floating_mini_player_pill")
        ) {
            AnimatedContent(
                targetState = isDocked,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "floatingMiniContent"
            ) { docked ->
                if (docked) {
                    // Teardrop / rounded edge peek showing portion of current track artwork
                    Box(
                        modifier = Modifier
                            .size(peekSizeDp)
                            .clickable {
                                isDocked = false
                                pillOffsetX = if (dockToRight) {
                                    (parentW - with(density) { 300.dp.toPx() } - marginPx).coerceAtLeast(marginPx)
                                } else {
                                    marginPx
                                }
                                activityToken++
                            }
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        TrackArtwork(
                            song = song,
                            cornerRadius = 24.dp,
                            isCurrentTrack = true,
                            isPlaying = playbackState.isPlaying,
                            bitmapSizePx = 128,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    // Expanded compact pill: artwork + title + prev / play-pause / next
                    Row(
                        modifier = Modifier
                            .widthIn(min = 240.dp, max = 330.dp)
                            .clickable {
                                activityToken++
                                onOpenFullPlayer()
                            }
                            .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TrackArtwork(
                            song = song,
                            cornerRadius = 22.dp,
                            isCurrentTrack = true,
                            isPlaying = playbackState.isPlaying,
                            bitmapSizePx = 128,
                            modifier = Modifier.size(42.dp)
                        )
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                activityToken++
                                onSkipPrevious()
                            },
                            modifier = Modifier.testTag("floating_mini_prev")
                        ) {
                            Icon(
                                imageVector = MikaIcons.PrevLinear,
                                contentDescription = "Previous",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                activityToken++
                                onTogglePlayPause()
                            },
                            shape = CircleShape,
                            color = accent,
                            modifier = Modifier
                                .size(48.dp)
                                .padding(4.dp)
                                .testTag("floating_mini_play_pause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) MikaIcons.PauseBold else MikaIcons.PlayBold,
                                    contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                activityToken++
                                onSkipNext()
                            },
                            modifier = Modifier.testTag("floating_mini_next")
                        ) {
                            Icon(
                                imageVector = MikaIcons.NextLinear,
                                contentDescription = "Next",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
