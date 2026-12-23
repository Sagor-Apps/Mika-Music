package dev.sagor.mika.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SubpageHeaderStyle
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily

@Composable
fun SubpageHeader(
    style: SubpageHeaderStyle,
    title: String,
    subtitle: String,
    backdropSong: Song?,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    artworkContent: @Composable (Modifier, Dp) -> Unit,
    primaryActionLabel: String = "Play All",
    actionsEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    badgeText: String? = null
) {
    val accent = MaterialTheme.colorScheme.primary
    val mikaColors = LocalMikaColors.current
    val headingFont = LocalMikaHeadingFontFamily.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("subpage_header_${style.name.lowercase()}")
    ) {
        when (style) {
            SubpageHeaderStyle.COMPACT -> {
                MikaGlassSurface(
                    shape = RoundedCornerShape(20.dp),
                    tintColor = accent,
                    tintStrength = if (mikaColors.isDark) 0.12f else 0.08f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            artworkContent(Modifier.size(80.dp), 16.dp)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (!badgeText.isNullOrBlank()) {
                                    HeaderBadge(badgeText, accent)
                                }
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = headingFont,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.3).sp
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onPlayAll,
                                enabled = actionsEnabled,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(primaryActionLabel, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = onShuffle,
                                enabled = actionsEnabled,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(MikaIcons.Shuffle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Shuffle", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }

            SubpageHeaderStyle.BANNER -> {
                MikaGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    tintColor = accent,
                    tintStrength = if (mikaColors.isDark) 0.14f else 0.09f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            accent.copy(alpha = if (mikaColors.isDark) 0.22f else 0.14f),
                                            mikaColors.accentSecondary.copy(alpha = 0.09f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            artworkContent(Modifier.size(98.dp), 18.dp)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (!badgeText.isNullOrBlank()) {
                                    HeaderBadge(badgeText, accent)
                                }
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = headingFont,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.3).sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onPlayAll,
                                        enabled = actionsEnabled,
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(primaryActionLabel, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = onShuffle,
                                        enabled = actionsEnabled,
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(MikaIcons.Shuffle, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Shuffle", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SubpageHeaderStyle.HERO_BANNER -> {
                val shape = RoundedCornerShape(26.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .height(256.dp)
                        .clip(shape)
                        .border(BorderStroke(1.dp, mikaGlassBorderBrush()), shape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accent.copy(alpha = 0.58f),
                                    mikaColors.accentSecondary.copy(alpha = 0.36f),
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                            )
                        )
                ) {
                    if (backdropSong != null) {
                        TrackArtwork(
                            song = backdropSong,
                            cornerRadius = 0.dp,
                            bitmapSizePx = 720,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to Color.Black.copy(alpha = 0.14f),
                                        0.42f to Color.Black.copy(alpha = 0.44f),
                                        1f to Color.Black.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!badgeText.isNullOrBlank()) {
                            HeaderBadge(badgeText, Color.White, containerAlpha = 0.22f)
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = headingFont,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.84f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onPlayAll,
                                enabled = actionsEnabled,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(primaryActionLabel, fontWeight = FontWeight.Bold)
                            }
                            FilledTonalButton(
                                onClick = onShuffle,
                                enabled = actionsEnabled,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.22f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(MikaIcons.Shuffle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Shuffle", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            SubpageHeaderStyle.LAYERED -> {
                MikaGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    tintColor = accent,
                    tintStrength = if (mikaColors.isDark) 0.11f else 0.07f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(196.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(152.dp)
                                    .offset(x = (-18).dp, y = (-6).dp)
                                    .rotate(-8f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(accent.copy(alpha = 0.28f))
                            )
                            Box(
                                modifier = Modifier
                                    .size(152.dp)
                                    .offset(x = 18.dp, y = (-4).dp)
                                    .rotate(8f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(mikaColors.accentSecondary.copy(alpha = 0.25f))
                            )
                            artworkContent(Modifier.size(168.dp), 22.dp)
                        }
                        Spacer(Modifier.height(10.dp))
                        if (!badgeText.isNullOrBlank()) {
                            HeaderBadge(badgeText, accent)
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = headingFont,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        HeaderActionRow(
                            primaryActionLabel = primaryActionLabel,
                            actionsEnabled = actionsEnabled,
                            onPlayAll = onPlayAll,
                            onShuffle = onShuffle
                        )
                    }
                }
            }

            SubpageHeaderStyle.BLUR_BACKDROP -> {
                val shape = RoundedCornerShape(26.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .heightIn(min = 278.dp)
                        .clip(shape)
                        .border(BorderStroke(1.dp, mikaGlassBorderBrush()), shape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center
                ) {
                    if (backdropSong != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        TrackArtwork(
                            song = backdropSong,
                            cornerRadius = 0.dp,
                            bitmapSizePx = 240,
                            modifier = Modifier
                                .matchParentSize()
                                .blur(28.dp)
                                .alpha(0.58f)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            accent.copy(alpha = 0.36f),
                                            mikaColors.accentSecondary.copy(alpha = 0.18f),
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        )
                                    )
                                )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.16f),
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.56f),
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        artworkContent(Modifier.size(144.dp), 22.dp)
                        Spacer(Modifier.height(12.dp))
                        if (!badgeText.isNullOrBlank()) {
                            HeaderBadge(badgeText, accent)
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = headingFont,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(14.dp))
                        HeaderActionRow(
                            primaryActionLabel = primaryActionLabel,
                            actionsEnabled = actionsEnabled,
                            onPlayAll = onPlayAll,
                            onShuffle = onShuffle
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderBadge(
    text: String,
    tint: Color,
    containerAlpha: Float = 0.16f
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = containerAlpha),
        border = BorderStroke(0.8.dp, tint.copy(alpha = (containerAlpha + 0.16f).coerceAtMost(0.55f)))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp
            ),
            color = tint,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun HeaderActionRow(
    primaryActionLabel: String,
    actionsEnabled: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = onPlayAll,
            enabled = actionsEnabled,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(primaryActionLabel, fontWeight = FontWeight.Bold)
        }
        FilledTonalButton(
            onClick = onShuffle,
            enabled = actionsEnabled,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Icon(MikaIcons.Shuffle, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Shuffle", fontWeight = FontWeight.Bold)
        }
    }
}
