package dev.sagor.mika.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppBackgroundWallpaper
import dev.sagor.mika.ui.theme.LocalMikaColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure code-generated procedural background wallpaper rendered via Compose Canvas.
 * Uses zero bundled image assets and applies capped GPU blur on API 31+ (with soft alpha
 * fallback on older devices) so low-end hardware stays responsive.
 */
@Composable
fun AppWallpaperBackground(
    wallpaper: AppBackgroundWallpaper,
    blurEnabled: Boolean,
    blurIntensity: Float,
    modifier: Modifier = Modifier,
    isPreview: Boolean = false,
    animated: Boolean = false,
    animationSpeed: Float = 1.0f
) {
    if (wallpaper == AppBackgroundWallpaper.NONE) return

    val colors = MaterialTheme.colorScheme
    val mikaColors = LocalMikaColors.current
    val baseColor = if (mikaColors.isDark && mikaColors.usePitchBlack) {
        Color.Black
    } else {
        colors.background
    }
    val primary = colors.primary
    val secondary = colors.secondary
    val tertiary = colors.tertiary

    val clampedIntensity = blurIntensity.coerceIn(0f, 1f)
    val canHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurEnabled && clampedIntensity > 0.02f
    // Cap blur radius (max 22.dp full screen, 10.dp preview) to keep GPU frame times fast.
    val blurRadiusDp = if (canHardwareBlur) {
        val maxDp = if (isPreview) 10f else 22f
        (clampedIntensity * maxDp).dp
    } else {
        0.dp
    }
    // On API < 31 where Modifier.blur is a no-op, soften shapes gently as intensity increases.
    val legacySoftFactor = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && blurEnabled) {
        1f - (clampedIntensity * 0.42f)
    } else {
        1f
    }
    val isDark = mikaColors.isDark
    val shouldAnimate = animated && !isPreview
    val safeSpeed = animationSpeed.coerceIn(0.3f, 2.5f)
    val animPhaseState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldAnimate, safeSpeed) {
        if (!shouldAnimate) {
            animPhaseState.floatValue = 0f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        val twoPi = (2.0 * PI).toFloat()
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
                    animPhaseState.floatValue = (animPhaseState.floatValue + dt * 0.24f * safeSpeed) % twoPi
                }
                lastNanos = frameNanos
            }
        }
    }

    val baseAlphaScale = (if (isDark) 1f else 0.72f) * legacySoftFactor
    val highlight = if (isDark) Color.White else primary

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        // Layer 1: Static pattern drawn once and transformed via GPU graphicsLayer (zero redraw per frame!)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (shouldAnimate) {
                        Modifier.graphicsLayer {
                            val p = animPhaseState.floatValue
                            // Strict integer harmonic frequencies guarantee 100% seamless looping at 2π
                            scaleX = 1.07f + 0.025f * sin(p)
                            scaleY = 1.07f + 0.025f * sin(p)
                            translationX = sin(p) * size.width * 0.020f
                            translationY = cos(p) * size.height * 0.016f
                            alpha = (0.94f + 0.06f * sin(p * 2f)).coerceIn(0.85f, 1f)
                        }
                    } else {
                        Modifier
                    }
                )
                .then(if (canHardwareBlur) Modifier.blur(blurRadiusDp) else Modifier)
        ) {
            drawRect(color = baseColor)
            when (wallpaper) {
                AppBackgroundWallpaper.NONE -> Unit
                AppBackgroundWallpaper.AURORA_WAVES ->
                    drawAuroraWaves(primary, secondary, tertiary, baseAlphaScale)
                AppBackgroundWallpaper.SOFT_ORBS ->
                    drawSoftOrbs(primary, secondary, tertiary, baseAlphaScale)
                AppBackgroundWallpaper.GEOMETRIC_MESH ->
                    drawGeometricMesh(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.TOPOGRAPHIC ->
                    drawTopographicContours(primary, secondary, tertiary, baseAlphaScale)
                AppBackgroundWallpaper.PRISM_RIBBONS ->
                    drawPrismRibbons(primary, secondary, tertiary, baseAlphaScale)
                AppBackgroundWallpaper.STARFIELD_NEBULA ->
                    drawStarfieldNebula(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.SILK_DUNES ->
                    drawSilkDunes(primary, secondary, tertiary, baseAlphaScale)
                AppBackgroundWallpaper.RADIAL_ECHO ->
                    drawRadialEcho(primary, secondary, tertiary, baseAlphaScale)
                AppBackgroundWallpaper.AURORA_CURTAIN ->
                    drawAuroraCurtain(primary, secondary, tertiary, baseAlphaScale)
                AppBackgroundWallpaper.BOKEH_MIST ->
                    drawBokehMist(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.HEX_HIVE ->
                    drawHexHive(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.HALFTONE_GRADIENT ->
                    drawHalftoneGradient(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.DIAMOND_HALFTONE ->
                    drawDiamondHalftone(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.MAZE_CIRCUIT ->
                    drawMazeCircuit(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.ART_DECO ->
                    drawArtDeco(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.DOT_GRID ->
                    drawDotGrid(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.SUNBURST_RAYS ->
                    drawSunburstRays(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.LIQUID_MARBLE ->
                    drawLiquidMarble(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.ISOMETRIC_CUBES ->
                    drawIsometricCubes(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.SOUND_SPECTRUM ->
                    drawSoundSpectrum(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.CELESTIAL_ORBITS ->
                    drawCelestialOrbits(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.SEIGAIHA_WAVES ->
                    drawSeigaihaWaves(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.TERRAIN_LAYERS ->
                    drawTerrainLayers(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.VORONOI_SHARDS ->
                    drawVoronoiShards(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.FLOW_FIELD ->
                    drawFlowField(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.VINYL_GROOVES ->
                    drawVinylGrooves(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.ISLAMIC_RUB_EL_HIZB ->
                    drawIslamicRubElHizb(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.ISLAMIC_GIRIH_STAR ->
                    drawIslamicGirihStar(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.ISLAMIC_ARABESQUE_ARCH ->
                    drawIslamicArabesqueArch(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.ISLAMIC_ZELLIJ_TILE ->
                    drawIslamicZellijTile(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.ISLAMIC_KUFIC_LATTICE ->
                    drawIslamicKuficLattice(primary, secondary, tertiary, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.ISLAMIC_MASHRABIYA ->
                    drawIslamicMashrabiya(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.ISLAMIC_MUQARNAS ->
                    drawIslamicMuqarnas(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.ISLAMIC_CRESCENT_NIGHT ->
                    drawIslamicCrescentNight(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.ISLAMIC_LOTUS_ROSETTE ->
                    drawIslamicLotusRosette(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.ISLAMIC_HEX_ROSETTE ->
                    drawIslamicHexRosette(primary, secondary, tertiary, highlight, baseAlphaScale, isPreview)
                AppBackgroundWallpaper.GRADIENT_DAWN_MIST,
                AppBackgroundWallpaper.GRADIENT_OCEAN_BREEZE,
                AppBackgroundWallpaper.GRADIENT_LAVENDER_HAZE,
                AppBackgroundWallpaper.GRADIENT_PEACH_VELVET,
                AppBackgroundWallpaper.GRADIENT_SAGE_DEW,
                AppBackgroundWallpaper.GRADIENT_TWILIGHT_SILK,
                AppBackgroundWallpaper.GRADIENT_ROSE_QUARTZ,
                AppBackgroundWallpaper.GRADIENT_ARCTIC_SKY,
                AppBackgroundWallpaper.GRADIENT_AMBER_GLOW,
                AppBackgroundWallpaper.GRADIENT_MINT_CLOUD ->
                    drawSoftGradientBackdrop(wallpaper, isDark, legacySoftFactor)
            }
        }

        // Layer 2: Lightweight unblurred ambient sheen & drifting motes with exact periodic loops
        if (shouldAnimate) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = animPhaseState.floatValue
                val normPhase = p / (2f * PI.toFloat())
                val w = size.width
                val h = size.height
                val sheenCenter = Offset(
                    x = w * (0.5f + 0.34f * sin(p)),
                    y = h * (0.45f + 0.30f * cos(p))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.13f * baseAlphaScale),
                            tertiary.copy(alpha = 0.05f * baseAlphaScale),
                            Color.Transparent
                        ),
                        center = sheenCenter,
                        radius = maxOf(w, h) * 0.46f
                    ),
                    radius = maxOf(w, h) * 0.46f,
                    center = sheenCenter
                )
                val moteCount = 10
                for (i in 0 until moteCount) {
                    val baseX = ((i * 0.37f) % 1f)
                    val baseY = ((i * 0.61f) % 1f)
                    val mx = w * ((baseX + 0.055f * sin(p + i * 1.3f)).coerceIn(0f, 1f))
                    // Exact 1.0 full wrap per cycle => zero jump at wrap boundary
                    val my = h * ((baseY - normPhase + 1f) % 1f)
                    val moteAlpha = (0.12f + 0.16f * (0.5f + 0.5f * sin(p * 2f + i))) * baseAlphaScale
                    val moteColor = when (i % 3) {
                        0 -> highlight
                        1 -> primary
                        else -> tertiary
                    }
                    drawCircle(
                        color = moteColor.copy(alpha = moteAlpha),
                        radius = (1.6f + (i % 3) * 0.9f).dp.toPx(),
                        center = Offset(mx, my)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawAuroraWaves(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float
) {
    val w = size.width
    val h = size.height

    val upperWave = Path().apply {
        moveTo(0f, h * 0.34f)
        cubicTo(w * 0.25f, h * 0.14f, w * 0.58f, h * 0.46f, w, h * 0.22f)
        lineTo(w, 0f)
        lineTo(0f, 0f)
        close()
    }
    drawPath(
        path = upperWave,
        brush = Brush.linearGradient(
            colors = listOf(
                primary.copy(alpha = 0.30f * alphaScale),
                tertiary.copy(alpha = 0.20f * alphaScale),
                Color.Transparent
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h * 0.46f)
        )
    )

    val midWave = Path().apply {
        moveTo(0f, h * 0.62f)
        cubicTo(w * 0.32f, h * 0.42f, w * 0.68f, h * 0.76f, w, h * 0.52f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(
        path = midWave,
        brush = Brush.linearGradient(
            colors = listOf(
                secondary.copy(alpha = 0.26f * alphaScale),
                primary.copy(alpha = 0.18f * alphaScale),
                Color.Transparent
            ),
            start = Offset(w * 0.1f, h * 0.45f),
            end = Offset(w * 0.9f, h)
        )
    )

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(tertiary.copy(alpha = 0.24f * alphaScale), Color.Transparent),
            center = Offset(w * 0.82f, h * 0.18f),
            radius = maxOf(w, h) * 0.42f
        ),
        radius = maxOf(w, h) * 0.42f,
        center = Offset(w * 0.82f, h * 0.18f)
    )
}

private fun DrawScope.drawSoftOrbs(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float
) {
    val w = size.width
    val h = size.height
    val maxDim = maxOf(w, h)

    val orbs = listOf(
        Triple(Offset(w * 0.18f, h * 0.20f), maxDim * 0.42f, primary.copy(alpha = 0.34f * alphaScale)),
        Triple(Offset(w * 0.85f, h * 0.34f), maxDim * 0.38f, tertiary.copy(alpha = 0.28f * alphaScale)),
        Triple(Offset(w * 0.30f, h * 0.76f), maxDim * 0.44f, secondary.copy(alpha = 0.30f * alphaScale)),
        Triple(Offset(w * 0.78f, h * 0.88f), maxDim * 0.34f, primary.copy(alpha = 0.22f * alphaScale))
    )
    orbs.forEach { (center, radius, color) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color, color.copy(alpha = color.alpha * 0.35f), Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }
}

private fun DrawScope.drawGeometricMesh(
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
                primary.copy(alpha = 0.16f * alphaScale),
                Color.Transparent,
                secondary.copy(alpha = 0.16f * alphaScale)
            ),
            start = Offset.Zero,
            end = Offset(w, h)
        )
    )

    val cols = if (isPreview) 4 else 6
    val rows = if (isPreview) 4 else 10
    val stepX = w / cols
    val stepY = h / rows
    val lineColor = primary.copy(alpha = 0.14f * alphaScale)
    val accentNode = tertiary.copy(alpha = 0.24f * alphaScale)
    val strokeW = if (isPreview) 1.dp.toPx() else 1.2.dp.toPx()

    fun nodeAt(c: Int, r: Int): Offset {
        val jitterX = if (c == 0 || c == cols) 0f else sin((c * 2.1f + r * 1.4f)) * stepX * 0.18f
        val jitterY = if (r == 0 || r == rows) 0f else cos((c * 1.7f + r * 2.3f)) * stepY * 0.18f
        return Offset(c * stepX + jitterX, r * stepY + jitterY)
    }

    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val a = nodeAt(c, r)
            val b = nodeAt(c + 1, r)
            val d = nodeAt(c, r + 1)
            val e = nodeAt(c + 1, r + 1)
            drawLine(lineColor, a, b, strokeWidth = strokeW)
            drawLine(lineColor, a, d, strokeWidth = strokeW)
            drawLine(secondary.copy(alpha = 0.10f * alphaScale), a, e, strokeWidth = strokeW)
            if ((c + r) % 3 == 0) {
                val fill = if ((c * r) % 2 == 0) primary else tertiary
                val tri = Path().apply {
                    moveTo(a.x, a.y)
                    lineTo(b.x, b.y)
                    lineTo(e.x, e.y)
                    close()
                }
                drawPath(tri, color = fill.copy(alpha = 0.08f * alphaScale))
            }
            if (c in 1 until cols && r in 1 until rows && (c + r) % 2 == 0) {
                drawCircle(accentNode, radius = if (isPreview) 1.8.dp.toPx() else 2.8.dp.toPx(), center = a)
            }
        }
    }
}

private fun DrawScope.drawTopographicContours(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float
) {
    val w = size.width
    val h = size.height

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.22f * alphaScale), Color.Transparent),
            center = Offset(w * 0.28f, h * 0.28f),
            radius = maxOf(w, h) * 0.55f
        ),
        radius = maxOf(w, h) * 0.55f,
        center = Offset(w * 0.28f, h * 0.28f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(secondary.copy(alpha = 0.20f * alphaScale), Color.Transparent),
            center = Offset(w * 0.78f, h * 0.76f),
            radius = maxOf(w, h) * 0.5f
        ),
        radius = maxOf(w, h) * 0.5f,
        center = Offset(w * 0.78f, h * 0.76f)
    )

    val centers = listOf(
        Triple(Offset(w * 0.24f, h * 0.24f), primary, 6),
        Triple(Offset(w * 0.80f, h * 0.72f), secondary, 6),
        Triple(Offset(w * 0.52f, h * 0.52f), tertiary, 4)
    )
    val baseUnit = minOf(w, h)
    val stroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)

    centers.forEach { (center, hue, rings) ->
        for (i in 1..rings) {
            val r = baseUnit * (0.10f + i * 0.085f)
            val path = Path()
            val steps = 40
            for (s in 0..steps) {
                val theta = (s.toFloat() / steps) * (2f * PI.toFloat())
                val wobble = 1f + 0.14f * sin(theta * 3f + i * 0.7f) + 0.08f * cos(theta * 2f - i * 0.5f)
                val x = center.x + cos(theta) * r * wobble
                val y = center.y + sin(theta) * r * wobble * 0.86f
                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(
                path = path,
                color = hue.copy(alpha = (0.26f - i * 0.03f).coerceAtLeast(0.06f) * alphaScale),
                style = stroke
            )
        }
    }
}

private fun DrawScope.drawPrismRibbons(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float
) {
    val w = size.width
    val h = size.height

    val ribbons = listOf(
        Triple(0.08f, 0.28f, primary.copy(alpha = 0.26f * alphaScale)),
        Triple(0.28f, 0.48f, tertiary.copy(alpha = 0.20f * alphaScale)),
        Triple(0.50f, 0.70f, secondary.copy(alpha = 0.24f * alphaScale)),
        Triple(0.72f, 0.92f, primary.copy(alpha = 0.18f * alphaScale))
    )
    ribbons.forEachIndexed { idx, (startFrac, endFrac, color) ->
        val path = Path().apply {
            if (idx % 2 == 0) {
                moveTo(-w * 0.1f, h * startFrac)
                lineTo(w * 1.1f, h * (startFrac - 0.14f))
                lineTo(w * 1.1f, h * (endFrac - 0.10f))
                lineTo(-w * 0.1f, h * endFrac)
            } else {
                moveTo(-w * 0.1f, h * (startFrac - 0.06f))
                lineTo(w * 1.1f, h * (startFrac + 0.12f))
                lineTo(w * 1.1f, h * (endFrac + 0.08f))
                lineTo(-w * 0.1f, h * (endFrac - 0.04f))
            }
            close()
        }
        drawPath(
            path = path,
            brush = Brush.horizontalGradient(
                colors = listOf(color.copy(alpha = color.alpha * 0.25f), color, color.copy(alpha = color.alpha * 0.15f))
            )
        )
    }
}

private fun DrawScope.drawStarfieldNebula(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val maxDim = maxOf(w, h)

    // Layered cosmic dust clouds
    val clouds = listOf(
        Triple(Offset(w * 0.22f, h * 0.24f), maxDim * 0.46f, primary.copy(alpha = 0.28f * alphaScale)),
        Triple(Offset(w * 0.78f, h * 0.42f), maxDim * 0.42f, tertiary.copy(alpha = 0.24f * alphaScale)),
        Triple(Offset(w * 0.35f, h * 0.78f), maxDim * 0.48f, secondary.copy(alpha = 0.26f * alphaScale))
    )
    clouds.forEach { (center, radius, color) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color, color.copy(alpha = color.alpha * 0.3f), Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }

    // Deterministic delicate starfield & soft twinkling dots
    val starCount = if (isPreview) 24 else 72
    var seed = 1337L
    fun nextFloat(): Float {
        seed = (seed * 6364136223846793005L + 1442695040888963407L)
        return ((seed ushr 40) and 0xFFFFFF).toFloat() / 0x1000000.toFloat()
    }

    val starPoints = ArrayList<Offset>(starCount)
    for (i in 0 until starCount) {
        val sx = nextFloat() * w
        val sy = nextFloat() * h
        val brightness = 0.25f + nextFloat() * 0.60f
        val rDp = (if (isPreview) 0.7f else 0.9f) + nextFloat() * (if (isPreview) 0.9f else 1.5f)
        val starColor = when (i % 4) {
            0 -> Color.White.copy(alpha = brightness * 0.75f * alphaScale)
            1 -> primary.copy(alpha = brightness * 0.85f * alphaScale)
            2 -> secondary.copy(alpha = brightness * 0.8f * alphaScale)
            else -> tertiary.copy(alpha = brightness * 0.75f * alphaScale)
        }
        val pt = Offset(sx, sy)
        if (i < 12) starPoints.add(pt)
        drawCircle(color = starColor, radius = rDp.dp.toPx(), center = pt)
        if (i % 9 == 0) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(starColor.copy(alpha = starColor.alpha * 0.45f), Color.Transparent),
                    center = pt,
                    radius = (rDp * 4.2f).dp.toPx()
                ),
                radius = (rDp * 4.2f).dp.toPx(),
                center = pt
            )
        }
    }

    // Subtle constellation lines connecting nearest hero stars
    val lineStroke = (if (isPreview) 0.6.dp else 0.8.dp).toPx()
    for (i in 0 until starPoints.lastIndex step 2) {
        drawLine(
            color = primary.copy(alpha = 0.14f * alphaScale),
            start = starPoints[i],
            end = starPoints[i + 1],
            strokeWidth = lineStroke
        )
    }
}

private fun DrawScope.drawSilkDunes(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float
) {
    val w = size.width
    val h = size.height

    // Soft top horizon glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(tertiary.copy(alpha = 0.24f * alphaScale), Color.Transparent),
            center = Offset(w * 0.72f, h * 0.16f),
            radius = maxOf(w, h) * 0.48f
        ),
        radius = maxOf(w, h) * 0.48f,
        center = Offset(w * 0.72f, h * 0.16f)
    )

    val layers = listOf(
        Triple(0.38f, 0.26f, primary.copy(alpha = 0.22f * alphaScale)),
        Triple(0.56f, 0.44f, tertiary.copy(alpha = 0.20f * alphaScale)),
        Triple(0.72f, 0.60f, secondary.copy(alpha = 0.24f * alphaScale)),
        Triple(0.86f, 0.78f, primary.copy(alpha = 0.26f * alphaScale))
    )
    layers.forEachIndexed { idx, (leftY, rightY, color) ->
        val path = Path().apply {
            moveTo(0f, h * leftY)
            if (idx % 2 == 0) {
                cubicTo(w * 0.34f, h * (leftY - 0.12f), w * 0.66f, h * (rightY + 0.12f), w, h * rightY)
            } else {
                cubicTo(w * 0.30f, h * (leftY + 0.10f), w * 0.70f, h * (rightY - 0.14f), w, h * rightY)
            }
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(color, color.copy(alpha = color.alpha * 0.20f), Color.Transparent),
                startY = h * minOf(leftY, rightY) * 0.85f,
                endY = h
            )
        )
    }
}

private fun DrawScope.drawRadialEcho(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float
) {
    val w = size.width
    val h = size.height
    val maxDim = maxOf(w, h)
    val origin = Offset(w * 0.82f, h * 0.22f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.28f * alphaScale), Color.Transparent),
            center = origin,
            radius = maxDim * 0.56f
        ),
        radius = maxDim * 0.56f,
        center = origin
    )

    val ringCount = 9
    val strokeW = 1.6.dp.toPx()
    for (i in 1..ringCount) {
        val radius = maxDim * (0.07f + i * 0.088f)
        val fade = (1f - i.toFloat() / (ringCount + 2)).coerceIn(0.18f, 1f)
        val ringColor = when (i % 3) {
            0 -> primary
            1 -> secondary
            else -> tertiary
        }.copy(alpha = 0.28f * fade * alphaScale)
        drawCircle(
            color = ringColor,
            radius = radius,
            center = origin,
            style = Stroke(width = strokeW)
        )
    }

    val counterOrigin = Offset(w * 0.16f, h * 0.84f)
    for (i in 1..5) {
        val radius = maxDim * (0.06f + i * 0.09f)
        drawCircle(
            color = secondary.copy(alpha = (0.20f - i * 0.03f).coerceAtLeast(0.05f) * alphaScale),
            radius = radius,
            center = counterOrigin,
            style = Stroke(width = strokeW * 0.85f)
        )
    }
}

private fun DrawScope.drawAuroraCurtain(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float
) {
    val w = size.width
    val h = size.height
    val beamCount = 7
    val beamWidth = w / beamCount.toFloat()

    for (i in 0 until beamCount) {
        val xStart = i * beamWidth - beamWidth * 0.15f
        val actualW = beamWidth * (1.15f + 0.35f * sin(i * 1.4f))
        val beamHeight = h * (0.48f + 0.28f * (0.5f + 0.5f * cos(i * 1.1f)))
        val hue = when (i % 3) {
            0 -> primary
            1 -> secondary
            else -> tertiary
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    hue.copy(alpha = 0.28f * alphaScale),
                    hue.copy(alpha = 0.14f * alphaScale),
                    Color.Transparent
                ),
                startY = 0f,
                endY = beamHeight
            ),
            topLeft = Offset(xStart, 0f),
            size = SizeCompat(actualW, beamHeight)
        )
    }

    // Soft bottom anchor glow
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, secondary.copy(alpha = 0.14f * alphaScale)),
            startY = h * 0.62f,
            endY = h
        )
    )
}

private fun SizeCompat(width: Float, height: Float) =
    androidx.compose.ui.geometry.Size(width, height)

private fun DrawScope.drawBokehMist(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val minDim = minOf(w, h)

    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                primary.copy(alpha = 0.14f * alphaScale),
                Color.Transparent,
                secondary.copy(alpha = 0.14f * alphaScale)
            ),
            start = Offset.Zero,
            end = Offset(w, h)
        )
    )

    val specs = if (isPreview) {
        listOf(
            Triple(Offset(0.22f, 0.24f), 0.26f, primary),
            Triple(Offset(0.76f, 0.30f), 0.22f, tertiary),
            Triple(Offset(0.45f, 0.68f), 0.28f, secondary),
            Triple(Offset(0.80f, 0.80f), 0.18f, primary)
        )
    } else {
        listOf(
            Triple(Offset(0.16f, 0.14f), 0.24f, primary),
            Triple(Offset(0.78f, 0.20f), 0.18f, tertiary),
            Triple(Offset(0.50f, 0.34f), 0.28f, secondary),
            Triple(Offset(0.24f, 0.56f), 0.20f, tertiary),
            Triple(Offset(0.82f, 0.58f), 0.26f, primary),
            Triple(Offset(0.38f, 0.82f), 0.24f, secondary),
            Triple(Offset(0.76f, 0.86f), 0.16f, tertiary),
            Triple(Offset(0.12f, 0.88f), 0.14f, primary)
        )
    }

    val rimStroke = Stroke(width = (if (isPreview) 1.dp else 1.4.dp).toPx())
    specs.forEach { (norm, rFrac, hue) ->
        val center = Offset(w * norm.x, h * norm.y)
        val radius = minDim * rFrac
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    hue.copy(alpha = 0.16f * alphaScale),
                    hue.copy(alpha = 0.08f * alphaScale),
                    Color.Transparent
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
        drawCircle(
            color = hue.copy(alpha = 0.22f * alphaScale),
            radius = radius * 0.96f,
            center = center,
            style = rimStroke
        )
    }
}

private fun DrawScope.drawHexHive(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.22f * alphaScale),
                secondary.copy(alpha = 0.10f * alphaScale),
                Color.Transparent
            ),
            center = Offset(w * 0.5f, h * 0.36f),
            radius = maxOf(w, h) * 0.62f
        ),
        radius = maxOf(w, h) * 0.62f,
        center = Offset(w * 0.5f, h * 0.36f)
    )

    val hexRadius = if (isPreview) 12.dp.toPx() else 28.dp.toPx()
    val hexW = hexRadius * 1.7320508f
    val rowStep = hexRadius * 1.5f
    val cols = (w / hexW).toInt() + 2
    val rows = (h / rowStep).toInt() + 2
    val stroke = Stroke(width = (if (isPreview) 0.75.dp else 1.1.dp).toPx())

    for (r in 0..rows) {
        val cy = r * rowStep
        val xOffset = if (r % 2 == 1) hexW * 0.5f else 0f
        for (c in -1..cols) {
            val cx = c * hexW + xOffset
            val path = Path()
            for (k in 0..5) {
                val angle = (k * 60f - 30f) * (PI.toFloat() / 180f)
                val px = cx + cos(angle) * hexRadius * 0.92f
                val py = cy + sin(angle) * hexRadius * 0.92f
                if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            val normDist = kotlin.math.sqrt(
                ((cx - w * 0.5f) / w) * ((cx - w * 0.5f) / w) +
                    ((cy - h * 0.42f) / h) * ((cy - h * 0.42f) / h)
            )
            val cellFade = (1f - normDist * 1.15f).coerceIn(0.18f, 1f)
            if ((r + c) % 5 == 0) {
                drawPath(
                    path = path,
                    color = tertiary.copy(alpha = 0.08f * cellFade * alphaScale)
                )
            }
            drawPath(
                path = path,
                color = primary.copy(alpha = 0.19f * cellFade * alphaScale),
                style = stroke
            )
        }
    }
}

