package dev.sagor.mika.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import kotlin.math.roundToLong

private val WaveformPattern = floatArrayOf(
    0.34f, 0.56f, 0.42f, 0.78f, 0.52f, 0.30f, 0.64f, 0.46f,
    0.88f, 0.62f, 0.36f, 0.54f, 0.40f, 0.72f, 0.48f, 0.32f,
    0.66f, 0.50f, 0.80f, 0.58f, 0.34f, 0.44f, 0.60f, 0.38f,
    0.74f, 0.46f, 0.30f, 0.58f, 0.42f, 0.68f, 0.50f, 0.36f
)

private fun formatMusicTotalDuration(totalDurationMs: Long): String {
    if (totalDurationMs <= 0L) return "0 m of music"
    val totalMinutes = (totalDurationMs / 60_000.0).roundToLong()
    return if (totalMinutes >= 60L) {
        val hours = totalMinutes / 60L
        "$hours h of music"
    } else {
        "${totalMinutes.coerceAtLeast(1L)} m of music"
    }
}

@Composable
fun HomeLibraryStatsSection(
    songsCount: Int,
    totalDurationMs: Long,
    albumsCount: Int,
    artistsCount: Int,
    onSongsClick: () -> Unit,
    onShuffleAllClick: () -> Unit,
    onAlbumsClick: () -> Unit,
    onArtistsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mikaColors = LocalMikaColors.current
    val isDark = mikaColors.isDark
    val surfaceBase = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White
    val onCard = MaterialTheme.colorScheme.onSurface
    val onCardMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val secondary = mikaColors.accentSecondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val borderStroke = BorderStroke(
        width = 1.dp,
        color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.90f)
    )
    val durationLabel = remember(totalDurationMs) { formatMusicTotalDuration(totalDurationMs) }
    val cardShape = RoundedCornerShape(28.dp)

    val songsTintStart = lerp(surfaceBase, primary, if (isDark) 0.12f else 0.05f)
    val songsTintEnd = lerp(surfaceBase, primary, if (isDark) 0.30f else 0.21f)

    val albumsTintStart = lerp(surfaceBase, tertiary, if (isDark) 0.11f else 0.04f)
    val albumsTintEnd = lerp(surfaceBase, tertiary, if (isDark) 0.28f else 0.20f)

    val artistsTintStart = lerp(surfaceBase, secondary, if (isDark) 0.11f else 0.04f)
    val artistsTintEnd = lerp(surfaceBase, secondary, if (isDark) 0.28f else 0.19f)

    val chevronBg = onCard.copy(alpha = if (isDark) 0.14f else 0.08f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(228.dp)
            .testTag("home_library_stats_section"),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left full-height Songs card
        Surface(
            shape = cardShape,
            color = Color.Transparent,
            border = borderStroke,
            modifier = Modifier
                .weight(1.06f)
                .fillMaxHeight()
                .mikaClayElevation(
                    cornerRadius = 28.dp,
                    isDark = isDark,
                    tintColor = primary,
                    elevationDp = 9.dp
                )
                .clip(cardShape)
                .clickable(onClick = onSongsClick)
                .testTag("home_stats_songs_card")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(songsTintStart, songsTintEnd)))
            ) {
                // Decorative vertical waveform bars across the middle
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .align(Alignment.Center)
                        .padding(top = 18.dp)
                ) {
                    val count = WaveformPattern.size
                    val step = size.width / count
                    val barW = (step * 0.44f).coerceAtLeast(2.dp.toPx())
                    val centerY = size.height / 2f
                    val barColor = onCard.copy(alpha = if (isDark) 0.22f else 0.16f)
                    for (i in 0 until count) {
                        val h = size.height * WaveformPattern[i]
                        val x = i * step + (step - barW) / 2f
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, centerY - h / 2f),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SONGS",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.2.sp
                                ),
                                color = onCardMuted,
                                maxLines = 1
                            )
                            Text(
                                text = songsCount.toString(),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = LocalMikaHeadingFontFamily.current,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 38.sp,
                                    lineHeight = 42.sp
                                ),
                                color = onCard,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = durationLabel,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = onCardMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(chevronBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MikaIcons.ArrowRight,
                                contentDescription = "Open songs",
                                tint = onCard,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Bottom-left Shuffle all pill
                    Surface(
                        onClick = onShuffleAllClick,
                        shape = RoundedCornerShape(50),
                        color = if (isDark) {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                        } else {
                            Color.White
                        },
                        shadowElevation = 4.dp,
                        border = BorderStroke(
                            1.dp,
                            if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.95f)
                        ),
                        modifier = Modifier
                            .height(44.dp)
                            .mikaClayElevation(
                                cornerRadius = 22.dp,
                                isDark = isDark,
                                tintColor = primary,
                                elevationDp = 5.dp
                            )
                            .testTag("home_stats_shuffle_all_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Shuffle,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Shuffle all",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = primary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Right column: Albums (top) + Artists (bottom)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top-right Albums card
            Surface(
                shape = cardShape,
                color = Color.Transparent,
                border = borderStroke,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .mikaClayElevation(
                        cornerRadius = 28.dp,
                        isDark = isDark,
                        tintColor = tertiary,
                        elevationDp = 8.dp
                    )
                    .clip(cardShape)
                    .clickable(onClick = onAlbumsClick)
                    .testTag("home_stats_albums_card")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(albumsTintStart, albumsTintEnd)))
                ) {
                    // Subtle vinyl record concentric rings anchored bottom-right
                    Canvas(
                        modifier = Modifier
                            .size(110.dp)
                            .align(Alignment.BottomEnd)
                            .offset(x = 24.dp, y = 26.dp)
                    ) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxR = size.minDimension / 2f
                        val discFill = onCard.copy(alpha = if (isDark) 0.16f else 0.22f)
                        val ringColor = onCard.copy(alpha = if (isDark) 0.18f else 0.16f)
                        drawCircle(color = discFill, radius = maxR, center = center)
                        drawCircle(color = ringColor, radius = maxR * 0.84f, center = center, style = Stroke(1.4.dp.toPx()))
                        drawCircle(color = ringColor, radius = maxR * 0.68f, center = center, style = Stroke(1.2.dp.toPx()))
                        drawCircle(color = ringColor, radius = maxR * 0.52f, center = center, style = Stroke(1.2.dp.toPx()))
                        drawCircle(color = onCard.copy(alpha = if (isDark) 0.28f else 0.30f), radius = maxR * 0.30f, center = center)
                        drawCircle(color = albumsTintEnd, radius = maxR * 0.08f, center = center)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ALBUMS",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.2.sp
                                ),
                                color = onCardMuted,
                                maxLines = 1
                            )
                            Text(
                                text = albumsCount.toString(),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = LocalMikaHeadingFontFamily.current,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 32.sp
                                ),
                                color = onCard,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(chevronBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MikaIcons.ArrowRight,
                                contentDescription = "Open albums",
                                tint = onCard,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // Bottom-right Artists card
            Surface(
                shape = cardShape,
                color = Color.Transparent,
                border = borderStroke,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .mikaClayElevation(
                        cornerRadius = 28.dp,
                        isDark = isDark,
                        tintColor = secondary,
                        elevationDp = 8.dp
                    )
                    .clip(cardShape)
                    .clickable(onClick = onArtistsClick)
                    .testTag("home_stats_artists_card")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(artistsTintStart, artistsTintEnd)))
                ) {
                    // 3 overlapping circular grouped-avatar icons anchored bottom-right
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 10.dp, bottom = 10.dp)
                            .width(74.dp)
                            .height(34.dp)
                    ) {
                        listOf(0.dp, 20.dp, 40.dp).forEach { xOffset ->
                            Box(
                                modifier = Modifier
                                    .offset(x = xOffset)
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(onCard.copy(alpha = if (isDark) 0.16f else 0.18f))
                                    .border(1.5.dp, onCard.copy(alpha = if (isDark) 0.30f else 0.34f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MikaIcons.User,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = if (isDark) 0.72f else 0.90f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ARTISTS",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.2.sp
                                ),
                                color = onCardMuted,
                                maxLines = 1
                            )
                            Text(
                                text = artistsCount.toString(),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = LocalMikaHeadingFontFamily.current,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 32.sp
                                ),
                                color = onCard,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(chevronBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MikaIcons.ArrowRight,
                                contentDescription = "Open artists",
                                tint = onCard,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
