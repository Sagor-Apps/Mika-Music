package dev.sagor.mika.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import dev.sagor.mika.ui.components.MikaSwitch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import dev.sagor.mika.model.AppBackgroundWallpaper
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BackgroundApplyTarget
import dev.sagor.mika.model.BackgroundEffect
import dev.sagor.mika.model.PlayerBackgroundMode
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.ui.theme.rememberIsAppForeground
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun rememberParallaxOffset(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val isForeground = rememberIsAppForeground()
    val effectiveEnabled = enabled && isForeground
    val state = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(effectiveEnabled) {
        if (!effectiveEnabled) {
            state.value = Offset.Zero
            return@DisposableEffect onDispose { }
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || sensor == null) {
            return@DisposableEffect onDispose { }
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val nx = (event.values.getOrNull(0) ?: 0f).coerceIn(-6f, 6f) / 6f
                val ny = ((event.values.getOrNull(1) ?: 0f) - 4f).coerceIn(-6f, 6f) / 6f
                val target = Offset(-nx * 18f, ny * 18f)
                state.value = Offset(
                    x = state.value.x * 0.8f + target.x * 0.2f,
                    y = state.value.y * 0.8f + target.y * 0.2f
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }
    return state
}

@Composable
fun PlayerBackgroundLayer(
    song: Song,
    settings: AppSettings,
    artworkAccentPair: Pair<Color, Color>?,
    baseBackgroundBrush: Brush,
    isExpanded: Boolean = true,
    modifier: Modifier = Modifier
) {
    val c1 = if (settings.playerBackgroundColorWhenExpanded && isExpanded && artworkAccentPair != null) {
        artworkAccentPair.first
    } else {
        MaterialTheme.colorScheme.primary
    }
    val c2 = if (settings.playerBackgroundColorWhenExpanded && isExpanded && artworkAccentPair != null) {
        artworkAccentPair.second
    } else {
        MaterialTheme.colorScheme.secondary
    }

    val isForeground = rememberIsAppForeground()
    val shouldAnimateBg = isForeground && isExpanded && (settings.playerBackgroundAnimated || settings.backgroundEffect != BackgroundEffect.NONE)
    val continuousTimeState = remember { mutableFloatStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(shouldAnimateBg) {
        if (!shouldAnimateBg) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
                    continuousTimeState.floatValue += dt
                }
                lastNanos = frameNanos
            }
        }
    }
    // Periodic 0..1 phase derived smoothly from continuousTimeState (for mesh/ambient integer harmonics)
    val animPhaseState: State<Float> = remember {
        androidx.compose.runtime.derivedStateOf { (continuousTimeState.floatValue / 14f) % 1f }
    }

    val blurDp = if (settings.enableBlurEffect) {
        settings.playerBackgroundBlurDp.coerceAtLeast(16).coerceIn(0, 28)
    } else {
        settings.playerBackgroundBlurDp.coerceIn(0, 28)
    }
    val dimAlpha = settings.playerBackgroundDimAlpha.coerceIn(0.15f, 0.75f)
    val intensity = settings.playerBackgroundIntensity.coerceIn(0.4f, 1.6f)

    val useSharedWallpaper = settings.appBackgroundWallpaper != AppBackgroundWallpaper.NONE &&
        settings.appBackgroundApplyTarget != BackgroundApplyTarget.APP_ONLY
    Box(modifier = modifier.fillMaxSize()) {
        // 1. Shared code-generated background (when applied to Player or Both) or base mode
        if (useSharedWallpaper) {
            AppWallpaperBackground(
                wallpaper = settings.appBackgroundWallpaper,
                blurEnabled = settings.appBackgroundBlurEnabled,
                blurIntensity = settings.appBackgroundBlurIntensity,
                animated = settings.appBackgroundAnimated,
                animationSpeed = settings.appBackgroundAnimationSpeed,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = (dimAlpha * 0.45f).coerceIn(0.08f, 0.35f)))
            )
        } else when (settings.playerBackgroundMode) {
            PlayerBackgroundMode.NONE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                )
            }
            PlayerBackgroundMode.ARTWORK -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(baseBackgroundBrush)
                )
                TrackArtwork(
                    song = song,
                    cornerRadius = 0.dp,
                    bitmapSizePx = 512,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha((0.40f * intensity).coerceIn(0.15f, 0.80f))
                        .then(
                            if (blurDp > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Modifier.blur(blurDp.dp)
                            } else Modifier
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = dimAlpha))
                )
            }
            PlayerBackgroundMode.CUSTOM -> {
                val context = LocalContext.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(baseBackgroundBrush)
                )
                val parsedCustomUri = remember(settings.playerBackgroundCustomUri) {
                    settings.playerBackgroundCustomUri.takeIf { it.isNotBlank() }?.let { raw ->
                        runCatching {
                            val parsed = Uri.parse(raw)
                            val path = parsed.path
                            if (parsed.scheme == "file" && path != null && path.contains("/files/player_bg_custom_")) {
                                val fileName = path.substringAfterLast('/')
                                Uri.fromFile(java.io.File(dev.sagor.mika.cache.CacheStorage.backgroundsDir(context), fileName))
                            } else {
                                parsed
                            }
                        }.getOrNull()
                    }
                }
                if (parsedCustomUri != null) {
                    AsyncImage(
                        model = parsedCustomUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha((0.58f * intensity).coerceIn(0.20f, 0.92f))
                            .then(
                                if (blurDp > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    Modifier.blur(blurDp.dp)
                                } else Modifier
                            )
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = dimAlpha))
                )
            }
            PlayerBackgroundMode.MESH_GRADIENT -> {
                val cMid = remember(c1, c2) { androidx.compose.ui.graphics.lerp(c1, c2, 0.5f) }
                val meshColors1 = remember(c1, intensity) {
                    val peak = (0.50f * intensity).coerceIn(0.14f, 0.88f)
                    listOf(
                        c1.copy(alpha = peak),
                        c1.copy(alpha = peak * 0.52f),
                        c1.copy(alpha = peak * 0.18f),
                        Color.Transparent
                    )
                }
                val meshColors2 = remember(c2, intensity) {
                    val peak = (0.46f * intensity).coerceIn(0.12f, 0.84f)
                    listOf(
                        c2.copy(alpha = peak),
                        c2.copy(alpha = peak * 0.48f),
                        c2.copy(alpha = peak * 0.15f),
                        Color.Transparent
                    )
                }
                val meshColors3 = remember(cMid, intensity) {
                    val peak = (0.30f * intensity).coerceIn(0.08f, 0.62f)
                    listOf(
                        cMid.copy(alpha = peak),
                        cMid.copy(alpha = peak * 0.36f),
                        Color.Transparent
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(baseBackgroundBrush)
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val animPhase = animPhaseState.value
                    val a1 = animPhase * 2f * PI.toFloat()
                    val a2 = animPhase * 4f * PI.toFloat()
                    val a3 = animPhase * 6f * PI.toFloat()
                    val cx1 = size.width * (0.26f + 0.16f * cos(a1) + 0.05f * sin(a2))
                    val cy1 = size.height * (0.24f + 0.12f * sin(a1) + 0.04f * cos(a3))
                    val cx2 = size.width * (0.76f - 0.16f * sin(a1) + 0.04f * cos(a2))
                    val cy2 = size.height * (0.68f - 0.12f * cos(a1) + 0.05f * sin(a3))
                    val cx3 = size.width * (0.48f + 0.14f * sin(a2 + 1.1f))
                    val cy3 = size.height * (0.48f + 0.14f * cos(a2 + 0.7f))

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = meshColors1,
                            center = Offset(cx1, cy1),
                            radius = size.width * 0.96f
                        ),
                        radius = size.width * 0.96f,
                        center = Offset(cx1, cy1)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = meshColors2,
                            center = Offset(cx2, cy2),
                            radius = size.width * 0.98f
                        ),
                        radius = size.width * 0.98f,
                        center = Offset(cx2, cy2)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = meshColors3,
                            center = Offset(cx3, cy3),
                            radius = size.width * 0.84f
                        ),
                        radius = size.width * 0.84f,
                        center = Offset(cx3, cy3)
                    )
                }
                val meshDim = (dimAlpha - 0.28f).coerceIn(0f, 0.46f)
                if (meshDim > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = meshDim))
                    )
                }
            }
            PlayerBackgroundMode.AMBIENT_LIGHTS -> {
                val cMid = remember(c1, c2) { androidx.compose.ui.graphics.lerp(c1, c2, 0.45f) }
                val ambColor1 = remember(c1, intensity) {
                    val base = c1.copy(alpha = (0.52f * intensity).coerceIn(0.14f, 0.88f))
                    listOf(base, base.copy(alpha = base.alpha * 0.50f), base.copy(alpha = base.alpha * 0.16f), Color.Transparent)
                }
                val ambColor2 = remember(c2, intensity) {
                    val base = c2.copy(alpha = (0.46f * intensity).coerceIn(0.12f, 0.84f))
                    listOf(base, base.copy(alpha = base.alpha * 0.48f), base.copy(alpha = base.alpha * 0.14f), Color.Transparent)
                }
                val ambColor3 = remember(cMid, intensity) {
                    val base = cMid.copy(alpha = (0.34f * intensity).coerceIn(0.08f, 0.68f))
                    listOf(base, base.copy(alpha = base.alpha * 0.42f), Color.Transparent)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(baseBackgroundBrush)
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val animPhase = animPhaseState.value
                    val a1 = animPhase * 2f * PI.toFloat()
                    val a2 = animPhase * 4f * PI.toFloat()
                    val orb1 = Offset(
                        size.width * (0.22f + 0.24f * sin(a1) + 0.06f * cos(a2)),
                        size.height * (0.20f + 0.08f * cos(a1))
                    )
                    val orb2 = Offset(
                        size.width * (0.78f - 0.22f * cos(a1) + 0.05f * sin(a2)),
                        size.height * (0.50f + 0.10f * sin(a1))
                    )
                    val orb3 = Offset(
                        size.width * (0.48f + 0.16f * cos(a2)),
                        size.height * (0.82f + 0.08f * sin(a1))
                    )
                    val r1 = size.width * 0.62f
                    val r2 = size.width * 0.58f
                    val r3 = size.width * 0.68f
                    drawCircle(
                        brush = Brush.radialGradient(colors = ambColor1, center = orb1, radius = r1),
                        radius = r1,
                        center = orb1
                    )
                    drawCircle(
                        brush = Brush.radialGradient(colors = ambColor2, center = orb2, radius = r2),
                        radius = r2,
                        center = orb2
                    )
                    drawCircle(
                        brush = Brush.radialGradient(colors = ambColor3, center = orb3, radius = r3),
                        radius = r3,
                        center = orb3
                    )
                }
                val ambDim = (dimAlpha - 0.28f).coerceIn(0f, 0.45f)
                if (ambDim > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = ambDim))
                    )
                }
            }
            PlayerBackgroundMode.BOKEH -> {
                val bokehColorsEven = remember(c1, intensity) {
                    listOf(
                        c1.copy(alpha = (0.22f * intensity).coerceIn(0.06f, 0.56f)),
                        c1.copy(alpha = (0.09f * intensity).coerceIn(0.02f, 0.28f)),
                        Color.Transparent
                    )
                }
                val bokehColorsOdd = remember(c2, intensity) {
                    listOf(
                        c2.copy(alpha = (0.22f * intensity).coerceIn(0.06f, 0.56f)),
                        c2.copy(alpha = (0.09f * intensity).coerceIn(0.02f, 0.28f)),
                        Color.Transparent
                    )
                }
                val bokehStrokeColor = remember(intensity) {
                    Color.White.copy(alpha = (0.11f * intensity).coerceIn(0.04f, 0.26f))
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(baseBackgroundBrush)
                )
                val bokehSeeds = remember {
                    val rnd = Random(42)
                    List(16) {
                        Triple(rnd.nextFloat(), rnd.nextFloat(), 26f + rnd.nextFloat() * 72f)
                    }
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val t = continuousTimeState.floatValue * 0.08f
                    bokehSeeds.forEachIndexed { idx, (bx, by, rDp) ->
                        val driftY = if (settings.playerBackgroundAnimated) {
                            ((by - t * (0.28f + (idx % 3) * 0.11f)).mod(1f))
                        } else by
                        val swayX = if (settings.playerBackgroundAnimated) {
                            0.045f * sin((t * 2f * PI + idx * 0.8f).toFloat())
                        } else 0f
                        val center = Offset(((bx + swayX).mod(1f)) * size.width, driftY * size.height)
                        val rPx = rDp.dp.toPx()
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = if (idx % 2 == 0) bokehColorsEven else bokehColorsOdd,
                                center = center,
                                radius = rPx
                            ),
                            radius = rPx,
                            center = center
                        )
                        if (idx % 3 == 0) {
                            drawCircle(
                                color = bokehStrokeColor,
                                radius = rPx * 0.86f,
                                center = center,
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                        }
                    }
                }
                val bokehDim = (dimAlpha - 0.26f).coerceIn(0f, 0.48f)
                if (bokehDim > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = bokehDim))
                    )
                }
            }
        }

        // 2. Seasonal / Particle Background Effect
        val resolvedEffect = remember(settings.backgroundEffect) {
            if (settings.backgroundEffect == BackgroundEffect.AUTO_SEASON) {
                when (Calendar.getInstance().get(Calendar.MONTH)) {
                    Calendar.DECEMBER, Calendar.JANUARY, Calendar.FEBRUARY -> BackgroundEffect.SNOW
                    Calendar.MARCH, Calendar.APRIL, Calendar.MAY -> BackgroundEffect.SAKURA
                    Calendar.JUNE, Calendar.JULY, Calendar.AUGUST -> BackgroundEffect.FIREFLIES
                    else -> BackgroundEffect.AUTUMN_LEAVES
                }
            } else {
                settings.backgroundEffect
            }
        }

        if (resolvedEffect != BackgroundEffect.NONE) {
            val particlePath = remember { Path() }
            val particles = remember(resolvedEffect) {
                val rnd = Random(resolvedEffect.ordinal * 131 + 17)
                val count = when (resolvedEffect) {
                    BackgroundEffect.RAIN -> 48
                    BackgroundEffect.STARS -> 64
                    BackgroundEffect.SNOW -> 42
                    BackgroundEffect.FIREFLIES -> 26
                    BackgroundEffect.SAKURA -> 32
                    BackgroundEffect.AUTUMN_LEAVES -> 24
                    else -> 32
                }
                List(count) { idx ->
                    val x = rnd.nextFloat()
                    val y = rnd.nextFloat()
                    val depth = 0.45f + (idx % 3) * 0.28f // far / mid / near parallax
                    val speed = (0.32f + rnd.nextFloat() * 0.72f) * depth
                    val sizeFactor = (0.62f + rnd.nextFloat() * 0.76f) * depth
                    val seed = rnd.nextFloat() * 6.283185f
                    floatArrayOf(x, y, speed, sizeFactor, depth, seed)
                }
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Continuous unbounded time => mathematically infinite flow with zero restart jump!
                val tSec = continuousTimeState.floatValue
                val tCycle = tSec * 0.082f
                // Subtle ambient atmospheric wash tailored per effect
                when (resolvedEffect) {
                    BackgroundEffect.SNOW -> drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFFBAE6FD).copy(alpha = 0.08f), Color.Transparent, Color(0xFFE0F2FE).copy(alpha = 0.06f))
                        )
                    )
                    BackgroundEffect.SAKURA -> drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFB7D5).copy(alpha = 0.10f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.14f),
                            radius = size.maxDimension * 0.65f
                        )
                    )
                    BackgroundEffect.RAIN -> drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF0F172A).copy(alpha = 0.14f), Color.Transparent, Color(0xFF1E3A5F).copy(alpha = 0.12f))
                        )
                    )
                    BackgroundEffect.FIREFLIES -> drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF365314).copy(alpha = 0.08f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.78f),
                            radius = size.maxDimension * 0.72f
                        )
                    )
                    BackgroundEffect.AUTUMN_LEAVES -> drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFEA580C).copy(alpha = 0.08f), Color.Transparent),
                            center = Offset(size.width * 0.2f, size.height * 0.18f),
                            radius = size.maxDimension * 0.65f
                        )
                    )
                    BackgroundEffect.STARS -> drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF312E81).copy(alpha = 0.14f), Color(0xFF0F172A).copy(alpha = 0.06f), Color.Transparent),
                            center = Offset(size.width * 0.3f, size.height * 0.25f),
                            radius = size.maxDimension * 0.85f
                        )
                    )
                    else -> {}
                }

                particles.forEachIndexed { idx, p ->
                    val px = p[0]
                    val py = p[1]
                    val speedScale = p[2]
                    val sizeScale = p[3]
                    val depth = p[4]
                    val phaseOffset = p[5]
                    val yFrac = (py + tCycle * speedScale).mod(1f)
                    val swayAmp = (12f + depth * 18f).dp.toPx()
                    val xSway = sin((tSec * (0.65f + (idx % 3) * 0.22f) + phaseOffset).toDouble()).toFloat() * swayAmp
                    val pos = Offset(
                        x = ((px * size.width) + xSway).mod(size.width),
                        y = yFrac * size.height
                    )
                    when (resolvedEffect) {
                        BackgroundEffect.SNOW -> {
                            val r = (1.8f + (idx % 4) * 0.95f) * sizeScale
                            val alpha = (0.28f + 0.48f * depth) * (0.76f + 0.24f * absSin(tSec * (1.2f + (idx % 3) * 0.3f) + phaseOffset))
                            val rPx = r.dp.toPx()
                            // Soft winter bokeh outer halo
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = alpha * 0.48f), Color(0xFFE0F2FE).copy(alpha = alpha * 0.18f), Color.Transparent),
                                    center = pos,
                                    radius = rPx * 3.1f
                                ),
                                radius = rPx * 3.1f,
                                center = pos
                            )
                            if (depth > 0.72f && idx % 3 == 0) {
                                // Realistic rotating 6-arm crystalline snowflake with delicate side barbs
                                val rotDeg = tSec * (16f + (idx % 4) * 6f) * (if (idx % 2 == 0) 1f else -1f) + idx * 24f
                                val arm = rPx * 2.15f
                                val barbOffset = arm * 0.58f
                                val barbLen = arm * 0.34f
                                val strokeMain = (0.95.dp.toPx()).coerceAtLeast(1f)
                                val strokeBarb = (0.65.dp.toPx()).coerceAtLeast(0.75f)
                                rotate(degrees = rotDeg, pivot = pos) {
                                    for (k in 0..2) {
                                        val a = k * (PI.toFloat() / 3f)
                                        val dx = cos(a) * arm
                                        val dy = sin(a) * arm
                                        drawLine(Color.White.copy(alpha = alpha * 0.92f), Offset(pos.x - dx, pos.y - dy), Offset(pos.x + dx, pos.y + dy), strokeWidth = strokeMain, cap = StrokeCap.Round)
                                        // Tiny chevron barbs on each end of the axis
                                        for (sign in listOf(-1f, 1f)) {
                                            val bx = pos.x + cos(a) * barbOffset * sign
                                            val by = pos.y + sin(a) * barbOffset * sign
                                            val a1 = a + 0.68f
                                            val a2 = a - 0.68f
                                            drawLine(Color.White.copy(alpha = alpha * 0.75f), Offset(bx, by), Offset(bx + cos(a1) * barbLen * sign, by + sin(a1) * barbLen * sign), strokeWidth = strokeBarb, cap = StrokeCap.Round)
                                            drawLine(Color.White.copy(alpha = alpha * 0.75f), Offset(bx, by), Offset(bx + cos(a2) * barbLen * sign, by + sin(a2) * barbLen * sign), strokeWidth = strokeBarb, cap = StrokeCap.Round)
                                        }
                                    }
                                    drawCircle(Color(0xFFFFFFFF).copy(alpha = alpha), radius = rPx * 0.42f, center = pos)
                                }
                            } else {
                                // Crisp distant snow orb
                                drawCircle(
                                    color = Color(0xFFF8FAFC).copy(alpha = alpha.coerceIn(0.18f, 0.92f)),
                                    radius = rPx * 0.85f,
                                    center = pos
                                )
                            }
                        }
                        BackgroundEffect.SAKURA -> {
                            val rot = tSec * (26f + (idx % 4) * 9f) * (if (idx % 2 == 0) 1f else -1f) + idx * 35f + 24f * sin((tSec * 1.4f + phaseOffset).toDouble()).toFloat()
                            val tiltScale = 0.42f + 0.58f * absSin(tSec * 1.15f + phaseOffset)
                            val petalR = (6.8f * sizeScale).dp.toPx()
                            val petalBase = when (idx % 4) {
                                0 -> Color(0xFFFFC9E3)
                                1 -> Color(0xFFFFA8CC)
                                2 -> Color(0xFFFCE7F3)
                                else -> Color(0xFFF472B6)
                            }
                            val alpha = (0.44f + 0.42f * depth).coerceIn(0.32f, 0.88f)
                            rotate(degrees = rot, pivot = pos) {
                                if (idx % 6 == 0 && depth > 0.65f) {
                                    // Full drifting 5-petal sakura blossom with golden stamens
                                    val blossomR = petalR * 0.85f
                                    for (pIdx in 0..4) {
                                        val pa = pIdx * 72f
                                        rotate(degrees = pa, pivot = pos) {
                                            particlePath.reset()
                                            particlePath.moveTo(pos.x, pos.y)
                                            particlePath.cubicTo(
                                                pos.x + blossomR * 0.55f, pos.y - blossomR * 0.35f,
                                                pos.x + blossomR * 0.48f, pos.y - blossomR * 1.05f,
                                                pos.x + blossomR * 0.14f, pos.y - blossomR * 0.96f
                                            )
                                            // Classic sakura tip notch
                                            particlePath.lineTo(pos.x, pos.y - blossomR * 0.78f)
                                            particlePath.lineTo(pos.x - blossomR * 0.14f, pos.y - blossomR * 0.96f)
                                            particlePath.cubicTo(
                                                pos.x - blossomR * 0.48f, pos.y - blossomR * 1.05f,
                                                pos.x - blossomR * 0.55f, pos.y - blossomR * 0.35f,
                                                pos.x, pos.y
                                            )
                                            particlePath.close()
                                            drawPath(
                                                path = particlePath,
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(Color.White.copy(alpha = alpha * 0.92f), petalBase.copy(alpha = alpha)),
                                                    startY = pos.y - blossomR,
                                                    endY = pos.y
                                                )
                                            )
                                        }
                                    }
                                    drawCircle(color = Color(0xFFFDE047).copy(alpha = alpha * 0.92f), radius = blossomR * 0.19f, center = pos)
                                } else {
                                    // Realistic notched drifting sakura petal with 3D tumble foreshortening
                                    particlePath.reset()
                                    val w = petalR * tiltScale
                                    particlePath.moveTo(pos.x, pos.y + petalR * 0.92f)
                                    particlePath.cubicTo(
                                        pos.x + w * 0.88f, pos.y + petalR * 0.45f,
                                        pos.x + w * 1.08f, pos.y - petalR * 0.62f,
                                        pos.x + w * 0.24f, pos.y - petalR * 0.96f
                                    )
                                    particlePath.lineTo(pos.x, pos.y - petalR * 0.66f)
                                    particlePath.lineTo(pos.x - w * 0.24f, pos.y - petalR * 0.96f)
                                    particlePath.cubicTo(
                                        pos.x - w * 1.08f, pos.y - petalR * 0.62f,
                                        pos.x - w * 0.88f, pos.y + petalR * 0.45f,
                                        pos.x, pos.y + petalR * 0.92f
                                    )
                                    particlePath.close()
                                    drawPath(
                                        path = particlePath,
                                        brush = Brush.linearGradient(
                                            colors = listOf(Color.White.copy(alpha = alpha * 0.94f), petalBase.copy(alpha = alpha), Color(0xFFEC4899).copy(alpha = alpha * 0.72f)),
                                            start = Offset(pos.x - w, pos.y - petalR),
                                            end = Offset(pos.x + w, pos.y + petalR)
                                        )
                                    )
                                    drawLine(
                                        color = Color(0xFFF472B6).copy(alpha = alpha * 0.42f),
                                        start = Offset(pos.x, pos.y + petalR * 0.76f),
                                        end = Offset(pos.x, pos.y - petalR * 0.34f),
                                        strokeWidth = 0.8.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                        BackgroundEffect.RAIN -> {
                            val rainY = ((py + tCycle * (speedScale * 2.8f)).mod(1f)) * size.height
                            val slant = 0.20f
                            val len = (14f + depth * 18f + (idx % 3) * 5f).dp.toPx()
                            val start = Offset(((px * size.width) - tCycle * 64f * depth).mod(size.width), rainY)
                            val end = Offset(start.x - len * slant, start.y + len)
                            val alpha = (0.14f + 0.32f * depth)
                            drawLine(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color.Transparent, Color(0xFFBAE6FD).copy(alpha = alpha)),
                                    start = start,
                                    end = end
                                ),
                                start = start,
                                end = end,
                                strokeWidth = (0.8f + depth * 0.8f).dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            if (rainY > size.height * 0.88f && depth > 0.65f) {
                                val rippleProgress = ((rainY - size.height * 0.88f) / (size.height * 0.12f)).coerceIn(0f, 1f)
                                val rw = (6.dp.toPx() + rippleProgress * 18.dp.toPx())
                                val rh = rw * 0.32f
                                val rc = Offset(end.x, size.height * 0.96f)
                                drawOval(
                                    color = Color(0xFFE0F2FE).copy(alpha = (1f - rippleProgress) * 0.34f),
                                    topLeft = Offset(rc.x - rw / 2f, rc.y - rh / 2f),
                                    size = androidx.compose.ui.geometry.Size(rw, rh),
                                    style = Stroke(width = 0.9.dp.toPx())
                                )
                            }
                        }
                        BackgroundEffect.FIREFLIES -> {
                            val fx = ((px + 0.08f * sin(tSec * (0.34f + depth * 0.24f) + phaseOffset)) * size.width).coerceIn(0f, size.width)
                            val fy = ((py + 0.065f * cos(tSec * (0.28f + depth * 0.22f) + idx * 1.1f)) * size.height).coerceIn(0f, size.height)
                            val centerPos = Offset(fx, fy)
                            val pulse = (0.18f + 0.82f * absSin(tSec * (0.85f + (idx % 3) * 0.25f) + phaseOffset)).let { it * it }
                            val coreR = (2.0f * sizeScale).dp.toPx()
                            val hueColor = if (idx % 3 == 0) Color(0xFFD9F99D) else Color(0xFFFDE047)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(hueColor.copy(alpha = pulse * 0.55f), hueColor.copy(alpha = pulse * 0.14f), Color.Transparent),
                                    center = centerPos,
                                    radius = coreR * 7.2f
                                ),
                                radius = coreR * 7.2f,
                                center = centerPos
                            )
                            drawCircle(
                                color = Color(0xFFFEFCE8).copy(alpha = (0.3f + pulse * 0.7f)),
                                radius = coreR,
                                center = centerPos
                            )
                        }
                        BackgroundEffect.AUTUMN_LEAVES -> {
                            val leafPrimary = when (idx % 4) {
                                0 -> Color(0xFFEA580C)
                                1 -> Color(0xFFD97706)
                                2 -> Color(0xFFDC2626)
                                else -> Color(0xFFF59E0B)
                            }
                            val leafHighlight = lerp(leafPrimary, Color(0xFFFEF3C7), 0.36f)
                            val r = (7.4f * sizeScale).dp.toPx()
                            val leafRot = tSec * (18f + (idx % 3) * 8f) * (if (idx % 2 == 0) 1f else -1f) +
                                34f * sin((tSec * 1.1f + phaseOffset).toDouble()).toFloat() + idx * 29f
                            val alpha = (0.40f + 0.38f * depth).coerceIn(0.32f, 0.82f)
                            rotate(degrees = leafRot, pivot = pos) {
                                particlePath.reset()
                                particlePath.moveTo(pos.x, pos.y - r)
                                particlePath.cubicTo(
                                    pos.x + r * 0.9f, pos.y - r * 0.35f,
                                    pos.x + r * 0.7f, pos.y + r * 0.55f,
                                    pos.x, pos.y + r
                                )
                                particlePath.cubicTo(
                                    pos.x - r * 0.7f, pos.y + r * 0.55f,
                                    pos.x - r * 0.9f, pos.y - r * 0.35f,
                                    pos.x, pos.y - r
                                )
                                particlePath.close()
                                drawPath(
                                    path = particlePath,
                                    brush = Brush.linearGradient(
                                        colors = listOf(leafHighlight.copy(alpha = alpha), leafPrimary.copy(alpha = alpha)),
                                        start = Offset(pos.x - r * 0.5f, pos.y - r),
                                        end = Offset(pos.x + r * 0.5f, pos.y + r)
                                    )
                                )
                                drawLine(
                                    color = Color(0xFFFEF3C7).copy(alpha = alpha * 0.65f),
                                    start = Offset(pos.x, pos.y - r * 0.75f),
                                    end = Offset(pos.x, pos.y + r * 1.15f),
                                    strokeWidth = 0.95.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = Color(0xFFFEF3C7).copy(alpha = alpha * 0.4f),
                                    start = Offset(pos.x, pos.y - r * 0.05f),
                                    end = Offset(pos.x + r * 0.36f, pos.y - r * 0.32f),
                                    strokeWidth = 0.7.dp.toPx()
                                )
                                drawLine(
                                    color = Color(0xFFFEF3C7).copy(alpha = alpha * 0.4f),
                                    start = Offset(pos.x, pos.y - r * 0.05f),
                                    end = Offset(pos.x - r * 0.36f, pos.y - r * 0.32f),
                                    strokeWidth = 0.7.dp.toPx()
                                )
                            }
                        }
                        BackgroundEffect.STARS -> {
                            val starCenter = Offset(px * size.width, py * size.height)
                            val twinkle = 0.16f + 0.84f * absSin(tSec * (0.9f + (idx % 3) * 0.45f) + phaseOffset)
                            val r = (0.9f + depth * 1.1f + (if (idx % 7 == 0) 0.8f else 0f)).dp.toPx()
                            val starColor = when (idx % 5) {
                                0 -> Color(0xFFE0F2FE)
                                1 -> Color(0xFFFEF9C3)
                                else -> Color.White
                            }
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(starColor.copy(alpha = twinkle * 0.55f), Color.Transparent),
                                    center = starCenter,
                                    radius = r * 3.8f
                                ),
                                radius = r * 3.8f,
                                center = starCenter
                            )
                            if (idx % 5 == 0) {
                                val flare = r * 3.1f
                                drawLine(starColor.copy(alpha = twinkle * 0.78f), Offset(starCenter.x - flare, starCenter.y), Offset(starCenter.x + flare, starCenter.y), strokeWidth = 0.85.dp.toPx())
                                drawLine(starColor.copy(alpha = twinkle * 0.78f), Offset(starCenter.x, starCenter.y - flare), Offset(starCenter.x, starCenter.y + flare), strokeWidth = 0.85.dp.toPx())
                            }
                            drawCircle(
                                color = starColor.copy(alpha = twinkle),
                                radius = r,
                                center = starCenter
                            )
                        }
                        else -> {}
                    }
                }
            }
        }

        // 3. Vignette overlay
        if (settings.playerBackgroundVignette && settings.playerBackgroundMode != PlayerBackgroundMode.NONE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.48f)),
                            radius = 1400f
                        )
                    )
            )
        }
    }
}

