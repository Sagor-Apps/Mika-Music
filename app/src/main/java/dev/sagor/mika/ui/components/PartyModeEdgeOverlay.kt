package dev.sagor.mika.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.playback.AudioSpectrumAnalyzer
import dev.sagor.mika.model.PartyModeColorPreset
import dev.sagor.mika.ui.theme.LocalMikaColors
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

private fun resolvePresetColors(
    preset: PartyModeColorPreset,
    primary: Color,
    secondary: Color
): Pair<Color, Color> = when (preset) {
    PartyModeColorPreset.THEME -> primary to secondary
    PartyModeColorPreset.NEON_PINK -> Color(0xFFFF4D9D) to Color(0xFFA855F7)
    PartyModeColorPreset.ELECTRIC_CYAN -> Color(0xFF00E5FF) to Color(0xFF2979FF)
    PartyModeColorPreset.SUNSET_GOLD -> Color(0xFFFF9100) to Color(0xFFFF3D57)
    PartyModeColorPreset.EMERALD -> Color(0xFF00E676) to Color(0xFF00B8D4)
    PartyModeColorPreset.ROYAL_VIOLET -> Color(0xFF9C4DFF) to Color(0xFF536DFE)
    PartyModeColorPreset.CRIMSON -> Color(0xFFFF2D55) to Color(0xFFFF6D00)
    PartyModeColorPreset.ICE_BLUE -> Color(0xFF64D2FF) to Color(0xFFB388FF)
}

@Composable
fun PartyModeEdgeOverlay(
    enabled: Boolean,
    edgeColorsSwitching: Boolean,
    isPlaying: Boolean,
    colorPreset: PartyModeColorPreset = PartyModeColorPreset.THEME,
    pulseEnabled: Boolean = true,
    spectrumFlow: StateFlow<FloatArray> = AudioSpectrumAnalyzer.bandsFlow,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val mikaColors = LocalMikaColors.current
    val (baseA, baseB) = resolvePresetColors(
        preset = colorPreset,
        primary = mikaColors.playerAccent,
        secondary = mikaColors.playerAccentSecondary
    )
    val bars by spectrumFlow.collectAsStateWithLifecycle()

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("party_mode_edge_overlay")
    ) {
        val avgEnergy = if (pulseEnabled && isPlaying && bars.isNotEmpty()) {
            var sum = 0f
            for (i in bars.indices) sum += abs(bars[i])
            (sum / bars.size).coerceIn(0f, 1f)
        } else 0f

        val phase = if (edgeColorsSwitching && isPlaying && bars.isNotEmpty()) {
            ((bars.firstOrNull() ?: 0f) * 3f).coerceIn(0f, 1f)
        } else 0f

        val c1 = if (phase > 0.5f) baseB else baseA
        val c2 = if (phase > 0.5f) baseA else baseB
        val brush = Brush.linearGradient(
            colors = listOf(c1, c2, c1),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )

        val outerWidthPx = if (pulseEnabled) {
            (2.4f + avgEnergy * 3.4f).dp.toPx()
        } else {
            2.6.dp.toPx()
        }
        val innerWidthPx = if (pulseEnabled) {
            (1.2f + avgEnergy * 1.4f).dp.toPx()
        } else {
            1.4.dp.toPx()
        }
        val outerAlpha = if (pulseEnabled && isPlaying) (0.28f + avgEnergy * 0.30f).coerceIn(0.28f, 0.58f) else 0.30f
        val innerAlpha = if (pulseEnabled && isPlaying) (0.62f + avgEnergy * 0.30f).coerceIn(0.62f, 0.92f) else 0.68f

        val insetOuter = outerWidthPx / 2f
        val insetInner = innerWidthPx / 2f + 0.5.dp.toPx()
        val radiusPx = 30.dp.toPx()

        drawRoundRect(
            brush = brush,
            topLeft = Offset(insetOuter, insetOuter),
            size = Size(
                width = (size.width - insetOuter * 2f).coerceAtLeast(1f),
                height = (size.height - insetOuter * 2f).coerceAtLeast(1f)
            ),
            cornerRadius = CornerRadius(radiusPx, radiusPx),
            style = Stroke(width = outerWidthPx),
            alpha = outerAlpha
        )
        drawRoundRect(
            brush = brush,
            topLeft = Offset(insetInner, insetInner),
            size = Size(
                width = (size.width - insetInner * 2f).coerceAtLeast(1f),
                height = (size.height - insetInner * 2f).coerceAtLeast(1f)
            ),
            cornerRadius = CornerRadius(radiusPx, radiusPx),
            style = Stroke(width = innerWidthPx),
            alpha = innerAlpha
        )
    }
}
