package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.model.LibraryTabStyle
import dev.sagor.mika.model.PlayingTrackHighlightStyle
import dev.sagor.mika.model.SongTileStyle

@Composable
internal fun LibraryTabStyleMiniPreview(
    style: LibraryTabStyle,
    accent: Color
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (style) {
            LibraryTabStyle.PILLS -> {
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accent)
                )
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surface)
                )
            }
            LibraryTabStyle.UNDERLINE -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Abc",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = accent
                    )
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accent)
                    )
                }
                Text(
                    "Def",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LibraryTabStyle.GLASS_CHIPS -> {
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                )
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                )
            }
            LibraryTabStyle.SEGMENTED -> {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 20.dp, height = 12.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 16.dp, height = 12.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                }
            }
            LibraryTabStyle.OUTLINE_CHIPS -> {
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 14.dp)
                        .clip(RoundedCornerShape(50))
                        .border(1.5.dp, accent, RoundedCornerShape(50))
                )
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 14.dp)
                        .clip(RoundedCornerShape(50))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                )
            }
        }
    }
}

@Composable
internal fun PlayingHighlightMiniPreview(
    style: PlayingTrackHighlightStyle,
    accent: Color
) {
    val borderColor = when (style) {
        PlayingTrackHighlightStyle.AURORA_GLOW -> accent.copy(alpha = 0.55f)
        PlayingTrackHighlightStyle.GLASS_PILL -> accent.copy(alpha = 0.45f)
        PlayingTrackHighlightStyle.NEON_BORDER -> accent
        else -> Color.Transparent
    }
    val bgColor = when (style) {
        PlayingTrackHighlightStyle.AURORA_GLOW -> accent.copy(alpha = 0.22f)
        PlayingTrackHighlightStyle.LEFT_ACCENT_BAR -> accent.copy(alpha = 0.14f)
        PlayingTrackHighlightStyle.GLASS_PILL -> MaterialTheme.colorScheme.surfaceContainerHigh
        PlayingTrackHighlightStyle.NEON_BORDER -> accent.copy(alpha = 0.10f)
        PlayingTrackHighlightStyle.SUBTLE_TINT -> accent.copy(alpha = 0.12f)
        PlayingTrackHighlightStyle.FULL_RECTANGLE -> MaterialTheme.colorScheme.secondaryContainer
    }
    val previewShape = if (style == PlayingTrackHighlightStyle.FULL_RECTANGLE) {
        RoundedCornerShape(0.dp)
    } else {
        RoundedCornerShape(7.dp)
    }
    Box(
        modifier = Modifier
            .size(width = 46.dp, height = 20.dp)
            .clip(previewShape)
            .background(bgColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.2.dp, borderColor, previewShape)
                } else Modifier
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        if (style == PlayingTrackHighlightStyle.LEFT_ACCENT_BAR) {
            Box(
                modifier = Modifier
                    .padding(start = 3.dp)
                    .size(width = 3.dp, height = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accent)
            )
        }
        Box(
            modifier = Modifier
                .padding(start = if (style == PlayingTrackHighlightStyle.LEFT_ACCENT_BAR) 10.dp else 7.dp, end = 7.dp)
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(accent.copy(alpha = 0.85f))
        )
    }
}

@Composable
internal fun SongTileMiniPreview(
    style: SongTileStyle,
    accent: Color
) {
    val bgColor = when (style) {
        SongTileStyle.CLASSIC_ROW,
        SongTileStyle.COMPACT_DENSE,
        SongTileStyle.DIVIDER_FLAT -> Color.Transparent
        SongTileStyle.ELEVATED_CARD -> MaterialTheme.colorScheme.surfaceContainerHigh
        SongTileStyle.GLASS_TILE -> accent.copy(alpha = 0.14f)
        SongTileStyle.SHOWCASE_META -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when (style) {
        SongTileStyle.ELEVATED_CARD -> MaterialTheme.colorScheme.outlineVariant
        SongTileStyle.GLASS_TILE -> accent.copy(alpha = 0.45f)
        SongTileStyle.SHOWCASE_META -> accent.copy(alpha = 0.30f)
        else -> Color.Transparent
    }
    val heightDp = when (style) {
        SongTileStyle.COMPACT_DENSE -> 20.dp
        SongTileStyle.SHOWCASE_META -> 28.dp
        else -> 24.dp
    }
    val thumbDp = when (style) {
        SongTileStyle.COMPACT_DENSE -> 12.dp
        SongTileStyle.SHOWCASE_META -> 18.dp
        else -> 14.dp
    }
    val tilePreviewShape = if (style == SongTileStyle.DIVIDER_FLAT) RoundedCornerShape(0.dp) else RoundedCornerShape(8.dp)
    Column(modifier = Modifier.size(width = 50.dp, height = heightDp)) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(tilePreviewShape)
                .background(bgColor)
                .then(
                    if (borderColor != Color.Transparent) {
                        Modifier.border(1.dp, borderColor, tilePreviewShape)
                    } else Modifier
                )
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(thumbDp)
                    .clip(RoundedCornerShape(if (style == SongTileStyle.DIVIDER_FLAT) 2.dp else 4.dp))
                    .background(accent.copy(alpha = 0.72f))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (style == SongTileStyle.SHOWCASE_META) 0.85f else 0.65f)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (style == SongTileStyle.SHOWCASE_META) accent.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                )
            }
        }
        if (style == SongTileStyle.DIVIDER_FLAT) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
            )
        }
    }
}
