package dev.sagor.mika.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.media.LyricsParser
import dev.sagor.mika.model.LyricLine
import dev.sagor.mika.model.LyricWord
import kotlin.math.PI
import kotlin.math.sin

/**
 * Builds a karaoke-highlighted [AnnotatedString] supporting stackable glow, word bump,
 * shimmer sheen, and full-line sweep effects.
 */
fun buildKaraokeAnnotatedString(
    words: List<LyricWord>,
    positionMs: Long,
    activeColor: Color,
    upcomingColor: Color,
    completedColor: Color = activeColor.copy(alpha = 0.96f),
    enableGlow: Boolean = true,
    enableWordBump: Boolean = false,
    enableShimmer: Boolean = false,
    enableFullLineSweep: Boolean = true,
    shimmerPhase: Float = 0f,
    intensity: Float = 1f,
    baseFontSizeSp: Float = 0f,
    activeFontWeight: FontWeight = FontWeight.ExtraBold,
    upcomingFontWeight: FontWeight = FontWeight.SemiBold
): AnnotatedString {
    if (words.isEmpty()) return AnnotatedString("")
    val glowRadius = (16f * intensity).coerceIn(6f, 26f)
    return buildAnnotatedString {
        words.forEachIndexed { idx, word ->
            val endMs = if (word.endTimestampMs > word.timestampMs) {
                word.endTimestampMs
            } else {
                word.timestampMs + 360L
            }
            val bumpFontSize = if (enableWordBump && baseFontSizeSp > 0f && positionMs in word.timestampMs..endMs) {
                val p = ((positionMs - word.timestampMs).toFloat() /
                    (endMs - word.timestampMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                val bumpAmt = sin(p * PI).toFloat() * 0.10f * intensity
                (baseFontSizeSp * (1f + bumpAmt)).sp
            } else {
                androidx.compose.ui.unit.TextUnit.Unspecified
            }
            val style = when {
                positionMs >= endMs -> {
                    val shimmerTint = if (enableShimmer) {
                        val band = ((idx.toFloat() / words.size.coerceAtLeast(1)) - shimmerPhase).let {
                            val d = kotlin.math.abs(((it + 1.5f) % 1.0f) - 0.5f)
                            (1f - (d / 0.22f)).coerceIn(0f, 1f)
                        }
                        lerp(completedColor, Color.White, band * 0.45f * intensity.coerceAtMost(1f))
                    } else completedColor
                    SpanStyle(
                        color = shimmerTint,
                        fontWeight = activeFontWeight,
                        shadow = if (enableGlow) {
                            Shadow(
                                color = activeColor.copy(alpha = 0.30f * intensity.coerceAtMost(1.2f)),
                                offset = Offset.Zero,
                                blurRadius = glowRadius * 0.62f
                            )
                        } else null
                    )
                }
                positionMs >= word.timestampMs -> {
                    val progress = ((positionMs - word.timestampMs).toFloat() /
                        (endMs - word.timestampMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                    val blended = lerp(upcomingColor, activeColor, 0.35f + progress * 0.65f)
                    val highlightBright = lerp(activeColor, Color.White, if (enableShimmer) 0.42f else 0.25f)
                    if (enableFullLineSweep) {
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
                            fontSize = bumpFontSize,
                            shadow = if (enableGlow) {
                                Shadow(
                                    color = activeColor.copy(alpha = 0.55f * intensity.coerceAtMost(1.2f)),
                                    offset = Offset.Zero,
                                    blurRadius = glowRadius
                                )
                            } else null
                        )
                    } else {
                        SpanStyle(
                            color = lerp(activeColor, highlightBright, if (enableShimmer) 0.35f else 0.12f),
                            fontWeight = activeFontWeight,
                            fontSize = bumpFontSize,
                            shadow = if (enableGlow) {
                                Shadow(
                                    color = activeColor.copy(alpha = 0.45f * intensity.coerceAtMost(1.2f)),
                                    offset = Offset.Zero,
                                    blurRadius = glowRadius
                                )
                            } else null
                        )
                    }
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
    enableWordBump: Boolean = false,
    enableShimmer: Boolean = false,
    enableFullLineSweep: Boolean = true,
    intensity: Float = 1f,
    activeFontWeight: FontWeight = FontWeight.ExtraBold,
    upcomingFontWeight: FontWeight = FontWeight.SemiBold
) {
    val words = remember(line, nextLineTimestampMs) {
        LyricsParser.resolveWordTimingsForLine(line, nextLineTimestampMs)
    }
    val shimmerPhase = if (enableShimmer) {
        val transition = rememberInfiniteTransition(label = "karaoke_shimmer")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "karaoke_shimmer_phase"
        )
        phase
    } else 0f

    if (words.isEmpty()) {
        Text(
            text = line.text,
            style = style.copy(
                fontWeight = activeFontWeight,
                shadow = if (enableGlow) {
                    Shadow(
                        color = activeColor.copy(alpha = 0.45f * intensity.coerceAtMost(1.2f)),
                        offset = Offset.Zero,
                        blurRadius = (14f * intensity).coerceIn(6f, 22f)
                    )
                } else null
            ),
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
        enableWordBump = enableWordBump,
        enableShimmer = enableShimmer,
        enableFullLineSweep = enableFullLineSweep,
        shimmerPhase = shimmerPhase,
        intensity = intensity,
        baseFontSizeSp = if (style.fontSize.isSp) style.fontSize.value else 0f,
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

/**
 * Applies a subtle horizontal soft-edge fade around lyric line boundaries.
 */
fun Modifier.lyricsSoftEdge(enabled: Boolean): Modifier {
    if (!enabled) return this
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        0.08f to Color.Black,
                        0.92f to Color.Black,
                        1f to Color.Transparent
                    )
                ),
                blendMode = BlendMode.DstIn
            )
        }
}

/**
 * Animated three-dot indicator rendered during instrumental interludes.
 */
@Composable
fun LyricsInterludeDots(
    color: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "lyrics_interlude_dots")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lyrics_interlude_pulse"
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { i ->
            val phase = pulse - i * 0.85f
            val weight = ((sin(phase) + 1f) * 0.5f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer {
                        val s = 0.72f + weight * 0.42f
                        scaleX = s
                        scaleY = s
                        alpha = 0.35f + weight * 0.65f
                    }
                    .background(color, CircleShape)
            )
        }
    }
}
