package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.playback.AudioSpectrumAnalyzer
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

private enum class SpectrumStyle(val label: String) {
    BARS("Bars"),
    SEGMENTS("LED"),
    MIRROR("Mirror"),
    RADIAL("Radial"),
    WAVE("Wave"),
    SCOPE("Scope"),
    WATERFALL("Waterfall")
}

private enum class SpectrumSensitivity(val label: String, val gain: Float) {
    LOW("0.8x", 0.8f),
    NORMAL("1.0x", 1.0f),
    HIGH("1.35x", 1.35f)
}

private enum class SpectrumPalette(val label: String, val colors: List<Color>) {
    AURORA("Aurora", listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF), Color(0xFFFF4081))),
    SUNSET("Sunset", listOf(Color(0xFFFFB74D), Color(0xFFFF5252), Color(0xFFC51162))),
    OCEAN("Ocean", listOf(Color(0xFF00B8D4), Color(0xFF2979FF), Color(0xFF1DE9B6))),
    NEON("Neon", listOf(Color(0xFF00FF87), Color(0xFF60EFFF), Color(0xFFFF00E5))),
    EMBER("Ember", listOf(Color(0xFFFFD54F), Color(0xFFFF6D00), Color(0xFFD50000))),
    MONO("Mono", listOf(Color(0xFFFFFFFF), Color(0xFFB0BEC5), Color(0xFF607D8B)))
}