private fun DrawScope.drawHalftoneGradient(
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
                primary.copy(alpha = 0.18f * alphaScale),
                secondary.copy(alpha = 0.08f * alphaScale),
                tertiary.copy(alpha = 0.16f * alphaScale)
            ),
            start = Offset.Zero,
            end = Offset(w, h)
        )
    )
    val step = if (isPreview) 8.dp.toPx() else 18.dp.toPx()
    val maxR = step * 0.40f
    val rows = (h / step).toInt() + 1
    val cols = (w / step).toInt() + 1
    for (r in 0..rows) {
        val y = r * step
        val ny = (y / h).coerceIn(0f, 1f)
        for (c in 0..cols) {
            val x = c * step + if (r % 2 == 1) step * 0.5f else 0f
            val nx = (x / w).coerceIn(0f, 1f)
            val diag = ((nx * 0.55f + ny * 0.75f) % 1.25f).coerceIn(0f, 1f)
            val radius = maxR * (0.18f + 0.82f * diag * diag)
            val tint = when {
                ny < 0.45f -> primary
                ny < 0.75f -> secondary
                else -> tertiary
            }
            drawCircle(
                color = tint.copy(alpha = (0.10f + 0.24f * diag) * alphaScale),
                radius = radius,
                center = Offset(x, y)
            )
        }
    }
}

