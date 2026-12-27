package dev.sagor.mika.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal fun DrawScope.drawSunburstRays(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val maxDim = maxOf(w, h)
    val origin = Offset(w * 0.50f, h * 0.24f)

    // Soft atmospheric sky gradient behind the beams
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = 0.20f * alphaScale),
                secondary.copy(alpha = 0.08f * alphaScale),
                Color.Transparent
            )
        )
    )

    // Alternating tapered light wedges fanning outward from the focal core
    val rayCount = if (isPreview) 14 else 22
    val wedgeRadius = maxDim * 1.35f
    val fullCircle = 2f * PI.toFloat()
    val sectorAngle = fullCircle / rayCount
    for (i in 0 until rayCount) {
        val startAngle = i * sectorAngle - 0.12f
        val widthFactor = if (i % 3 == 0) 0.54f else if (i % 2 == 0) 0.36f else 0.24f
        val endAngle = startAngle + sectorAngle * widthFactor
        val path = Path().apply {
            moveTo(origin.x, origin.y)
            lineTo(origin.x + cos(startAngle) * wedgeRadius, origin.y + sin(startAngle) * wedgeRadius)
            lineTo(origin.x + cos(endAngle) * wedgeRadius, origin.y + sin(endAngle) * wedgeRadius)
            close()
        }
        val hue = when (i % 3) {
            0 -> primary
            1 -> tertiary
            else -> secondary
        }
        val peakAlpha = (if (i % 3 == 0) 0.28f else 0.16f) * alphaScale
        drawPath(
            path = path,
            brush = Brush.radialGradient(
                colors = listOf(
                    hue.copy(alpha = peakAlpha),
                    hue.copy(alpha = peakAlpha * 0.35f),
                    Color.Transparent
                ),
                center = origin,
                radius = maxDim * 0.92f
            )
        )
    }

    // Luminous halo & delicate astrolabe rings around origin
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                highlight.copy(alpha = 0.26f * alphaScale),
                primary.copy(alpha = 0.28f * alphaScale),
                tertiary.copy(alpha = 0.12f * alphaScale),
                Color.Transparent
            ),
            center = origin,
            radius = maxDim * 0.36f
        ),
        radius = maxDim * 0.36f,
        center = origin
    )
    val ringStroke = Stroke(width = (if (isPreview) 0.7.dp else 1.2.dp).toPx())
    drawCircle(
        color = primary.copy(alpha = 0.22f * alphaScale),
        radius = minOf(w, h) * 0.16f,
        center = origin,
        style = ringStroke
    )
    drawCircle(
        color = tertiary.copy(alpha = 0.16f * alphaScale),
        radius = minOf(w, h) * 0.28f,
        center = origin,
        style = ringStroke
    )
}

internal fun DrawScope.drawLiquidMarble(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val maxDim = maxOf(w, h)

    // Soft base pigment wash
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                primary.copy(alpha = 0.16f * alphaScale),
                tertiary.copy(alpha = 0.10f * alphaScale),
                secondary.copy(alpha = 0.18f * alphaScale)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )

    // Broad layered organic marble strata
    val bandCount = if (isPreview) 6 else 10
    val steps = if (isPreview) 22 else 36
    for (b in 0 until bandCount) {
        val baseY = h * ((b.toFloat() / bandCount) - 0.08f)
        val bandThickness = h / bandCount * 1.45f
        val phase = b * 0.85f
        val path = Path()
        for (s in 0..steps) {
            val t = s.toFloat() / steps
            val x = -w * 0.08f + t * w * 1.16f
            val wave = sin(t * PI.toFloat() * 2.1f + phase) * h * 0.09f +
                cos(t * PI.toFloat() * 4.2f - phase * 1.3f) * h * 0.032f +
                sin(t * PI.toFloat() * 1.0f + b * 1.4f) * h * 0.045f
            val y = baseY + wave
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val fillPath = Path().apply {
            addPath(path)
            lineTo(w * 1.1f, baseY + bandThickness)
            lineTo(-w * 0.1f, baseY + bandThickness)
            close()
        }
        val hue = when (b % 3) {
            0 -> primary
            1 -> secondary
            else -> tertiary
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    hue.copy(alpha = (0.14f + (b % 2) * 0.07f) * alphaScale),
                    hue.copy(alpha = 0.03f * alphaScale)
                ),
                startY = baseY - h * 0.08f,
                endY = baseY + bandThickness
            )
        )
        // Metallic marble vein highlight tracing the ridge
        val veinColor = if (b % 3 == 1) highlight else hue
        drawPath(
            path = path,
            color = veinColor.copy(alpha = (if (b % 3 == 1) 0.18f else 0.28f) * alphaScale),
            style = Stroke(width = (if (isPreview) 0.8.dp else (1.1f + (b % 3) * 0.45f).dp).toPx(), cap = StrokeCap.Round)
        )
    }

    // Soft ambient bloom to unify depth
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(tertiary.copy(alpha = 0.22f * alphaScale), Color.Transparent),
            center = Offset(w * 0.78f, h * 0.26f),
            radius = maxDim * 0.44f
        ),
        radius = maxDim * 0.44f,
        center = Offset(w * 0.78f, h * 0.26f)
    )
}

