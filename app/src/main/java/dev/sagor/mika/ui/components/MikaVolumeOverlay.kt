package dev.sagor.mika.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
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
 * Features smooth spring fill, interactive mute/unmute toggle, haptic boundary ticks, and clear scale ticks.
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
    val isMuted = clamped == 0
    val accent = MaterialTheme.colorScheme.primary
    val boostColor = Color(0xFFFF7A2F)
    val muteColor = MaterialTheme.colorScheme.onSurfaceVariant
    val targetColor = when {
        isBoosted -> boostColor
        isMuted -> muteColor
        else -> accent
    }
    val activeColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "volume_active_color"
    )
    val animatedFill by animateFloatAsState(
        targetValue = (clamped / 200f).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
        label = "volume_fill_fraction"
    )
    val haptics = LocalHapticFeedback.current
    var lastNonZeroVolume by remember { mutableIntStateOf(if (clamped > 0) clamped else 60) }
    var lastHapticMilestone by remember { mutableIntStateOf(-1) }
    if (clamped > 0) {
        lastNonZeroVolume = clamped
    }

    val cornerDp = LocalMikaColors.current.cornerRadiusDp.coerceIn(18, 32).dp

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInHorizontally(
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.8f),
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
            border = BorderStroke(
                width = if (isBoosted) 1.5.dp else 1.dp,
                color = activeColor.copy(alpha = if (isBoosted) 0.65f else 0.30f)
            ),
            tonalElevation = 10.dp,
            shadowElevation = 14.dp,
            modifier = Modifier
                .width(70.dp)
                .testTag("mika_volume_overlay")
        ) {
            Column(
                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = activeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "$clamped%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        ),
                        color = activeColor,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("mika_volume_overlay_pct")
                    )
                }

                AnimatedVisibility(
                    visible = isBoosted,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = boostColor.copy(alpha = 0.18f),
                        border = BorderStroke(0.75.dp, boostColor.copy(alpha = 0.45f))
                    ) {
                        val boostDb = MikaVolumeBoostMath.volumePctToBoostPreAmpDb(clamped)
                        Text(
                            text = "+${boostDb.roundToInt()}dB",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.3.sp
                            ),
                            color = boostColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Vertical interactive slider track (0% bottom, 100% mid, 200% top)
                var trackHeightPx by remember { mutableFloatStateOf(1f) }
                val latestOnChange by rememberUpdatedState(onVolumePctChange)
                val latestOnInteract by rememberUpdatedState(onInteract)

                fun updateFromY(y: Float) {
                    val frac = 1f - (y / trackHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val newPct = (frac * 200f).roundToInt().coerceIn(0, 200)
                    val milestone = when (newPct) {
                        0 -> 0
                        in 99..101 -> 100
                        200 -> 200
                        else -> -1
                    }
                    if (milestone != -1 && milestone != lastHapticMilestone) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    lastHapticMilestone = milestone
                    latestOnInteract()
                    latestOnChange(newPct)
                }

                val baseFillFraction by animateFloatAsState(
                    targetValue = (clamped.coerceIn(0, 100) / 100f),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
                    label = "volume_base_fill_fraction"
                )
                val boostFillFraction by animateFloatAsState(
                    targetValue = ((clamped - 100).coerceIn(0, 100) / 100f),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
                    label = "volume_boost_fill_fraction"
                )
                val activeThumbFraction = if (isBoosted) boostFillFraction else baseFillFraction

                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(188.dp)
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
                    // Recessed single-bar track capsule
                    Box(
                        modifier = Modifier
                            .width(14.dp)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                    )
                    // Pass 1: 0%..100% fills the full bar in base color
                    Box(
                        modifier = Modifier
                            .width(14.dp)
                            .fillMaxHeight(baseFillFraction.coerceIn(0f, 1f))
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(accent, accent.copy(alpha = 0.72f))
                                )
                            )
                    )
                    // Pass 2: 100%..200% fills the same bar length again from bottom in boost color
                    if (boostFillFraction > 0.005f) {
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .fillMaxHeight(boostFillFraction.coerceIn(0f, 1f))
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(boostColor, Color(0xFFFFB020))
                                    )
                                )
                        )
                    }
                    // Subtle floating thumb dot aligned to active pass edge
                    val thumbBottomPadding = (activeThumbFraction * 172f).coerceIn(0f, 172f).dp
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = thumbBottomPadding)
                            .size(16.dp)
                            .shadow(3.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(activeColor)
                    )
                }

                // Interactive Mute / Unmute Button (48.dp touch target)
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onInteract()
                        if (isMuted) {
                            onVolumePctChange(lastNonZeroVolume.coerceIn(10, 200))
                        } else {
                            onVolumePctChange(0)
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mika_volume_overlay_mute_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = activeColor.copy(alpha = 0.14f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isMuted) MikaIcons.VolumeMute else MikaIcons.VolumeHigh,
                                contentDescription = if (isMuted) "Unmute volume" else "Mute volume",
                                tint = activeColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