private fun DrawScope.drawDiamondHalftone(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.46f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                secondary.copy(alpha = 0.20f * alphaScale),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = maxOf(w, h) * 0.6f
        ),
        radius = maxOf(w, h) * 0.6f,
        center = Offset(cx, cy)
    )
    val step = if (isPreview) 10.dp.toPx() else 22.dp.toPx()
    val maxHalf = step * 0.40f
    val rows = (h / step).toInt() + 1
    val cols = (w / step).toInt() + 1
    val maxDist = kotlin.math.sqrt((w * w + h * h).toDouble()).toFloat() * 0.55f
    for (r in 0..rows) {
        val y = r * step
        for (c in 0..cols) {
            val x = c * step + if (r % 2 == 1) step * 0.5f else 0f
            val dist = kotlin.math.sqrt(((x - cx) * (x - cx) + (y - cy) * (y - cy)).toDouble()).toFloat()
            val norm = (dist / maxDist).coerceIn(0f, 1f)
            val wave = kotlin.math.abs(sin(norm * PI.toFloat() * 1.4f))
            val d = maxHalf * (0.18f + 0.78f * (1f - norm * 0.55f) * (0.4f + 0.6f * wave))
            val path = Path().apply {
                moveTo(x, y - d)
                lineTo(x + d, y)
                lineTo(x, y + d)
                lineTo(x - d, y)
                close()
            }
            val color = if ((r + c) % 3 == 0) tertiary else if (norm < 0.45f) primary else secondary
            drawPath(
                path = path,
                color = color.copy(alpha = (0.12f + 0.22f * (1f - norm * 0.5f)) * alphaScale)
            )
        }
    }
}