internal fun DrawScope.drawIsometricCubes(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val cxCenter = w * 0.50f
    val cyCenter = h * 0.42f
    val maxDist = sqrt(w * w + h * h) * 0.65f

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.18f * alphaScale),
                Color.Transparent
            ),
            center = Offset(cxCenter, cyCenter),
            radius = maxOf(w, h) * 0.62f
        ),
        radius = maxOf(w, h) * 0.62f,
        center = Offset(cxCenter, cyCenter)
    )

    val r = if (isPreview) 14.dp.toPx() else 34.dp.toPx()
    val dx = r * 0.8660254f // cos(30°)
    val dy = r * 0.5f       // sin(30°)
    val colStep = dx * 2f
    val rowStep = r * 1.5f
    val cols = (w / colStep).toInt() + 2
    val rows = (h / rowStep).toInt() + 2
    val edgeStroke = Stroke(width = (if (isPreview) 0.65.dp else 1.dp).toPx())

    for (row in -1..rows) {
        val cy = row * rowStep
        val xShift = if (abs(row) % 2 == 1) dx else 0f
        for (col in -1..cols) {
            val cx = col * colStep + xShift
            val dist = sqrt((cx - cxCenter) * (cx - cxCenter) + (cy - cyCenter) * (cy - cyCenter))
            val falloff = (1f - dist / maxDist).coerceIn(0.22f, 1f)
            val hash = ((row * 31 + col * 17) and 0x7FFFFFFF) % 6
            if (hash == 5 && !isPreview) continue // breathing space makes mosaic feel airy & intentional

            val accent = when {
                hash == 0 -> tertiary
                (row + col) % 2 == 0 -> primary
                else -> secondary
            }
            val top = Offset(cx, cy - r)
            val upperRight = Offset(cx + dx, cy - dy)
            val lowerRight = Offset(cx + dx, cy + dy)
            val bottom = Offset(cx, cy + r)
            val lowerLeft = Offset(cx - dx, cy + dy)
            val upperLeft = Offset(cx - dx, cy - dy)
            val mid = Offset(cx, cy)

            val topFace = Path().apply {
                moveTo(top.x, top.y)
                lineTo(upperRight.x, upperRight.y)
                lineTo(mid.x, mid.y)
                lineTo(upperLeft.x, upperLeft.y)
                close()
            }
            val leftFace = Path().apply {
                moveTo(upperLeft.x, upperLeft.y)
                lineTo(mid.x, mid.y)
                lineTo(bottom.x, bottom.y)
                lineTo(lowerLeft.x, lowerLeft.y)
                close()
            }
            val rightFace = Path().apply {
                moveTo(mid.x, mid.y)
                lineTo(upperRight.x, upperRight.y)
                lineTo(lowerRight.x, lowerRight.y)
                lineTo(bottom.x, bottom.y)
                close()
            }

            drawPath(topFace, color = accent.copy(alpha = 0.24f * falloff * alphaScale))
            drawPath(leftFace, color = accent.copy(alpha = 0.14f * falloff * alphaScale))
            drawPath(rightFace, color = accent.copy(alpha = 0.08f * falloff * alphaScale))
            drawPath(topFace, color = highlight.copy(alpha = 0.10f * falloff * alphaScale), style = edgeStroke)
            drawPath(leftFace, color = accent.copy(alpha = 0.18f * falloff * alphaScale), style = edgeStroke)
            drawPath(rightFace, color = accent.copy(alpha = 0.18f * falloff * alphaScale), style = edgeStroke)
        }
    }
}

