package dev.sagor.mika.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import dev.sagor.mika.media.LyricsParser
import dev.sagor.mika.model.LyricLine
import dev.sagor.mika.model.LyricWord

/**
 * Builds a karaoke-highlighted [AnnotatedString] where completed words glow steadily,
 * the active word smoothly interpolates across its duration, and upcoming words stay muted.
 */
fun buildKaraokeAnnotatedString(
    words: List<LyricWord>,
    positionMs: Long,
    activeColor: Color,
    upcomingColor: Color,
    completedColor: Color = activeColor.copy(alpha = 0.96f),
    enableGlow: Boolean = true,
    activeFontWeight: FontWeight = FontWeight.ExtraBold,
    upcomingFontWeight: FontWeight = FontWeight.SemiBold
): AnnotatedString {
    if (words.isEmpty()) return AnnotatedString("")
    return buildAnnotatedString {
        words.forEachIndexed { idx, word ->
            val endMs = if (word.endTimestampMs > word.timestampMs) {
                word.endTimestampMs
            } else {
                word.timestampMs + 360L
            }
            val style = when {
                positionMs >= endMs -> {
                    SpanStyle(
                        color = completedColor,
                        fontWeight = activeFontWeight,
                        shadow = if (enableGlow) {
                            Shadow(
                                color = activeColor.copy(alpha = 0.30f),
                                offset = Offset.Zero,
                                blurRadius = 10f
                            )
                        } else null
                    )
                }
                positionMs >= word.timestampMs -> {
                    val progress = ((positionMs - word.timestampMs).toFloat() /
                        (endMs - word.timestampMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                    val blended = lerp(upcomingColor, activeColor, 0.35f + progress * 0.65f)
                    val highlightBright = lerp(activeColor, Color.White, 0.25f)
                    SpanStyle(
                        brush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0f to activeColor,
                                progress.coerceIn(0.05f, 0.95f) to highlightBright,
                                (progress + 0.08f).coerceIn(0.10f, 1f) to blended,
                                1f to upcomingColor.copy(alpha = 0.72f + progress * 0.28f)
                            )
                        ),
                        fontWeight = activeFontWeight,
                        shadow = if (enableGlow) {
                            Shadow(
                                color = activeColor.copy(alpha = 0.55f),
                                offset = Offset.Zero,
                                blurRadius = 18f
                            )
                        } else null
                    )
                }
                else -> {
                    SpanStyle(
                        color = upcomingColor,
                        fontWeight = upcomingFontWeight
                    )
                }
            }
            withStyle(style) {
                append(word.text)
            }
            if (idx < words.lastIndex) {
                withStyle(SpanStyle(color = Color.Transparent)) {
                    append(" ")
                }
            }
        }
    }
}

@Composable
fun KaraokeLyricsText(
    line: LyricLine,
    nextLineTimestampMs: Long?,
    positionMs: Long,
    activeColor: Color,
    upcomingColor: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    enableGlow: Boolean = true,
    activeFontWeight: FontWeight = FontWeight.ExtraBold,
    upcomingFontWeight: FontWeight = FontWeight.SemiBold
) {
    val words = remember(line, nextLineTimestampMs) {
        LyricsParser.resolveWordTimingsForLine(line, nextLineTimestampMs)
    }
    if (words.isEmpty()) {
        Text(
            text = line.text,
            style = style.copy(fontWeight = activeFontWeight),
            color = activeColor,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = overflow,
            modifier = modifier
        )
        return
    }
    val annotated = buildKaraokeAnnotatedString(
        words = words,
        positionMs = positionMs,
        activeColor = activeColor,
        upcomingColor = upcomingColor,
        completedColor = activeColor.copy(alpha = 0.96f),
        enableGlow = enableGlow,
        activeFontWeight = activeFontWeight,
        upcomingFontWeight = upcomingFontWeight
    )
    Text(
        text = annotated,
        style = style,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier
    )
}