private fun DrawScope.drawMazeCircuit(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = 0.14f * alphaScale),
                Color.Transparent,
                tertiary.copy(alpha = 0.14f * alphaScale)
            )
        )
    )
    val cell = if (isPreview) 11.dp.toPx() else 26.dp.toPx()
    val cols = (w / cell).toInt() + 1
    val rows = (h / cell).toInt() + 1
    val strokePx = (if (isPreview) 0.9.dp else 1.5.dp).toPx()
    val nodeR = (if (isPreview) 1.4.dp else 2.8.dp).toPx()
    for (r in 0..rows) {
        for (c in 0..cols) {
            val hash = ((r * 73856093) xor (c * 19349663)) and 0x7FFFFFFF
            val x0 = c * cell
            val y0 = r * cell
            val tint = when (hash % 5) {
                0 -> tertiary
                1, 2 -> secondary
                else -> primary
            }
            val alpha = (if (hash % 3 == 0) 0.26f else 0.15f) * alphaScale
            when (hash % 4) {
                0 -> drawLine(tint.copy(alpha = alpha), Offset(x0, y0), Offset(x0 + cell, y0 + cell), strokePx, StrokeCap.Round)
                1 -> drawLine(tint.copy(alpha = alpha), Offset(x0 + cell, y0), Offset(x0, y0 + cell), strokePx, StrokeCap.Round)
                2 -> drawLine(tint.copy(alpha = alpha), Offset(x0, y0 + cell * 0.5f), Offset(x0 + cell, y0 + cell * 0.5f), strokePx, StrokeCap.Round)
                else -> drawLine(tint.copy(alpha = alpha), Offset(x0 + cell * 0.5f, y0), Offset(x0 + cell * 0.5f, y0 + cell), strokePx, StrokeCap.Round)
            }
            if (hash % 7 == 0) {
                drawCircle(
                    color = tint.copy(alpha = alpha * 1.4f),
                    radius = nodeR,
                    center = Offset(x0 + cell * 0.5f, y0 + cell * 0.5f)
                )
            }
        }
    }
}

