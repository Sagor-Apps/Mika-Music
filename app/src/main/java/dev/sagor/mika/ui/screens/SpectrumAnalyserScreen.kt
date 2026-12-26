package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.playback.AudioSpectrumAnalyzer
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class SpectrumStyle(val label: String) {
    BARS("Bars"),
    MIRROR("Mirror"),
    RADIAL("Radial"),
    WAVE("Wave"),
    WATERFALL("Waterfall")
}

private enum class SpectrumPalette(val label: String, val colors: List<Color>) {
    AURORA("Aurora", listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF), Color(0xFFFF4081))),
    SUNSET("Sunset", listOf(Color(0xFFFFB74D), Color(0xFFFF5252), Color(0xFFC51162))),
    OCEAN("Ocean", listOf(Color(0xFF00B8D4), Color(0xFF2979FF), Color(0xFF1DE9B6))),
    NEON("Neon", listOf(Color(0xFF00FF87), Color(0xFF60EFFF), Color(0xFFFF00E5))),
    EMBER("Ember", listOf(Color(0xFFFFD54F), Color(0xFFFF6D00), Color(0xFFD50000))),
    MONO("Mono", listOf(Color(0xFFFFFFFF), Color(0xFFB0BEC5), Color(0xFF607D8B)))
}

private const val WATERFALL_ROWS = 40

