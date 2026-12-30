package dev.sagor.mika.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.model.PlayingTrackHighlightStyle
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.model.isVideoTrack
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaActualArtworkInLists
import dev.sagor.mika.ui.theme.LocalMikaColors
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.vector.ImageVector
import dev.sagor.mika.model.ArtworkGestureAction
import dev.sagor.mika.ui.theme.LocalMikaListArtworkGestures
import dev.sagor.mika.ui.theme.LocalMikaOnListArtworkGesture
import dev.sagor.mika.ui.theme.LocalMikaPlayingHighlightStyle
import dev.sagor.mika.ui.theme.LocalMikaSongTileStyle
import dev.sagor.mika.ui.theme.LocalMikaTrackSwipeEnabled
import dev.sagor.mika.ui.theme.LocalMikaTrackTileConfig
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRow(
    song: Song,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    showLyricsBadge: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit,
    onLyricsBadgeClick: (() -> Unit)? = null,
    onLyricsBadgeLongClick: (() -> Unit)? = null,
    showLikeButton: Boolean = false,
    swipeLeftAction: TrackSwipeAction = TrackSwipeAction.NONE,
    swipeRightAction: TrackSwipeAction = TrackSwipeAction.NONE,
    onToggleFavorite: ((Song) -> Unit)? = null,
    onExecuteSwipeAction: ((Song, TrackSwipeAction) -> Unit)? = null,
    onRateAndMood: ((Song) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val mikaColors = LocalMikaColors.current
    val secondaryAccent = mikaColors.accentSecondary
    val shape = remember(mikaColors.cornerRadiusDp) {
        RoundedCornerShape(mikaColors.cornerRadiusDp.coerceIn(10, 14).dp)
    }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 82.dp.toPx() }
    val maxSwipePx = with(density) { 116.dp.toPx() }
    val offsetX = remember(song.id) { Animatable(0f) }

    val swipeEnabled = LocalMikaTrackSwipeEnabled.current
    val highlightStyle = LocalMikaPlayingHighlightStyle.current
    val tileStyle = LocalMikaSongTileStyle.current
    val tileConfig = LocalMikaTrackTileConfig.current
    val tileShape = remember(mikaColors.cornerRadiusDp, tileStyle, highlightStyle, isCurrentTrack) {
        when {
            (isCurrentTrack && highlightStyle == PlayingTrackHighlightStyle.FULL_RECTANGLE) ||
                tileStyle == SongTileStyle.DIVIDER_FLAT -> RoundedCornerShape(0.dp)
            tileStyle == SongTileStyle.COMPACT_DENSE -> RoundedCornerShape(mikaColors.cornerRadiusDp.coerceIn(8, 12).dp)
            tileStyle == SongTileStyle.GLASS_TILE -> RoundedCornerShape(mikaColors.cornerRadiusDp.coerceIn(12, 14).dp)
            else -> shape
        }
    }
    val auroraGlowBrush = remember(accent, secondaryAccent) {
        Brush.horizontalGradient(
            listOf(
                accent.copy(alpha = 0.22f),
                secondaryAccent.copy(alpha = 0.08f)
            )
        )
    }
    val neonBorderBrush = remember(accent, secondaryAccent) {
        Brush.horizontalGradient(listOf(accent, secondaryAccent))
    }
    val leftBarBrush = remember(accent, secondaryAccent) {
        Brush.verticalGradient(listOf(accent, secondaryAccent))
    }
    val badgeShape4 = remember { RoundedCornerShape(4.dp) }
    val badgeShape6 = remember { RoundedCornerShape(6.dp) }
    val latestSong by rememberUpdatedState(song)
    val latestSwipeLeft by rememberUpdatedState(swipeLeftAction)
    val latestSwipeRight by rememberUpdatedState(swipeRightAction)
    val latestOnSwipe by rememberUpdatedState(onExecuteSwipeAction)
    val canSwipe = swipeEnabled && !isSelectionMode && onExecuteSwipeAction != null &&
        (swipeLeftAction != TrackSwipeAction.NONE || swipeRightAction != TrackSwipeAction.NONE)

    val rowBackground = when {
        isSelected -> Modifier
            .background(accent.copy(alpha = 0.16f))
            .then(
                if (tileStyle == SongTileStyle.ELEVATED_CARD || tileStyle == SongTileStyle.GLASS_TILE) {
                    Modifier.border(1.dp, accent.copy(alpha = 0.45f), tileShape)
                } else Modifier
            )
        isCurrentTrack -> when (highlightStyle) {
            PlayingTrackHighlightStyle.AURORA_GLOW -> Modifier
                .background(auroraGlowBrush)
                .border(1.3.dp, accent.copy(alpha = 0.65f), tileShape)
            PlayingTrackHighlightStyle.LEFT_ACCENT_BAR -> Modifier
                .background(accent.copy(alpha = 0.12f))
            PlayingTrackHighlightStyle.GLASS_PILL -> Modifier
                .background(mikaColors.glassSurface)
                .border(1.dp, accent.copy(alpha = 0.45f), tileShape)
            PlayingTrackHighlightStyle.NEON_BORDER -> Modifier
                .background(accent.copy(alpha = 0.07f))
                .border(
                    width = 1.6.dp,
                    brush = neonBorderBrush,
                    shape = tileShape
                )
            PlayingTrackHighlightStyle.SUBTLE_TINT -> Modifier
                .background(accent.copy(alpha = 0.10f))
            PlayingTrackHighlightStyle.FULL_RECTANGLE -> Modifier
                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (mikaColors.isDark) 0.72f else 0.88f))
        }
        else -> when (tileStyle) {
            SongTileStyle.CLASSIC_ROW,
            SongTileStyle.COMPACT_DENSE,
            SongTileStyle.DIVIDER_FLAT -> Modifier
            SongTileStyle.ELEVATED_CARD -> Modifier
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f), tileShape)
            SongTileStyle.GLASS_TILE -> Modifier
                .background(mikaColors.glassSurface.copy(alpha = if (mikaColors.isDark) 0.54f else 0.72f))
                .border(1.dp, mikaColors.glassBorder, tileShape)
            SongTileStyle.SHOWCASE_META -> Modifier
                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f))
                .border(1.dp, accent.copy(alpha = 0.18f), tileShape)
        }
    }

    val swipeDirection by remember {
        derivedStateOf {
            val x = offsetX.value
            when {
                x > 14f -> 1
                x < -14f -> -1
                else -> 0
            }
        }
    }
    val activeSwipeAction = when (swipeDirection) {
        1 -> swipeRightAction
        -1 -> swipeLeftAction
        else -> TrackSwipeAction.NONE
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (tileStyle == SongTileStyle.ELEVATED_CARD ||
                    tileStyle == SongTileStyle.GLASS_TILE ||
                    tileStyle == SongTileStyle.SHOWCASE_META
                ) {
                    Modifier.padding(vertical = 2.dp)
                } else Modifier
            )
            .clip(tileShape)
    ) {
        if (canSwipe && activeSwipeAction != TrackSwipeAction.NONE) {
            SongRowSwipeBackdrop(
                activeSwipeAction = activeSwipeAction,
                isFavorite = song.isFavorite,
                isRight = swipeDirection > 0,
                offsetProvider = { offsetX.value },
                swipeThresholdPx = swipeThresholdPx,
                accent = accent,
                shape = shape,
                modifier = Modifier.matchParentSize()
            )
        }

        val startPad = when {
            tileStyle == SongTileStyle.ELEVATED_CARD || tileStyle == SongTileStyle.GLASS_TILE || tileStyle == SongTileStyle.SHOWCASE_META -> 10.dp
            else -> 8.dp
        }
        val endPad = 0.dp
        val verticalPad = when (tileStyle) {
            SongTileStyle.COMPACT_DENSE -> 5.dp
            SongTileStyle.ELEVATED_CARD, SongTileStyle.GLASS_TILE -> 9.dp
            SongTileStyle.SHOWCASE_META -> 10.dp
            SongTileStyle.CLASSIC_ROW, SongTileStyle.DIVIDER_FLAT -> 8.dp
        }
        val baseArtSize = when (tileStyle) {
            SongTileStyle.COMPACT_DENSE -> 44.dp
            SongTileStyle.SHOWCASE_META -> 62.dp
            else -> 54.dp
        }
        val artSize = if (tileConfig.thumbnailSizeDp > 0) tileConfig.thumbnailSizeDp.dp else baseArtSize
        val artCorner = when (tileStyle) {
            SongTileStyle.COMPACT_DENSE -> 9.dp
            SongTileStyle.SHOWCASE_META -> 13.dp
            SongTileStyle.DIVIDER_FLAT -> 6.dp
            else -> 11.dp
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (tileConfig.tileHeightDp > 0) {
                        Modifier.heightIn(min = tileConfig.tileHeightDp.dp)
                    } else Modifier
                )
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .clip(tileShape)
                .then(rowBackground)
                .then(
                    if (canSwipe) {
                        Modifier.pointerInput(song.id, swipeLeftAction, swipeRightAction) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    val x = offsetX.value
                                    val triggered = when {
                                        x >= swipeThresholdPx && latestSwipeRight != TrackSwipeAction.NONE -> latestSwipeRight
                                        x <= -swipeThresholdPx && latestSwipeLeft != TrackSwipeAction.NONE -> latestSwipeLeft
                                        else -> TrackSwipeAction.NONE
                                    }
                                    if (triggered != TrackSwipeAction.NONE) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        latestOnSwipe?.invoke(latestSong, triggered)
                                    }
                                    scope.launch {
                                        offsetX.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        offsetX.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                },
                                onHorizontalDrag = { _, dragAmount ->
                                    val damping = if (abs(offsetX.value) >= swipeThresholdPx) 0.42f else 0.92f
                                    val current = offsetX.value + dragAmount * damping
                                    val clamped = when {
                                        current > 0f && latestSwipeRight == TrackSwipeAction.NONE -> 0f
                                        current < 0f && latestSwipeLeft == TrackSwipeAction.NONE -> 0f
                                        else -> current.coerceIn(-maxSwipePx, maxSwipePx)
                                    }
                                    scope.launch { offsetX.snapTo(clamped) }
                                }
                            )
                        }
                    } else Modifier
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(start = startPad, end = endPad, top = verticalPad, bottom = verticalPad)
                .testTag("song_row_${song.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) accent else Color.Transparent)
                        .border(
                            width = 1.8.dp,
                            color = if (isSelected) accent else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = MikaIcons.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(mikaScaledIcon(16.dp))
                        )
                    }
                }
            }

            val listArtworkGestures = LocalMikaListArtworkGestures.current
            val latestOnListArtworkGesture by rememberUpdatedState(LocalMikaOnListArtworkGesture.current)
            val hasListArtworkGestures = !isSelectionMode && (
                listArtworkGestures.tapAction != ArtworkGestureAction.NONE ||
                    listArtworkGestures.doubleTapAction != ArtworkGestureAction.NONE ||
                    listArtworkGestures.longPressAction != ArtworkGestureAction.NONE ||
                    listArtworkGestures.swipeAction != ArtworkGestureAction.NONE
                )
            Box(
                modifier = Modifier
                    .size(artSize)
                    .then(
                        if (hasListArtworkGestures && listArtworkGestures.swipeAction != ArtworkGestureAction.NONE) {
                            Modifier.pointerInput(song.id, listArtworkGestures.swipeAction) {
                                var dragAccum = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { dragAccum = 0f },
                                    onDragCancel = { dragAccum = 0f },
                                    onHorizontalDrag = { change, dragAmount ->
                                        dragAccum += dragAmount
                                        if (abs(dragAccum) > 12f) change.consume()
                                    },
                                    onDragEnd = {
                                        if (abs(dragAccum) >= 42f) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            latestOnListArtworkGesture(
                                                latestSong,
                                                listArtworkGestures.swipeAction,
                                                if (dragAccum > 0f) 1 else -1
                                            )
                                        }
                                        dragAccum = 0f
                                    }
                                )
                            }
                        } else Modifier
                    )
                    .then(
                        if (hasListArtworkGestures) {
                            Modifier.pointerInput(
                                song.id,
                                listArtworkGestures.tapAction,
                                listArtworkGestures.doubleTapAction,
                                listArtworkGestures.longPressAction
                            ) {
                                detectTapGestures(
                                    onTap = {
                                        if (listArtworkGestures.tapAction != ArtworkGestureAction.NONE) {
                                            latestOnListArtworkGesture(latestSong, listArtworkGestures.tapAction, 0)
                                        } else {
                                            onClick()
                                        }
                                    },
                                    onDoubleTap = if (listArtworkGestures.doubleTapAction != ArtworkGestureAction.NONE) {
                                        {
                                            latestOnListArtworkGesture(latestSong, listArtworkGestures.doubleTapAction, 0)
                                        }
                                    } else null,
                                    onLongPress = {
                                        if (listArtworkGestures.longPressAction != ArtworkGestureAction.NONE) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            latestOnListArtworkGesture(latestSong, listArtworkGestures.longPressAction, 0)
                                        } else {
                                            onLongClick()
                                        }
                                    }
                                )
                            }
                        } else Modifier
                    )
                    .testTag("song_artwork_${song.id}")
            ) {
                TrackArtwork(
                    song = song,
                    cornerRadius = artCorner,
                    isCurrentTrack = isCurrentTrack,
                    isPlaying = isPlaying,
                    preserveAspectRatio = !tileConfig.forceSquared && LocalMikaActualArtworkInLists.current,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.width(if (tileStyle == SongTileStyle.COMPACT_DENSE) 10.dp else 12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (tileStyle == SongTileStyle.COMPACT_DENSE) 1.5.dp else 3.dp)
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = if (tileStyle == SongTileStyle.COMPACT_DENSE) 14.5.sp else 15.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isCurrentTrack) accent else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (song.isVideoTrack()) {
                        Box(
                            modifier = Modifier
                                .clip(badgeShape4)
                                .background(accent.copy(alpha = 0.14f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "VID",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }

                    if (showLyricsBadge && song.hasLyrics) {
                        val badgeMod = Modifier
                            .clip(badgeShape4)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                shape = badgeShape4
                            )
                            .let { base ->
                                if (onLyricsBadgeClick != null || onLyricsBadgeLongClick != null) {
                                    base.combinedClickable(
                                        onClick = { onLyricsBadgeClick?.invoke() ?: onClick() },
                                        onLongClick = onLyricsBadgeLongClick
                                    )
                                } else {
                                    base
                                }
                            }
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                        Box(modifier = badgeMod) {
                            Text(
                                text = "LYRICS",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (song.isFavorite && !showLikeButton) {
                        Icon(
                            imageVector = MikaIcons.HeartBold,
                            contentDescription = "Favorite",
                            tint = accent,
                            modifier = Modifier.size(mikaScaledIcon(14.dp))
                        )
                    }

                    if (song.rating > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(badgeShape4)
                                .then(
                                    if (onRateAndMood != null) Modifier.clickable { onRateAndMood(song) } else Modifier
                                )
                                .padding(horizontal = 2.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.StarFilled,
                                contentDescription = "Rated ${song.rating} stars",
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "${song.rating}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (song.mood.isNotBlank()) {
                        Surface(
                            shape = badgeShape6,
                            color = accent.copy(alpha = 0.14f),
                            modifier = if (onRateAndMood != null) Modifier.clickable { onRateAndMood(song) } else Modifier
                        ) {
                            Text(
                                text = song.mood,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                                color = accent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }

                    Text(
                        text = if (tileStyle == SongTileStyle.SHOWCASE_META) song.artist
                        else "${song.artist} · ${Formatters.formatDuration(song.durationMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isCurrentTrack) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (tileStyle == SongTileStyle.SHOWCASE_META) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = song.album.ifBlank { "Single" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = badgeShape6,
                            color = accent.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = Formatters.formatDuration(song.durationMs),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            if (!isSelectionMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showLikeButton && onToggleFavorite != null) {
                        Box(
                            contentAlignment = Alignment.CenterEnd,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onToggleFavorite(song) }
                                .testTag("song_like_${song.id}")
                        ) {
                            MikaFavoriteHeartIcon(
                                isFavorite = song.isFavorite,
                                activeColor = accent,
                                inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                contentDescription = if (song.isFavorite) "Unlike ${song.title}" else "Like ${song.title}",
                                modifier = Modifier
                                    .padding(end = 2.dp)
                                    .size(mikaScaledIcon(19.dp))
                            )
                        }
                    }

                    Box(
                        contentAlignment = if (showLikeButton && onToggleFavorite != null) {
                            Alignment.CenterStart
                        } else {
                            Alignment.Center
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onMoreClick)
                            .testTag("song_more_${song.id}")
                    ) {
                        Icon(
                            imageVector = MikaIcons.MoreVert,
                            contentDescription = "More options for ${song.title}",
                            tint = if (isCurrentTrack) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(
                                    start = if (showLikeButton && onToggleFavorite != null) 4.dp else 0.dp
                                )
                                .size(mikaScaledIcon(22.dp))
                        )
                    }
                }
            }
        }
        if (tileStyle == SongTileStyle.DIVIDER_FLAT) {
            androidx.compose.material3.HorizontalDivider(
                thickness = 0.6.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = artSize + 24.dp, end = 12.dp)
            )
        }
    }
}

@Composable
fun MikaSwipeableRow(
    key: Any,
    isFavorite: Boolean,
    swipeLeftAction: TrackSwipeAction,
    swipeRightAction: TrackSwipeAction,
    onExecuteSwipeAction: ((TrackSwipeAction) -> Unit)?,
    enabled: Boolean = true,
    shape: RoundedCornerShape = RoundedCornerShape(12.dp),
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 84.dp.toPx() }
    val maxSwipePx = with(density) { 126.dp.toPx() }
    val offsetX = remember(key) { Animatable(0f) }

    val latestSwipeLeft by rememberUpdatedState(swipeLeftAction)
    val latestSwipeRight by rememberUpdatedState(swipeRightAction)
    val latestOnSwipe by rememberUpdatedState(onExecuteSwipeAction)

    val canSwipe = enabled && onExecuteSwipeAction != null &&
        (swipeLeftAction != TrackSwipeAction.NONE || swipeRightAction != TrackSwipeAction.NONE)

    val swipeDirection by remember {
        derivedStateOf {
            val x = offsetX.value
            when {
                x > 14f -> 1
                x < -14f -> -1
                else -> 0
            }
        }
    }
    val activeSwipeAction = when (swipeDirection) {
        1 -> swipeRightAction
        -1 -> swipeLeftAction
        else -> TrackSwipeAction.NONE
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
    ) {
        if (canSwipe && activeSwipeAction != TrackSwipeAction.NONE) {
            SongRowSwipeBackdrop(
                activeSwipeAction = activeSwipeAction,
                isFavorite = isFavorite,
                isRight = swipeDirection > 0,
                offsetProvider = { offsetX.value },
                swipeThresholdPx = swipeThresholdPx,
                accent = accent,
                shape = shape,
                modifier = Modifier.matchParentSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .then(
                    if (canSwipe) {
                        Modifier.pointerInput(key, swipeLeftAction, swipeRightAction) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    val x = offsetX.value
                                    val triggered = when {
                                        x >= swipeThresholdPx && latestSwipeRight != TrackSwipeAction.NONE -> latestSwipeRight
                                        x <= -swipeThresholdPx && latestSwipeLeft != TrackSwipeAction.NONE -> latestSwipeLeft
                                        else -> TrackSwipeAction.NONE
                                    }
                                    if (triggered != TrackSwipeAction.NONE) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        latestOnSwipe?.invoke(triggered)
                                    }
                                    scope.launch {
                                        offsetX.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        offsetX.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                },
                                onHorizontalDrag = { _, dragAmount ->
                                    val damping = if (abs(offsetX.value) >= swipeThresholdPx) 0.42f else 0.92f
                                    val current = offsetX.value + dragAmount * damping
                                    val clamped = when {
                                        current > 0f && latestSwipeRight == TrackSwipeAction.NONE -> 0f
                                        current < 0f && latestSwipeLeft == TrackSwipeAction.NONE -> 0f
                                        else -> current.coerceIn(-maxSwipePx, maxSwipePx)
                                    }
                                    scope.launch { offsetX.snapTo(clamped) }
                                }
                            )
                        }
                    } else Modifier
                )
        ) {
            content()
        }
    }
}