private fun DrawScope.drawArtDeco(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                primary.copy(alpha = 0.16f * alphaScale),
                secondary.copy(alpha = 0.08f * alphaScale),
                tertiary.copy(alpha = 0.16f * alphaScale)
            )
        )
    )
    val fanW = if (isPreview) 26.dp.toPx() else 64.dp.toPx()
    val fanH = fanW * 0.72f
    val cols = (w / fanW).toInt() + 2
    val rows = (h / fanH).toInt() + 2
    val stroke = Stroke(width = (if (isPreview) 0.75.dp else 1.25.dp).toPx())
    for (r in 0..rows) {
        val cy = r * fanH
        val offsetX = if (r % 2 == 1) fanW * 0.5f else 0f
        for (c in -1..cols) {
            val cx = c * fanW + offsetX
            val baseColor = when ((r + c) % 3) {
                0 -> primary
                1 -> secondary
                else -> tertiary
            }
            for (ring in 1..3) {
                val rr = (fanW * 0.52f) * (ring / 3f)
                drawArc(
                    color = baseColor.copy(alpha = (0.14f + 0.06f * ring) * alphaScale),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - rr, cy - rr),
                    size = androidx.compose.ui.geometry.Size(rr * 2f, rr * 2f),
                    style = stroke
                )
            }
            drawLine(
                color = baseColor.copy(alpha = 0.16f * alphaScale),
                start = Offset(cx, cy - fanW * 0.52f),
                end = Offset(cx, cy),
                strokeWidth = stroke.width
            )
        }
    }
}