@Composable
fun SpectrumAnalyserScreen(
    playbackState: PlaybackUiState,
    onTogglePlayPause: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    // Subscribing here activates AudioSpectrumProcessor FFT only while this screen is visible.
    val bands by AudioSpectrumAnalyzer.bandsFlow.collectAsStateWithLifecycle()
    val beatEnergy by AudioSpectrumAnalyzer.beatEnergyFlow.collectAsStateWithLifecycle()

    val mikaColors = LocalMikaColors.current
    val baseBg = MaterialTheme.colorScheme.background
    val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val fgPrimary = MaterialTheme.colorScheme.onBackground
    val fgSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = mikaColors.playerAccent

    var selectedStyle by remember { mutableStateOf(SpectrumStyle.BARS) }
    var selectedPalette by remember { mutableStateOf(SpectrumPalette.AURORA) }

    // Ring buffer for waterfall mode
    val waterfallHistory = remember { Array(WATERFALL_ROWS) { FloatArray(AudioSpectrumAnalyzer.BAND_COUNT) } }
    var waterfallTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(bands, selectedStyle) {
        if (selectedStyle == SpectrumStyle.WATERFALL) {
            for (r in WATERFALL_ROWS - 1 downTo 1) {
                System.arraycopy(waterfallHistory[r - 1], 0, waterfallHistory[r], 0, AudioSpectrumAnalyzer.BAND_COUNT)
            }
            System.arraycopy(
                bands,
                0,
                waterfallHistory[0],
                0,
                minOf(bands.size, AudioSpectrumAnalyzer.BAND_COUNT)
            )
            waterfallTick++
        }
    }

    val lowLevel = remember(bands) {
        if (bands.isEmpty()) 0f else (0 until minOf(6, bands.size)).map { bands[it] }.average().toFloat()
    }
    val midLevel = remember(bands) {
        if (bands.size < 16) 0f else (6 until minOf(18, bands.size)).map { bands[it] }.average().toFloat()
    }
    val highLevel = remember(bands) {
        if (bands.size < 20) 0f else (18 until bands.size).map { bands[it] }.average().toFloat()
    }

    val animLow by animateFloatAsState(lowLevel.coerceIn(0f, 1f), spring(stiffness = 420f), label = "low")
    val animMid by animateFloatAsState(midLevel.coerceIn(0f, 1f), spring(stiffness = 420f), label = "mid")
    val animHigh by animateFloatAsState(highLevel.coerceIn(0f, 1f), spring(stiffness = 420f), label = "high")

    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            lerp(baseBg, selectedPalette.colors.first(), if (mikaColors.isDark) 0.14f else 0.08f),
            baseBg,
            lerp(baseBg, selectedPalette.colors.last(), if (mikaColors.isDark) 0.12f else 0.06f)
        )
    )

    val song = playbackState.currentSong

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .testTag("spectrum_analyser_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("spectrum_back_button")
            ) {
                Icon(
                    imageVector = MikaIcons.ArrowLeft,
                    contentDescription = "Back",
                    tint = fgPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song?.title ?: "Spectrum Analyser",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = fgPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (song != null) "${song.artist} · Live FFT" else "Play a track to visualize audio",
                    style = MaterialTheme.typography.bodySmall,
                    color = fgSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                onClick = onTogglePlayPause,
                shape = CircleShape,
                color = accent,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("spectrum_play_pause_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) MikaIcons.PauseBold else MikaIcons.PlayBold,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Main FFT Canvas
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = if (mikaColors.isDark) Color(0xFF0A0D14).copy(alpha = 0.85f) else cardBg.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("spectrum_canvas_card")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                val paletteColors = selectedPalette.colors
                val gridLineColor = fgPrimary.copy(alpha = 0.06f)
                val activeTick = waterfallTick
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Subtle reference grid
                    for (g in 1..3) {
                        val y = size.height * (g / 4f)
                        drawLine(
                            color = gridLineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val count = bands.size.coerceAtLeast(1)
                    when (selectedStyle) {
                        SpectrumStyle.BARS -> {
                            val gap = 4.dp.toPx()
                            val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                            val brush = Brush.verticalGradient(
                                colors = listOf(paletteColors.last(), paletteColors[1], paletteColors.first())
                            )
                            for (i in 0 until count) {
                                val amp = bands[i].coerceIn(0.03f, 1f)
                                val barH = amp * size.height * 0.92f
                                val x = i * (barW + gap)
                                drawRoundRect(
                                    brush = brush,
                                    topLeft = Offset(x, size.height - barH),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                )
                            }
                        }

                        SpectrumStyle.MIRROR -> {
                            val midY = size.height / 2f
                            val gap = 4.dp.toPx()
                            val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                            val brush = Brush.horizontalGradient(colors = paletteColors)
                            for (i in 0 until count) {
                                val amp = bands[i].coerceIn(0.03f, 1f)
                                val halfH = amp * (size.height * 0.44f)
                                val x = i * (barW + gap)
                                drawRoundRect(
                                    brush = brush,
                                    topLeft = Offset(x, midY - halfH),
                                    size = Size(barW, halfH * 2f),
                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                )
                            }
                        }

                        SpectrumStyle.RADIAL -> {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val minDim = minOf(size.width, size.height)
                            val innerR = minDim * 0.22f * (1f + beatEnergy.coerceIn(0f, 1f) * 0.14f)
                            val maxExtraR = minDim * 0.24f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        paletteColors.first().copy(alpha = 0.26f),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = innerR + maxExtraR * 0.8f
                                ),
                                radius = innerR + maxExtraR * 0.8f,
                                center = center
                            )
                            val sweepColors = paletteColors + paletteColors.first()
                            for (i in 0 until count) {
                                val angle = (i.toFloat() / count) * 2f * PI.toFloat() - (PI.toFloat() / 2f)
                                val amp = bands[i].coerceIn(0.04f, 1f)
                                val rEnd = innerR + amp * maxExtraR
                                val start = Offset(center.x + cos(angle) * innerR, center.y + sin(angle) * innerR)
                                val end = Offset(center.x + cos(angle) * rEnd, center.y + sin(angle) * rEnd)
                                val colorIdx = ((i.toFloat() / count) * (sweepColors.size - 1)).toInt()
                                    .coerceIn(0, sweepColors.size - 2)
                                val frac = ((i.toFloat() / count) * (sweepColors.size - 1)) - colorIdx
                                val barColor = lerp(sweepColors[colorIdx], sweepColors[colorIdx + 1], frac)
                                drawLine(
                                    color = barColor,
                                    start = start,
                                    end = end,
                                    strokeWidth = 5.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                            drawCircle(
                                color = paletteColors.first().copy(alpha = 0.5f),
                                radius = innerR * 0.96f,
                                center = center,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }

                        SpectrumStyle.WAVE -> {
                            val stepX = if (count > 1) size.width / (count - 1) else size.width
                            val linePath = Path()
                            val fillPath = Path()
                            for (i in 0 until count) {
                                val amp = bands[i].coerceIn(0.02f, 1f)
                                val x = i * stepX
                                val y = size.height * (0.90f - amp * 0.78f)
                                if (i == 0) {
                                    linePath.moveTo(x, y)
                                    fillPath.moveTo(x, size.height)
                                    fillPath.lineTo(x, y)
                                } else {
                                    val prevX = (i - 1) * stepX
                                    val prevY = size.height * (0.90f - bands[i - 1].coerceIn(0.02f, 1f) * 0.78f)
                                    val ctrlX = (prevX + x) / 2f
                                    linePath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                                    fillPath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                                }
                            }
                            fillPath.lineTo(size.width, size.height)
                            fillPath.close()
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        paletteColors.first().copy(alpha = 0.42f),
                                        paletteColors.last().copy(alpha = 0.06f)
                                    )
                                )
                            )
                            drawPath(
                                path = linePath,
                                brush = Brush.horizontalGradient(colors = paletteColors),
                                style = Stroke(
                                    width = 3.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        SpectrumStyle.WATERFALL -> {
                            // Touch activeTick so Compose redraws on every pushed frame
                            if (activeTick >= 0) {
                                val rows = WATERFALL_ROWS
                                val cols = AudioSpectrumAnalyzer.BAND_COUNT
                                val cellW = size.width / cols
                                val cellH = size.height / rows
                                for (r in 0 until rows) {
                                    val rowArr = waterfallHistory[r]
                                    val y = r * cellH
                                    val fade = 1f - (r.toFloat() / rows) * 0.45f
                                    for (c in 0 until cols) {
                                        val v = rowArr[c].coerceIn(0f, 1f)
                                        if (v < 0.04f) continue
                                        val color = when {
                                            v < 0.5f -> lerp(paletteColors.first(), paletteColors[1], v * 2f)
                                            else -> lerp(paletteColors[1], paletteColors.last(), (v - 0.5f) * 2f)
                                        }
                                        drawRect(
                                            color = color.copy(alpha = (0.18f + v * 0.82f) * fade),
                                            topLeft = Offset(c * cellW, y),
                                            size = Size(cellW + 0.5f, cellH + 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Low / Mid / High Energy Indicators
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("spectrum_band_meters"),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BandEnergyMeter(
                label = "LOW",
                subLabel = "Sub / Bass",
                level = animLow,
                color = selectedPalette.colors.first(),
                modifier = Modifier.weight(1f)
            )
            BandEnergyMeter(
                label = "MID",
                subLabel = "Vocals",
                level = animMid,
                color = selectedPalette.colors[1],
                modifier = Modifier.weight(1f)
            )
            BandEnergyMeter(
                label = "HIGH",
                subLabel = "Treble",
                level = animHigh,
                color = selectedPalette.colors.last(),
                modifier = Modifier.weight(1f)
            )
        }

        // Visual Style Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("spectrum_style_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpectrumStyle.entries.forEach { style ->
                val selected = style == selectedStyle
                Surface(
                    onClick = { selectedStyle = style },
                    shape = RoundedCornerShape(50),
                    color = if (selected) accent else cardBg.copy(alpha = 0.72f),
                    border = BorderStroke(
                        1.dp,
                        if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("spectrum_style_${style.name.lowercase()}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else fgPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Color Theme Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("spectrum_palette_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpectrumPalette.entries.forEach { palette ->
                val selected = palette == selectedPalette
                Surface(
                    onClick = { selectedPalette = palette },
                    shape = RoundedCornerShape(50),
                    color = if (selected) cardBg else Color.Transparent,
                    border = BorderStroke(
                        if (selected) 1.5.dp else 1.dp,
                        if (selected) palette.colors.first() else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("spectrum_palette_${palette.name.lowercase()}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(palette.colors))
                        )
                        Text(
                            text = palette.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = fgPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BandEnergyMeter(
    label: String,
    subLabel: String,
    level: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = color
                )
                Text(
                    text = "${(level * 100f).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(level.coerceIn(0.02f, 1f))
                        .clip(CircleShape)
                        .background(color)
                )
            }
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
