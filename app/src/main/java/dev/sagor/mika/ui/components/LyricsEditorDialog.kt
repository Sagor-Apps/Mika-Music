package dev.sagor.mika.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.sagor.mika.media.LyricsParser
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.util.Formatters

@Composable
fun LyricsEditorDialog(
    song: Song,
    initialText: String,
    isLoading: Boolean = false,
    currentPositionMs: Long = 0L,
    isPlaying: Boolean = false,
    onTogglePlayPause: (() -> Unit)? = null,
    onSeekTo: ((Long) -> Unit)? = null,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var draftText by remember(song.id, initialText) { mutableStateOf(initialText) }
    var editorTab by remember { mutableIntStateOf(0) } // 0 = Raw / LRC, 1 = Live Sync
    var syncPointer by remember { mutableIntStateOf(0) }
    val draftLines = remember(draftText) {
        draftText.replace("\r\n", "\n").replace('\r', '\n').lines()
    }
    val tagStripRegex = remember { Regex("""^\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 560.dp)
                .fillMaxHeight(0.84f)
                .testTag("lyrics_studio_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lyrics Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    MikaTooltipIconButton(
                        description = "Close editor",
                        onClick = onDismiss,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(MikaIcons.Close, contentDescription = "Close editor", modifier = Modifier.size(20.dp))
                    }
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = editorTab == 0,
                            onClick = { editorTab = 0 },
                            label = { Text("Raw / LRC", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("lyrics_studio_tab_raw")
                        )
                        if (onTogglePlayPause != null && onSeekTo != null) {
                            FilterChip(
                                selected = editorTab == 1,
                                onClick = { editorTab = 1 },
                                label = { Text("Live Sync", fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("lyrics_studio_tab_sync")
                            )
                        }
                    }

                    if (editorTab == 0 || onTogglePlayPause == null || onSeekTo == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { draftText = LyricsParser.shiftLrcTimestamps(draftText, -500L) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("-0.5s", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { draftText = LyricsParser.shiftLrcTimestamps(draftText, 500L) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("+0.5s", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { draftText = LyricsParser.stripLrcTimestamps(draftText) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Strip", fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            placeholder = { Text("[00:12.40]Write or paste lyrics here...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("lyrics_editor_input")
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = accent.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = Formatters.formatDuration(currentPositionMs),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Text(
                                        text = "Tap Stamp as lines play",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Surface(
                                    onClick = onTogglePlayPause,
                                    shape = CircleShape,
                                    color = accent,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPlaying) MikaIcons.PauseBold else MikaIcons.PlayBold,
                                            contentDescription = if (isPlaying) "Pause" else "Play",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (draftLines.all { it.isBlank() }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Add lyric lines in Raw / LRC first, then sync timestamps here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsIndexed(draftLines) { idx, rawLine ->
                                    val match = tagStripRegex.find(rawLine)
                                    val cleanText = if (match != null) rawLine.removeRange(match.range).trimStart() else rawLine
                                    val stampedTag = match?.value
                                    val isCurrentTarget = idx == syncPointer.coerceIn(0, draftLines.lastIndex)

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isCurrentTarget) {
                                            accent.copy(alpha = 0.14f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                syncPointer = idx
                                                if (match != null) {
                                                    val min = match.groupValues[1].toLongOrNull() ?: 0L
                                                    val sec = match.groupValues[2].toLongOrNull() ?: 0L
                                                    val frac = match.groupValues[3]
                                                    val ms = when (frac.length) {
                                                        1 -> (frac.toLongOrNull() ?: 0L) * 100L
                                                        2 -> (frac.toLongOrNull() ?: 0L) * 10L
                                                        3 -> frac.toLongOrNull() ?: 0L
                                                        else -> 0L
                                                    }
                                                    onSeekTo(min * 60_000L + sec * 1000L + ms)
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = stampedTag ?: "[--:--.--]",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (stampedTag != null) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = cleanText.ifBlank { "(blank line)" },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (cleanText.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            FilledTonalButton(
                                                onClick = {
                                                    draftText = LyricsParser.stampLineTimestamp(draftText, idx, currentPositionMs)
                                                    val nextNonBlank = ((idx + 1)..draftLines.lastIndex).firstOrNull {
                                                        draftLines[it].isNotBlank()
                                                    } ?: (idx + 1).coerceAtMost(draftLines.lastIndex)
                                                    syncPointer = nextNonBlank
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.testTag("lyrics_stamp_line_$idx")
                                            ) {
                                                Text("Stamp", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onDismiss()
                            onSave(draftText)
                        },
                        enabled = !isLoading,
                        modifier = Modifier.testTag("lyrics_editor_save")
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