private fun DrawScope.drawDotGrid(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float,
    isPreview: Boolean
) {
    val w = size.width
    val h = size.height
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.22f * alphaScale),
                secondary.copy(alpha = 0.10f * alphaScale),
                Color.Transparent
            ),
            center = Offset(w * 0.25f, h * 0.22f),
            radius = maxOf(w, h) * 0.58f
        ),
        radius = maxOf(w, h) * 0.58f,
        center = Offset(w * 0.25f, h * 0.22f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                tertiary.copy(alpha = 0.20f * alphaScale),
                Color.Transparent
            ),
            center = Offset(w * 0.80f, h * 0.78f),
            radius = maxOf(w, h) * 0.52f
        ),
        radius = maxOf(w, h) * 0.52f,
        center = Offset(w * 0.80f, h * 0.78f)
    )
    val step = if (isPreview) 8.dp.toPx() else 20.dp.toPx()
    val dotR = if (isPreview) 1.6.dp.toPx() else 3.4.dp.toPx()
    val rows = (h / step).toInt() + 1
    val cols = (w / step).toInt() + 1
    for (r in 0..rows) {
        val y = r * step + step * 0.5f
        for (c in 0..cols) {
            val x = c * step + step * 0.5f
            val checker = (r + c) % 4
            val color = when (checker) {
                0 -> primary
                2 -> tertiary
                else -> secondary
            }
            val sizeMul = if ((r % 2 == 0) && (c % 2 == 0)) 1.15f else 0.78f
            drawCircle(
                color = color.copy(alpha = (if (checker == 0) 0.28f else 0.17f) * alphaScale),
                radius = dotR * sizeMul,
                center = Offset(x, y)
            )
        }
    }
}