@Composable
private fun SongRowSwipeBackdrop(
    activeSwipeAction: TrackSwipeAction,
    isFavorite: Boolean,
    isRight: Boolean,
    offsetProvider: () -> Float,
    swipeThresholdPx: Float,
    accent: Color,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    val ready by remember(swipeThresholdPx) {
        derivedStateOf { abs(offsetProvider()) >= swipeThresholdPx }
    }
    val iconScale by animateFloatAsState(
        targetValue = if (ready) 1.16f else 0.90f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "swipe_icon_scale"
    )
    val badgeTint = activeSwipeAction.swipeTint(accent, MaterialTheme.colorScheme.error)
    val actionIcon = activeSwipeAction.swipeIcon(isFavorite)
    val backdropBrush = remember(badgeTint, isRight) {
        Brush.horizontalGradient(
            if (isRight) {
                listOf(
                    badgeTint.copy(alpha = 0.24f),
                    badgeTint.copy(alpha = 0.04f)
                )
            } else {
                listOf(
                    badgeTint.copy(alpha = 0.04f),
                    badgeTint.copy(alpha = 0.24f)
                )
            }
        )
    }
    Row(
        modifier = modifier
            .graphicsLayer {
                alpha = (abs(offsetProvider()) / swipeThresholdPx).coerceIn(0.35f, 1f)
            }
            .background(backdropBrush, shape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (isRight) Arrangement.Start else Arrangement.End
    ) {
        Surface(
            shape = CircleShape,
            color = badgeTint.copy(alpha = if (ready) 0.24f else 0.14f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isRight) {
                    Icon(
                        actionIcon,
                        contentDescription = activeSwipeAction.label,
                        tint = badgeTint,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                    )
                    Text(
                        text = activeSwipeAction.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = badgeTint
                    )
                } else {
                    Text(
                        text = activeSwipeAction.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = badgeTint
                    )
                    Icon(
                        actionIcon,
                        contentDescription = activeSwipeAction.label,
                        tint = badgeTint,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                    )
                }
            }
        }
    }
}

