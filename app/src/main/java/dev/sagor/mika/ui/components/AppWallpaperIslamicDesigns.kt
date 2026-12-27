package dev.sagor.mika.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val DEG_TO_RAD = (PI / 180.0).toFloat()

/**
 * Ten procedural Islamic geometric & architectural wallpaper patterns drawn purely on Canvas
 * using the active theme colors.
 */

internal fun DrawScope.drawIslamicRubElHizb(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.22f * alphaScale),
                secondary.copy(alpha = 0.10f * alphaScale),
                Color.Transparent
            ),
            center = Offset(w * 0.5f, h * 0.42f),
            radius = maxOf(w, h) * 0.65f
        )
    )
    val cell = if (isPreview) 24.dp.toPx() else 64.dp.toPx()
    val r = cell * 0.36f
    val stroke = Stroke(width = (if (isPreview) 0.75.dp else 1.25.dp).toPx(), join = StrokeJoin.Round)
    val innerStroke = Stroke(width = (if (isPreview) 0.5.dp else 0.9.dp).toPx())
    val cols = (w / cell).toInt() + 2
    val rows = (h / cell).toInt() + 2
    for (row in -1..rows) {
        val cy = row * cell
        for (col in -1..cols) {
            val cx = col * cell + if (row % 2 != 0) cell * 0.5f else 0f
            val tint = when ((row + col) and 3) {
                0 -> primary
                1 -> tertiary
                else -> secondary
            }
            val sq1 = rotatedSquare(cx, cy, r, 0f)
            val sq2 = rotatedSquare(cx, cy, r, 45f)
            drawPath(sq1, color = tint.copy(alpha = 0.06f * alphaScale))
            drawPath(sq2, color = tint.copy(alpha = 0.06f * alphaScale))
            drawPath(sq1, color = tint.copy(alpha = 0.28f * alphaScale), style = stroke)
            drawPath(sq2, color = tint.copy(alpha = 0.28f * alphaScale), style = stroke)
            drawCircle(
                color = highlight.copy(alpha = 0.16f * alphaScale),
                radius = r * 0.34f,
                center = Offset(cx, cy),
                style = innerStroke
            )
            drawCircle(
                color = primary.copy(alpha = 0.24f * alphaScale),
                radius = r * 0.10f,
                center = Offset(cx, cy)
            )
        }
    }
}

internal fun DrawScope.drawIslamicGirihStar(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                primary.copy(alpha = 0.18f * alphaScale),
                Color.Transparent,
                tertiary.copy(alpha = 0.20f * alphaScale)
            ),
            start = Offset.Zero,
            end = Offset(w, h)
        )
    )
    val spacing = if (isPreview) 30.dp.toPx() else 84.dp.toPx()
    val outerR = spacing * 0.44f
    val innerR = outerR * 0.56f
    val coreR = outerR * 0.28f
    val stroke = Stroke(width = (if (isPreview) 0.75.dp else 1.2.dp).toPx(), join = StrokeJoin.Round)
    val cols = (w / spacing).toInt() + 2
    val rows = (h / (spacing * 0.88f)).toInt() + 2
    for (row in -1..rows) {
        val cy = row * spacing * 0.88f
        val offsetX = if (row % 2 != 0) spacing * 0.5f else 0f
        for (col in -1..cols) {
            val cx = col * spacing + offsetX
            val star = starPolygon(cx, cy, 10, outerR, innerR)
            val tint = if ((row + col) % 2 == 0) primary else tertiary
            drawPath(star, color = tint.copy(alpha = 0.08f * alphaScale))
            drawPath(star, color = tint.copy(alpha = 0.30f * alphaScale), style = stroke)
            val innerStar = starPolygon(cx, cy, 10, coreR, coreR * 0.62f, offsetDeg = 18f)
            drawPath(innerStar, color = secondary.copy(alpha = 0.24f * alphaScale), style = stroke)
            for (k in 0 until 10) {
                val angle = (k * 36f) * DEG_TO_RAD
                val p1 = Offset(cx + cos(angle) * innerR, cy + sin(angle) * innerR)
                val p2 = Offset(cx + cos(angle) * (outerR * 1.12f), cy + sin(angle) * (outerR * 1.12f))
                drawLine(highlight.copy(alpha = 0.14f * alphaScale), p1, p2, strokeWidth = stroke.width * 0.75f)
            }
        }
    }
}

