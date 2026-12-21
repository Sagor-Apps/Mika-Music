package dev.sagor.mika.youtube.ui.components

import android.view.TextureView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import coil.ImageLoader
import coil.compose.SubcomposeAsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import dev.sagor.mika.ui.components.MikaSlimSlider
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.util.Formatters
import dev.sagor.mika.youtube.data.YouTubeSessionController
import dev.sagor.mika.youtube.data.auth.GoogleSessionWebViewLogin

val LocalYouTubeImageLoader = compositionLocalOf<ImageLoader?> { null }
val LocalYouTubeSessionLogin = compositionLocalOf<GoogleSessionWebViewLogin?> { null }

@Composable
fun YouTubeImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackTitle: String = ""
) {
    val context = LocalContext.current
    val loader = LocalYouTubeImageLoader.current ?: context.imageLoader

    if (url.isBlank()) {
        YouTubePlaceholderBox(title = fallbackTitle, modifier = modifier)
        return
    }

    SubcomposeAsyncImage(
        model = ImageRequest.Builder(context)
            .data(url)
            .crossfade(true)
            .build(),
        imageLoader = loader,
        contentDescription = contentDescription,
        contentScale = contentScale,
        loading = {
            YouTubePlaceholderBox(title = fallbackTitle, modifier = Modifier.fillMaxSize())
        },
        error = {
            YouTubePlaceholderBox(title = fallbackTitle, modifier = Modifier.fillMaxSize())
        },
        modifier = modifier
    )
}