internal fun DrawScope.drawSoundSpectrum(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val centerY = h * 0.62f

    // Horizon glow behind the sound waves
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.26f * alphaScale),
                tertiary.copy(alpha = 0.14f * alphaScale),
                Color.Transparent
            ),
            center = Offset(w * 0.50f, centerY),
            radius = maxOf(w, h) * 0.56f
        ),
        radius = maxOf(w, h) * 0.56f,
        center = Offset(w * 0.50f, centerY)
    )

    // Symmetric glowing acoustic equalizer bars
    val barCount = if (isPreview) 16 else 36
    val slotW = w / barCount
    val barW = slotW * 0.54f
    val maxBarHalfH = h * 0.28f
    val corner = CornerRadius(barW * 0.5f, barW * 0.5f)
    for (i in 0 until barCount) {
        val t = i.toFloat() / (barCount - 1).coerceAtLeast(1)
        val env = sin(t * PI.toFloat()).coerceAtLeast(0.15f)
        val harmonic = 0.42f + 0.36f * abs(sin(t * PI.toFloat() * 5.2f + 0.6f)) +
            0.22f * abs(cos(t * PI.toFloat() * 9.3f))
        val halfH = (maxBarHalfH * env * harmonic).coerceAtLeast(4.dp.toPx())
        val x = i * slotW + (slotW - barW) * 0.5f
        val barColor = when {
            t < 0.35f -> primary
            t < 0.68f -> tertiary
            else -> secondary
        }
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    barColor.copy(alpha = 0.28f * alphaScale),
                    barColor.copy(alpha = 0.14f * alphaScale),
                    barColor.copy(alpha = 0.24f * alphaScale)
                ),
                startY = centerY - halfH,
                endY = centerY + halfH
            ),
            topLeft = Offset(x, centerY - halfH),
            size = Size(barW, halfH * 2f),
            cornerRadius = corner
        )
    }

    // Layered smooth sine harmonic ribbons sweeping across the full width
    val waveColors = listOf(primary, tertiary, secondary)
    val steps = if (isPreview) 28 else 64
    waveColors.forEachIndexed { idx, color ->
        val path = Path()
        val amp = h * (0.11f - idx * 0.022f)
        val freq = 2.0f + idx * 0.85f
        val phase = idx * 1.15f
        val yOffset = h * (0.48f + idx * 0.07f)
        for (s in 0..steps) {
            val t = s.toFloat() / steps
            val x = t * w
            val envelope = 0.35f + 0.65f * sin(t * PI.toFloat())
            val y = yOffset + sin(t * PI.toFloat() * freq + phase) * amp * envelope
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color.copy(alpha = (0.34f - idx * 0.06f) * alphaScale),
            style = Stroke(width = (if (isPreview) 1.2.dp else (2.4f - idx * 0.4f).dp).toPx(), cap = StrokeCap.Round)
        )
    }
}

