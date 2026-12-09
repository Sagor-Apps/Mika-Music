package dev.sagor.mika.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.sagor.mika.media.ArtworkDetails
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Composable
fun FullscreenArtworkViewer(
    song: Song,
    cornerRadiusDp: Int = 18,
    onSaveArtwork: (Song) -> Unit,
    onInspectArtworkDetails: suspend (Song) -> ArtworkDetails?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var showArtworkDetails by remember { mutableStateOf(false) }
    var showChrome by remember { mutableStateOf(true) }
    var artworkDetails by remember(song.id) { mutableStateOf<ArtworkDetails?>(null) }

    val originalArtworkBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = song.id,
        key2 = song.contentUri,
        key3 = song.filePath
    ) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ArtworkManager.loadOriginalArtworkBitmap(context, song, maxSafeDimension = 1024)
                    ?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }

    LaunchedEffect(song.id, showArtworkDetails) {
        if (showArtworkDetails && artworkDetails == null) {
            artworkDetails = runCatching { onInspectArtworkDetails(song) }.getOrNull()
        }
    }

    var scale by remember(song.id) { mutableFloatStateOf(1f) }
    var offsetX by remember(song.id) { mutableFloatStateOf(0f) }
    var offsetY by remember(song.id) { mutableFloatStateOf(0f) }
    var dismissDragY by remember(song.id) { mutableFloatStateOf(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var animJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun animateTransformTo(targetScale: Float, targetOffsetX: Float, targetOffsetY: Float) {
        animJob?.cancel()
        val startScale = scale
        val startX = offsetX
        val startY = offsetY
        animJob = scope.launch {
            val progress = Animatable(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ) {
                val t = value
                scale = startScale + (targetScale - startScale) * t
                offsetX = startX + (targetOffsetX - startX) * t
                offsetY = startY + (targetOffsetY - startY) * t
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler { onDismiss() }

        val backdropAlpha = (1f - (abs(dismissDragY) / 900f)).coerceIn(0.45f, 0.96f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = backdropAlpha))
                .onSizeChanged { containerSize = it }
                .testTag("full_player_artwork_viewer")
        ) {
            val containerWidthPx = containerSize.width.toFloat().coerceAtLeast(1f)
            val containerHeightPx = containerSize.height.toFloat().coerceAtLeast(1f)
            val dismissThresholdPx = with(density) { 120.dp.toPx() }
            val viewerCorner = cornerRadiusDp.coerceIn(4, 28).dp

            fun clampOffset(rawX: Float, rawY: Float, currentScale: Float): Offset {
                val maxPanX = ((containerWidthPx * (currentScale - 1f)) * 0.5f).coerceAtLeast(0f)
                val maxPanY = ((containerHeightPx * (currentScale - 1f)) * 0.5f).coerceAtLeast(0f)
                return Offset(
                    x = rawX.coerceIn(-maxPanX, maxPanX),
                    y = rawY.coerceIn(-maxPanY, maxPanY)
                )
            }

            // Interactive Zoom / Pan / Swipe-down-to-dismiss canvas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(song.id) {
                        detectTapGestures(
                            onTap = {
                                if (scale <= 1.02f) {
                                    showChrome = !showChrome
                                }
                            },
                            onDoubleTap = { tapOffset ->
                                val targetScale = if (scale > 1.25f) 1f else 2.5f
                                val targetOffset = if (targetScale <= 1.01f) {
                                    Offset.Zero
                                } else {
                                    val center = Offset(containerWidthPx / 2f, containerHeightPx / 2f)
                                    val raw = (center - tapOffset) * (targetScale - 1f) * 0.65f
                                    clampOffset(raw.x, raw.y, targetScale)
                                }
                                animateTransformTo(targetScale, targetOffset.x, targetOffset.y)
                            }
                        )
                    }
                    .pointerInput(song.id) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            animJob?.cancel()
                            var isDismissDragging = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount == 0) {
                                    if (isDismissDragging) {
                                        if (dismissDragY > dismissThresholdPx) {
                                            dismissDragY = 0f
                                            onDismiss()
                                        } else {
                                            dismissDragY = 0f
                                        }
                                    } else if (scale < 1f) {
                                        animateTransformTo(1f, 0f, 0f)
                                    }
                                    break
                                }

                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()

                                if (pressedCount >= 2 || scale > 1.02f || abs(zoomChange - 1f) > 0.01f) {
                                    isDismissDragging = false
                                    dismissDragY = 0f
                                    val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                                    val clamped = clampOffset(
                                        rawX = offsetX + panChange.x,
                                        rawY = offsetY + panChange.y,
                                        currentScale = newScale
                                    )
                                    scale = newScale
                                    offsetX = if (newScale <= 1.01f) 0f else clamped.x
                                    offsetY = if (newScale <= 1.01f) 0f else clamped.y
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                } else if (pressedCount == 1 && scale <= 1.02f) {
                                    if (panChange.y > 4f || isDismissDragging) {
                                        isDismissDragging = true
                                        dismissDragY = (dismissDragY + panChange.y).coerceAtLeast(0f)
                                        event.changes.forEach { change ->
                                            if (change.positionChanged()) change.consume()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 72.dp),
                contentAlignment = Alignment.Center
            ) {
                val activeScale = scale
                val dismissScale = (1f - (dismissDragY / 2400f)).coerceIn(0.84f, 1f)
                val imageModifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .heightIn(max = 560.dp)
                    .graphicsLayer {
                        scaleX = activeScale * dismissScale
                        scaleY = activeScale * dismissScale
                        translationX = offsetX
                        translationY = offsetY + dismissDragY
                    }
                    .clip(RoundedCornerShape(if (activeScale > 1.05f) 4.dp else viewerCorner))

                val original = originalArtworkBitmap
                if (original != null) {
                    Image(
                        bitmap = original,
                        contentDescription = "Artwork for ${song.title}",
                        contentScale = ContentScale.Fit,
                        modifier = imageModifier
                    )
                } else {
                    TrackArtwork(
                        song = song,
                        cornerRadius = viewerCorner,
                        bitmapSizePx = 720,
                        preserveAspectRatio = true,
                        modifier = imageModifier
                    )
                }
            }

            // Top Bar with Close button + Title/Subtitle + Icon-Only Info & Download buttons
            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.82f),
                                    Color.Black.copy(alpha = 0.42f),
                                    Color.Transparent
                                )
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("artwork_viewer_close")
                        ) {
                            Icon(
                                imageVector = MikaIcons.Close,
                                contentDescription = "Close artwork view",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp)
                        ) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Formatters.formatArtistAndAlbum(song.artist, song.album),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Icon-only Artwork Info button in top bar
                        IconButton(
                            onClick = { showArtworkDetails = !showArtworkDetails },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("artwork_viewer_details")
                        ) {
                            Icon(
                                imageVector = MikaIcons.InfoCircle,
                                contentDescription = "Artwork info",
                                tint = if (showArtworkDetails) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        // Icon-only Download Artwork button in top bar
                        IconButton(
                            onClick = { onSaveArtwork(song) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("artwork_viewer_save")
                        ) {
                            Icon(
                                imageVector = MikaIcons.ArtworkDownload,
                                contentDescription = "Download artwork",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = showArtworkDetails) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.76f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            val details = artworkDetails
                            if (details == null) {
                                Text(
                                    text = "Inspecting artwork metadata...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.padding(14.dp)
                                )
                            } else {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${details.width} x ${details.height} px · ${details.format}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Size: ${Formatters.formatFileSize(details.sizeBytes)} · Source: ${details.sourceLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.80f)
                                    )
                                    Text(
                                        text = "Palette: ${details.dominantHex} / ${details.secondaryHex}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.80f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Subtle zoom indicator / gesture hint at the bottom (no action buttons)
            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                ) {
                    val zoomPct = (scale * 100).toInt()
                    Text(
                        text = if (scale > 1.05f) "${zoomPct}% · Double-tap to reset" else "Pinch or double-tap to zoom",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