@Composable
private fun YouTubePlaceholderBox(
    title: String,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(
                    container,
                    primary.copy(alpha = 0.22f)
                )
            )
        )
    ) {
        val initial = title.trim().firstOrNull()?.uppercaseChar()?.toString()
        if (initial != null) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Icon(
                imageVector = MikaIcons.VideoLinear,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

/**
 * Isolated player host slot for Watch screen.
 * Renders real Media3 ExoPlayer video via [TextureView] when a stream is active, while keeping
 * thumbnail preview, resolving spinner, error/retry, and offline states cleanly layered.
 */
@Composable
fun YouTubePlayerHost(
    videoId: String,
    thumbnailUrl: String,
    title: String,
    durationText: String,
    resumePositionMs: Long,
    isOnline: Boolean,
    onRetry: () -> Unit,
    isPlaying: Boolean = false,
    playbackSpeed: Float = 1.0f,
    qualityLabel: String = "Auto",
    isLooping: Boolean = false,
    hasNext: Boolean = false,
    onSeekTo: ((Long) -> Unit)? = null,
    onSeekBy: ((Long) -> Unit)? = null,
    onSkipNext: (() -> Unit)? = null,
    onOpenSpeedPicker: (() -> Unit)? = null,
    onOpenQualityPicker: (() -> Unit)? = null,
    player: ExoPlayer? = null,
    isResolving: Boolean = false,
    streamError: String? = null,
    hasVideoSurface: Boolean = false,
    onRetryStream: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val totalDurationMs = remember(durationText, resumePositionMs) {
        YouTubeSessionController.parseDurationMs(durationText).coerceAtLeast(resumePositionMs)
    }
    var controlsVisible by remember(videoId) { mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(isPlaying, hasVideoSurface, isResolving, streamError, controlsVisible) {
        if (isOnline && isPlaying && hasVideoSurface && !isResolving && streamError == null && controlsVisible) {
            kotlinx.coroutines.delay(3_000L)
            controlsVisible = false
        } else if (!isPlaying || !hasVideoSurface || isResolving || streamError != null) {
            controlsVisible = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
            .testTag("youtube_player_host_$videoId")
    ) {
        YouTubeImage(
            url = thumbnailUrl,
            contentDescription = title,
            fallbackTitle = title,
            modifier = Modifier.fillMaxSize()
        )

        if (isOnline && player != null && hasVideoSurface && streamError == null) {
            var textureRef by remember(player, videoId) { mutableStateOf<TextureView?>(null) }
            DisposableEffect(player, videoId) {
                onDispose {
                    textureRef?.let { view ->
                        runCatching { player.clearVideoTextureView(view) }
                    }
                    textureRef = null
                }
            }
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        textureRef = this
                        player.setVideoTextureView(this)
                    }
                },
                update = { view ->
                    if (textureRef !== view) {
                        textureRef = view
                        player.setVideoTextureView(view)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("youtube_player_video_surface")
            )
            // Dedicated sibling tap target behind controls so child buttons/labels keep separate semantics
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) {
                        controlsVisible = !controlsVisible
                    }
            )
        }

        if (!isOnline || controlsVisible || !hasVideoSurface || isResolving || streamError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = if (hasVideoSurface && isPlaying) 0.34f else if (isOnline) 0.50f else 0.72f),
                                Color.Black.copy(alpha = if (hasVideoSurface && isPlaying) 0.08f else if (isOnline) 0.30f else 0.62f),
                                Color.Black.copy(alpha = if (hasVideoSurface && isPlaying) 0.52f else if (isOnline) 0.72f else 0.78f)
                            )
                        )
                    )
            )
        }

        if (isOnline) {
            if (controlsVisible || !hasVideoSurface || isResolving || streamError != null) {
            // Top bar badges (Quality, Speed, Loop, Live Equalizer)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                if (isPlaying) {
                    PlayingMiniBars()
                }
                if (isLooping) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                    ) {
                        Text(
                            text = "Loop",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (onOpenSpeedPicker != null) {
                    Surface(
                        onClick = onOpenSpeedPicker,
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = if (playbackSpeed % 1f == 0f) "${playbackSpeed.toInt()}.0x" else "${playbackSpeed}x",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (onOpenQualityPicker != null) {
                    Surface(
                        onClick = onOpenQualityPicker,
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = qualityLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Center transport bar
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    if (onSeekBy != null) {
                        IconButton(
                            onClick = { onSeekBy(-10_000L) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                                .testTag("yt_player_rewind_10")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isResolving) {
                                if (streamError != null && onRetryStream != null) {
                                    onRetryStream()
                                } else {
                                    onRetry()
                                }
                            }
                            .testTag("yt_player_play_pause_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isResolving) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(26.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = when {
                                        streamError != null -> MikaIcons.Refresh
                                        isPlaying -> MikaIcons.PauseBold
                                        else -> Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = when {
                                        streamError != null -> "Retry playback"
                                        isPlaying -> "Pause video"
                                        else -> "Play video"
                                    },
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }

                    if (onSeekBy != null) {
                        IconButton(
                            onClick = { onSeekBy(10_000L) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                                .testTag("yt_player_forward_10")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    if (hasNext && onSkipNext != null) {
                        IconButton(
                            onClick = onSkipNext,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                                .testTag("yt_player_next_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next video",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        isResolving -> "Resolving stream..."
                        streamError != null -> streamError
                        isPlaying && hasVideoSurface -> "Playing · $qualityLabel"
                        isPlaying -> "Playing · Audio synced"
                        else -> "Tap play to start theater & mini player"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (streamError != null) MaterialTheme.colorScheme.errorContainer else Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag(
                        if (streamError != null) "youtube_player_stream_error" else "youtube_player_online_placeholder"
                    )
                )
            }

            // Bottom scrub bar & duration
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = Formatters.formatDuration(resumePositionMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    if (durationText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (durationText.equals("LIVE", ignoreCase = true)) Color(0xFFDC2626) else Color.Black.copy(alpha = 0.72f)
                        ) {
                            Text(
                                text = durationText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (totalDurationMs > 0L && onSeekTo != null) {
                    var isDragging by remember { mutableStateOf(false) }
                    var dragFraction by remember { mutableFloatStateOf(0f) }
                    val currentFraction = (resumePositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                    MikaSlimSlider(
                        value = if (isDragging) dragFraction else currentFraction,
                        onValueChange = { frac ->
                            isDragging = true
                            dragFraction = frac
                        },
                        onValueChangeFinished = {
                            isDragging = false
                            onSeekTo((dragFraction * totalDurationMs).toLong())
                        },
                        accentColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.32f),
                        trackHeight = 3.dp,
                        thumbRadius = 5.5.dp,
                        touchHeight = 26.dp,
                        throttleMs = 0L,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("yt_player_seek_slider")
                    )
                }
            }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = "Offline",
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Internet required to play",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("youtube_player_offline_message")
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("youtube_player_retry_button")
                ) {
                    Icon(
                        imageVector = MikaIcons.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Retry", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PlayingMiniBars() {
    val infinite = rememberInfiniteTransition(label = "yt_eq")
    val b1 by infinite.animateFloat(0.35f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val b2 by infinite.animateFloat(1f, 0.3f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "b2")
    val b3 by infinite.animateFloat(0.4f, 0.95f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "b3")
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.62f)
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
        ) {
            listOf(b1, b2, b3).forEach { frac ->
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height((12f * frac).dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}
