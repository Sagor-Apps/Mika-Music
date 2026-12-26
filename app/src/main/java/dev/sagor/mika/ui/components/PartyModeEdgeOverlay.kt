package dev.sagor.mika.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.model.PartyModeColorPreset
import dev.sagor.mika.playback.AudioSpectrumAnalyzer
import dev.sagor.mika.ui.theme.LocalMikaColors
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

internal fun resolvePartyPresetColors(
    preset: PartyModeColorPreset,
    primary: Color,
    secondary: Color
): List<Color> = when (preset) {
    PartyModeColorPreset.THEME -> listOf(primary, secondary, lerp(primary, secondary, 0.5f))
    PartyModeColorPreset.NEON_PINK -> listOf(Color(0xFFFF4D9D), Color(0xFFA855F7), Color(0xFFEC4899))
    PartyModeColorPreset.ELECTRIC_CYAN -> listOf(Color(0xFF00E5FF), Color(0xFF2979FF), Color(0xFF18FFFF))
    PartyModeColorPreset.SUNSET_GOLD -> listOf(Color(0xFFFF9100), Color(0xFFFF3D57), Color(0xFFFFC400))
    PartyModeColorPreset.EMERALD -> listOf(Color(0xFF00E676), Color(0xFF00B8D4), Color(0xFF69F0AE))
    PartyModeColorPreset.ROYAL_VIOLET -> listOf(Color(0xFF9C4DFF), Color(0xFF536DFE), Color(0xFFCE93D8))
    PartyModeColorPreset.CRIMSON -> listOf(Color(0xFFFF2D55), Color(0xFFFF6D00), Color(0xFFFF5252))
    PartyModeColorPreset.ICE_BLUE -> listOf(Color(0xFF64D2FF), Color(0xFFB388FF), Color(0xFFE0F7FA))
}

private fun sampleCyclicColor(colors: List<Color>, position: Float): Color {
    if (colors.isEmpty()) return Color.White
    if (colors.size == 1) return colors[0]
    val n = colors.size
    val wrapped = ((position % 1f) + 1f) % 1f
    val scaled = wrapped * n
    val idx = floor(scaled).toInt() % n
    val nextIdx = (idx + 1) % n
    val frac = scaled - floor(scaled)
    // Smoothstep interpolation avoids sharp color seams along the edges
    val smooth = frac * frac * (3f - 2f * frac)
    return lerp(colors[idx], colors[nextIdx], smooth)
}

/**
 * Renders a soft, blurred, edge-anchored ambient glow strictly along the four screen borders.
 * Colors drift smoothly from side to side along the perimeter (never rotating around the center)
 * and breathe smoothly in brightness, pulsing deeper with live audio bass energy when enabled.
 */