internal fun TrackSwipeAction.swipeIcon(isFavorite: Boolean): ImageVector = when (this) {
    TrackSwipeAction.PLAY_NEXT -> MikaIcons.PlayNext
    TrackSwipeAction.ADD_TO_QUEUE -> MikaIcons.Queue
    TrackSwipeAction.FAVORITE -> if (isFavorite) MikaIcons.HeartLinear else MikaIcons.HeartBold
    TrackSwipeAction.ADD_TO_PLAYLIST -> MikaIcons.PlaylistAdd
    TrackSwipeAction.SHARE -> MikaIcons.Share
    TrackSwipeAction.TRASH -> MikaIcons.Trash
    TrackSwipeAction.SONG_INFO -> MikaIcons.InfoCircle
    TrackSwipeAction.EDIT_TAGS -> MikaIcons.TagEdit
    TrackSwipeAction.SET_AS_RINGTONE -> MikaIcons.VolumeHigh
    TrackSwipeAction.HIDE -> MikaIcons.EyeSlash
    TrackSwipeAction.GO_TO_ALBUM -> MikaIcons.Disc
    TrackSwipeAction.GO_TO_ARTIST -> MikaIcons.User
    TrackSwipeAction.RATE_MOOD -> MikaIcons.Mood
    TrackSwipeAction.COPY_OR_MOVE -> MikaIcons.FolderAdd
    TrackSwipeAction.SLEEP_TIMER -> MikaIcons.SleepTimer
    TrackSwipeAction.SPEED_PITCH -> MikaIcons.Speedometer
    TrackSwipeAction.NONE -> MikaIcons.Check
}