internal fun DrawScope.drawIslamicArabesqueArch(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = 0.24f * alphaScale),
                secondary.copy(alpha = 0.10f * alphaScale),
                tertiary.copy(alpha = 0.18f * alphaScale)
            )
        )
    )
    val archW = if (isPreview) 26.dp.toPx() else 72.dp.toPx()
    val archH = archW * 1.35f
    val stroke = Stroke(width = (if (isPreview) 0.75.dp else 1.2.dp).toPx(), cap = StrokeCap.Round)
    val cols = (w / archW).toInt() + 2
    val rows = (h / (archH * 0.56f)).toInt() + 2
    for (row in -1..rows) {
        val baseY = row * archH * 0.56f
        val xOff = if (row % 2 != 0) archW * 0.5f else 0f
        for (col in -1..cols) {
            val cx = col * archW + xOff
            val halfW = archW * 0.46f
            val tint = when ((row + col) % 3) {
                0 -> primary
                1 -> secondary
                else -> tertiary
            }
            val outer = ogeeArchPath(cx, baseY + archH * 0.5f, halfW, archH * 0.78f)
            val inner = ogeeArchPath(cx, baseY + archH * 0.5f, halfW * 0.72f, archH * 0.56f)
            drawPath(outer, color = tint.copy(alpha = 0.06f * alphaScale))
            drawPath(outer, color = tint.copy(alpha = 0.28f * alphaScale), style = stroke)
            drawPath(inner, color = highlight.copy(alpha = 0.18f * alphaScale), style = stroke)
            drawCircle(
                color = tertiary.copy(alpha = 0.26f * alphaScale),
                radius = archW * 0.06f,
                center = Offset(cx, baseY + archH * 0.16f)
            )
        }
    }
}

internal fun DrawScope.drawIslamicZellijTile(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                tertiary.copy(alpha = 0.20f * alphaScale),
                primary.copy(alpha = 0.10f * alphaScale),
                Color.Transparent
            ),
            center = Offset(w * 0.72f, h * 0.26f),
            radius = maxOf(w, h) * 0.72f
        )
    )
    val tile = if (isPreview) 22.dp.toPx() else 58.dp.toPx()
    val stroke = Stroke(width = (if (isPreview) 0.65.dp else 1.1.dp).toPx(), join = StrokeJoin.Round)
    val cols = (w / tile).toInt() + 2
    val rows = (h / tile).toInt() + 2
    for (row in 0..rows) {
        val cy = row * tile
        for (col in 0..cols) {
            val cx = col * tile
            val star = starPolygon(cx, cy, 8, tile * 0.36f, tile * 0.20f, offsetDeg = 22.5f)
            val tint = if ((row + col) % 2 == 0) primary else secondary
            drawPath(star, color = tint.copy(alpha = 0.10f * alphaScale))
            drawPath(star, color = tint.copy(alpha = 0.30f * alphaScale), style = stroke)
            // Cross-diamond at tile midpoint
            val mx = cx + tile * 0.5f
            val my = cy + tile * 0.5f
            val d = tile * 0.22f
            val diamond = Path().apply {
                moveTo(mx, my - d)
                lineTo(mx + d, my)
                lineTo(mx, my + d)
                lineTo(mx - d, my)
                close()
            }
            drawPath(diamond, color = tertiary.copy(alpha = 0.12f * alphaScale))
            drawPath(diamond, color = highlight.copy(alpha = 0.22f * alphaScale), style = stroke)
            drawCircle(
                color = secondary.copy(alpha = 0.26f * alphaScale),
                radius = tile * 0.06f,
                center = Offset(mx, my)
            )
        }
    }
}

internal fun DrawScope.drawIslamicKuficLattice(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                secondary.copy(alpha = 0.16f * alphaScale),
                Color.Transparent,
                primary.copy(alpha = 0.18f * alphaScale)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )
    val unit = if (isPreview) 6.dp.toPx() else 14.dp.toPx()
    val block = unit * 4f
    val strokeW = (if (isPreview) 1.3.dp else 2.6.dp).toPx()
    val cols = (w / block).toInt() + 1
    val rows = (h / block).toInt() + 1
    for (row in 0..rows) {
        val y = row * block
        for (col in 0..cols) {
            val x = col * block
            val tint = when ((row * 3 + col) % 3) {
                0 -> primary
                1 -> secondary
                else -> tertiary
            }.copy(alpha = 0.24f * alphaScale)
            val flip = (row + col) % 2 == 0
            val p = Path().apply {
                if (flip) {
                    moveTo(x, y + unit)
                    lineTo(x + unit * 3f, y + unit)
                    lineTo(x + unit * 3f, y + unit * 3f)
                    lineTo(x + unit, y + unit * 3f)
                    lineTo(x + unit, y + unit * 2f)
                    lineTo(x + unit * 2f, y + unit * 2f)
                } else {
                    moveTo(x + unit, y)
                    lineTo(x + unit, y + unit * 3f)
                    lineTo(x + unit * 3f, y + unit * 3f)
                    lineTo(x + unit * 3f, y + unit)
                    lineTo(x + unit * 2f, y + unit)
                    lineTo(x + unit * 2f, y + unit * 2f)
                }
            }
            drawPath(
                path = p,
                color = tint,
                style = Stroke(width = strokeW, cap = StrokeCap.Square, join = StrokeJoin.Miter)
            )
            drawRect(
                color = tertiary.copy(alpha = 0.16f * alphaScale),
                topLeft = Offset(x + unit * 0.25f, y + unit * 0.25f),
                size = Size(unit * 0.5f, unit * 0.5f)
            )
        }
    }
}