@Composable
fun PartyModeEdgeOverlay(
    enabled: Boolean,
    edgeColorsSwitching: Boolean,
    isPlaying: Boolean,
    colorPreset: PartyModeColorPreset = PartyModeColorPreset.THEME,
    pulseEnabled: Boolean = true,
    thicknessDp: Float = 3.5f,
    rotationEnabled: Boolean = true,
    rotationSpeed: Float = 1.0f,
    spectrumFlow: StateFlow<FloatArray> = AudioSpectrumAnalyzer.bandsFlow,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val mikaColors = LocalMikaColors.current
    val paletteColors = remember(colorPreset, mikaColors.playerAccent, mikaColors.playerAccentSecondary) {
        resolvePartyPresetColors(
            preset = colorPreset,
            primary = mikaColors.playerAccent,
            secondary = mikaColors.playerAccentSecondary
        )
    }

    val bars by spectrumFlow.collectAsStateWithLifecycle()
    val safeSpeed = rotationSpeed.coerceIn(0.25f, 3.0f)
    val shouldAnimate = isPlaying || edgeColorsSwitching || rotationEnabled
    var phase by remember { mutableFloatStateOf(0f) }
    var breathPhase by remember { mutableFloatStateOf(0f) }
    var smoothedEnergy by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldAnimate, rotationEnabled, safeSpeed) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (rotationEnabled) {
                        phase = (phase + dtSec * 0.14f * safeSpeed) % 1f
                    }
                    breathPhase = (breathPhase + dtSec * (0.42f + 0.18f * safeSpeed)) % 1f
                }
                lastNanos = frameNanos
            }
        }
    }

    val rawEnergy = if (pulseEnabled && isPlaying && bars.isNotEmpty()) {
        var sum = 0f
        val bassCount = minOf(8, bars.size)
        for (i in 0 until bassCount) sum += abs(bars[i])
        (sum / bassCount).coerceIn(0f, 1f)
    } else 0f

    LaunchedEffect(rawEnergy) {
        val factor = if (rawEnergy > smoothedEnergy) 0.45f else 0.18f
        smoothedEnergy += (rawEnergy - smoothedEnergy) * factor
    }

    val baseThick = thicknessDp.coerceIn(1.5f, 10f)
    val canHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    // Apply a smooth blur across the entire glow layer so edges look velvety and seamless
    val blurModifier = if (canHardwareBlur) {
        Modifier.blur((10f + baseThick * 1.4f).coerceIn(12f, 26f).dp)
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(blurModifier)
            .testTag("party_mode_edge_overlay")
    ) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // Smooth continuous brightness breathing wave (0.62..1.0) boosted by beat energy
        val breathWave = 0.5f + 0.5f * sin(breathPhase * 2f * PI.toFloat())
        val energyBoost = if (pulseEnabled && isPlaying) smoothedEnergy * 0.42f else 0f
        val masterIntensity = ((0.60f + breathWave * 0.34f) + energyBoost).coerceIn(0.42f, 1.15f)

        // When edge color switching is active during loud beats, smoothly bias palette phase
        val switchOffset = if (edgeColorsSwitching && isPlaying) {
            (0.5f + 0.5f * sin(breathPhase * PI.toFloat())) * 0.35f + smoothedEnergy * 0.18f
        } else 0f
        val p = phase + switchOffset

        // Smooth traveling edge colors anchored strictly to each side (never sweeping through center)
        val cTopStart = sampleCyclicColor(paletteColors, p + 0.00f)
        val cTopMid = sampleCyclicColor(paletteColors, p + 0.18f)
        val cTopEnd = sampleCyclicColor(paletteColors, p + 0.34f)

        val cRightStart = sampleCyclicColor(paletteColors, p + 0.34f)
        val cRightMid = sampleCyclicColor(paletteColors, p + 0.50f)
        val cRightEnd = sampleCyclicColor(paletteColors, p + 0.66f)

        val cBottomStart = sampleCyclicColor(paletteColors, p + 0.66f)
        val cBottomMid = sampleCyclicColor(paletteColors, p + 0.82f)
        val cBottomEnd = sampleCyclicColor(paletteColors, p + 0.96f)

        val cLeftStart = sampleCyclicColor(paletteColors, p + 0.96f)
        val cLeftMid = sampleCyclicColor(paletteColors, p + 0.10f)
        val cLeftEnd = sampleCyclicColor(paletteColors, p + 0.00f)

        // Continuous feather depth along each edge (single seamless gradient, zero banding)
        val edgeDepthPx = ((baseThick * (if (canHardwareBlur) 8.5f else 9.5f)) + energyBoost * 18f)
            .dp.toPx()
            .coerceAtMost(minOf(w, h) * 0.22f)

        // 1. Traveling color wash anchored right along each edge (softly fading to 0 inward)
        val edgeAlphaCore = (0.78f * masterIntensity).coerceIn(0.32f, 0.95f)
        val edgeAlphaMid = (0.34f * masterIntensity).coerceIn(0.14f, 0.50f)
        val edgeAlphaTail = (0.10f * masterIntensity).coerceIn(0.04f, 0.18f)

        fun drawSoftEdgeGlow(
            isHorizontal: Boolean,
            startOffset: Offset,
            endOffset: Offset,
            colors: List<Color>,
            depth: Float
        ) {
            val steps = 6
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val center = Offset(
                    x = startOffset.x + (endOffset.x - startOffset.x) * t,
                    y = startOffset.y + (endOffset.y - startOffset.y) * t
                )
                val color = sampleCyclicColor(colors, t)
                val radius = depth * (if (isHorizontal) 2.25f else 2.55f)
                // Smooth overlapping radial blooms pushed slightly past the screen border
                // produce a silky, organic, completely band-free glow pinned to the edge.
                drawCircle(
                    brush = Brush.radialGradient(
                        0.00f to color.copy(alpha = edgeAlphaCore * 0.62f),
                        0.32f to color.copy(alpha = edgeAlphaMid * 0.58f),
                        0.68f to color.copy(alpha = edgeAlphaTail * 0.52f),
                        1.00f to Color.Transparent,
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
        }

        // Top edge (slightly outside y = 0 so color stays firmly pinned to edge)
        val edgeBleed = edgeDepthPx * 0.18f
        drawSoftEdgeGlow(
            isHorizontal = true,
            startOffset = Offset(0f, -edgeBleed),
            endOffset = Offset(w, -edgeBleed),
            colors = listOf(cTopStart, cTopMid, cTopEnd),
            depth = edgeDepthPx
        )
        // Bottom edge
        drawSoftEdgeGlow(
            isHorizontal = true,
            startOffset = Offset(w, h + edgeBleed),
            endOffset = Offset(0f, h + edgeBleed),
            colors = listOf(cBottomStart, cBottomMid, cBottomEnd),
            depth = edgeDepthPx
        )
        // Left edge
        drawSoftEdgeGlow(
            isHorizontal = false,
            startOffset = Offset(-edgeBleed, h),
            endOffset = Offset(-edgeBleed, 0f),
            colors = listOf(cLeftStart, cLeftMid, cLeftEnd),
            depth = edgeDepthPx
        )
        // Right edge
        drawSoftEdgeGlow(
            isHorizontal = false,
            startOffset = Offset(w + edgeBleed, 0f),
            endOffset = Offset(w + edgeBleed, h),
            colors = listOf(cRightStart, cRightMid, cRightEnd),
            depth = edgeDepthPx
        )

        // Thin luminous perimeter highlight right on the bezel edge to sharpen the luxury feel
        val rimThickness = (baseThick * 0.95f).dp.toPx().coerceAtLeast(1.5f)
        val rimAlpha = (0.72f * masterIntensity).coerceIn(0.32f, 0.92f)
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(cTopStart.copy(alpha = rimAlpha), cTopMid.copy(alpha = rimAlpha), cTopEnd.copy(alpha = rimAlpha))
            ),
            topLeft = Offset.Zero,
            size = Size(w, rimThickness)
        )
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(cBottomEnd.copy(alpha = rimAlpha), cBottomMid.copy(alpha = rimAlpha), cBottomStart.copy(alpha = rimAlpha))
            ),
            topLeft = Offset(0f, h - rimThickness),
            size = Size(w, rimThickness)
        )
        drawRect(
            brush = Brush.verticalGradient(
                listOf(cLeftEnd.copy(alpha = rimAlpha), cLeftMid.copy(alpha = rimAlpha), cLeftStart.copy(alpha = rimAlpha))
            ),
            topLeft = Offset.Zero,
            size = Size(rimThickness, h)
        )
        drawRect(
            brush = Brush.verticalGradient(
                listOf(cRightStart.copy(alpha = rimAlpha), cRightMid.copy(alpha = rimAlpha), cRightEnd.copy(alpha = rimAlpha))
            ),
            topLeft = Offset(w - rimThickness, 0f),
            size = Size(rimThickness, h)
        )
    }
}
