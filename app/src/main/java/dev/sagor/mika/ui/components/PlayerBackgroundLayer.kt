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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BackgroundEffect
import dev.sagor.mika.model.PlayerBackgroundMode
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.icons.MikaIcons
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
    val animPhaseState: State<Float> = if (isForeground && isExpanded && (settings.playerBackgroundAnimated || settings.backgroundEffect != BackgroundEffect.NONE)) {
        val transition = rememberInfiniteTransition(label = "player_bg_anim")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bg_phase"
        )
    } else {
        remember { mutableFloatStateOf(0.2f) }
    }

    val blurDp = settings.playerBackgroundBlurDp.coerceIn(0, 28)
    val dimAlpha = settings.playerBackgroundDimAlpha.coerceIn(0.15f, 0.75f)
    val intensity = settings.playerBackgroundIntensity.coerceIn(0.4f, 1.6f)

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Base background mode
        when (settings.playerBackgroundMode) {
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
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(baseBackgroundBrush)
                )
                val parsedCustomUri = remember(settings.playerBackgroundCustomUri) {
                    settings.playerBackgroundCustomUri.takeIf { it.isNotBlank() }?.let { raw ->
                        runCatching { Uri.parse(raw) }.getOrNull()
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
                val meshColors1 = remember(c1, intensity) {
                    listOf(
                        c1.copy(alpha = (0.44f * intensity).coerceIn(0.12f, 0.85f)),
                        c1.copy(alpha = (0.14f * intensity).coerceIn(0.04f, 0.42f)),
                        Color.Transparent
                    )
                }
                val meshColors2 = remember(c2, intensity) {
                    listOf(
                        c2.copy(alpha = (0.40f * intensity).coerceIn(0.10f, 0.82f)),
                        c2.copy(alpha = (0.12f * intensity).coerceIn(0.03f, 0.36f)),
                        Color.Transparent
                    )
                }
                val meshColors3 = remember(c1, intensity) {
                    listOf(
                        c1.copy(alpha = (0.24f * intensity).coerceIn(0.06f, 0.56f)),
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
                            radius = size.width * 0.90f
                        ),
                        radius = size.width * 0.90f,
                        center = Offset(cx1, cy1)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = meshColors2,
                            center = Offset(cx2, cy2),
                            radius = size.width * 0.92f
                        ),
                        radius = size.width * 0.92f,
                        center = Offset(cx2, cy2)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = meshColors3,
                            center = Offset(cx3, cy3),
                            radius = size.width * 0.78f
                        ),
                        radius = size.width * 0.78f,
                        center = Offset(cx3, cy3)
                    )
                }
                val meshDim = (dimAlpha - 0.25f).coerceIn(0f, 0.50f)
                if (meshDim > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = meshDim))
                    )
                }
            }
            PlayerBackgroundMode.AMBIENT_LIGHTS -> {
                val ambColor1 = remember(c1, intensity) {
                    val base = c1.copy(alpha = (0.48f * intensity).coerceIn(0.12f, 0.85f))
                    listOf(base, base.copy(alpha = base.alpha * 0.35f), Color.Transparent)
                }
                val ambColor2 = remember(c2, intensity) {
                    val base = c2.copy(alpha = (0.42f * intensity).coerceIn(0.10f, 0.80f))
                    listOf(base, base.copy(alpha = base.alpha * 0.35f), Color.Transparent)
                }
                val ambColor3 = remember(c1, intensity) {
                    val base = c1.copy(alpha = (0.30f * intensity).coerceIn(0.08f, 0.65f))
                    listOf(base, base.copy(alpha = base.alpha * 0.35f), Color.Transparent)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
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
                    val animPhase = animPhaseState.value
                    bokehSeeds.forEachIndexed { idx, (bx, by, rDp) ->
                        val driftY = if (settings.playerBackgroundAnimated) {
                            ((by - animPhase * (0.25f + (idx % 3) * 0.10f) + 1f) % 1f)
                        } else by
                        val swayX = if (settings.playerBackgroundAnimated) {
                            0.04f * sin((animPhase * 2f * PI + idx * 0.8f).toFloat())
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
                val rnd = Random(resolvedEffect.ordinal * 97 + 7)
                List(30) {
                    val x = rnd.nextFloat()
                    val y = rnd.nextFloat()
                    val speed = 0.35f + rnd.nextFloat() * 0.95f
                    val sizeFactor = 0.65f + rnd.nextFloat() * 0.75f
                    floatArrayOf(x, y, speed, sizeFactor)
                }
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val animPhase = animPhaseState.value
                particles.forEachIndexed { idx, p ->
                    val px = p[0]
                    val py = p[1]
                    val speedScale = p[2]
                    val sizeScale = p[3]
                    val phaseOffset = idx * 0.43f
                    val yFrac = (py + animPhase * speedScale) % 1f
                    val xSway = sin((animPhase * 2f * PI + phaseOffset).toDouble()).toFloat() * (12f + (idx % 3) * 6f).dp.toPx()
                    val pos = Offset(
                        x = ((px * size.width) + xSway).mod(size.width),
                        y = yFrac * size.height
                    )
                    when (resolvedEffect) {
                        BackgroundEffect.SNOW -> {
                            val r = (1.8f + (idx % 4) * 0.9f) * sizeScale
                            val alpha = 0.28f + 0.34f * absSin(animPhase * 2f + phaseOffset)
                            drawCircle(
                                color = Color.White.copy(alpha = alpha * 0.35f),
                                radius = (r * 1.9f).dp.toPx(),
                                center = pos
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = alpha),
                                radius = r.dp.toPx(),
                                center = pos
                            )
                        }
                        BackgroundEffect.SAKURA -> {
                            val rot = animPhase * 360f * (if (idx % 2 == 0) 1f else -1f) + idx * 35f
                            val petalR = (5.2f * sizeScale).dp.toPx()
                            val petalColor = if (idx % 3 == 0) Color(0xFFFFD6EB) else Color(0xFFFFA8CE)
                            rotate(degrees = rot, pivot = pos) {
                                particlePath.reset()
                                particlePath.moveTo(pos.x, pos.y - petalR)
                                particlePath.cubicTo(
                                    pos.x + petalR * 0.95f, pos.y - petalR * 0.55f,
                                    pos.x + petalR * 0.72f, pos.y + petalR * 0.68f,
                                    pos.x, pos.y + petalR * 0.85f
                                )
                                particlePath.cubicTo(
                                    pos.x - petalR * 0.72f, pos.y + petalR * 0.68f,
                                    pos.x - petalR * 0.95f, pos.y - petalR * 0.55f,
                                    pos.x, pos.y - petalR * 0.45f
                                )
                                particlePath.close()
                                drawPath(path = particlePath, color = petalColor.copy(alpha = 0.68f))
                                drawCircle(
                                    color = Color(0xFFFFF0F6).copy(alpha = 0.55f),
                                    radius = petalR * 0.22f,
                                    center = Offset(pos.x, pos.y + petalR * 0.15f)
                                )
                            }
                        }
                        BackgroundEffect.RAIN -> {
                            val rainY = ((py + animPhase * (speedScale * 2.2f)) % 1f) * size.height
                            val rainPos = Offset(px * size.width, rainY)
                            val len = (14f + (idx % 4) * 6f).dp.toPx()
                            drawLine(
                                color = Color(0xFF93C5FD).copy(alpha = 0.36f),
                                start = rainPos,
                                end = Offset(rainPos.x - len * 0.22f, rainPos.y + len),
                                strokeWidth = 1.4.dp.toPx()
                            )
                            if (rainY > size.height * 0.85f) {
                                val rippleProgress = ((rainY - size.height * 0.85f) / (size.height * 0.15f)).coerceIn(0f, 1f)
                                drawCircle(
                                    color = Color(0xFFBAE6FD).copy(alpha = (1f - rippleProgress) * 0.32f),
                                    radius = (4.dp.toPx() + rippleProgress * 12.dp.toPx()),
                                    center = Offset(rainPos.x - 3.dp.toPx(), size.height * 0.96f),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                                )
                            }
                        }
                        BackgroundEffect.FIREFLIES -> {
                            val fx = ((px + 0.06f * sin(animPhase * 2f * PI.toFloat() + idx)) * size.width).coerceIn(0f, size.width)
                            val fy = ((py + 0.05f * cos(animPhase * 2f * PI.toFloat() * 0.7f + idx * 1.3f)) * size.height).coerceIn(0f, size.height)
                            val centerPos = Offset(fx, fy)
                            val pulse = 0.25f + 0.75f * absSin(animPhase * 4.5f + idx)
                            val coreR = (2.2f * sizeScale).dp.toPx()
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFFEF08A).copy(alpha = pulse * 0.68f), Color.Transparent),
                                    center = centerPos,
                                    radius = coreR * 4.8f
                                ),
                                radius = coreR * 4.8f,
                                center = centerPos
                            )
                            drawCircle(
                                color = Color(0xFFFEF9C3).copy(alpha = pulse),
                                radius = coreR,
                                center = centerPos
                            )
                        }
                        BackgroundEffect.AUTUMN_LEAVES -> {
                            val leafColor = when (idx % 3) {
                                0 -> Color(0xFFF97316)
                                1 -> Color(0xFFEA580C)
                                else -> Color(0xFFF59E0B)
                            }
                            val r = (6.8f * sizeScale).dp.toPx()
                            val leafRot = animPhase * 220f * (if (idx % 2 == 0) 1f else -1f) +
                                32f * sin((animPhase * 4f * PI + idx).toFloat()) + idx * 27f
                            rotate(degrees = leafRot, pivot = pos) {
                                particlePath.reset()
                                particlePath.moveTo(pos.x, pos.y - r)
                                particlePath.quadraticTo(pos.x + r * 0.95f, pos.y, pos.x, pos.y + r)
                                particlePath.quadraticTo(pos.x - r * 0.95f, pos.y, pos.x, pos.y - r)
                                particlePath.close()
                                drawPath(path = particlePath, color = leafColor.copy(alpha = 0.62f))
                                drawLine(
                                    color = Color(0xFFFEF3C7).copy(alpha = 0.48f),
                                    start = Offset(pos.x, pos.y - r * 0.72f),
                                    end = Offset(pos.x, pos.y + r * 0.85f),
                                    strokeWidth = 1.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                        BackgroundEffect.STARS -> {
                            val starCenter = Offset(px * size.width, py * size.height)
                            val twinkle = 0.20f + 0.78f * absSin(animPhase * 5.2f + idx * 0.75f)
                            val r = (1.6f + (idx % 3) * 0.7f).dp.toPx()
                            drawCircle(
                                color = Color.White.copy(alpha = twinkle * 0.32f),
                                radius = r * 2.4f,
                                center = starCenter
                            )
                            drawLine(
                                color = Color.White.copy(alpha = twinkle * 0.8f),
                                start = Offset(starCenter.x - r * 2.2f, starCenter.y),
                                end = Offset(starCenter.x + r * 2.2f, starCenter.y),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawLine(
                                color = Color.White.copy(alpha = twinkle * 0.8f),
                                start = Offset(starCenter.x, starCenter.y - r * 2.2f),
                                end = Offset(starCenter.x, starCenter.y + r * 2.2f),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = twinkle),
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
    val modes = PlayerBackgroundMode.entries
    val modeRows = remember(modes) { modes.chunked(3) }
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
            shape = RoundedCornerShape(22.dp),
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
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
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

                // Compact 3x2 Grid of Background Modes
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    modeRows.forEach { rowModes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            rowModes.forEach { mode ->
                                val selected = settings.playerBackgroundMode == mode
                                val modeIcon = when (mode) {
                                    PlayerBackgroundMode.NONE -> MikaIcons.Close
                                    PlayerBackgroundMode.ARTWORK -> MikaIcons.MusicNote
                                    PlayerBackgroundMode.CUSTOM -> MikaIcons.Palette
                                    PlayerBackgroundMode.MESH_GRADIENT -> MikaIcons.Disc
                                    PlayerBackgroundMode.AMBIENT_LIGHTS -> MikaIcons.Sun
                                    PlayerBackgroundMode.BOKEH -> MikaIcons.Star
                                }
                                Surface(
                                    onClick = {
                                        onSelectMode(mode)
                                        if (mode == PlayerBackgroundMode.CUSTOM && settings.playerBackgroundCustomUri.isBlank()) {
                                            onPickCustomImage()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        accent.copy(alpha = 0.18f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f)
                                    },
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("player_bg_mode_${mode.name.lowercase()}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = modeIcon,
                                            contentDescription = mode.label,
                                            tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(mikaScaledIcon(16.dp))
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                            ),
                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (rowModes.size < 3) {
                                repeat(3 - rowModes.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
