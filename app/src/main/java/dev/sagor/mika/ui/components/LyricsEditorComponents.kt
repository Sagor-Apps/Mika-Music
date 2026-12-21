package dev.sagor.mika.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import dev.sagor.mika.ui.icons.MikaIcons
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

@Immutable
data class EditableLyricLine(
    val id: Long,
    val timestampMs: Long?,
    val text: String
)

private val LrcTagRegex = Regex("""^\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

internal fun parseEditableLyrics(raw: String): List<EditableLyricLine> {
    val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
    if (normalized.isEmpty()) return emptyList()
    val lines = normalized.lines()
    // Keep non-empty or meaningfully separated blank lines; avoid trailing phantom blank line
    val trimmedEnd = lines.dropLastWhile { it.isBlank() }
    if (trimmedEnd.isEmpty()) return emptyList()
    return trimmedEnd.mapIndexed { index, rawLine ->
        val match = LrcTagRegex.find(rawLine)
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
            val clean = rawLine.removeRange(match.range).trimStart()
            EditableLyricLine(
                id = (index + 1).toLong(),
                timestampMs = (min * 60_000L) + (sec * 1_000L) + ms,
                text = clean
            )
        } else {
            EditableLyricLine(
                id = (index + 1).toLong(),
                timestampMs = null,
                text = rawLine
            )
        }
    }
}

internal fun serializeEditableLyrics(lines: List<EditableLyricLine>): String {
    return lines.joinToString("\n") { line ->
        val ts = line.timestampMs
        if (ts != null) {
            "${formatLrcTimestampBracketed(ts)}${line.text}"
        } else {
            line.text
        }
    }
}

internal fun formatCentiseconds(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalCentis = safe / 10L
    val centis = totalCentis % 100L
    val totalSec = totalCentis / 100L
    val sec = totalSec % 60L
    val min = totalSec / 60L
    return "%02d:%02d.%02d".format(min, sec, centis)
}

internal fun formatLrcTimestampBracketed(ms: Long): String = "[${formatCentiseconds(ms)}]"

internal fun nudgeLyricTimestamps(
    lines: List<EditableLyricLine>,
    deltaMs: Long
): List<EditableLyricLine> = lines.map { line ->
    val ts = line.timestampMs
    if (ts != null) {
        line.copy(timestampMs = (ts + deltaMs).coerceAtLeast(0L))
    } else {
        line
    }
}

internal fun stretchLyricTimestamps(
    lines: List<EditableLyricLine>,
    factor: Float
): List<EditableLyricLine> {
    val safeFactor = factor.coerceIn(0.25f, 4.0f)
    return lines.map { line ->
        val ts = line.timestampMs
        if (ts != null) {
            line.copy(timestampMs = (ts * safeFactor).roundToLong().coerceAtLeast(0L))
        } else {
            line
        }
    }
}

internal fun activeLineIndexForPosition(
    lines: List<EditableLyricLine>,
    positionMs: Long
): Int {
    var best = -1
    var bestTs = Long.MIN_VALUE
    lines.forEachIndexed { idx, line ->
        val ts = line.timestampMs ?: return@forEachIndexed
        if (ts <= positionMs && ts >= bestTs) {
            bestTs = ts
            best = idx
        }
    }
    return best
}

@Composable
internal fun LyricsWaveformTimeline(
    songSeed: Long,
    currentPositionMs: Long,
    durationMs: Long,
    lines: List<EditableLyricLine>,
    selectedIndex: Int,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val inactiveBar = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    val playedBar = accent.copy(alpha = 0.85f)
    val markerBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val markerSelectedBg = accent
    val markerTextColor = MaterialTheme.colorScheme.onSurface
    val markerSelectedText = MaterialTheme.colorScheme.onPrimary
    val playheadColor = MaterialTheme.colorScheme.onSurface
    val safeDuration = durationMs.coerceAtLeast(60_000L)
    val windowMs = 20_000L // 10s before and 10s after center playhead

    val barHeights = remember(songSeed) {
        FloatArray(160) { i ->
            val phase = (songSeed % 97L).toFloat() * 0.13f + i * 0.37f
            val wave = abs(sin(phase)) * 0.62f + abs(sin(phase * 2.13f + 0.9f)) * 0.38f
            wave.coerceIn(0.14f, 1.0f)
        }
    }

    val latestPositionMs by androidx.compose.runtime.rememberUpdatedState(currentPositionMs)
    val latestOnSeekTo by androidx.compose.runtime.rememberUpdatedState(onSeekTo)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .pointerInput(safeDuration) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    val msPerPx = windowMs.toFloat() / size.width.coerceAtLeast(1)
                    val deltaMs = (-dragAmount * msPerPx).roundToLong()
                    if (deltaMs != 0L) {
                        latestOnSeekTo((latestPositionMs + deltaMs).coerceIn(0L, safeDuration))
                    }
                }
            }
            .pointerInput(safeDuration) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val offsetMs = ((fraction - 0.5f) * windowMs).roundToLong()
                    latestOnSeekTo((latestPositionMs + offsetMs).coerceIn(0L, safeDuration))
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
            val w = size.width
            val h = size.height
            val centerY = h * 0.62f
            val startMs = currentPositionMs - windowMs / 2L
            val stepMs = 250L
            val firstBucket = ((startMs / stepMs) - 1L).coerceAtLeast(0L)
            val endMs = startMs + windowMs
            val lastBucket = (endMs / stepMs) + 1L

            val barWidth = 3.dp.toPx()
            for (bucket in firstBucket..lastBucket) {
                val tMs = bucket * stepMs
                if (tMs < 0L || tMs > safeDuration) continue
                val x = ((tMs - startMs).toFloat() / windowMs.toFloat()) * w
                if (x < -barWidth || x > w + barWidth) continue
                val amp = barHeights[(bucket.toInt() and 0x7FFF) % barHeights.size]
                val barH = (h * 0.48f * amp).coerceAtLeast(4.dp.toPx())
                drawRoundRect(
                    color = if (tMs <= currentPositionMs) playedBar else inactiveBar,
                    topLeft = Offset(x - barWidth / 2f, centerY - barH / 2f),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }

            // Center vertical playhead line
            val playheadX = w / 2f
            drawLine(
                color = playheadColor,
                start = Offset(playheadX, 6.dp.toPx()),
                end = Offset(playheadX, h - 6.dp.toPx()),
                strokeWidth = 2.dp.toPx()
            )
            drawCircle(
                color = playheadColor,
                radius = 4.dp.toPx(),
                center = Offset(playheadX, 6.dp.toPx())
            )
        }

        // Numbered markers pinned along top edge of visible window
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, start = 4.dp, end = 4.dp)
        ) {
            val widthPx = maxWidth
            val startMs = currentPositionMs - windowMs / 2L
            lines.forEachIndexed { idx, line ->
                val ts = line.timestampMs ?: return@forEachIndexed
                if (ts < startMs || ts > startMs + windowMs) return@forEachIndexed
                val fraction = (ts - startMs).toFloat() / windowMs.toFloat()
                val isSelected = idx == selectedIndex
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSelected) markerSelectedBg else markerBg,
                    border = BorderStroke(
                        width = if (isSelected) 1.dp else 0.7.dp,
                        color = if (isSelected) markerSelectedBg else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = (widthPx * fraction - 10.dp).coerceAtLeast(0.dp))
                        .clickable { onSeekTo(ts) }
                ) {
                    Text(
                        text = "${idx + 1}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (isSelected) markerSelectedText else markerTextColor,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun LyricsEditorOverflowMenu(
    expanded: Boolean,
    latencyMs: Long,
    fontScalePercent: Int,
    onDismiss: () -> Unit,
    onOpenRawText: () -> Unit,
    onOpenPreview: () -> Unit,
    onOpenOffset: () -> Unit,
    onOpenStretch: () -> Unit,
    onClearAll: () -> Unit,
    onOpenLatency: () -> Unit,
    onFontScaleChange: (Int) -> Unit
) {
    if (!expanded) return
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(-16, 112),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Column(horizontalAlignment = Alignment.End) {
            // Subtle upward pointer triangle
            Canvas(
                modifier = Modifier
                    .padding(end = 18.dp)
                    .size(width = 16.dp, height = 8.dp)
            ) {
                val path = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(size.width / 2f, 0f)
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(path = path, color = surfaceColor)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = surfaceColor,
                border = BorderStroke(1.dp, borderColor),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .width(248.dp)
                    .testTag("lyrics_editor_overflow_menu")
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    OverflowMenuItem(
                        icon = MikaIcons.TextT,
                        label = "Text",
                        tag = "lyrics_menu_text",
                        onClick = {
                            onDismiss()
                            onOpenRawText()
                        }
                    )
                    OverflowMenuItem(
                        icon = MikaIcons.Eye,
                        label = "Preview",
                        tag = "lyrics_menu_preview",
                        onClick = {
                            onDismiss()
                            onOpenPreview()
                        }
                    )
                    OverflowMenuItem(
                        icon = MikaIcons.Clock,
                        label = "Offset",
                        tag = "lyrics_menu_offset",
                        onClick = {
                            onDismiss()
                            onOpenOffset()
                        }
                    )
                    OverflowMenuItem(
                        icon = MikaIcons.TimerBroken,
                        label = "Stretch Lyrics Duration",
                        tag = "lyrics_menu_stretch",
                        onClick = {
                            onDismiss()
                            onOpenStretch()
                        }
                    )
                    OverflowMenuItem(
                        icon = MikaIcons.EraserBroken,
                        label = "Clear",
                        tint = MaterialTheme.colorScheme.error,
                        tag = "lyrics_menu_clear",
                        onClick = {
                            onDismiss()
                            onClearAll()
                        }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 14.dp)
                    )
                    OverflowMenuItem(
                        icon = MikaIcons.TimerBroken,
                        label = "Latency: ${latencyMs}ms",
                        tag = "lyrics_menu_latency",
                        onClick = {
                            onDismiss()
                            onOpenLatency()
                        }
                    )
                    // Inline Font Scale stepper
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.TextT,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Font Scale",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onFontScaleChange((fontScalePercent - 10).coerceAtLeast(70)) },
                                modifier = Modifier.testTag("lyrics_font_scale_dec")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.MinusCircle,
                                    contentDescription = "Decrease font scale",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "$fontScalePercent%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(min = 34.dp)
                            )
                            IconButton(
                                onClick = { onFontScaleChange((fontScalePercent + 10).coerceAtMost(160)) },
                                modifier = Modifier.testTag("lyrics_font_scale_inc")
                            ) {
                                Icon(
                                    imageVector = MikaIcons.AddCircle,
                                    contentDescription = "Increase font scale",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverflowMenuItem(
    icon: ImageVector,
    label: String,
    tag: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun LyricsOffsetDialog(
    onApply: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("0") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Shift All Timestamps", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Offset all synced lines in milliseconds. Use negative values to make lyrics appear earlier.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { s ->
                        if (s.matches(Regex("""^-?\d{0,6}$"""))) input = s
                    },
                    label = { Text("Offset (ms)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(-500L, -100L, 100L, 500L).forEach { delta ->
                        OutlinedButton(
                            onClick = {
                                val current = input.toLongOrNull() ?: 0L
                                input = (current + delta).toString()
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (delta > 0) "+$delta" else "$delta",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ms = input.toLongOrNull() ?: 0L
                    onApply(ms)
                    onDismiss()
                }
            ) {
                Text("Apply", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun LyricsStretchDialog(
    onApply: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    var factorInput by remember { mutableStateOf("1.00") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stretch Lyrics Duration", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Multiply every timestamp by a scale factor (e.g. 1.05 stretches by +5%, 0.95 compresses by 5%).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = factorInput,
                    onValueChange = { s ->
                        if (s.matches(Regex("""^\d{0,2}(\.\d{0,3})?$"""))) factorInput = s
                    },
                    label = { Text("Factor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0.9f, 0.98f, 1.02f, 1.1f).forEach { preset ->
                        OutlinedButton(
                            onClick = { factorInput = "%.2f".format(preset) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "%.2fx".format(preset),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val f = factorInput.toFloatOrNull() ?: 1f
                    onApply(f.coerceIn(0.25f, 4.0f))
                    onDismiss()
                }
            ) {
                Text("Apply", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun LyricsLatencyDialog(
    initialLatencyMs: Long,
    onApply: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var latency by remember(initialLatencyMs) { mutableLongStateOf(initialLatencyMs) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sync Tap Latency", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Compensates for reaction time when tapping Sync. Higher values place stamps slightly earlier.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(onClick = { latency = (latency - 25L).coerceAtLeast(-500L) }) {
                        Icon(MikaIcons.MinusCircle, contentDescription = "Decrease latency")
                    }
                    Text(
                        text = "${latency} ms",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    IconButton(onClick = { latency = (latency + 25L).coerceAtMost(800L) }) {
                        Icon(MikaIcons.AddCircle, contentDescription = "Increase latency")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApply(latency)
                    onDismiss()
                }
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun LyricsClearConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clear All Lyrics?", fontWeight = FontWeight.Bold) },
        text = {
            Text("This removes all lines and timestamps in the editor. You can still tap Undo or leave without saving.")
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Clear", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun LyricsEditLineDialog(
    title: String,
    initialText: String,
    showDelete: Boolean,
    onSave: (String) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var text by remember(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Lyric text") },
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lyrics_line_edit_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(text)
                    onDismiss()
                }
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (showDelete && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
internal fun LyricsRawTextDialog(
    initialRaw: String,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var raw by remember(initialRaw) { mutableStateOf(initialRaw) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .padding(vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Raw / LRC Text",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(MikaIcons.Close, contentDescription = "Close raw editor")
                    }
                }
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    placeholder = { Text("[00:12.40]Write or paste lyrics here...") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .testTag("lyrics_editor_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onApply(raw)
                            onDismiss()
                        }
                    ) {
                        Text("Apply", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun LyricsPreviewDialog(
    lines: List<EditableLyricLine>,
    currentPositionMs: Long,
    fontScalePercent: Int,
    onSeekTo: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val activeIdx = remember(lines, currentPositionMs) {
        activeLineIndexForPosition(lines, currentPositionMs)
    }
    val fontScale = fontScalePercent / 100f
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .height(480.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Live Preview",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(MikaIcons.Close, contentDescription = "Close preview")
                    }
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                if (lines.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No lyric lines to preview.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        itemsIndexed(lines) { idx, line ->
                            val isActive = idx == activeIdx
                            Text(
                                text = line.text.ifBlank { "♪" },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = (if (isActive) 20f else 16f).times(fontScale).sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = line.timestampMs != null) {
                                        line.timestampMs?.let(onSeekTo)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