internal fun DrawScope.drawCelestialOrbits(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val minDim = minOf(w, h)
    val focus = Offset(w * 0.56f, h * 0.42f)

    // Deep atmospheric backdrop nebula
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.30f * alphaScale),
                tertiary.copy(alpha = 0.14f * alphaScale),
                Color.Transparent
            ),
            center = focus,
            radius = maxOf(w, h) * 0.58f
        ),
        radius = maxOf(w, h) * 0.58f,
        center = focus
    )

    // Tilted concentric elliptical orbital tracks + glowing planet nodes
    val orbitSpecs = listOf(
        Triple(0.32f, 0.14f, -24f),
        Triple(0.48f, 0.21f, -14f),
        Triple(0.66f, 0.28f, -28f),
        Triple(0.84f, 0.35f, -18f)
    )
    val orbitStroke = Stroke(width = (if (isPreview) 0.75.dp else 1.2.dp).toPx())
    orbitSpecs.forEachIndexed { idx, (rxFrac, ryFrac, deg) ->
        val rx = minDim * rxFrac
        val ry = minDim * ryFrac
        val hue = when (idx % 3) {
            0 -> primary
            1 -> secondary
            else -> tertiary
        }
        rotate(degrees = deg, pivot = focus) {
            drawOval(
                color = hue.copy(alpha = (0.28f - idx * 0.04f) * alphaScale),
                topLeft = Offset(focus.x - rx, focus.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = orbitStroke
            )
            // Planet positioned along the orbital ellipse
            val theta = (idx * 1.65f) + 0.55f
            val px = focus.x + cos(theta) * rx
            val py = focus.y + sin(theta) * ry
            val nodeR = (if (isPreview) 2.4f else (4.2f + (idx % 2) * 2.2f)).dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(hue.copy(alpha = 0.42f * alphaScale), Color.Transparent),
                    center = Offset(px, py),
                    radius = nodeR * 3.2f
                ),
                radius = nodeR * 3.2f,
                center = Offset(px, py)
            )
            drawCircle(
                color = hue.copy(alpha = 0.55f * alphaScale),
                radius = nodeR,
                center = Offset(px, py)
            )
            if (idx == 2) {
                // Delicate planetary ring around the feature world
                drawOval(
                    color = highlight.copy(alpha = 0.28f * alphaScale),
                    topLeft = Offset(px - nodeR * 2.0f, py - nodeR * 0.65f),
                    size = Size(nodeR * 4.0f, nodeR * 1.3f),
                    style = Stroke(width = (if (isPreview) 0.5.dp else 0.9.dp).toPx())
                )
            }
        }
    }

    // Central luminous solar disc
    val sunR = minDim * (if (isPreview) 0.11f else 0.095f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                highlight.copy(alpha = 0.42f * alphaScale),
                tertiary.copy(alpha = 0.36f * alphaScale),
                primary.copy(alpha = 0.18f * alphaScale),
                Color.Transparent
            ),
            center = focus,
            radius = sunR * 2.6f
        ),
        radius = sunR * 2.6f,
        center = focus
    )
    drawCircle(
        color = tertiary.copy(alpha = 0.38f * alphaScale),
        radius = sunR,
        center = focus
    )

    // Sparse ambient twinkling stars
    val starCount = if (isPreview) 12 else 36
    var seed = 4242L
    fun nextF(): Float {
        seed = seed * 6364136223846793005L + 1442695040888963407L
        return ((seed ushr 40) and 0xFFFFFF).toFloat() / 0x1000000.toFloat()
    }
    for (i in 0 until starCount) {
        val sx = nextF() * w
        val sy = nextF() * h
        val sr = (if (isPreview) 0.6f else 0.9f + nextF() * 1.1f).dp.toPx()
        val starHue = if (i % 3 == 0) highlight else if (i % 2 == 0) primary else secondary
        drawCircle(
            color = starHue.copy(alpha = (0.22f + nextF() * 0.35f) * alphaScale),
            radius = sr,
            center = Offset(sx, sy)
        )
    }
}