private fun absSin(x: Float): Float = kotlin.math.abs(sin(x))

@Composable
fun PlayerBackgroundDialog(
    settings: AppSettings,
    onSelectMode: (PlayerBackgroundMode) -> Unit,
    onPickCustomImage: () -> Unit,
    onToggleVignette: (Boolean) -> Unit,
    onToggleAnimated: (Boolean) -> Unit,
    onToggleColorWhenExpanded: (Boolean) -> Unit,
    onChangeBlurDp: (Int) -> Unit = {},
    onChangeDimAlpha: (Float) -> Unit = {},
    onChangeIntensity: (Float) -> Unit = {},
    previewSong: Song? = null,
    artworkAccentPair: Pair<Color, Color>? = null,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val showFineTuning = settings.playerBackgroundMode != PlayerBackgroundMode.NONE
    val showBlurControl = settings.playerBackgroundMode == PlayerBackgroundMode.ARTWORK ||
        settings.playerBackgroundMode == PlayerBackgroundMode.CUSTOM
    val fallbackPreviewSong = remember(previewSong) {
        previewSong ?: Song(
            id = -77L,
            title = "Aurora Echoes",
            artist = "Mika Audio",
            album = "Hi-Fi Studio",
            albumId = -1L,
            artistId = -1L,
            durationMs = 200_000L,
            contentUri = "",
            filePath = "",
            folderPath = "",
            folderName = "Music",
            mimeType = "audio/flac",
            sizeBytes = 0L,
            dateAddedSec = 0L,
            dateModifiedSec = 0L
        )
    }
    val previewBaseBrush = remember(accent, secondary) {
        Brush.verticalGradient(
            listOf(
                accent.copy(alpha = 0.28f),
                secondary.copy(alpha = 0.16f),
                Color(0xFF0E1320)
            )
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        MikaGlassSurface(
            shape = RoundedCornerShape(12.dp),
            tintColor = accent,
            tintStrength = 0.11f,
            frostedAlpha = 1f,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("player_background_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MikaIcons.Palette,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(mikaScaledIcon(16.dp))
                            )
                        }
                        Text(
                            text = "Player background",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(50),
                        color = accent,
                        modifier = Modifier
                            .heightIn(min = 30.dp)
                            .testTag("player_bg_done_button")
                    ) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // Live compact preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                ) {
                    PlayerBackgroundLayer(
                        song = fallbackPreviewSong,
                        settings = settings,
                        artworkAccentPair = artworkAccentPair ?: (accent to secondary),
                        baseBackgroundBrush = previewBaseBrush,
                        isExpanded = true,
                        modifier = Modifier.fillMaxSize()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TrackArtwork(
                            song = fallbackPreviewSong,
                            cornerRadius = 10.dp,
                            bitmapSizePx = 120,
                            modifier = Modifier.size(48.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fallbackPreviewSong.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${settings.playerBackgroundMode.label} · Blur ${settings.playerBackgroundBlurDp}dp",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Background Style Picker (6 modes)
                SettingsDropdownRow(
                    title = "Background Style",
                    selectedValue = settings.playerBackgroundMode,
                    options = PlayerBackgroundMode.entries.map { mode ->
                        val modeIcon = when (mode) {
                            PlayerBackgroundMode.NONE -> MikaIcons.Close
                            PlayerBackgroundMode.ARTWORK -> MikaIcons.MusicNote
                            PlayerBackgroundMode.CUSTOM -> MikaIcons.Palette
                            PlayerBackgroundMode.MESH_GRADIENT -> MikaIcons.Disc
                            PlayerBackgroundMode.AMBIENT_LIGHTS -> MikaIcons.Sun
                            PlayerBackgroundMode.BOKEH -> MikaIcons.Star
                        }
                        SettingsDropdownOption(
                            value = mode,
                            label = mode.label,
                            icon = modeIcon,
                            testTag = "player_bg_mode_${mode.name.lowercase()}"
                        )
                    },
                    onSelect = { mode ->
                        onSelectMode(mode)
                        if (mode == PlayerBackgroundMode.CUSTOM && settings.playerBackgroundCustomUri.isBlank()) {
                            onPickCustomImage()
                        }
                    },
                    leadingIcon = MikaIcons.Palette,
                    rowTestTag = "player_bg_mode_dropdown",
                    popupTestTag = "player_bg_mode_popup",
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                )

                AnimatedVisibility(visible = showFineTuning) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("player_bg_tuning_section"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (settings.playerBackgroundMode == PlayerBackgroundMode.CUSTOM) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (settings.playerBackgroundCustomUri.isNotBlank()) {
                                    AsyncImage(
                                        model = Uri.parse(settings.playerBackgroundCustomUri),
                                        contentDescription = "Custom background preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = onPickCustomImage)
                                    )
                                }
                                OutlinedButton(
                                    onClick = onPickCustomImage,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                ) {
                                    Text(
                                        text = if (settings.playerBackgroundCustomUri.isBlank()) "Choose Photo" else "Change Photo",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        if (showBlurControl) {
                            DialogSliderRow(
                                label = "Backdrop Blur",
                                valueText = "${settings.playerBackgroundBlurDp}dp",
                                value = settings.playerBackgroundBlurDp.toFloat(),
                                valueRange = 0f..40f,
                                onValueChange = { onChangeBlurDp(it.roundToInt()) },
                                accent = accent,
                                testTag = "player_bg_blur_slider"
                            )
                        }

                        DialogSliderRow(
                            label = "Dim Scrim",
                            valueText = "${(settings.playerBackgroundDimAlpha * 100f).roundToInt()}%",
                            value = settings.playerBackgroundDimAlpha,
                            valueRange = 0.15f..0.75f,
                            onValueChange = onChangeDimAlpha,
                            accent = accent,
                            testTag = "player_bg_dim_slider"
                        )

                        DialogSliderRow(
                            label = "Color Intensity",
                            valueText = "${(settings.playerBackgroundIntensity * 100f).roundToInt()}%",
                            value = settings.playerBackgroundIntensity,
                            valueRange = 0.4f..1.6f,
                            onValueChange = onChangeIntensity,
                            accent = accent,
                            testTag = "player_bg_intensity_slider"
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        DialogSwitchRow(
                            icon = MikaIcons.Shield,
                            label = "Vignette",
                            checked = settings.playerBackgroundVignette,
                            onCheckedChange = onToggleVignette
                        )
                        DialogSwitchRow(
                            icon = MikaIcons.Changelog,
                            label = "Animated",
                            checked = settings.playerBackgroundAnimated,
                            onCheckedChange = onToggleAnimated
                        )
                        DialogSwitchRow(
                            icon = MikaIcons.Palette,
                            label = "Color when expanded",
                            checked = settings.playerBackgroundColorWhenExpanded,
                            onCheckedChange = onToggleColorWhenExpanded
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    accent: Color,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
        MikaSleekSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            accentColor = accent,
            trackHeight = 4.dp,
            thumbRadius = 6.dp,
            touchHeight = 28.dp,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun DialogSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(mikaScaledIcon(16.dp))
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        MikaSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
