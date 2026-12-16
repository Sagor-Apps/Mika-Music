package dev.sagor.mika.ui.components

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import dev.sagor.mika.cache.PerTrackArtworkCache
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.media.toArtworkRequest
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.isVideoTrack
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaActualArtworkInLists
import dev.sagor.mika.ui.theme.rememberIsAppForeground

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
    cornerRadius: Dp = 12.dp,
    isCurrentTrack: Boolean = false,
    isPlaying: Boolean = false,
    crossfade: Boolean = false,
    bitmapSizePx: Int = 200,
    preserveAspectRatio: Boolean = false
) {
    val context = LocalContext.current
    val actualArtworkInLists = LocalMikaActualArtworkInLists.current
    val resolvedTrackKey = remember(song?.id, song?.filePath, song?.contentUri, song?.trackKey) {
        song?.resolvedTrackKey().orEmpty()
    }
    val safeDim = bitmapSizePx.coerceIn(64, 720)
    val useThumb = safeDim <= 240
    val shouldGroupByAlbum = song != null &&
        useThumb &&
        !song.isVideoTrack() &&
        song.albumId > 0L &&
        !actualArtworkInLists
    val effectiveAlbumId = if (shouldGroupByAlbum) (song?.albumId ?: -1L) else -1L
    val isExtractedEmpty = song != null && song.artworkExtracted && !song.hasArtwork && !shouldGroupByAlbum
    var isImageLoaded by remember(
        song?.id,
        resolvedTrackKey,
        song?.tagRevision,
        preserveAspectRatio,
        actualArtworkInLists,
        shouldGroupByAlbum
    ) {
        mutableStateOf(false)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                if (preserveAspectRatio && isImageLoaded) {
                    Color.Transparent
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!preserveAspectRatio || !isImageLoaded || isExtractedEmpty) {
            TrackArtworkPlaceholder()
        }
        if (song != null && !isExtractedEmpty) {
            val targetDim = safeDim
            val imageRequest = remember(
                song.id,
                resolvedTrackKey,
                effectiveAlbumId,
                shouldGroupByAlbum,
                song.dateModifiedSec,
                song.tagRevision,
                song.artworkExtracted,
                song.hasArtwork,
                actualArtworkInLists,
                crossfade,
                targetDim,
                useThumb
            ) {
                val cacheEnabled = ArtworkManager.artworkCacheEnabled
                val cachedFile = when {
                    !cacheEnabled -> null
                    song.isVideoTrack() -> VideoScanner.getValidCachedThumbnailFile(context, song.contentUri)
                    shouldGroupByAlbum -> ArtworkManager.getCachedFileForAlbum(context, song.albumId)
                        .takeIf { it.exists() && it.length() > 0L }
                    song.artworkExtracted && song.hasArtwork && resolvedTrackKey.isNotBlank() -> {
                        if (useThumb) {
                            PerTrackArtworkCache.thumbArtworkFileIfExists(context, resolvedTrackKey)
                                ?: PerTrackArtworkCache.fullArtworkFileIfExists(context, resolvedTrackKey)
                        } else {
                            PerTrackArtworkCache.fullArtworkFileIfExists(context, resolvedTrackKey)
                                ?: PerTrackArtworkCache.thumbArtworkFileIfExists(context, resolvedTrackKey)
                        }
                    }
                    else -> null
                }
                if (cachedFile != null) {
                    val cacheKey = if (shouldGroupByAlbum) {
                        "alb_${song.albumId}_${song.tagRevision}_$targetDim"
                    } else {
                        "webp_${resolvedTrackKey}_${song.dateModifiedSec}_${song.tagRevision}_$targetDim"
                    }
                    ImageRequest.Builder(context)
                        .data(cachedFile)
                        .allowHardware(false)
                        .memoryCacheKey(cacheKey)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.DISABLED)
                        .size(Size(targetDim, targetDim))
                        .crossfade(crossfade)
                        .build()
                } else {
                    ImageRequest.Builder(context)
                        .data(song.toArtworkRequest(groupByAlbum = shouldGroupByAlbum))
                        .allowHardware(false)
                        .diskCachePolicy(
                            if (song.isVideoTrack() || !cacheEnabled) CachePolicy.DISABLED else CachePolicy.ENABLED
                        )
                        .size(Size(targetDim, targetDim))
                        .crossfade(crossfade)
                        .build()
                }
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = "${song.title} artwork",
                contentScale = if (preserveAspectRatio) ContentScale.Fit else ContentScale.Crop,
                onSuccess = { isImageLoaded = true },
                onError = { isImageLoaded = false },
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
    cornerRadius: Dp = 12.dp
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