internal fun DrawScope.drawSeigaihaWaves(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height

    // Soft top-to-bottom tint backing
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = 0.18f * alphaScale),
                Color.Transparent,
                secondary.copy(alpha = 0.18f * alphaScale)
            )
        )
    )

    val waveR = if (isPreview) 18.dp.toPx() else 42.dp.toPx()
    val xStep = waveR * 1.92f
    val yStep = waveR * 0.62f
    val cols = (w / xStep).toInt() + 2
    val rows = (h / yStep).toInt() + 3
    val arcStroke = Stroke(width = (if (isPreview) 0.75.dp else 1.15.dp).toPx())

    for (r in 0..rows) {
        val cy = r * yStep
        val xOffset = if (r % 2 == 1) xStep * 0.5f else 0f
        val rowProgress = (cy / h).coerceIn(0f, 1f)
        val hue = when {
            rowProgress < 0.38f -> primary
            rowProgress < 0.72f -> secondary
            else -> tertiary
        }
        val rowAlpha = (0.62f + 0.38f * rowProgress)
        for (c in -1..cols) {
            val cx = c * xStep + xOffset
            // Opaque-tinted inner dome masks previous row slightly for classic layered scale depth
            drawCircle(
                color = hue.copy(alpha = 0.08f * rowAlpha * alphaScale),
                radius = waveR,
                center = Offset(cx, cy)
            )
            // 4 crisp concentric Japanese wave arcs
            for (ring in 1..4) {
                val rr = waveR * (ring / 4f)
                val ringAlpha = (if (ring == 4) 0.28f else 0.18f) * rowAlpha * alphaScale
                drawArc(
                    color = hue.copy(alpha = ringAlpha),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - rr, cy - rr),
                    size = Size(rr * 2f, rr * 2f),
                    style = arcStroke
                )
            }
        }
    }
}

internal fun DrawScope.drawTerrainLayers(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val moonCenter = Offset(w * 0.72f, h * 0.22f)
    val moonR = minOf(w, h) * 0.11f

    // Atmospheric twilight sky gradient
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = 0.22f * alphaScale),
                tertiary.copy(alpha = 0.14f * alphaScale),
                Color.Transparent
            ),
            startY = 0f,
            endY = h * 0.65f
        )
    )

    // Soft glowing moon halo + disc
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                tertiary.copy(alpha = 0.36f * alphaScale),
                primary.copy(alpha = 0.16f * alphaScale),
                Color.Transparent
            ),
            center = moonCenter,
            radius = moonR * 3.8f
        ),
        radius = moonR * 3.8f,
        center = moonCenter
    )
    drawCircle(
        color = highlight.copy(alpha = 0.32f * alphaScale),
        radius = moonR,
        center = moonCenter
    )
    drawCircle(
        color = tertiary.copy(alpha = 0.24f * alphaScale),
        radius = moonR * 0.96f,
        center = moonCenter
    )

    // 5 atmospheric mountain ridge layers receding from foreground to misty peak
    val ridgeSpecs = listOf(
        Triple(0.44f, 0.08f, tertiary.copy(alpha = 0.14f * alphaScale)),
        Triple(0.55f, 0.11f, primary.copy(alpha = 0.18f * alphaScale)),
        Triple(0.67f, 0.10f, secondary.copy(alpha = 0.22f * alphaScale)),
        Triple(0.79f, 0.09f, primary.copy(alpha = 0.26f * alphaScale)),
        Triple(0.90f, 0.06f, secondary.copy(alpha = 0.30f * alphaScale))
    )
    val steps = if (isPreview) 14 else 28
    val rimStroke = Stroke(width = (if (isPreview) 0.7.dp else 1.2.dp).toPx(), cap = StrokeCap.Round)
    ridgeSpecs.forEachIndexed { idx, (baseYFrac, ampFrac, fillColor) ->
        val baseY = h * baseYFrac
        val amp = h * ampFrac
        val ridgePath = Path()
        val phase = idx * 1.9f + 0.4f
        for (s in 0..steps) {
            val t = s.toFloat() / steps
            val x = t * w
            val jagged = abs(sin(t * PI.toFloat() * (1.8f + idx * 0.35f) + phase)) * 0.65f +
                sin(t * PI.toFloat() * 4.5f - phase) * 0.22f +
                cos(t * PI.toFloat() * 7.2f + idx) * 0.10f
            val y = baseY - jagged * amp
            if (s == 0) ridgePath.moveTo(x, y) else ridgePath.lineTo(x, y)
        }
        val fillPath = Path().apply {
            addPath(ridgePath)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(fillColor, fillColor.copy(alpha = fillColor.alpha * 0.22f)),
                startY = baseY - amp,
                endY = h
            )
        )
        drawPath(
            path = ridgePath,
            color = highlight.copy(alpha = (0.08f + idx * 0.015f) * alphaScale),
            style = rimStroke
        )
    }
}

