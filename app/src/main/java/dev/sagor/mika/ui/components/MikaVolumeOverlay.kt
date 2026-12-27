package dev.sagor.mika.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import kotlin.math.roundToInt

object MikaVolumeBoostMath {
    const val MAX_BOOST_PREAMP_DB = 12f

    fun volumePctToSystemVolume(volumePct: Int, maxSystemVol: Int): Int {
        if (maxSystemVol <= 0) return 0
        val base = volumePct.coerceIn(0, 100)
        return ((base / 100f) * maxSystemVol).roundToInt().coerceIn(0, maxSystemVol)
    }

    fun volumePctToBoostPreAmpDb(volumePct: Int): Float {
        val clamped = volumePct.coerceIn(0, 200)
        return if (clamped <= 100) 0f else ((clamped - 100) / 100f) * MAX_BOOST_PREAMP_DB
    }

    fun computeVolumePct(
        systemVol: Int,
        maxSystemVol: Int,
        loudnessEnabled: Boolean,
        preAmpDb: Float
    ): Int {
        val base = if (maxSystemVol <= 0) {
            100
        } else {
            ((systemVol.toFloat() / maxSystemVol) * 100f).roundToInt().coerceIn(0, 100)
        }
        val boost = if (base >= 99 && loudnessEnabled && preAmpDb > 0.05f) {
            ((preAmpDb / MAX_BOOST_PREAMP_DB) * 100f).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
        return (base + boost).coerceIn(0, 200)
    }
}

/**
 * Custom in-app volume overlay supporting 0%..200% (0..100% system volume + 101..200% LoudnessEnhancer boost).
 * Replaces the phone's default system volume overlay inside Mika Player.
 */
@Composable
fun MikaVolumeOverlay(
    visible: Boolean,
    volumePct: Int, // 0..200
    onVolumePctChange: (Int) -> Unit,
    onInteract: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clamped = volumePct.coerceIn(0, 200)
    val isBoosted = clamped > 100
    val accent = MaterialTheme.colorScheme.primary
    val boostColor = Color(0xFFFF7A2F)
    val activeColor = if (isBoosted) boostColor else accent
    val cornerDp = LocalMikaColors.current.cornerRadiusDp.coerceIn(8, 28).dp

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInHorizontally(
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            initialOffsetX = { it / 2 }
        ),
        exit = fadeOut() + slideOutHorizontally(
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            targetOffsetX = { it / 2 }
        ),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(cornerDp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
            border = BorderStroke(1.2.dp, activeColor.copy(alpha = if (isBoosted) 0.65f else 0.32f)),
            tonalElevation = 8.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .width(64.dp)
                .testTag("mika_volume_overlay")
        ) {
            Column(
                modifier = Modifier
                    .padding(vertical = 12.dp, horizontal = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "$clamped",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    ),
                    color = activeColor,
                    modifier = Modifier.testTag("mika_volume_overlay_pct")
                )

                if (isBoosted) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = boostColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "BOOST",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = boostColor,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                // Vertical touchable track (0 at bottom, 100% halfway, 200% at top)
                var trackHeightPx by remember { mutableFloatStateOf(1f) }
                val latestOnChange by rememberUpdatedState(onVolumePctChange)
                val latestOnInteract by rememberUpdatedState(onInteract)

                fun updateFromY(y: Float) {
                    val frac = 1f - (y / trackHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    latestOnInteract()
                    latestOnChange((frac * 200f).roundToInt().coerceIn(0, 200))
                }

                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(176.dp)
                        .onSizeChanged { trackHeightPx = it.height.toFloat() }
                        .pointerInput(Unit) {
                            detectTapGestures { offset -> updateFromY(offset.y) }
                        }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { start -> updateFromY(start.y) },
                                onVerticalDrag = { change, _ ->
                                    change.consume()
                                    updateFromY(change.position.y)
                                }
                            )
                        }
                        .testTag("mika_volume_overlay_track"),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    // Track capsule
                    Box(
                        modifier = Modifier
                            .width(10.dp)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
                    )
                    // Fill bar
                    val fillFraction = (clamped / 200f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .width(10.dp)
                            .fillMaxHeight(fillFraction)
                            .clip(CircleShape)
                            .background(
                                if (isBoosted) {
                                    Brush.verticalGradient(listOf(boostColor, Color(0xFFFFB020), accent))
                                } else {
                                    Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.78f)))
                                }
                            )
                    )
                    // 100% reference tick notch
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.55f)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f))
                    )
                }

                Spacer(Modifier.height(2.dp))
                Icon(
                    imageVector = if (clamped == 0) MikaIcons.VolumeMute else MikaIcons.VolumeHigh,
                    contentDescription = "Volume $clamped percent",
                    tint = activeColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