internal fun DrawScope.drawIslamicMashrabiya(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.24f * alphaScale),
                Color.Transparent
            ),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = maxOf(w, h) * 0.7f
        )
    )
    val cell = if (isPreview) 16.dp.toPx() else 42.dp.toPx()
    val stroke = Stroke(width = (if (isPreview) 0.75.dp else 1.25.dp).toPx())
    val cols = (w / cell).toInt() + 2
    val rows = (h / cell).toInt() + 2
    // Diagonal latticework
    for (i in -rows..cols + rows) {
        val xStart = i * cell
        drawLine(
            color = primary.copy(alpha = 0.18f * alphaScale),
            start = Offset(xStart, 0f),
            end = Offset(xStart + h, h),
            strokeWidth = stroke.width
        )
        drawLine(
            color = secondary.copy(alpha = 0.16f * alphaScale),
            start = Offset(xStart, 0f),
            end = Offset(xStart - h, h),
            strokeWidth = stroke.width
        )
    }
    for (row in 0..rows) {
        val cy = row * cell
        for (col in 0..cols) {
            val cx = col * cell + if (row % 2 != 0) cell * 0.5f else 0f
            val r = cell * 0.24f
            drawCircle(
                color = tertiary.copy(alpha = 0.24f * alphaScale),
                radius = r,
                center = Offset(cx, cy),
                style = stroke
            )
            drawCircle(
                color = highlight.copy(alpha = 0.18f * alphaScale),
                radius = r * 0.32f,
                center = Offset(cx, cy)
            )
        }
    }
}

internal fun DrawScope.drawIslamicMuqarnas(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val apex = Offset(w * 0.5f, h * 0.14f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                highlight.copy(alpha = 0.22f * alphaScale),
                primary.copy(alpha = 0.20f * alphaScale),
                Color.Transparent
            ),
            center = apex,
            radius = maxOf(w, h) * 0.72f
        ),
        radius = maxOf(w, h) * 0.72f,
        center = apex
    )
    val tiers = if (isPreview) 6 else 10
    val stroke = Stroke(width = (if (isPreview) 0.7.dp else 1.2.dp).toPx(), join = StrokeJoin.Round)
    val maxR = hypot(w.toDouble(), h.toDouble()).toFloat() * 0.85f
    for (t in 1..tiers) {
        val rInner = maxR * ((t - 1).toFloat() / tiers) * 0.86f
        val rOuter = maxR * (t.toFloat() / tiers) * 0.86f
        val petals = 8 + t * 2
        val tint = when (t % 3) {
            0 -> primary
            1 -> secondary
            else -> tertiary
        }
        val path = Path()
        for (p in 0 until petals) {
            val a0 = (p.toFloat() / petals) * (2f * PI.toFloat())
            val aMid = ((p + 0.5f) / petals) * (2f * PI.toFloat())
            val a1 = ((p + 1f) / petals) * (2f * PI.toFloat())
            val p0 = Offset(apex.x + cos(a0) * rInner, apex.y + sin(a0) * rInner)
            val pm = Offset(apex.x + cos(aMid) * rOuter, apex.y + sin(aMid) * rOuter)
            val p1 = Offset(apex.x + cos(a1) * rInner, apex.y + sin(a1) * rInner)
            path.moveTo(p0.x, p0.y)
            path.quadraticTo(pm.x, pm.y, p1.x, p1.y)
        }
        drawPath(path, color = tint.copy(alpha = (0.30f - t * 0.015f).coerceAtLeast(0.10f) * alphaScale), style = stroke)
    }
}

