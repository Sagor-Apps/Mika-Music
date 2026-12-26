package dev.sagor.mika.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val FLOATING_MINI_AUTO_DOCK_MS = 3_000L
private val FLOATING_SQUARE_SIZE_DP = 152.dp
private val FLOATING_PEEK_SIZE_DP = 56.dp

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
    val scope = rememberCoroutineScope()

    var isDocked by remember { mutableStateOf(false) }
    var dockToRight by remember { mutableStateOf(true) }
    var isDragging by remember { mutableStateOf(false) }
    var activityToken by remember { mutableIntStateOf(0) }

    // Direct GPU translation state for zero-latency 1:1 finger tracking during drags
    var dragRawX by remember { mutableFloatStateOf(0f) }
    var dragRawY by remember { mutableFloatStateOf(0f) }
    // Spring-animated settlement state used only when idle/docking/snapping
    val settleX = remember { Animatable(0f) }
    val settleY = remember { Animatable(0f) }
    var hasInitialPosition by remember { mutableStateOf(false) }
    var tileSizePx by remember { mutableFloatStateOf(with(density) { FLOATING_SQUARE_SIZE_DP.toPx() }) }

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
        val peekVisiblePx = with(density) { 34.dp.toPx() }
        val peekSizePx = with(density) { FLOATING_PEEK_SIZE_DP.toPx() }
        val squareDefaultPx = with(density) { FLOATING_SQUARE_SIZE_DP.toPx() }
        val minYPx = with(density) { 96.dp.toPx() }
        val maxYPx = (parentH - with(density) { 128.dp.toPx() } - squareDefaultPx).coerceAtLeast(minYPx)
        val dockSnapThresholdPx = with(density) { 26.dp.toPx() }
        val maxOverDragPx = with(density) { 72.dp.toPx() }

        if (!hasInitialPosition && parentW > 0f && parentH > 0f) {
            val initX = (parentW - squareDefaultPx - marginPx).coerceAtLeast(marginPx)
            val initY = (parentH - squareDefaultPx - with(density) { 148.dp.toPx() }).coerceIn(minYPx, maxYPx)
            dragRawX = initX
            dragRawY = initY
            hasInitialPosition = true
        }

        val currentSquarePx = tileSizePx.coerceAtLeast(squareDefaultPx)
        val maxNormalX = (parentW - currentSquarePx - marginPx).coerceAtLeast(marginPx)
        val dragMinX = marginPx - maxOverDragPx
        val dragMaxX = maxNormalX + maxOverDragPx

        val targetX = if (isDocked) {
            if (dockToRight) parentW - peekVisiblePx else -(peekSizePx - peekVisiblePx)
        } else {
            dragRawX.coerceIn(marginPx, maxNormalX)
        }
        val targetY = dragRawY.coerceIn(minYPx, maxYPx)

        // Snap immediately on first layout, spring gently only when not actively dragging
        LaunchedEffect(hasInitialPosition, isDragging, targetX, targetY) {
            if (!hasInitialPosition || isDragging) return@LaunchedEffect
            if (settleX.value == 0f && settleY.value == 0f) {
                settleX.snapTo(targetX)
                settleY.snapTo(targetY)
            } else {
                launch {
                    settleX.animateTo(
                        targetValue = targetX,
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
                    )
                }
                launch {
                    settleY.animateTo(
                        targetValue = targetY,
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                    )
                }
            }
        }

        val cornerShape = if (isDocked) {
            if (dockToRight) {
                RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp, topEnd = 6.dp, bottomEnd = 6.dp)
            } else {
                RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp)
            }
        } else {
            RoundedCornerShape(16.dp)
        }

        val latestParentW by rememberUpdatedState(parentW)
        val latestMinYPx by rememberUpdatedState(minYPx)
        val latestMaxYPx by rememberUpdatedState(maxYPx)
        val latestMarginPx by rememberUpdatedState(marginPx)
        val latestMaxNormalX by rememberUpdatedState(maxNormalX)
        val latestDragMinX by rememberUpdatedState(dragMinX)
        val latestDragMaxX by rememberUpdatedState(dragMaxX)
        val latestSquarePx by rememberUpdatedState(currentSquarePx)
        val latestPeekSizePx by rememberUpdatedState(peekSizePx)
        val latestSnapThresholdPx by rememberUpdatedState(dockSnapThresholdPx)
        val latestIsDocked by rememberUpdatedState(isDocked)
        val latestDockToRight by rememberUpdatedState(dockToRight)

        Surface(
            shape = cornerShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            shadowElevation = if (isDragging) 14.dp else 8.dp,
            border = BorderStroke(1.2.dp, accent.copy(alpha = if (isDocked) 0.55f else 0.38f)),
            modifier = Modifier
                // GPU-only translation read in the draw/layer phase avoids layout passes on every drag frame
                .graphicsLayer {
                    translationX = if (isDragging) dragRawX else settleX.value
                    translationY = if (isDragging) dragRawY else settleY.value
                    val s = if (isDragging) 1.03f else 1f
                    scaleX = s
                    scaleY = s
                }
                .onSizeChanged {
                    if (!isDocked && it.width > 0) {
                        tileSizePx = it.width.toFloat()
                    }
                }
                // Keep pointerInput keyed to Unit so undocking mid-drag never cancels onDragEnd/onDragCancel
                // and leaves isDragging permanently stuck at true.
                .pointerInput(Unit) {
                    var startedDocked = false
                    var accumulatedX = 0f
                    detectDragGestures(
                        onDragStart = {
                            // Capture current rendered coordinates so drag always starts smoothly under the finger
                            dragRawX = settleX.value
                            dragRawY = settleY.value
                            scope.launch {
                                settleX.stop()
                                settleY.stop()
                            }
                            isDragging = true
                            startedDocked = latestIsDocked
                            accumulatedX = 0f
                            activityToken++
                        },
                        onDragEnd = {
                            val pw = latestParentW
                            val curX = dragRawX
                            val squareW = latestSquarePx
                            val maxX = latestMaxNormalX
                            val margin = latestMarginPx
                            val threshold = latestSnapThresholdPx

                            // Keep Animatable starting from the exact release point for a seamless spring settle
                            scope.launch {
                                settleX.snapTo(dragRawX)
                                settleY.snapTo(dragRawY)
                            }

                            if (startedDocked) {
                                val pulledInward = if (latestDockToRight) {
                                    accumulatedX < -threshold
                                } else {
                                    accumulatedX > threshold
                                }
                                if (pulledInward) {
                                    isDocked = false
                                    dragRawX = if (latestDockToRight) maxX else margin
                                } else {
                                    isDocked = true
                                }
                            } else {
                                val pushedLeftEdge = curX < margin - threshold || (curX <= margin + 2f && accumulatedX < -threshold)
                                val pushedRightEdge = curX > maxX + threshold || (curX >= maxX - 2f && accumulatedX > threshold)
                                when {
                                    pushedLeftEdge -> {
                                        dockToRight = false
                                        isDocked = true
                                    }
                                    pushedRightEdge -> {
                                        dockToRight = true
                                        isDocked = true
                                    }
                                    else -> {
                                        val center = curX + (if (latestIsDocked) latestPeekSizePx else squareW) / 2f
                                        dockToRight = center >= pw / 2f
                                        dragRawX = curX.coerceIn(margin, maxX)
                                        isDocked = false
                                    }
                                }
                            }
                            dragRawY = dragRawY.coerceIn(latestMinYPx, latestMaxYPx)
                            isDragging = false
                            activityToken++
                        },
                        onDragCancel = {
                            scope.launch {
                                settleX.snapTo(dragRawX)
                                settleY.snapTo(dragRawY)
                            }
                            dragRawX = dragRawX.coerceIn(latestMarginPx, latestMaxNormalX)
                            dragRawY = dragRawY.coerceIn(latestMinYPx, latestMaxYPx)
                            isDragging = false
                            activityToken++
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            accumulatedX += dragAmount.x
                            if (startedDocked) {
                                val pulledInward = if (latestDockToRight) {
                                    accumulatedX < -latestSnapThresholdPx
                                } else {
                                    accumulatedX > latestSnapThresholdPx
                                }
                                if (pulledInward && isDocked) {
                                    isDocked = false
                                    dragRawX = if (latestDockToRight) latestMaxNormalX else latestMarginPx
                                } else if (!isDocked) {
                                    dragRawX = (dragRawX + dragAmount.x).coerceIn(latestDragMinX, latestDragMaxX)
                                }
                            } else {
                                dragRawX = (dragRawX + dragAmount.x).coerceIn(latestDragMinX, latestDragMaxX)
                            }
                            dragRawY = (dragRawY + dragAmount.y).coerceIn(latestMinYPx, latestMaxYPx)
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
                    Box(
                        modifier = Modifier
                            .size(FLOATING_PEEK_SIZE_DP)
                            .clickable {
                                isDocked = false
                                dragRawX = if (dockToRight) maxNormalX else marginPx
                                activityToken++
                            }
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        TrackArtwork(
                            song = song,
                            cornerRadius = 12.dp,
                            isCurrentTrack = true,
                            isPlaying = playbackState.isPlaying,
                            bitmapSizePx = 128,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(FLOATING_SQUARE_SIZE_DP)
                            .clickable {
                                activityToken++
                                onOpenFullPlayer()
                            }
                    ) {
                        TrackArtwork(
                            song = song,
                            cornerRadius = 16.dp,
                            isCurrentTrack = true,
                            isPlaying = playbackState.isPlaying,
                            bitmapSizePx = 384,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.25f),
                                            Color.Black.copy(alpha = 0.78f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.56f)
                                )
                                .padding(top = 4.dp, bottom = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                                        tint = Color.White,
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
                                        .padding(6.dp)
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
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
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
