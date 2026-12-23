package dev.sagor.mika.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.model.EqPreset
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.ui.components.MikaSwitch
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.util.Formatters
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Hardware-inspired mastering console Equalizer tab.
 * Features an interactive touch-editable response graph, scrollable preset strip,
 * precision bipolar console faders (double-tap to zero), and dual rotary hardware knobs.
 */
@Composable
fun EqualizerStudioTab(
    equalizerState: EqualizerState,
    eqCurveMode: Boolean,
    onToggleCurveMode: () -> Unit,
    accent: Color,
    secondary: Color,
    onEqToggle: (Boolean) -> Unit,
    onEqSelectPreset: (EqPreset) -> Unit,
    onEqBandChange: (Int, Int) -> Unit,
    onEqBassBoostChange: (Int) -> Unit,
    onEqVirtualizerChange: (Int) -> Unit,
    onEqReset: () -> Unit
) {
    val mikaColors = LocalMikaColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val miniInset = LocalMikaMiniPlayerBottomInset.current
    val haptics = LocalHapticFeedback.current

    var activeBandIndex by remember { mutableIntStateOf(-1) }

    val deckColor = if (mikaColors.isDark) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val consoleBorder = if (equalizerState.enabled) {
        accent.copy(alpha = if (mikaColors.isDark) 0.34f else 0.28f)
    } else {
        mikaColors.glassBorder.copy(alpha = 0.7f)
    }

    val statusColor by animateColorAsState(
        targetValue = if (equalizerState.enabled) accent else onSurfaceVariant,
        animationSpec = tween(220),
        label = "eq_studio_status_color"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (equalizerState.enabled) 1f else 0.62f,
        animationSpec = tween(220),
        label = "eq_studio_bypass_alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .padding(bottom = 28.dp + miniInset),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Studio Header Strip
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                alpha = if (mikaColors.isDark) 0.85f else 0.94f
            ),
            border = BorderStroke(1.dp, consoleBorder),
            tonalElevation = if (mikaColors.isDark) 2.dp else 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(statusColor.copy(alpha = if (equalizerState.enabled) 0.18f else 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = MikaIcons.Equalizer,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = statusColor.copy(alpha = if (equalizerState.enabled) 0.16f else 0.1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Text(
                                    text = if (equalizerState.enabled) "DSP LIVE" else "BYPASS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = statusColor
                                )
                            }
                        }
                        Text(
                            text = if (equalizerState.enabled) {
                                "${equalizerState.preset.label} · ${if (equalizerState.isSupported) "Hardware" else "Software"} DSP"
                            } else {
                                "Flat signal passthrough"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onEqReset()
                        },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(
                            alpha = if (mikaColors.isDark) 0.85f else 0.9f
                        ),
                        border = BorderStroke(1.dp, mikaColors.glassBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .testTag("sound_control_eq_reset_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Refresh,
                                contentDescription = "Reset equalizer",
                                tint = onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = onSurface
                            )
                        }
                    }
                    MikaSwitch(
                        checked = equalizerState.enabled,
                        onCheckedChange = onEqToggle,
                        modifier = Modifier.testTag("sound_control_eq_switch")
                    )
                }
            }
        }

        // 2. Hero Interactive Frequency-Response Graph Canvas
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = deckColor,
            border = BorderStroke(1.dp, consoleBorder),
            tonalElevation = if (mikaColors.isDark) 0.dp else 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val minDb = equalizerState.minBandLevelMb / 100
                val maxDb = equalizerState.maxBandLevelMb / 100
                val activeBadgeText = if (activeBandIndex in equalizerState.bandLevelsMb.indices) {
                    val hz = equalizerState.bandFrequenciesHz.getOrElse(activeBandIndex) { 1000 }
                    val db = equalizerState.bandLevelsMb[activeBandIndex] / 100f
                    "${Formatters.formatFrequencyHz(hz)}  ${formatSignedDb(db)} dB"
                } else {
                    if (equalizerState.enabled) "Drag graph to sculpt" else "Enable DSP to edit"
                }

                // Subtle graph axis top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RESPONSE CURVE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (activeBandIndex >= 0 && equalizerState.enabled) {
                            accent.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
                        }
                    ) {
                        Text(
                            text = activeBadgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (activeBandIndex >= 0 && equalizerState.enabled) accent else onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                // Interactive Graph Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .padding(horizontal = 10.dp)
                ) {
                    // Left dB axis labels
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .height(164.dp)
                            .width(34.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "+$maxDb",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = onSurfaceVariant.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "0 dB",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (equalizerState.enabled) onSurface.copy(alpha = 0.65f) else onSurfaceVariant.copy(alpha = 0.45f)
                        )
                        Text(
                            text = "$minDb",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }

                    InteractiveEqGraphCanvas(
                        bandLevelsMb = equalizerState.bandLevelsMb,
                        bandFrequenciesHz = equalizerState.bandFrequenciesHz,
                        minMb = equalizerState.minBandLevelMb,
                        maxMb = equalizerState.maxBandLevelMb,
                        curveMode = eqCurveMode,
                        enabled = equalizerState.enabled,
                        activeBandIndex = activeBandIndex,
                        accent = accent,
                        secondary = secondary,
                        onActiveBandChange = { activeBandIndex = it },
                        onBandLevelChange = { idx, mb ->
                            val prev = equalizerState.bandLevelsMb.getOrNull(idx) ?: 0
                            if (mb == 0 && prev != 0) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onEqBandChange(idx, mb)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 38.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .testTag("sound_control_eq_preview")
                    )
                }

                // Integrated Graph Footer: Curve/Bars Toggle + Band Count
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                            alpha = if (mikaColors.isDark) 0.9f else 0.95f
                        ),
                        border = BorderStroke(1.dp, mikaColors.glassBorder.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("Curve" to true, "Bars" to false).forEach { (label, isCurve) ->
                                val selected = eqCurveMode == isCurve
                                Surface(
                                    onClick = { if (eqCurveMode != isCurve) onToggleCurveMode() },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (selected) accent else Color.Transparent,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "${equalizerState.bandLevelsMb.size}-band · $minDb to +$maxDb dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        // 3. Horizontal Scrollable Preset Strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sound_control_eq_preset_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(EqPreset.entries, key = { it.name }) { preset ->
                val selected = equalizerState.preset == preset
                val chipBg by animateColorAsState(
                    targetValue = if (selected) accent else MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                        alpha = if (mikaColors.isDark) 0.8f else 0.94f
                    ),
                    animationSpec = tween(180),
                    label = "eq_preset_bg_${preset.name}"
                )
                val chipText by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else onSurface,
                    animationSpec = tween(180),
                    label = "eq_preset_text_${preset.name}"
                )
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onEqSelectPreset(preset)
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = chipBg,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) accent.copy(alpha = 0.9f) else mikaColors.glassBorder.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("sound_control_eq_preset_${preset.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = chipText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // 4. Precision Mixing Console Faders
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                alpha = if (mikaColors.isDark) 0.78f else 0.92f
            ),
            border = BorderStroke(1.dp, mikaColors.glassBorder.copy(alpha = 0.75f)),
            modifier = Modifier
                .fillMaxWidth()
                .alpha(contentAlpha)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MIXING CONSOLE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = onSurface
                    )
                    Text(
                        text = if (equalizerState.enabled) "Double-tap fader for 0 dB" else "Bypassed",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (equalizerState.enabled) accent else onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = deckColor.copy(alpha = if (mikaColors.isDark) 0.88f else 0.96f),
                    border = BorderStroke(1.dp, mikaColors.glassBorder.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sound_control_frequency_bands")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        equalizerState.bandLevelsMb.forEachIndexed { idx, lvl ->
                            val hz = equalizerState.bandFrequenciesHz.getOrElse(idx) { 1000 }
                            ConsoleVerticalFader(
                                frequencyLabel = Formatters.formatFrequencyHz(hz),
                                levelMb = lvl,
                                minMb = equalizerState.minBandLevelMb,
                                maxMb = equalizerState.maxBandLevelMb,
                                enabled = equalizerState.enabled,
                                isHighlighted = activeBandIndex == idx,
                                accent = accent,
                                secondary = secondary,
                                onLevelChange = { next ->
                                    if (next == 0 && lvl != 0) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onEqBandChange(idx, next)
                                },
                                onResetBand = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onEqBandChange(idx, 0)
                                },
                                onActiveChange = { isActive ->
                                    activeBandIndex = if (isActive) idx else if (activeBandIndex == idx) -1 else activeBandIndex
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sound_control_eq_fader_$idx")
                            )
                        }
                    }
                }
            }
        }

        // 5. Side-by-Side Rotary Hardware Knobs (Bass Boost & Virtualizer)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(contentAlpha),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RotaryHardwareKnobCard(
                title = "Bass Boost",
                subtitle = "Low-end punch",
                value = equalizerState.bassBoostStrength,
                enabled = equalizerState.enabled,
                accent = accent,
                secondary = secondary,
                icon = MikaIcons.Sound,
                onValueChange = onEqBassBoostChange,
                onReset = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onEqBassBoostChange(0)
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("sound_control_bass_knob")
            )
            RotaryHardwareKnobCard(
                title = "Virtualizer",
                subtitle = "3D soundstage",
                value = equalizerState.virtualizerStrength,
                enabled = equalizerState.enabled,
                accent = secondary,
                secondary = accent,
                icon = MikaIcons.Radar,
                onValueChange = onEqVirtualizerChange,
                onReset = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onEqVirtualizerChange(0)
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("sound_control_virtualizer_knob")
            )
        }
    }
}

