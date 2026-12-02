package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Size
import com.example.cache.PerTrackArtworkCache
import com.example.media.toArtworkRequest
import com.example.model.Song
import com.example.ui.icons.MikaIcons
import com.example.ui.theme.rememberIsAppForeground

@Composable
private fun TrackArtworkPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = MikaIcons.Disc,
            contentDescription = "Music artwork placeholder",
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
fun TrackArtwork(
    song: Song?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    isCurrentTrack: Boolean = false,
    isPlaying: Boolean = false,
    crossfade: Boolean = false,
    bitmapSizePx: Int = 200,
    preserveAspectRatio: Boolean = false
) {
    val context = LocalContext.current
    val resolvedTrackKey = song?.resolvedTrackKey().orEmpty()
    val isExtractedEmpty = song != null && song.artworkExtracted && !song.hasArtwork

    if (preserveAspectRatio && song != null) {
        if (isExtractedEmpty) {
            Box(
                modifier = modifier
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                TrackArtworkPlaceholder()
            }
            return
        }
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            val boundedDim = if (bitmapSizePx <= 240) 360 else 720
            val imageRequest = remember(
                song.id,
                resolvedTrackKey,
                song.dateModifiedSec,
                song.tagRevision,
                song.artworkExtracted,
                song.hasArtwork,
                crossfade,
                boundedDim
            ) {
                if (song.artworkExtracted && song.hasArtwork) {
                    val file = if (boundedDim <= 240) {
                        PerTrackArtworkCache.thumbArtworkFile(context, resolvedTrackKey)
                    } else {
                        PerTrackArtworkCache.fullArtworkFile(context, resolvedTrackKey)
                    }
                    ImageRequest.Builder(context)
                        .data(file)
                        .memoryCacheKey("webp_${resolvedTrackKey}_${song.dateModifiedSec}_${song.tagRevision}_$boundedDim")
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.DISABLED)
                        .size(Size(boundedDim, boundedDim))
                        .crossfade(crossfade)
                        .build()
                } else {
                    ImageRequest.Builder(context)
                        .data(song.toArtworkRequest())
                        .size(Size(boundedDim, boundedDim))
                        .crossfade(crossfade)
                        .build()
                }
            }
            val painter = coil.compose.rememberAsyncImagePainter(model = imageRequest)
            val intrinsic = painter.intrinsicSize
            val ratio = if (intrinsic.width.isFinite() && intrinsic.height.isFinite() && intrinsic.width > 1f && intrinsic.height > 1f) {
                (intrinsic.width / intrinsic.height).coerceIn(0.35f, 3.0f)
            } else {
                1f
            }
            val availW = if (maxWidth.value.isFinite() && maxWidth > 0.dp) maxWidth else 240.dp
            val availH = if (maxHeight.value.isFinite() && maxHeight > 0.dp) maxHeight else availW
            val (fitW, fitH) = if (availW / ratio <= availH) {
                availW to (availW / ratio).coerceAtLeast(1.dp)
            } else {
                (availH * ratio).coerceAtLeast(1.dp) to availH
            }
            val adaptiveCorner = (minOf(fitW, fitH) * 0.10f).coerceAtLeast(2.dp)
            Box(
                modifier = Modifier
                    .size(width = fitW, height = fitH)
                    .clip(RoundedCornerShape(adaptiveCorner))
                    .background(Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                TrackArtworkPlaceholder()
                androidx.compose.foundation.Image(
                    painter = painter,
                    contentDescription = "${song.title} artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        return
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(if (preserveAspectRatio) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        TrackArtworkPlaceholder()
        if (song != null && !isExtractedEmpty) {
            val safeDim = bitmapSizePx.coerceIn(64, 720)
            val useThumb = safeDim <= 240
            val imageRequest = remember(
                song.id,
                resolvedTrackKey,
                song.dateModifiedSec,
                song.tagRevision,
                song.artworkExtracted,
                song.hasArtwork,
                crossfade,
                safeDim,
                preserveAspectRatio
            ) {
                val targetDim = if (preserveAspectRatio) 720 else safeDim
                if (song.artworkExtracted && song.hasArtwork) {
                    val file = if (useThumb && !preserveAspectRatio) {
                        PerTrackArtworkCache.thumbArtworkFile(context, resolvedTrackKey)
                    } else {
                        PerTrackArtworkCache.fullArtworkFile(context, resolvedTrackKey)
                    }
                    ImageRequest.Builder(context)
                        .data(file)
                        .memoryCacheKey("webp_${resolvedTrackKey}_${song.dateModifiedSec}_${song.tagRevision}_$targetDim")
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.DISABLED)
                        .size(Size(targetDim, targetDim))
                        .crossfade(crossfade)
                        .build()
                } else {
                    ImageRequest.Builder(context)
                        .data(song.toArtworkRequest())
                        .size(Size(targetDim, targetDim))
                        .crossfade(crossfade)
                        .build()
                }
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = "${song.title} artwork",
                contentScale = if (preserveAspectRatio) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun EqualizerWaveOverlay(
    isAnimating: Boolean,
    modifier: Modifier = Modifier,
    barColor: Color = Color.White
) {
    val isForeground = rememberIsAppForeground()
    val animatedStates: List<State<Float>>? = if (isAnimating && isForeground) {
        val transition = rememberInfiniteTransition(label = "eq_wave")
        val bar1 = transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(420, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar1"
        )
        val bar2 = transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(360, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar2"
        )
        val bar3 = transition.animateFloat(
            initialValue = 0.4f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(480, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar3"
        )
        val bar4 = transition.animateFloat(
            initialValue = 0.7f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(390, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar4"
        )
        remember(bar1, bar2, bar3, bar4) { listOf(bar1, bar2, bar3, bar4) }
    } else {
        null
    }

    Canvas(modifier = modifier.size(width = 23.dp, height = 20.dp)) {
        val barWidthPx = 3.5.dp.toPx()
        val gapPx = 3.dp.toPx()
        val radiusPx = 2.dp.toPx()
        val corner = CornerRadius(radiusPx, radiusPx)
        val f0 = animatedStates?.get(0)?.value ?: 0.45f
        val f1 = animatedStates?.get(1)?.value ?: 0.70f
        val f2 = animatedStates?.get(2)?.value ?: 0.50f
        val f3 = animatedStates?.get(3)?.value ?: 0.65f
        for (i in 0 until 4) {
            val frac = when (i) {
                0 -> f0
                1 -> f1
                2 -> f2
                else -> f3
            }.coerceIn(0.15f, 1f)
            val barH = size.height * frac
            val left = i * (barWidthPx + gapPx)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, size.height - barH),
                size = ComposeSize(barWidthPx, barH),
                cornerRadius = corner
            )
        }
    }
}

@Composable
fun PlaylistCollageArtwork(
    songs: List<Song>,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        when {
            songs.isEmpty() -> {
                Icon(
                    imageVector = MikaIcons.Playlist,
                    contentDescription = "Empty playlist artwork",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp)
                )
            }
            songs.size < 4 -> {
                TrackArtwork(
                    song = songs.first(),
                    cornerRadius = 0.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        TrackArtwork(
                            song = songs[0],
                            cornerRadius = 0.dp,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        TrackArtwork(
                            song = songs[1],
                            cornerRadius = 0.dp,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        TrackArtwork(
                            song = songs[2],
                            cornerRadius = 0.dp,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        TrackArtwork(
                            song = songs[3],
                            cornerRadius = 0.dp,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}