private const val WATERFALL_ROWS = 44
private val FREQ_AXIS_LABELS = listOf("60Hz", "250Hz", "1kHz", "4kHz", "16kHz")
private val DB_AXIS_LABELS = listOf("0dB", "-6", "-12", "-18")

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
    val waveformHistory by AudioSpectrumAnalyzer.waveformHistoryFlow.collectAsStateWithLifecycle()

    val mikaColors = LocalMikaColors.current
    val baseBg = MaterialTheme.colorScheme.background
    val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val fgPrimary = MaterialTheme.colorScheme.onBackground
    val fgSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = mikaColors.playerAccent

    var selectedStyle by remember { mutableStateOf(SpectrumStyle.BARS) }
    var selectedPalette by remember { mutableStateOf(SpectrumPalette.AURORA) }
    var peakHoldEnabled by remember { mutableStateOf(true) }
    var sensitivity by remember { mutableStateOf(SpectrumSensitivity.NORMAL) }

    val scaledBands = remember(bands, sensitivity) {
        FloatArray(bands.size) { idx ->
            (bands[idx] * sensitivity.gain).coerceIn(0f, 1f)
        }
    }

    // Peak hold tracking with smooth gravity decay
    val peakCaps = remember { FloatArray(AudioSpectrumAnalyzer.BAND_COUNT) }
    val waterfallHistory = remember { Array(WATERFALL_ROWS) { FloatArray(AudioSpectrumAnalyzer.BAND_COUNT) } }
    var frameTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(scaledBands, selectedStyle) {
        val count = minOf(scaledBands.size, AudioSpectrumAnalyzer.BAND_COUNT)
        for (i in 0 until count) {
            val v = scaledBands[i]
            if (v >= peakCaps[i]) {
                peakCaps[i] = v
            } else {
                peakCaps[i] = max(v, peakCaps[i] - 0.022f)
            }
        }
        if (selectedStyle == SpectrumStyle.WATERFALL) {
            for (r in WATERFALL_ROWS - 1 downTo 1) {
                System.arraycopy(waterfallHistory[r - 1], 0, waterfallHistory[r], 0, AudioSpectrumAnalyzer.BAND_COUNT)
            }
            System.arraycopy(scaledBands, 0, waterfallHistory[0], 0, count)
        }
        frameTick++
    }

    val lowLevel = remember(scaledBands) {
        if (scaledBands.isEmpty()) 0f else (0 until minOf(6, scaledBands.size)).map { scaledBands[it] }.average().toFloat()
    }
    val midLevel = remember(scaledBands) {
        if (scaledBands.size < 16) 0f else (6 until minOf(18, scaledBands.size)).map { scaledBands[it] }.average().toFloat()
    }
    val highLevel = remember(scaledBands) {
        if (scaledBands.size < 20) 0f else (18 until scaledBands.size).map { scaledBands[it] }.average().toFloat()
    }
    val peakOverall = remember(scaledBands) {
        scaledBands.maxOrNull()?.coerceIn(0f, 1f) ?: 0f
    }

    val animLow by animateFloatAsState(lowLevel.coerceIn(0f, 1f), spring(stiffness = 440f), label = "low")
    val animMid by animateFloatAsState(midLevel.coerceIn(0f, 1f), spring(stiffness = 440f), label = "mid")
    val animHigh by animateFloatAsState(highLevel.coerceIn(0f, 1f), spring(stiffness = 440f), label = "high")
    val animBeat by animateFloatAsState(beatEnergy.coerceIn(0f, 1f), spring(stiffness = 380f), label = "beat")
    val beatBadgeColor by animateColorAsState(
        targetValue = if (animBeat > 0.35f) selectedPalette.colors.last() else selectedPalette.colors.first(),
        animationSpec = tween(140),
        label = "beat_badge_color"
    )

    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            lerp(baseBg, selectedPalette.colors.first(), if (mikaColors.isDark) 0.16f else 0.08f),
            baseBg,
            lerp(baseBg, selectedPalette.colors.last(), if (mikaColors.isDark) 0.14f else 0.06f)
        )
    )

    val song = playbackState.currentSong

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 5.dp, vertical = 10.dp)
            .testTag("spectrum_analyser_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row (borderless back button)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .graphicsLayer {
                                val s = 0.85f + animBeat * 0.55f
                                scaleX = s
                                scaleY = s
                            }
                            .clip(CircleShape)
                            .background(if (playbackState.isPlaying) beatBadgeColor else fgSecondary.copy(alpha = 0.4f))
                    )
                    Text(
                        text = if (song != null) "${song.artist} · ${if (playbackState.isPlaying) "Live FFT" else "Paused"}"
                        else "Play a track to visualize audio",
                        style = MaterialTheme.typography.bodySmall,
                        color = fgSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            // Live peak readout chip
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = cardBg.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, beatBadgeColor.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "${(peakOverall * 100f).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = beatBadgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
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

        // Main Studio FFT Canvas Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (mikaColors.isDark) Color(0xFF070A11).copy(alpha = 0.92f) else cardBg.copy(alpha = 0.88f),
            border = BorderStroke(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        selectedPalette.colors.first().copy(alpha = 0.35f),
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                        selectedPalette.colors.last().copy(alpha = 0.30f)
                    )
                )
            ),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("spectrum_canvas_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Studio top strip with active mode badge + beat meter bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = selectedPalette.colors.first().copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${selectedStyle.label.uppercase()} · ${sensitivity.label}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp
                            ),
                            color = selectedPalette.colors.first(),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "BEAT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = fgSecondary.copy(alpha = 0.72f)
                        )
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(fgPrimary.copy(alpha = 0.1f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animBeat.coerceIn(0.04f, 1f))
                                    .clip(CircleShape)
                                    .background(Brush.horizontalGradient(selectedPalette.colors))
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    // dB grid labels along left edge for linear styles
                    if (selectedStyle != SpectrumStyle.RADIAL && selectedStyle != SpectrumStyle.WATERFALL) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxHeight()
                                .padding(top = 4.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            DB_AXIS_LABELS.forEach { dbLabel ->
                                Text(
                                    text = dbLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = fgSecondary.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }

                    val canvasStartPad = if (selectedStyle != SpectrumStyle.RADIAL && selectedStyle != SpectrumStyle.WATERFALL) 26.dp else 0.dp
                    val paletteColors = selectedPalette.colors
                    val gridLineColor = fgPrimary.copy(alpha = 0.08f)
                    val activeTick = frameTick
                    val showPeaks = peakHoldEnabled
                    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = canvasStartPad)
                    ) {
                        // Touch activeTick so peak hold / waterfall redraw smoothly every frame
                        if (activeTick < 0) return@Canvas

                        // Ambient radial glow behind the spectrum responding to beat energy
                        if (animBeat > 0.08f && selectedStyle != SpectrumStyle.WATERFALL) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        paletteColors[1].copy(alpha = 0.14f * animBeat),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = maxOf(size.width, size.height) * 0.6f
                                ),
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = maxOf(size.width, size.height) * 0.6f
                            )
                        }

                        // Subtle dashed reference grid
                        if (selectedStyle != SpectrumStyle.RADIAL && selectedStyle != SpectrumStyle.WATERFALL) {
                            for (g in 1..3) {
                                val y = size.height * (g / 4f)
                                drawLine(
                                    color = gridLineColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = dashEffect
                                )
                            }
                        }

                        val count = scaledBands.size.coerceAtLeast(1)
                        when (selectedStyle) {
                            SpectrumStyle.BARS -> {
                                val gap = 3.5.dp.toPx()
                                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                                val brush = Brush.verticalGradient(
                                    colors = listOf(paletteColors.last(), paletteColors[1], paletteColors.first())
                                )
                                for (i in 0 until count) {
                                    val amp = scaledBands[i].coerceIn(0.025f, 1f)
                                    val barH = amp * size.height * 0.88f
                                    val x = i * (barW + gap)
                                    val topY = size.height - barH
                                    // Soft glow behind tall bars
                                    if (amp > 0.25f) {
                                        drawRoundRect(
                                            color = paletteColors[1].copy(alpha = 0.16f * amp),
                                            topLeft = Offset(x - 1.5.dp.toPx(), topY - 2.dp.toPx()),
                                            size = Size(barW + 3.dp.toPx(), barH + 2.dp.toPx()),
                                            cornerRadius = CornerRadius(barW, barW)
                                        )
                                    }
                                    drawRoundRect(
                                        brush = brush,
                                        topLeft = Offset(x, topY),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                    )
                                    // Subtle floor reflection
                                    val refH = (barH * 0.08f).coerceAtLeast(2f)
                                    drawRoundRect(
                                        color = paletteColors.first().copy(alpha = 0.18f),
                                        topLeft = Offset(x, size.height - refH),
                                        size = Size(barW, refH),
                                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                    )
                                    // Peak hold cap
                                    if (showPeaks && i < peakCaps.size) {
                                        val peakY = (size.height - peakCaps[i].coerceIn(0.03f, 1f) * size.height * 0.88f - 4.dp.toPx())
                                            .coerceAtLeast(1.dp.toPx())
                                        drawRoundRect(
                                            color = Color.White.copy(alpha = 0.9f),
                                            topLeft = Offset(x, peakY),
                                            size = Size(barW, 2.5.dp.toPx()),
                                            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                                        )
                                    }
                                }
                            }

                            SpectrumStyle.SEGMENTS -> {
                                val gapX = 3.5.dp.toPx()
                                val barW = ((size.width - gapX * (count - 1)) / count).coerceAtLeast(2f)
                                val totalRows = 18
                                val gapY = 2.5.dp.toPx()
                                val segH = ((size.height - gapY * (totalRows - 1)) / totalRows).coerceAtLeast(2f)
                                for (i in 0 until count) {
                                    val x = i * (barW + gapX)
                                    val amp = scaledBands[i].coerceIn(0f, 1f)
                                    val litRows = (amp * totalRows).toInt().coerceIn(0, totalRows)
                                    for (r in 0 until litRows) {
                                        val frac = r.toFloat() / (totalRows - 1).coerceAtLeast(1)
                                        val segColor = when {
                                            frac < 0.5f -> lerp(paletteColors.first(), paletteColors[1], frac * 2f)
                                            else -> lerp(paletteColors[1], paletteColors.last(), (frac - 0.5f) * 2f)
                                        }
                                        val y = size.height - (r + 1) * segH - r * gapY
                                        drawRoundRect(
                                            color = segColor,
                                            topLeft = Offset(x, y),
                                            size = Size(barW, segH),
                                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                        )
                                    }
                                    if (showPeaks && i < peakCaps.size && peakCaps[i] > 0.04f) {
                                        val peakRow = floor(peakCaps[i] * totalRows).toInt().coerceIn(0, totalRows - 1)
                                        val py = size.height - (peakRow + 1) * segH - peakRow * gapY
                                        drawRoundRect(
                                            color = Color.White.copy(alpha = 0.92f),
                                            topLeft = Offset(x, py),
                                            size = Size(barW, segH),
                                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                        )
                                    }
                                }
                            }

                            SpectrumStyle.MIRROR -> {
                                val midY = size.height / 2f
                                val gap = 3.5.dp.toPx()
                                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                                val brush = Brush.horizontalGradient(colors = paletteColors)
                                // Center axis glow line
                                drawLine(
                                    color = paletteColors[1].copy(alpha = 0.35f),
                                    start = Offset(0f, midY),
                                    end = Offset(size.width, midY),
                                    strokeWidth = 1.dp.toPx()
                                )
                                for (i in 0 until count) {
                                    val amp = scaledBands[i].coerceIn(0.025f, 1f)
                                    val halfH = amp * (size.height * 0.44f)
                                    val x = i * (barW + gap)
                                    drawRoundRect(
                                        color = paletteColors.first().copy(alpha = 0.14f * amp),
                                        topLeft = Offset(x - 1.dp.toPx(), midY - halfH - 2.dp.toPx()),
                                        size = Size(barW + 2.dp.toPx(), halfH * 2f + 4.dp.toPx()),
                                        cornerRadius = CornerRadius(barW, barW)
                                    )
                                    drawRoundRect(
                                        brush = brush,
                                        topLeft = Offset(x, midY - halfH),
                                        size = Size(barW, halfH * 2f),
                                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                    )
                                    if (showPeaks && i < peakCaps.size && peakCaps[i] > 0.05f) {
                                        val ph = peakCaps[i] * (size.height * 0.44f)
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.85f),
                                            radius = (barW * 0.32f).coerceAtLeast(1.8.dp.toPx()),
                                            center = Offset(x + barW / 2f, midY - ph - 4.dp.toPx())
                                        )
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.5f),
                                            radius = (barW * 0.32f).coerceAtLeast(1.8.dp.toPx()),
                                            center = Offset(x + barW / 2f, midY + ph + 4.dp.toPx())
                                        )
                                    }
                                }
                            }

                            SpectrumStyle.RADIAL -> {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val minDim = minOf(size.width, size.height)
                                val innerR = minDim * 0.21f * (1f + animBeat * 0.16f)
                                val maxExtraR = minDim * 0.24f
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            paletteColors.first().copy(alpha = 0.30f),
                                            paletteColors[1].copy(alpha = 0.12f),
                                            Color.Transparent
                                        ),
                                        center = center,
                                        radius = innerR + maxExtraR * 0.9f
                                    ),
                                    radius = innerR + maxExtraR * 0.9f,
                                    center = center
                                )
                                // Outer guide ring
                                drawCircle(
                                    color = fgPrimary.copy(alpha = 0.08f),
                                    radius = innerR + maxExtraR,
                                    center = center,
                                    style = Stroke(width = 1.dp.toPx())
                                )
                                val sweepColors = paletteColors + paletteColors.first()
                                for (i in 0 until count) {
                                    val angle = (i.toFloat() / count) * 2f * PI.toFloat() - (PI.toFloat() / 2f)
                                    val amp = scaledBands[i].coerceIn(0.035f, 1f)
                                    val rEnd = innerR + amp * maxExtraR
                                    val rInStart = innerR * (0.94f - amp * 0.18f)
                                    val start = Offset(center.x + cos(angle) * rInStart, center.y + sin(angle) * rInStart)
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
                                    if (showPeaks && i < peakCaps.size && peakCaps[i] > 0.06f) {
                                        val rPeak = innerR + peakCaps[i] * maxExtraR + 6.dp.toPx()
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.85f),
                                            radius = 2.dp.toPx(),
                                            center = Offset(center.x + cos(angle) * rPeak, center.y + sin(angle) * rPeak)
                                        )
                                    }
                                }
                                drawCircle(
                                    color = beatBadgeColor.copy(alpha = 0.65f),
                                    radius = innerR * 0.72f,
                                    center = center,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }

                            SpectrumStyle.WAVE -> {
                                val stepX = if (count > 1) size.width / (count - 1) else size.width
                                val linePath = Path()
                                val mirrorPath = Path()
                                val fillPath = Path()
                                val midY = size.height * 0.56f
                                for (i in 0 until count) {
                                    val amp = scaledBands[i].coerceIn(0.02f, 1f)
                                    val x = i * stepX
                                    val y = size.height * (0.86f - amp * 0.74f)
                                    val my = (midY + (midY - y) * 0.35f).coerceIn(0f, size.height)
                                    if (i == 0) {
                                        linePath.moveTo(x, y)
                                        mirrorPath.moveTo(x, my)
                                        fillPath.moveTo(x, size.height)
                                        fillPath.lineTo(x, y)
                                    } else {
                                        val prevX = (i - 1) * stepX
                                        val prevY = size.height * (0.86f - scaledBands[i - 1].coerceIn(0.02f, 1f) * 0.74f)
                                        val prevMy = (midY + (midY - prevY) * 0.35f).coerceIn(0f, size.height)
                                        val ctrlX = (prevX + x) / 2f
                                        linePath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                                        mirrorPath.cubicTo(ctrlX, prevMy, ctrlX, my, x, my)
                                        fillPath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                                    }
                                }
                                fillPath.lineTo(size.width, size.height)
                                fillPath.close()
                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            paletteColors.first().copy(alpha = 0.44f),
                                            paletteColors[1].copy(alpha = 0.18f),
                                            paletteColors.last().copy(alpha = 0.04f)
                                        )
                                    )
                                )
                                drawPath(
                                    path = mirrorPath,
                                    brush = Brush.horizontalGradient(colors = paletteColors.map { it.copy(alpha = 0.35f) }),
                                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                // Soft glow stroke behind main line
                                drawPath(
                                    path = linePath,
                                    brush = Brush.horizontalGradient(colors = paletteColors.map { it.copy(alpha = 0.28f) }),
                                    style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                drawPath(
                                    path = linePath,
                                    brush = Brush.horizontalGradient(colors = paletteColors),
                                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }

                            SpectrumStyle.SCOPE -> {
                                val midY = size.height / 2f
                                val samples = if (waveformHistory.isNotEmpty()) waveformHistory else scaledBands
                                val sCount = samples.size.coerceAtLeast(2)
                                val stepX = size.width / (sCount - 1)
                                val scopePath = Path()
                                drawLine(
                                    color = paletteColors[1].copy(alpha = 0.25f),
                                    start = Offset(0f, midY),
                                    end = Offset(size.width, midY),
                                    strokeWidth = 1.dp.toPx()
                                )
                                for (i in 0 until sCount) {
                                    val x = i * stepX
                                    val sample = samples[i].coerceIn(0f, 1f)
                                    val dir = if (i % 2 == 0) -1f else 1f
                                    val y = midY + dir * sample * (size.height * 0.42f)
                                    if (i == 0) scopePath.moveTo(x, y)
                                    else {
                                        val prevX = (i - 1) * stepX
                                        val prevSample = samples[i - 1].coerceIn(0f, 1f)
                                        val prevDir = if ((i - 1) % 2 == 0) -1f else 1f
                                        val prevY = midY + prevDir * prevSample * (size.height * 0.42f)
                                        val cx = (prevX + x) / 2f
                                        scopePath.cubicTo(cx, prevY, cx, y, x, y)
                                    }
                                }
                                drawPath(
                                    path = scopePath,
                                    brush = Brush.horizontalGradient(paletteColors.map { it.copy(alpha = 0.28f) }),
                                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                drawPath(
                                    path = scopePath,
                                    brush = Brush.horizontalGradient(paletteColors),
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }

                            SpectrumStyle.WATERFALL -> {
                                val rows = WATERFALL_ROWS
                                val cols = AudioSpectrumAnalyzer.BAND_COUNT
                                val cellW = size.width / cols
                                val cellH = size.height / rows
                                for (r in 0 until rows) {
                                    val rowArr = waterfallHistory[r]
                                    val y = r * cellH
                                    val fade = 1f - (r.toFloat() / rows) * 0.48f
                                    for (c in 0 until cols) {
                                        val v = rowArr[c].coerceIn(0f, 1f)
                                        if (v < 0.035f) continue
                                        val color = when {
                                            v < 0.5f -> lerp(paletteColors.first(), paletteColors[1], v * 2f)
                                            else -> lerp(paletteColors[1], paletteColors.last(), (v - 0.5f) * 2f)
                                        }
                                        drawRoundRect(
                                            color = color.copy(alpha = (0.16f + v * 0.84f) * fade),
                                            topLeft = Offset(c * cellW, y),
                                            size = Size(cellW - 0.5f, cellH - 0.5f),
                                            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Frequency Axis Footer
                if (selectedStyle != SpectrumStyle.RADIAL) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = if (selectedStyle != SpectrumStyle.WATERFALL) 26.dp else 0.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        FREQ_AXIS_LABELS.forEach { freq ->
                            Text(
                                text = freq,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = fgSecondary.copy(alpha = 0.55f)
                            )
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
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp)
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

        // Controls & Color Theme Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("spectrum_palette_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Peak Hold Toggle Chip
            Surface(
                onClick = { peakHoldEnabled = !peakHoldEnabled },
                shape = RoundedCornerShape(50),
                color = if (peakHoldEnabled) selectedPalette.colors.first().copy(alpha = 0.16f) else Color.Transparent,
                border = BorderStroke(
                    1.dp,
                    if (peakHoldEnabled) selectedPalette.colors.first() else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("spectrum_peak_hold_chip")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (peakHoldEnabled) "Peaks ON" else "Peaks OFF",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (peakHoldEnabled) selectedPalette.colors.first() else fgSecondary,
                        maxLines = 1
                    )
                }
            }

            // Sensitivity Cycle Chip
            Surface(
                onClick = {
                    val values = SpectrumSensitivity.entries
                    sensitivity = values[(values.indexOf(sensitivity) + 1) % values.size]
                },
                shape = RoundedCornerShape(50),
                color = cardBg.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("spectrum_sensitivity_chip")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Gain ${sensitivity.label}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = fgPrimary,
                        maxLines = 1
                    )
                }
            }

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
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(13.dp)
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
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.76f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.22f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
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
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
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
                        .background(
                            Brush.horizontalGradient(
                                listOf(color.copy(alpha = 0.7f), color)
                            )
                        )
                )
            }
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
