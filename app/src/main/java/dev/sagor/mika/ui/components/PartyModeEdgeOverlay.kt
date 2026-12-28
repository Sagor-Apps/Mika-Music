package dev.sagor.mika.ui.components

import android.graphics.Matrix
import android.graphics.SweepGradient
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.model.PartyModeColorPreset
import dev.sagor.mika.playback.AudioSpectrumAnalyzer
import dev.sagor.mika.ui.theme.LocalMikaColors
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

internal fun resolvePartyPresetColors(
    preset: PartyModeColorPreset,
    primary: Color,
    secondary: Color
): List<Color> = when (preset) {
    PartyModeColorPreset.THEME -> listOf(
        primary,
        secondary,
        lerp(primary, Color.White, 0.25f),
        lerp(primary, secondary, 0.55f)
    )
    PartyModeColorPreset.NEON_PINK -> listOf(Color(0xFFFF4D9D), Color(0xFFA855F7), Color(0xFFEC4899), Color(0xFFFF80AB))
    PartyModeColorPreset.ELECTRIC_CYAN -> listOf(Color(0xFF00E5FF), Color(0xFF2979FF), Color(0xFF18FFFF), Color(0xFF40C4FF))
    PartyModeColorPreset.SUNSET_GOLD -> listOf(Color(0xFFFF9100), Color(0xFFFF3D57), Color(0xFFFFC400), Color(0xFFFF6D00))
    PartyModeColorPreset.EMERALD -> listOf(Color(0xFF00E676), Color(0xFF00B8D4), Color(0xFF69F0AE), Color(0xFF1DE9B6))
    PartyModeColorPreset.ROYAL_VIOLET -> listOf(Color(0xFF9C4DFF), Color(0xFF536DFE), Color(0xFFCE93D8), Color(0xFF7C4DFF))
    PartyModeColorPreset.CRIMSON -> listOf(Color(0xFFFF2D55), Color(0xFFFF6D00), Color(0xFFFF5252), Color(0xFFFF1744))
    PartyModeColorPreset.ICE_BLUE -> listOf(Color(0xFF64D2FF), Color(0xFFB388FF), Color(0xFFE0F7FA), Color(0xFF80D8FF))
}

