package dev.sagor.mika.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.sagor.mika.model.SubpageHeaderStyle
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.mikaScaledIcon

@Composable
fun SubpageHeaderStyleDialog(
    albumStyle: SubpageHeaderStyle,
    artistStyle: SubpageHeaderStyle,
    genreStyle: SubpageHeaderStyle,
    playlistStyle: SubpageHeaderStyle,
    onSelect: (
        album: SubpageHeaderStyle?,
        artist: SubpageHeaderStyle?,
        genre: SubpageHeaderStyle?,
        playlist: SubpageHeaderStyle?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp)
                .testTag("subpage_header_style_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.ArtworkImage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(mikaScaledIcon(24.dp))
                    )
                    Text(
                        text = "Subpage Header Style",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                HeaderStylePickerSection(
                    label = "Albums",
                    sectionKey = "albums",
                    selected = albumStyle,
                    onPick = { onSelect(it, null, null, null) }
                )

                HeaderStylePickerSection(
                    label = "Artists",
                    sectionKey = "artists",
                    selected = artistStyle,
                    onPick = { onSelect(null, it, null, null) }
                )

                HeaderStylePickerSection(
                    label = "Genres",
                    sectionKey = "genres",
                    selected = genreStyle,
                    onPick = { onSelect(null, null, it, null) }
                )

                HeaderStylePickerSection(
                    label = "Playlists",
                    sectionKey = "playlists",
                    selected = playlistStyle,
                    onPick = { onSelect(null, null, null, it) }
                )

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.testTag("subpage_header_style_done")
                    ) {
                        Box(
                            modifier = Modifier.padding(
                                PaddingValues(horizontal = 26.dp, vertical = 12.dp)
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderStylePickerSection(
    label: String,
    sectionKey: String,
    selected: SubpageHeaderStyle,
    onPick: (SubpageHeaderStyle) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = selected.label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SubpageHeaderStyle.entries.forEach { style ->
                val isSelected = style == selected
                Surface(
                    onClick = { onPick(style) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        accent.copy(alpha = 0.22f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
                    },
                    border = if (isSelected) {
                        BorderStroke(1.dp, accent.copy(alpha = 0.42f))
                    } else {
                        BorderStroke(0.5.dp, Color.Transparent)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("header_style_${sectionKey}_${style.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = style.icon(),
                            contentDescription = "$label ${style.label}",
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(mikaScaledIcon(22.dp))
                        )
                    }
                }
            }
        }
    }
}

private fun SubpageHeaderStyle.icon(): ImageVector = when (this) {
    SubpageHeaderStyle.COMPACT -> MikaIcons.GridView
    SubpageHeaderStyle.BANNER -> MikaIcons.BannerCard
    SubpageHeaderStyle.HERO_BANNER -> MikaIcons.MaximizeDiagonal
    SubpageHeaderStyle.LAYERED -> MikaIcons.Layers
    SubpageHeaderStyle.BLUR_BACKDROP -> MikaIcons.BlurDrop
}