private fun DrawScope.drawSoftGradientBackdrop(
    wallpaper: AppBackgroundWallpaper,
    isDark: Boolean,
    softFactor: Float
) {
    val palette: List<Color> = when (wallpaper) {
        AppBackgroundWallpaper.GRADIENT_DAWN_MIST -> if (isDark) {
            listOf(Color(0xFF3E2634), Color(0xFF2B2440), Color(0xFF1A2033))
        } else {
            listOf(Color(0xFFFFE5DC), Color(0xFFF6DFF2), Color(0xFFE1E8FA))
        }
        AppBackgroundWallpaper.GRADIENT_OCEAN_BREEZE -> if (isDark) {
            listOf(Color(0xFF14353C), Color(0xFF162C3B), Color(0xFF121E2E))
        } else {
            listOf(Color(0xFFD6F5F0), Color(0xFFD8EDF8), Color(0xFFE3ECFA))
        }
        AppBackgroundWallpaper.GRADIENT_LAVENDER_HAZE -> if (isDark) {
            listOf(Color(0xFF2E2346), Color(0xFF26233E), Color(0xFF1C2032))
        } else {
            listOf(Color(0xFFEFE4FD), Color(0xFFE3E0FA), Color(0xFFDDE7F9))
        }
        AppBackgroundWallpaper.GRADIENT_PEACH_VELVET -> if (isDark) {
            listOf(Color(0xFF432924), Color(0xFF3A2431), Color(0xFF231D28))
        } else {
            listOf(Color(0xFFFFE9D6), Color(0xFFFCE0E2), Color(0xFFF8ECEF))
        }
        AppBackgroundWallpaper.GRADIENT_SAGE_DEW -> if (isDark) {
            listOf(Color(0xFF1E332C), Color(0xFF1B2B2B), Color(0xFF162223))
        } else {
            listOf(Color(0xFFE1F2E6), Color(0xFFE2F0EB), Color(0xFFEDF4F1))
        }
        AppBackgroundWallpaper.GRADIENT_TWILIGHT_SILK -> if (isDark) {
            listOf(Color(0xFF1D2246), Color(0xFF2D2144), Color(0xFF1E192E))
        } else {
            listOf(Color(0xFFDCE1F9), Color(0xFFE8DCF6), Color(0xFFF1E3F3))
        }
        AppBackgroundWallpaper.GRADIENT_ROSE_QUARTZ -> if (isDark) {
            listOf(Color(0xFF3C2230), Color(0xFF2F2334), Color(0xFF211C28))
        } else {
            listOf(Color(0xFFFCE1EB), Color(0xFFF5E5F1), Color(0xFFEDEAF5))
        }
        AppBackgroundWallpaper.GRADIENT_ARCTIC_SKY -> if (isDark) {
            listOf(Color(0xFF192E42), Color(0xFF1D2A3A), Color(0xFF17202B))
        } else {
            listOf(Color(0xFFD8EEFD), Color(0xFFE4F0FA), Color(0xFFEEF3F8))
        }
        AppBackgroundWallpaper.GRADIENT_AMBER_GLOW -> if (isDark) {
            listOf(Color(0xFF3E301C), Color(0xFF33261E), Color(0xFF211B18))
        } else {
            listOf(Color(0xFFFFF0D4), Color(0xFFFAE6D2), Color(0xFFF6EFE6))
        }
        AppBackgroundWallpaper.GRADIENT_MINT_CLOUD -> if (isDark) {
            listOf(Color(0xFF163434), Color(0xFF1A2D39), Color(0xFF15222C))
        } else {
            listOf(Color(0xFFD7F6EE), Color(0xFFDDF3F7), Color(0xFFE7EFFA))
        }
        else -> return
    }
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.linearGradient(
            colors = palette,
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )
    // Soft luminous radial blooms for velvety depth
    val bloomAlpha = (if (isDark) 0.28f else 0.42f) * softFactor
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette[0].copy(alpha = bloomAlpha), Color.Transparent),
            center = Offset(w * 0.18f, h * 0.16f),
            radius = maxOf(w, h) * 0.62f
        ),
        radius = maxOf(w, h) * 0.62f,
        center = Offset(w * 0.18f, h * 0.16f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette[2].copy(alpha = bloomAlpha * 0.9f), Color.Transparent),
            center = Offset(w * 0.86f, h * 0.82f),
            radius = maxOf(w, h) * 0.58f
        ),
        radius = maxOf(w, h) * 0.58f,
        center = Offset(w * 0.86f, h * 0.82f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                (if (isDark) Color.White else Color.White).copy(alpha = (if (isDark) 0.045f else 0.34f) * softFactor),
                Color.Transparent
            ),
            center = Offset(w * 0.52f, h * 0.42f),
            radius = maxOf(w, h) * 0.50f
        ),
        radius = maxOf(w, h) * 0.50f,
        center = Offset(w * 0.52f, h * 0.42f)
    )
}