internal fun DrawScope.drawVoronoiShards(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val cols = if (isPreview) 4 else 6
    val rows = if (isPreview) 5 else 9
    val cellW = w / cols
    val cellH = h / rows
    val stroke = Stroke(width = (if (isPreview) 0.75.dp else 1.2.dp).toPx())

    fun pt(c: Int, r: Int): Offset {
        if (c == 0 || c == cols || r == 0 || r == rows) {
            return Offset(c * cellW, r * cellH)
        }
        val jx = sin(c * 2.4f + r * 3.1f) * cellW * 0.34f
        val jy = cos(c * 1.9f - r * 2.7f) * cellH * 0.34f
        return Offset(c * cellW + jx, r * cellH + jy)
    }

    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val a = pt(c, r)
            val b = pt(c + 1, r)
            val d = pt(c, r + 1)
            val e = pt(c + 1, r + 1)
            val hash = ((r * 41 + c * 23) and 0x7FFFFFFF)
            val splitMainDiag = (hash % 2 == 0)

            val tri1 = Path().apply {
                moveTo(a.x, a.y)
                lineTo(b.x, b.y)
                if (splitMainDiag) lineTo(e.x, e.y) else lineTo(d.x, d.y)
                close()
            }
            val tri2 = Path().apply {
                if (splitMainDiag) {
                    moveTo(a.x, a.y)
                    lineTo(e.x, e.y)
                    lineTo(d.x, d.y)
                } else {
                    moveTo(b.x, b.y)
                    lineTo(e.x, e.y)
                    lineTo(d.x, d.y)
                }
                close()
            }
            val ny = (r + 0.5f) / rows
            val c1 = when ((hash) % 3) {
                0 -> primary
                1 -> secondary
                else -> tertiary
            }
            val c2 = when ((hash + 1) % 3) {
                0 -> primary
                1 -> secondary
                else -> tertiary
            }
            val a1 = (0.06f + 0.18f * (1f - abs(ny - 0.42f)).coerceIn(0.2f, 1f) * ((hash % 5 + 1) / 5f)) * alphaScale
            val a2 = (0.05f + 0.15f * (((hash + 2) % 4 + 1) / 4f)) * alphaScale

            drawPath(tri1, color = c1.copy(alpha = a1))
            drawPath(tri2, color = c2.copy(alpha = a2))
            drawPath(tri1, color = highlight.copy(alpha = 0.09f * alphaScale), style = stroke)
            drawPath(tri2, color = c2.copy(alpha = 0.16f * alphaScale), style = stroke)
        }
    }

    // Diagonal glass sheen highlight across the crystal facets
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                highlight.copy(alpha = 0.09f * alphaScale),
                Color.Transparent
            ),
            start = Offset(0f, h * 0.12f),
            end = Offset(w, h * 0.62f)
        )
    )
}