@Composable
private fun InteractiveEqGraphCanvas(
    bandLevelsMb: List<Int>,
    bandFrequenciesHz: List<Int>,
    minMb: Int,
    maxMb: Int,
    curveMode: Boolean,
    enabled: Boolean,
    activeBandIndex: Int,
    accent: Color,
    secondary: Color,
    onActiveBandChange: (Int) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val mikaColors = LocalMikaColors.current
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(
        alpha = if (mikaColors.isDark) 0.08f else 0.07f
    )
    val zeroLineColor = MaterialTheme.colorScheme.onSurface.copy(
        alpha = if (mikaColors.isDark) 0.26f else 0.2f
    )
    val inactiveLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val activeAccent = if (enabled) accent else inactiveLineColor
    val activeSecondary = if (enabled) secondary else inactiveLineColor

    val latestBands by rememberUpdatedState(bandLevelsMb)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestMinMb by rememberUpdatedState(minMb)
    val latestMaxMb by rememberUpdatedState(maxMb)
    val latestOnActive by rememberUpdatedState(onActiveBandChange)
    val latestOnChange by rememberUpdatedState(onBandLevelChange)

    var canvasSize by remember { mutableStateOf(Size.Zero) }

    fun applyTouchAt(offset: Offset) {
        if (!latestEnabled || latestBands.isEmpty() || canvasSize.width <= 0f || canvasSize.height <= 0f) return
        val padH = 18f
        val padV = 18f
        val drawW = (canvasSize.width - padH * 2f).coerceAtLeast(1f)
        val drawH = (canvasSize.height - padV * 2f).coerceAtLeast(1f)
        val count = latestBands.size
        val normX = ((offset.x - padH) / drawW).coerceIn(0f, 1f)
        val nearestIdx = if (count == 1) 0 else (normX * (count - 1)).roundToInt().coerceIn(0, count - 1)
        val normY = 1f - ((offset.y - padV) / drawH).coerceIn(0f, 1f)
        val rawMb = latestMinMb + (normY * (latestMaxMb - latestMinMb)).roundToInt()
        val snappedMb = if (abs(rawMb) <= 75) 0 else ((rawMb / 50f).roundToInt() * 50).coerceIn(latestMinMb, latestMaxMb)
        latestOnActive(nearestIdx)
        latestOnChange(nearestIdx, snappedMb)
    }

    Canvas(
        modifier = modifier
            .onSizeChanged { canvasSize = Size(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { pos ->
                        applyTouchAt(pos)
                        tryAwaitRelease()
                        latestOnActive(-1)
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { start -> applyTouchAt(start) },
                    onDrag = { change, _ ->
                        change.consume()
                        applyTouchAt(change.position)
                    },
                    onDragEnd = { latestOnActive(-1) },
                    onDragCancel = { latestOnActive(-1) }
                )
            }
            .semantics {
                contentDescription = "Interactive equalizer frequency response graph"
            }
    ) {
        val w = size.width
        val h = size.height
        val padH = 18.dp.toPx()
        val padV = 18.dp.toPx()
        val drawW = (w - padH * 2f).coerceAtLeast(1f)
        val drawH = (h - padV * 2f).coerceAtLeast(1f)
        val range = (maxMb - minMb).coerceAtLeast(1).toFloat()
        val zeroNorm = ((0f - minMb) / range).coerceIn(0f, 1f)
        val zeroY = padV + (1f - zeroNorm) * drawH

        // Horizontal dB gridlines
        listOf(0f, 0.25f, 0.75f, 1f).forEach { frac ->
            val y = padV + frac * drawH
            drawLine(
                color = gridColor,
                start = Offset(padH, y),
                end = Offset(w - padH, y),
                strokeWidth = 1.dp.toPx()
            )
        }
        // Dashed 0 dB center reference
        drawLine(
            color = zeroLineColor,
            start = Offset(padH, zeroY),
            end = Offset(w - padH, zeroY),
            strokeWidth = 1.25.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )

        if (bandLevelsMb.isEmpty()) return@Canvas
        val count = bandLevelsMb.size
        val points = bandLevelsMb.mapIndexed { idx, mb ->
            val x = if (count == 1) padH + drawW / 2f else padH + drawW * (idx.toFloat() / (count - 1))
            val norm = ((mb - minMb) / range).coerceIn(0f, 1f)
            val y = padV + (1f - norm) * drawH
            Offset(x, y)
        }

        // Vertical frequency guide rails
        points.forEachIndexed { idx, pt ->
            val isActive = idx == activeBandIndex && enabled
            drawLine(
                color = if (isActive) activeAccent.copy(alpha = 0.45f) else gridColor,
                start = Offset(pt.x, padV),
                end = Offset(pt.x, h - padV),
                strokeWidth = if (isActive) 1.6.dp.toPx() else 1.dp.toPx()
            )
        }

        if (curveMode) {
            // Smooth cubic-bezier spline path
            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, zeroY)
                lineTo(points.first().x, zeroY)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        activeAccent.copy(alpha = if (enabled) 0.34f else 0.1f),
                        activeSecondary.copy(alpha = if (enabled) 0.12f else 0.04f),
                        Color.Transparent
                    ),
                    startY = padV,
                    endY = h - padV
                )
            )
            // Soft outer neon glow
            if (enabled) {
                drawPath(
                    path = linePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(activeAccent.copy(alpha = 0.32f), activeSecondary.copy(alpha = 0.32f))
                    ),
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(colors = listOf(activeAccent, activeSecondary)),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            // Luminous node dots
            points.forEachIndexed { idx, pt ->
                val isSelected = idx == activeBandIndex && enabled
                val t = if (count <= 1) 0f else idx.toFloat() / (count - 1)
                val nodeColor = lerpColor(activeAccent, activeSecondary, t)
                if (enabled) {
                    drawCircle(
                        color = nodeColor.copy(alpha = if (isSelected) 0.38f else 0.2f),
                        radius = if (isSelected) 15.dp.toPx() else 9.dp.toPx(),
                        center = pt
                    )
                }
                drawCircle(
                    color = if (mikaColors.isDark) Color(0xFF0E131B) else Color.White,
                    radius = if (isSelected) 7.5.dp.toPx() else 5.5.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = nodeColor,
                    radius = if (isSelected) 5.dp.toPx() else 3.5.dp.toPx(),
                    center = pt
                )
            }
        } else {
            // LED-segmented spectrum bars radiating from 0 dB center
            val segCount = 14
            val halfGap = 3.dp.toPx()
            val barWidth = (drawW / (count * 1.55f)).coerceIn(14.dp.toPx(), 32.dp.toPx())
            val maxSpan = ((zeroY - padV).coerceAtLeast(1f))
            val segH = ((maxSpan - halfGap) / segCount * 0.72f).coerceAtLeast(3.dp.toPx())
            val segStep = ((maxSpan - halfGap) / segCount)

            points.forEachIndexed { idx, pt ->
                val mb = bandLevelsMb[idx]
                val isPositive = mb >= 0
                val ratio = if (isPositive) {
                    (mb / maxMb.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                } else {
                    (abs(mb) / abs(minMb).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                }
                val litSegs = (ratio * segCount).roundToInt().coerceIn(0, segCount)
                val t = if (count <= 1) 0f else idx.toFloat() / (count - 1)
                val barColor = lerpColor(activeAccent, activeSecondary, t)
                val isSelected = idx == activeBandIndex && enabled

                for (s in 0 until segCount) {
                    val lit = s < litSegs
                    val segY = if (isPositive) {
                        zeroY - halfGap - (s + 1) * segStep
                    } else {
                        zeroY + halfGap + s * segStep
                    }
                    drawRoundRect(
                        color = if (lit) {
                            barColor.copy(alpha = if (isSelected) 1f else if (enabled) 0.88f else 0.38f)
                        } else {
                            gridColor.copy(alpha = 0.7f)
                        },
                        topLeft = Offset(pt.x - barWidth / 2f, segY),
                        size = Size(barWidth, segH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsoleVerticalFader(
    frequencyLabel: String,
    levelMb: Int,
    minMb: Int,
    maxMb: Int,
    enabled: Boolean,
    isHighlighted: Boolean,
    accent: Color,
    secondary: Color,
    onLevelChange: (Int) -> Unit,
    onResetBand: () -> Unit,
    onActiveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val mikaColors = LocalMikaColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val slotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (mikaColors.isDark) 0.14f else 0.1f)
    val tickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (mikaColors.isDark) 0.18f else 0.14f)
    val thumbCore = if (mikaColors.isDark) Color(0xFFE6ECF5) else Color.White
    val thumbBorder = if (enabled) (if (levelMb >= 0) accent else secondary) else onSurfaceVariant.copy(alpha = 0.4f)

    val range = (maxMb - minMb).coerceAtLeast(1)
    val norm by animateFloatAsState(
        targetValue = ((levelMb - minMb).toFloat() / range.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(70),
        label = "console_fader_$frequencyLabel"
    )
    val dbValue = levelMb / 100f
    val dbText = formatSignedDb(dbValue)

    val latestMinMb by rememberUpdatedState(minMb)
    val latestMaxMb by rememberUpdatedState(maxMb)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnLevelChange by rememberUpdatedState(onLevelChange)
    val latestOnReset by rememberUpdatedState(onResetBand)
    val latestOnActive by rememberUpdatedState(onActiveChange)
    var trackHeightPx by remember { mutableFloatStateOf(1f) }

    Column(
        modifier = modifier
            .widthIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isHighlighted && enabled) accent.copy(alpha = 0.08f) else Color.Transparent
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top dB readout pill
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = when {
                !enabled -> Color.Transparent
                abs(levelMb) < 50 -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                levelMb > 0 -> accent.copy(alpha = 0.18f)
                else -> secondary.copy(alpha = 0.18f)
            }
        ) {
            Text(
                text = dbText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                ),
                color = when {
                    !enabled -> onSurfaceVariant.copy(alpha = 0.55f)
                    levelMb > 0 -> accent
                    levelMb < 0 -> secondary
                    else -> onSurfaceVariant
                },
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        // Precision fader slot + tactile cap
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(168.dp)
                .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (latestEnabled) latestOnReset()
                        },
                        onTap = { pos ->
                            if (!latestEnabled) return@detectTapGestures
                            val frac = 1f - (pos.y / trackHeightPx).coerceIn(0f, 1f)
                            val raw = latestMinMb + (frac * (latestMaxMb - latestMinMb)).roundToInt()
                            val snapped = if (abs(raw) <= 75) 0 else raw.coerceIn(latestMinMb, latestMaxMb)
                            latestOnLevelChange(snapped)
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { start ->
                            if (!latestEnabled) return@detectVerticalDragGestures
                            latestOnActive(true)
                            val frac = 1f - (start.y / trackHeightPx).coerceIn(0f, 1f)
                            val raw = latestMinMb + (frac * (latestMaxMb - latestMinMb)).roundToInt()
                            val snapped = if (abs(raw) <= 75) 0 else raw.coerceIn(latestMinMb, latestMaxMb)
                            latestOnLevelChange(snapped)
                        },
                        onVerticalDrag = { change, _ ->
                            if (!latestEnabled) return@detectVerticalDragGestures
                            change.consume()
                            val frac = 1f - (change.position.y / trackHeightPx).coerceIn(0f, 1f)
                            val raw = latestMinMb + (frac * (latestMaxMb - latestMinMb)).roundToInt()
                            val snapped = if (abs(raw) <= 75) 0 else raw.coerceIn(latestMinMb, latestMaxMb)
                            latestOnLevelChange(snapped)
                        },
                        onDragEnd = { latestOnActive(false) },
                        onDragCancel = { latestOnActive(false) }
                    )
                }
                .semantics {
                    contentDescription = "$frequencyLabel equalizer band at $dbText decibels"
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val padV = 12.dp.toPx()
                val usableH = (size.height - padV * 2f).coerceAtLeast(1f)
                val slotW = 6.dp.toPx()
                val zeroNorm = ((0f - minMb) / range.toFloat()).coerceIn(0f, 1f)
                val zeroY = padV + (1f - zeroNorm) * usableH
                val knobY = padV + (1f - norm) * usableH

                // Calibration tick marks left & right of fader slot
                val tickSteps = 8
                for (i in 0..tickSteps) {
                    val ty = padV + (i.toFloat() / tickSteps) * usableH
                    val isCenter = i == tickSteps / 2
                    val tickLen = if (isCenter) 9.dp.toPx() else 5.dp.toPx()
                    val tColor = if (isCenter) thumbBorder.copy(alpha = 0.55f) else tickColor
                    drawLine(
                        color = tColor,
                        start = Offset(cx - slotW / 2f - 4.dp.toPx() - tickLen, ty),
                        end = Offset(cx - slotW / 2f - 4.dp.toPx(), ty),
                        strokeWidth = if (isCenter) 1.5.dp.toPx() else 1.dp.toPx()
                    )
                    drawLine(
                        color = tColor,
                        start = Offset(cx + slotW / 2f + 4.dp.toPx(), ty),
                        end = Offset(cx + slotW / 2f + 4.dp.toPx() + tickLen, ty),
                        strokeWidth = if (isCenter) 1.5.dp.toPx() else 1.dp.toPx()
                    )
                }

                // Recessed slot
                drawRoundRect(
                    color = slotColor,
                    topLeft = Offset(cx - slotW / 2f, padV),
                    size = Size(slotW, usableH),
                    cornerRadius = CornerRadius(slotW / 2f, slotW / 2f)
                )

                // Bipolar active gain/cut fill from 0 dB center
                val fillTop = minOf(zeroY, knobY)
                val fillH = abs(knobY - zeroY)
                if (fillH > 1f) {
                    drawRoundRect(
                        color = if (enabled) {
                            if (levelMb >= 0) accent else secondary
                        } else {
                            onSurfaceVariant.copy(alpha = 0.35f)
                        },
                        topLeft = Offset(cx - slotW / 2f, fillTop),
                        size = Size(slotW, fillH),
                        cornerRadius = CornerRadius(slotW / 2f, slotW / 2f)
                    )
                }

                // Brushed hardware fader cap
                val capW = 28.dp.toPx()
                val capH = 14.dp.toPx()
                drawRoundRect(
                    color = Color.Black.copy(alpha = if (mikaColors.isDark) 0.45f else 0.16f),
                    topLeft = Offset(cx - capW / 2f, knobY - capH / 2f + 2.dp.toPx()),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )
                drawRoundRect(
                    color = thumbCore,
                    topLeft = Offset(cx - capW / 2f, knobY - capH / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )
                drawRoundRect(
                    color = thumbBorder,
                    topLeft = Offset(cx - capW / 2f, knobY - capH / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                    style = Stroke(width = if (isHighlighted && enabled) 1.8.dp.toPx() else 1.2.dp.toPx())
                )
                // Tactile center groove line on fader cap
                drawLine(
                    color = thumbBorder,
                    start = Offset(cx - capW / 2f + 5.dp.toPx(), knobY),
                    end = Offset(cx + capW / 2f - 5.dp.toPx(), knobY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Bottom Hz label
        Text(
            text = frequencyLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isHighlighted && enabled) FontWeight.ExtraBold else FontWeight.SemiBold,
                fontSize = 11.sp
            ),
            color = if (isHighlighted && enabled) accent else onSurface,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun RotaryHardwareKnobCard(
    title: String,
    subtitle: String,
    value: Int,
    enabled: Boolean,
    accent: Color,
    secondary: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onValueChange: (Int) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mikaColors = LocalMikaColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val deckColor = if (mikaColors.isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
    }
    val dialSurface = if (mikaColors.isDark) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val trackColor = onSurface.copy(alpha = if (mikaColors.isDark) 0.14f else 0.1f)
    val percent = (value / 10).coerceIn(0, 100)
    val animatedFrac by animateFloatAsState(
        targetValue = (value / 1000f).coerceIn(0f, 1f),
        animationSpec = tween(90),
        label = "rotary_knob_$title"
    )

    val latestValue by rememberUpdatedState(value)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnReset by rememberUpdatedState(onReset)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = deckColor,
        border = BorderStroke(
            1.dp,
            if (enabled && value > 0) accent.copy(alpha = 0.35f) else mikaColors.glassBorder.copy(alpha = 0.72f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accent else onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Rotary Hardware Dial
            Box(
                modifier = Modifier
                    .size(108.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { if (latestEnabled) latestOnReset() },
                            onTap = {
                                if (!latestEnabled) return@detectTapGestures
                                val next = ((latestValue + 100).takeIf { it <= 1000 } ?: 0)
                                latestOnChange(next)
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            if (!latestEnabled) return@detectDragGestures
                            change.consume()
                            val delta = (-dragAmount.y + dragAmount.x) * 4.5f
                            val next = (latestValue + delta).roundToInt().coerceIn(0, 1000)
                            latestOnChange(next)
                        }
                    }
                    .semantics {
                        contentDescription = "$title knob at $percent percent. Drag to adjust or double-tap to reset."
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = size.minDimension / 2f - 6.dp.toPx()
                    val startAngle = 135f
                    val sweepTotal = 270f

                    // 19 radial calibration ticks
                    val ticks = 18
                    for (i in 0..ticks) {
                        val frac = i.toFloat() / ticks
                        val rad = ((startAngle + frac * sweepTotal) * PI / 180.0)
                        val isLit = enabled && frac <= animatedFrac + 0.01f
                        val innerTick = outerRadius - 3.dp.toPx()
                        val outerTick = outerRadius + 3.dp.toPx()
                        drawLine(
                            color = if (isLit) lerpColor(accent, secondary, frac) else trackColor,
                            start = Offset(
                                center.x + (cos(rad) * innerTick).toFloat(),
                                center.y + (sin(rad) * innerTick).toFloat()
                            ),
                            end = Offset(
                                center.x + (cos(rad) * outerTick).toFloat(),
                                center.y + (sin(rad) * outerTick).toFloat()
                            ),
                            strokeWidth = if (i % 6 == 0) 2.2.dp.toPx() else 1.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // Recessed arc track
                    val arcRadius = outerRadius - 10.dp.toPx()
                    val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                    val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                    drawArc(
                        color = trackColor,
                        startAngle = startAngle,
                        sweepAngle = sweepTotal,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    if (animatedFrac > 0.005f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = if (enabled) listOf(accent, secondary, accent) else listOf(trackColor, trackColor)
                            ),
                            startAngle = startAngle,
                            sweepAngle = sweepTotal * animatedFrac,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Physical dial cap
                    val capRadius = arcRadius - 9.dp.toPx()
                    drawCircle(
                        color = Color.Black.copy(alpha = if (mikaColors.isDark) 0.45f else 0.12f),
                        radius = capRadius,
                        center = Offset(center.x, center.y + 2.dp.toPx())
                    )
                    drawCircle(
                        color = dialSurface,
                        radius = capRadius,
                        center = center
                    )
                    drawCircle(
                        color = if (enabled && value > 0) accent.copy(alpha = 0.5f) else trackColor,
                        radius = capRadius,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx())
                    )

                    // Indicator dot on cap perimeter
                    val indicatorRad = ((startAngle + animatedFrac * sweepTotal) * PI / 180.0)
                    val dotDist = capRadius - 6.dp.toPx()
                    drawCircle(
                        color = if (enabled) accent else onSurfaceVariant.copy(alpha = 0.45f),
                        radius = 3.dp.toPx(),
                        center = Offset(
                            center.x + (cos(indicatorRad) * dotDist).toFloat(),
                            center.y + (sin(indicatorRad) * dotDist).toFloat()
                        )
                    )
                }

                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (enabled && value > 0) accent else onSurface
                )
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatSignedDb(db: Float): String {
    return when {
        abs(db) < 0.05f -> "0"
        db > 0f -> if (abs(db - db.roundToInt()) < 0.05f) "+${db.roundToInt()}" else String.format(Locale.US, "+%.1f", db)
        else -> if (abs(db - db.roundToInt()) < 0.05f) "${db.roundToInt()}" else String.format(Locale.US, "%.1f", db)
    }
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * t,
        green = start.green + (end.green - start.green) * t,
        blue = start.blue + (end.blue - start.blue) * t,
        alpha = start.alpha + (end.alpha - start.alpha) * t
    )
}