internal fun DrawScope.drawIslamicCrescentNight(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val moonCenter = Offset(w * 0.62f, h * 0.28f)
    val moonR = minOf(w, h) * 0.22f
    // Luminous halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                highlight.copy(alpha = 0.24f * alphaScale),
                primary.copy(alpha = 0.22f * alphaScale),
                Color.Transparent
            ),
            center = moonCenter,
            radius = moonR * 3.1f
        ),
        radius = moonR * 3.1f,
        center = moonCenter
    )
    // Soft geometric ornamental rings around crescent
    val ringStroke = Stroke(width = (if (isPreview) 0.7.dp else 1.2.dp).toPx())
    drawCircle(
        color = tertiary.copy(alpha = 0.20f * alphaScale),
        radius = moonR * 1.48f,
        center = moonCenter,
        style = ringStroke
    )
    drawCircle(
        color = secondary.copy(alpha = 0.14f * alphaScale),
        radius = moonR * 1.92f,
        center = moonCenter,
        style = ringStroke
    )
    // Crescent constructed by two overlapping arcs via Path.combine
    val outerMoon = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(moonCenter, moonR))
    }
    val cutMoon = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(Offset(moonCenter.x - moonR * 0.34f, moonCenter.y - moonR * 0.16f), moonR * 0.86f))
    }
    val crescent = Path().apply {
        op(outerMoon, cutMoon, androidx.compose.ui.graphics.PathOperation.Difference)
    }
    drawPath(crescent, color = highlight.copy(alpha = 0.42f * alphaScale))
    drawPath(crescent, color = primary.copy(alpha = 0.48f * alphaScale), style = ringStroke)

    // Delicate 8-point Islamic stars
    val stars = listOf(
        Triple(Offset(w * 0.26f, h * 0.18f), moonR * 0.22f, highlight),
        Triple(Offset(w * 0.84f, h * 0.15f), moonR * 0.15f, tertiary),
        Triple(Offset(w * 0.18f, h * 0.42f), moonR * 0.14f, secondary),
        Triple(Offset(w * 0.40f, h * 0.56f), moonR * 0.18f, primary),
        Triple(Offset(w * 0.82f, h * 0.52f), moonR * 0.16f, highlight),
        Triple(Offset(w * 0.28f, h * 0.78f), moonR * 0.19f, tertiary),
        Triple(Offset(w * 0.70f, h * 0.84f), moonR * 0.14f, secondary)
    )
    stars.forEach { (pt, sr, tint) ->
        val star = starPolygon(pt.x, pt.y, 8, sr, sr * 0.42f)
        drawPath(star, color = tint.copy(alpha = 0.34f * alphaScale))
    }
    // Lower mosque skyline silhouette hint
    val archW = w * 0.52f
    val domePath = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.88f)
        quadraticTo(w * 0.16f, h * 0.82f, w * 0.28f, h * 0.90f)
        quadraticTo(w * 0.50f, h * 0.72f, w * 0.50f + archW * 0.42f, h * 0.90f)
        quadraticTo(w * 0.86f, h * 0.82f, w, h * 0.88f)
        lineTo(w, h)
        close()
    }
    drawPath(
        domePath,
        brush = Brush.verticalGradient(
            colors = listOf(primary.copy(alpha = 0.16f * alphaScale), secondary.copy(alpha = 0.24f * alphaScale)),
            startY = h * 0.74f,
            endY = h
        )
    )
}

internal fun DrawScope.drawIslamicLotusRosette(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.22f * alphaScale),
                tertiary.copy(alpha = 0.12f * alphaScale),
                Color.Transparent
            ),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = maxOf(w, h) * 0.65f
        )
    )
    val spacing = if (isPreview) 30.dp.toPx() else 86.dp.toPx()
    val stroke = Stroke(width = (if (isPreview) 0.65.dp else 1.15.dp).toPx())
    val cols = (w / spacing).toInt() + 2
    val rows = (h / spacing).toInt() + 2
    for (row in -1..rows) {
        val cy = row * spacing
        val xOff = if (row % 2 != 0) spacing * 0.5f else 0f
        for (col in -1..cols) {
            val cx = col * spacing + xOff
            val outerR = spacing * 0.40f
            val tint = if ((row + col) % 2 == 0) primary else tertiary
            for (k in 0 until 12) {
                val angle = (k * 30f) * DEG_TO_RAD
                val left = (k * 30f - 14f) * DEG_TO_RAD
                val right = (k * 30f + 14f) * DEG_TO_RAD
                val petal = Path().apply {
                    moveTo(cx, cy)
                    quadraticTo(
                        cx + cos(left) * outerR * 0.78f,
                        cy + sin(left) * outerR * 0.78f,
                        cx + cos(angle) * outerR,
                        cy + sin(angle) * outerR
                    )
                    quadraticTo(
                        cx + cos(right) * outerR * 0.78f,
                        cy + sin(right) * outerR * 0.78f,
                        cx,
                        cy
                    )
                    close()
                }
                drawPath(petal, color = tint.copy(alpha = 0.06f * alphaScale))
                drawPath(petal, color = tint.copy(alpha = 0.22f * alphaScale), style = stroke)
            }
            drawCircle(
                color = secondary.copy(alpha = 0.26f * alphaScale),
                radius = outerR * 0.22f,
                center = Offset(cx, cy),
                style = stroke
            )
            drawCircle(
                color = highlight.copy(alpha = 0.20f * alphaScale),
                radius = outerR * 0.08f,
                center = Offset(cx, cy)
            )
        }
    }
}