internal fun DrawScope.drawFlowField(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height

    // Subtle soft glow anchors matching the flow direction
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.22f * alphaScale), Color.Transparent),
            center = Offset(w * 0.18f, h * 0.25f),
            radius = maxOf(w, h) * 0.50f
        ),
        radius = maxOf(w, h) * 0.50f,
        center = Offset(w * 0.18f, h * 0.25f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(secondary.copy(alpha = 0.20f * alphaScale), Color.Transparent),
            center = Offset(w * 0.84f, h * 0.78f),
            radius = maxOf(w, h) * 0.48f
        ),
        radius = maxOf(w, h) * 0.48f,
        center = Offset(w * 0.84f, h * 0.78f)
    )

    val streamCount = if (isPreview) 16 else 42
    val stepLen = if (isPreview) 6.dp.toPx() else 12.dp.toPx()
    val segCount = if (isPreview) 14 else 24
    val baseStroke = (if (isPreview) 1.0f else 1.8f).dp.toPx()

    var seed = 9001L
    fun nextF(): Float {
        seed = seed * 6364136223846793005L + 1442695040888963407L
        return ((seed ushr 40) and 0xFFFFFF).toFloat() / 0x1000000.toFloat()
    }

    for (i in 0 until streamCount) {
        var px = -w * 0.05f + nextF() * w * 1.1f
        var py = -h * 0.05f + nextF() * h * 1.1f
        val path = Path().apply { moveTo(px, py) }
        for (s in 0 until segCount) {
            val nx = px / w.coerceAtLeast(1f)
            val ny = py / h.coerceAtLeast(1f)
            val angle = (sin(nx * 4.2f + ny * 2.1f) + cos(ny * 3.8f - nx * 1.7f)) * 1.35f + 0.35f
            px += cos(angle) * stepLen
            py += sin(angle) * stepLen
            path.lineTo(px, py)
        }
        val hue = when (i % 3) {
            0 -> primary
            1 -> secondary
            else -> tertiary
        }
        val alpha = (0.14f + (i % 4) * 0.045f) * alphaScale
        val width = baseStroke * (0.7f + (i % 3) * 0.35f)
        drawPath(
            path = path,
            color = hue.copy(alpha = alpha),
            style = Stroke(width = width, cap = StrokeCap.Round)
        )
    }
}

internal fun DrawScope.drawVinylGrooves(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val maxDim = maxOf(w, h)
    val center = Offset(w * 0.50f, h * 0.50f)

    // Subtle rich vinyl base glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.22f * alphaScale),
                secondary.copy(alpha = 0.12f * alphaScale),
                Color.Transparent
            ),
            center = center,
            radius = maxDim * 0.62f
        ),
        radius = maxDim * 0.62f,
        center = center
    )

    // Diagonal light-reflection bow-tie sheen like a spinning LP record
    val sheenPath1 = Path().apply {
        moveTo(center.x, center.y)
        lineTo(w * 0.02f, -h * 0.06f)
        lineTo(w * 0.42f, -h * 0.06f)
        close()
    }
    val sheenPath2 = Path().apply {
        moveTo(center.x, center.y)
        lineTo(w * 0.58f, h * 1.06f)
        lineTo(w * 0.98f, h * 1.06f)
        close()
    }
    val sheenBrush = Brush.radialGradient(
        colors = listOf(
            highlight.copy(alpha = 0.22f * alphaScale),
            primary.copy(alpha = 0.16f * alphaScale),
            Color.Transparent
        ),
        center = center,
        radius = maxDim * 0.68f
    )
    drawPath(sheenPath1, brush = sheenBrush)
    drawPath(sheenPath2, brush = sheenBrush)

    // Fine concentric record grooves
    val grooveStep = if (isPreview) 3.4.dp.toPx() else 6.8.dp.toPx()
    val innerR = minOf(w, h) * 0.16f
    val outerR = maxDim * 0.72f
    val grooveStroke = Stroke(width = (if (isPreview) 0.55.dp else 0.9.dp).toPx())
    var r = innerR
    var idx = 0
    while (r < outerR) {
        val progress = ((r - innerR) / (outerR - innerR)).coerceIn(0f, 1f)
        val hue = when {
            idx % 9 == 0 -> tertiary
            idx % 3 == 0 -> primary
            else -> secondary
        }
        val grooveAlpha = (if (idx % 9 == 0) 0.26f else 0.12f) * (1f - progress * 0.35f) * alphaScale
        drawCircle(
            color = hue.copy(alpha = grooveAlpha),
            radius = r,
            center = center,
            style = grooveStroke
        )
        r += grooveStep
        idx++
    }

    // Center record label ring + spindle accent
    drawCircle(
        color = primary.copy(alpha = 0.22f * alphaScale),
        radius = innerR * 0.92f,
        center = center
    )
    drawCircle(
        color = tertiary.copy(alpha = 0.30f * alphaScale),
        radius = innerR * 0.92f,
        center = center,
        style = Stroke(width = (if (isPreview) 1.dp else 1.8.dp).toPx())
    )
    drawCircle(
        color = highlight.copy(alpha = 0.30f * alphaScale),
        radius = innerR * 0.16f,
        center = center
    )
}