/**
 * Renders a smooth, rotating neon glow around all four screen edges and corners.
 * Uses a true SweepGradient shader rotated around the screen center and clipped strictly
 * to the perimeter border strokes (outer halo + crisp inner rim), with frame-smoothed
 * bass energy pulsing when Beat Pulsing is enabled.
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
    val rawEnergy = if (pulseEnabled && isPlaying && bars.isNotEmpty()) {
        var sum = 0f
        val bassCount = minOf(8, bars.size)
        for (i in 0 until bassCount) sum += abs(bars[i])
        (sum / bassCount).coerceIn(0f, 1f)
    } else 0f

    val latestRawEnergy by rememberUpdatedState(rawEnergy)
    val latestPulseEnabled by rememberUpdatedState(pulseEnabled)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestSwitching by rememberUpdatedState(edgeColorsSwitching)
    val latestRotation by rememberUpdatedState(rotationEnabled)
    val safeSpeed = rotationSpeed.coerceIn(0.25f, 3.0f)

    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var breathPhase by remember { mutableFloatStateOf(0f) }
    var smoothedEnergy by remember { mutableFloatStateOf(0f) }

    val shouldAnimate = isPlaying || edgeColorsSwitching || rotationEnabled || pulseEnabled
    LaunchedEffect(shouldAnimate, safeSpeed) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (latestRotation) {
                        // Continuous 360-degree angular sweep around all 4 corners
                        rotationDeg = (rotationDeg + dtSec * 65f * safeSpeed) % 360f
                    } else if (latestSwitching && latestIsPlaying) {
                        // Subtle drift when edge colors switching is on without full rotation
                        rotationDeg = (rotationDeg + dtSec * 18f * safeSpeed) % 360f
                    }
                    breathPhase = (breathPhase + dtSec * (0.45f + 0.2f * safeSpeed)) % 1f

                    // Frame-rate-smooth attack/release for live audio bass pulsing
                    val targetEnergy = if (latestPulseEnabled && latestIsPlaying) latestRawEnergy else 0f
                    val rate = if (targetEnergy > smoothedEnergy) 14f else 5.5f
                    val alpha = (1f - kotlin.math.exp(-rate * dtSec)).coerceIn(0f, 1f)
                    smoothedEnergy += (targetEnergy - smoothedEnergy) * alpha
                }
                lastNanos = frameNanos
            }
        }
    }

    val baseThick = thicknessDp.coerceIn(1.5f, 10f)
    val canHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val blurModifier = if (canHardwareBlur) {
        Modifier.blur((6f + baseThick * 1.1f).coerceIn(8f, 20f).dp)
    } else {
        Modifier
    }

    val shaderMatrix = remember { Matrix() }
    val sweepColorInts = remember(paletteColors) {
        val list = if (paletteColors.size >= 2) paletteColors else listOf(Color.White, Color.White)
        // Close the loop seamlessly by appending the first color at stop 1.0
        IntArray(list.size + 1) { idx ->
            list[idx % list.size].toArgb()
        }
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

        val cx = w * 0.5f
        val cy = h * 0.5f

        val breathWave = 0.5f + 0.5f * sin(breathPhase * 2f * PI.toFloat())
        val energyBoost = if (pulseEnabled && isPlaying) smoothedEnergy * 0.55f else 0f
        val masterIntensity = ((0.62f + breathWave * 0.28f) + energyBoost).coerceIn(0.45f, 1.0f)

        val sweepAngle = if (edgeColorsSwitching && isPlaying && rotationEnabled) {
            (rotationDeg + smoothedEnergy * 24f) % 360f
        } else {
            rotationDeg
        }

        val sweepShader = SweepGradient(cx, cy, sweepColorInts, null)
        shaderMatrix.reset()
        shaderMatrix.setRotate(sweepAngle, cx, cy)
        sweepShader.setLocalMatrix(shaderMatrix)
        val perimeterBrush = ShaderBrush(sweepShader)

        val cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx())

        // Wide ambient halo stroke pinned right to the 4 edges and corners
        val haloStrokePx = ((baseThick * 5.2f) + energyBoost * 18f)
            .dp.toPx()
            .coerceIn(6f, minOf(w, h) * 0.14f)
        drawRoundRect(
            brush = perimeterBrush,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = cornerRadius,
            alpha = (0.42f * masterIntensity).coerceIn(0.18f, 0.72f),
            style = Stroke(width = haloStrokePx)
        )

        // Medium glowing band for rich saturation around corners
        val midStrokePx = ((baseThick * 2.2f) + energyBoost * 7f)
            .dp.toPx()
            .coerceIn(3f, minOf(w, h) * 0.08f)
        drawRoundRect(
            brush = perimeterBrush,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = cornerRadius,
            alpha = (0.68f * masterIntensity).coerceIn(0.28f, 0.90f),
            style = Stroke(width = midStrokePx)
        )

        // Crisp luminous rim right on the bezel perimeter
        val rimStrokePx = (baseThick * 1.15f).dp.toPx().coerceAtLeast(2f)
        drawRoundRect(
            brush = perimeterBrush,
            topLeft = Offset(rimStrokePx * 0.25f, rimStrokePx * 0.25f),
            size = Size((w - rimStrokePx * 0.5f).coerceAtLeast(1f), (h - rimStrokePx * 0.5f).coerceAtLeast(1f)),
            cornerRadius = cornerRadius,
            alpha = (0.90f * masterIntensity).coerceIn(0.45f, 1.0f),
            style = Stroke(width = rimStrokePx)
        )
    }
}