internal fun DrawScope.drawIslamicHexRosette(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    highlight: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                primary.copy(alpha = 0.16f * alphaScale),
                secondary.copy(alpha = 0.08f * alphaScale),
                tertiary.copy(alpha = 0.18f * alphaScale)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )
    val hexR = if (isPreview) 16.dp.toPx() else 42.dp.toPx()
    val hexW = hexR * 1.7320508f
    val rowStep = hexR * 1.5f
    val stroke = Stroke(width = (if (isPreview) 0.7.dp else 1.2.dp).toPx(), join = StrokeJoin.Round)
    val cols = (w / hexW).toInt() + 2
    val rows = (h / rowStep).toInt() + 2
    for (row in -1..rows) {
        val cy = row * rowStep
        val xOff = if (row % 2 != 0) hexW * 0.5f else 0f
        for (col in -1..cols) {
            val cx = col * hexW + xOff
            val tint = when ((row + col) % 3) {
                0 -> primary
                1 -> secondary
                else -> tertiary
            }
            val hexPath = regularPolygon(cx, cy, 6, hexR * 0.90f, offsetDeg = -30f)
            val tri1 = regularPolygon(cx, cy, 3, hexR * 0.68f, offsetDeg = -90f)
            val tri2 = regularPolygon(cx, cy, 3, hexR * 0.68f, offsetDeg = 90f)
            drawPath(hexPath, color = tint.copy(alpha = 0.24f * alphaScale), style = stroke)
            drawPath(tri1, color = tint.copy(alpha = 0.07f * alphaScale))
            drawPath(tri2, color = tint.copy(alpha = 0.07f * alphaScale))
            drawPath(tri1, color = highlight.copy(alpha = 0.22f * alphaScale), style = stroke)
            drawPath(tri2, color = highlight.copy(alpha = 0.22f * alphaScale), style = stroke)
            drawCircle(
                color = tertiary.copy(alpha = 0.26f * alphaScale),
                radius = hexR * 0.14f,
                center = Offset(cx, cy),
                style = stroke
            )
        }
    }
}

private fun rotatedSquare(cx: Float, cy: Float, radius: Float, angleDeg: Float): Path =
    regularPolygon(cx, cy, 4, radius, offsetDeg = angleDeg)

private fun regularPolygon(cx: Float, cy: Float, sides: Int, radius: Float, offsetDeg: Float = 0f): Path {
    val path = Path()
    for (i in 0 until sides) {
        val angle = (offsetDeg + i * (360f / sides)) * DEG_TO_RAD
        val px = cx + cos(angle) * radius
        val py = cy + sin(angle) * radius
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    return path
}

private fun starPolygon(
    cx: Float,
    cy: Float,
    points: Int,
    outerR: Float,
    innerR: Float,
    offsetDeg: Float = -90f
): Path {
    val path = Path()
    val total = points * 2
    for (i in 0 until total) {
        val angle = (offsetDeg + i * (360f / total)) * DEG_TO_RAD
        val r = if (i % 2 == 0) outerR else innerR
        val px = cx + cos(angle) * r
        val py = cy + sin(angle) * r
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    return path
}

private fun ogeeArchPath(cx: Float, bottomY: Float, halfW: Float, height: Float): Path {
    val topY = bottomY - height
    return Path().apply {
        moveTo(cx - halfW, bottomY)
        lineTo(cx - halfW, bottomY - height * 0.42f)
        cubicTo(
            cx - halfW, topY + height * 0.25f,
            cx - halfW * 0.28f, topY + height * 0.14f,
            cx, topY
        )
        cubicTo(
            cx + halfW * 0.28f, topY + height * 0.14f,
            cx + halfW, topY + height * 0.25f,
            cx + halfW, bottomY - height * 0.42f
        )
        lineTo(cx + halfW, bottomY)
    }
}