@Composable
fun MikaFavoriteHeartIcon(
    isFavorite: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val bounceScale = remember { Animatable(1f) }
    var previousFavorite by remember { mutableStateOf(isFavorite) }
    LaunchedEffect(isFavorite) {
        if (isFavorite && !previousFavorite) {
            bounceScale.snapTo(0.86f)
            bounceScale.animateTo(
                targetValue = 1.28f,
                animationSpec = tween(durationMillis = 120)
            )
            bounceScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        } else if (!isFavorite && previousFavorite) {
            bounceScale.animateTo(1f, tween(durationMillis = 120))
        }
        previousFavorite = isFavorite
    }

    val fillProgress by animateFloatAsState(
        targetValue = if (isFavorite) 1f else 0f,
        animationSpec = tween(durationMillis = if (isFavorite) 240 else 170),
        label = "heart_fill_progress"
    )
    val outlineTint = lerp(inactiveColor, activeColor, fillProgress)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.graphicsLayer {
            val s = bounceScale.value
            scaleX = s
            scaleY = s
        }
    ) {
        Icon(
            imageVector = MikaIcons.HeartLinear,
            contentDescription = contentDescription,
            tint = outlineTint,
            modifier = Modifier.fillMaxSize()
        )
        if (fillProgress > 0.01f) {
            Icon(
                imageVector = MikaIcons.HeartBold,
                contentDescription = null,
                tint = activeColor,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = fillProgress
                        scaleY = fillProgress
                        alpha = fillProgress
                    }
            )
        }
    }
}

internal fun TrackSwipeAction.swipeTint(accent: Color, errorColor: Color): Color = when (this) {
    TrackSwipeAction.TRASH -> errorColor
    else -> accent
}
