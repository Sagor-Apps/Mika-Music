package dev.sagor.mika.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import dev.sagor.mika.ui.components.MikaSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import dev.sagor.mika.model.EqPreset
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.model.SoundControlSettings
import dev.sagor.mika.model.SoundEffectType
import dev.sagor.mika.ui.components.MikaIconTooltip
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSleekSlider
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownOption
import dev.sagor.mika.ui.screens.settings.components.SettingsDropdownRow
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.util.Formatters
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.round
import kotlin.math.roundToInt

private data class SoundControlPreset(
    val id: String,
    val label: String,
    val speed: Float,
    val pitchSemitones: Float,
    val resetsEffects: Boolean = false
)

private val soundControlPresets = listOf(
    SoundControlPreset("normal", "Normal", 1.00f, 0f, resetsEffects = true),
    SoundControlPreset("chill", "Chill", 0.90f, 0f),
    SoundControlPreset("slowed_deep", "Slowed + Deep", 0.82f, -2f),
    SoundControlPreset("daycore", "Daycore", 0.70f, -3f),
    SoundControlPreset("podcast", "Podcast", 1.25f, 0f),
    SoundControlPreset("nightcore", "Nightcore", 1.35f, 4f),
    SoundControlPreset("fast", "Fast", 1.50f, 0f),
    SoundControlPreset("turbo", "2x Turbo", 2.00f, 0f)
)

private val quickSpeedShortcuts = listOf(1.0f, 1.3f, 1.5f, 1.7f, 2.0f)

private enum class SoundControlTab(
    val title: String,
    val icon: ImageVector,
    val testTag: String
) {
    SPEED_PITCH("Speed & Pitch", MikaIcons.Speedometer, "sound_control_tab_speed_pitch"),
    EQUALIZER("Equalizer", MikaIcons.Equalizer, "sound_control_tab_equalizer"),
    EFFECTS_MIX("Effects & Mix", MikaIcons.AudioSquare, "sound_control_tab_effects")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SoundControlScreen(
    currentSpeed: Float,
    skipSilence: Boolean,
    soundControl: SoundControlSettings,
    equalizerState: EqualizerState,
    onUpdateSoundControl: (SoundControlSettings, Float?) -> Unit,
    onToggleSkipSilence: (Boolean) -> Unit,
    onEqToggle: (Boolean) -> Unit,
    onEqSelectPreset: (EqPreset) -> Unit,
    onEqBandChange: (Int, Int) -> Unit,
    onEqBassBoostChange: (Int) -> Unit,
    onEqVirtualizerChange: (Int) -> Unit,
    onEqReset: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val mikaColors = LocalMikaColors.current
    val accent = MaterialTheme.colorScheme.primary
    val secondary = mikaColors.accentSecondary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { SoundControlTab.entries.size })
    var eqCurveMode by remember { mutableStateOf(true) }

    fun round2(v: Float): Float = round(v * 100f) / 100f

    val chipBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (mikaColors.isDark) 0.55f else 0.70f
    )
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        labelColor = onSurface,
        iconColor = onSurfaceVariant,
        selectedContainerColor = accent.copy(alpha = if (mikaColors.isDark) 0.24f else 0.16f),
        selectedLabelColor = accent,
        selectedLeadingIconColor = accent
    )

    val activeEffectsCount = remember(soundControl, equalizerState) {
        SoundEffectType.entries.count { effect ->
            when (effect) {
                SoundEffectType.BASS_ENHANCER -> equalizerState.enabled && equalizerState.bassBoostStrength > 0
                SoundEffectType.VIRTUAL_SURROUND -> equalizerState.enabled && equalizerState.virtualizerStrength > 0
                SoundEffectType.REVERB -> soundControl.reverbEnabled
                SoundEffectType.EIGHT_D -> soundControl.eightDEnabled
                SoundEffectType.INSTRUMENTAL -> soundControl.instrumentalEnabled
                SoundEffectType.COMPRESSOR -> soundControl.compressorEnabled
                SoundEffectType.CROSSFEED -> soundControl.crossfeedEnabled
                SoundEffectType.ECHO -> soundControl.echoEnabled
                SoundEffectType.TUBE_WARMTH -> soundControl.tubeWarmthEnabled
                SoundEffectType.CHORUS -> soundControl.chorusEnabled
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("sound_control_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MikaScreenHeader(
                title = "Sound Control",
                onNavigationClick = onBack,
                actions = {
                    TextButton(
                        onClick = {
                            onUpdateSoundControl(SoundControlSettings(), 1.0f)
                            onToggleSkipSilence(false)
                            onEqReset()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = accent),
                        modifier = Modifier.testTag("sound_control_reset_all")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Refresh,
                            contentDescription = "Reset all sound controls",
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reset All", fontWeight = FontWeight.Bold, color = accent)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            // Enlarged Live DSP Preview Display
            val isAnyCustomDsp = abs(currentSpeed - 1.0f) > 0.01f ||
                abs(soundControl.pitchSemitones) > 0.01f ||
                equalizerState.enabled ||
                activeEffectsCount > 0 ||
                soundControl.loudnessEnhancerEnabled ||
                skipSilence ||
                soundControl.monoAudio
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    width = 1.2.dp,
                    color = if (isAnyCustomDsp) accent.copy(alpha = 0.45f) else chipBorderColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("sound_control_preview_display")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accent.copy(alpha = if (mikaColors.isDark) 0.22f else 0.13f),
                                    secondary.copy(alpha = if (mikaColors.isDark) 0.16f else 0.09f),
                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = 0.20f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MikaIcons.SoundControl,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Live Audio Preview",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = onSurface
                                )
                                Text(
                                    text = buildString {
                                        append("Vol ${soundControl.playerVolumePct.toInt()}%")
                                        if (soundControl.loudnessEnhancerEnabled) {
                                            append(" · PreAmp +${String.format(Locale.US, "%.1f", soundControl.preAmpDb)}dB")
                                        }
                                        if (soundControl.monoAudio) append(" · Mono")
                                        if (skipSilence) append(" · Skip Silence")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isAnyCustomDsp) accent.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                            border = BorderStroke(
                                1.dp,
                                if (isAnyCustomDsp) accent.copy(alpha = 0.55f) else chipBorderColor
                            )
                        ) {
                            Text(
                                text = if (isAnyCustomDsp) "DSP ACTIVE" else "FLAT",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isAnyCustomDsp) accent else onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryStatPill(
                            label = "Speed",
                            value = String.format(Locale.US, "%.2fx", currentSpeed),
                            highlighted = abs(currentSpeed - 1.0f) > 0.01f,
                            accent = accent,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatPill(
                            label = "Pitch",
                            value = String.format(Locale.US, "%+.1f st", soundControl.pitchSemitones),
                            highlighted = abs(soundControl.pitchSemitones) > 0.01f,
                            accent = accent,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatPill(
                            label = "EQ",
                            value = if (equalizerState.enabled) equalizerState.preset.label else "Off",
                            highlighted = equalizerState.enabled,
                            accent = accent,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatPill(
                            label = "FX",
                            value = if (activeEffectsCount > 0) "$activeEffectsCount On" else "Clean",
                            highlighted = activeEffectsCount > 0 || soundControl.loudnessEnhancerEnabled,
                            accent = accent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Segmented Tab Strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, chipBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SoundControlTab.entries.forEachIndexed { idx, tab ->
                        val selected = pagerState.currentPage == idx
                        val bg by animateColorAsState(
                            targetValue = if (selected) accent else Color.Transparent,
                            animationSpec = tween(180),
                            label = "sound_tab_bg"
                        )
                        val fg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else onSurfaceVariant,
                            animationSpec = tween(180),
                            label = "sound_tab_fg"
                        )
                        Surface(
                            onClick = {
                                coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag(tab.testTag)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.title,
                                    tint = fg,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = tab.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = fg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f)
            ) { page ->
                when (SoundControlTab.entries[page]) {
                    SoundControlTab.SPEED_PITCH -> SpeedAndPitchTab(
                        currentSpeed = currentSpeed,
                        skipSilence = skipSilence,
                        soundControl = soundControl,
                        equalizerState = equalizerState,
                        activeEffectsCount = activeEffectsCount,
                        accent = accent,
                        secondary = secondary,
                        chipBorderColor = chipBorderColor,
                        chipColors = chipColors,
                        round2 = ::round2,
                        onUpdateSoundControl = onUpdateSoundControl,
                        onToggleSkipSilence = onToggleSkipSilence,
                        onEqReset = onEqReset
                    )

                    SoundControlTab.EQUALIZER -> EqualizerTab(
                        equalizerState = equalizerState,
                        eqCurveMode = eqCurveMode,
                        onToggleCurveMode = { eqCurveMode = !eqCurveMode },
                        accent = accent,
                        secondary = secondary,
                        chipBorderColor = chipBorderColor,
                        chipColors = chipColors,
                        onEqToggle = onEqToggle,
                        onEqSelectPreset = onEqSelectPreset,
                        onEqBandChange = onEqBandChange,
                        onEqBassBoostChange = onEqBassBoostChange,
                        onEqVirtualizerChange = onEqVirtualizerChange,
                        onEqReset = onEqReset
                    )

                    SoundControlTab.EFFECTS_MIX -> EffectsAndMixTab(
                        soundControl = soundControl,
                        equalizerState = equalizerState,
                        activeEffectsCount = activeEffectsCount,
                        accent = accent,
                        secondary = secondary,
                        onUpdateSoundControl = onUpdateSoundControl,
                        onEqBassBoostChange = onEqBassBoostChange,
                        onEqVirtualizerChange = onEqVirtualizerChange
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedAndPitchTab(
    currentSpeed: Float,
    skipSilence: Boolean,
    soundControl: SoundControlSettings,
    equalizerState: EqualizerState,
    activeEffectsCount: Int,
    accent: Color,
    secondary: Color,
    chipBorderColor: Color,
    chipColors: androidx.compose.material3.SelectableChipColors,
    round2: (Float) -> Float,
    onUpdateSoundControl: (SoundControlSettings, Float?) -> Unit,
    onToggleSkipSilence: (Boolean) -> Unit,
    onEqReset: () -> Unit
) {
    val mikaColors = LocalMikaColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val roundedSpeed = round2(currentSpeed)
    val effectivePitchSemitones = if (soundControl.linkPitchToSpeed) {
        round2(12f * log2(currentSpeed.coerceIn(0.5f, 2.0f)))
    } else {
        round2(soundControl.pitchSemitones)
    }

    val miniInset = LocalMikaMiniPlayerBottomInset.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(bottom = 24.dp + miniInset),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sound Profiles / Presets (2 columns x 4 rows)
        SoundPanelCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(MikaIcons.SoundControl, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Speed & Pitch Profiles",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = onSurface
                        )
                    }
                    
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sound_control_presets_row")
                ) {
                    soundControlPresets.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { preset ->
                                val isSelected = abs(roundedSpeed - preset.speed) < 0.005f &&
                                    abs(effectivePitchSemitones - preset.pitchSemitones) < 0.05f &&
                                    (!preset.resetsEffects || (
                                        !equalizerState.enabled &&
                                            activeEffectsCount == 0 &&
                                            !soundControl.loudnessEnhancerEnabled &&
                                            !soundControl.monoAudio &&
                                            !skipSilence
                                        ))
                                Surface(
                                    onClick = {
                                        if (preset.resetsEffects) {
                                            onUpdateSoundControl(
                                                SoundControlSettings(playerVolumePct = soundControl.playerVolumePct),
                                                preset.speed
                                            )
                                            onToggleSkipSilence(false)
                                            onEqReset()
                                        } else {
                                            onUpdateSoundControl(
                                                soundControl.copy(
                                                    pitchSemitones = preset.pitchSemitones,
                                                    linkPitchToSpeed = false
                                                ),
                                                preset.speed
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        accent.copy(alpha = if (mikaColors.isDark) 0.24f else 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.4.dp else 1.dp,
                                        color = if (isSelected) accent.copy(alpha = 0.78f) else chipBorderColor
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("speed_preset_${preset.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) accent else onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = String.format(Locale.US, "%.2fx", preset.speed),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isSelected) accent else onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Speed Card
        SoundPanelCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Playback Speed",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = onSurface
                        )
                        Text(
                            text = String.format(Locale.US, "%.2fx", currentSpeed),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = soundControl.linkPitchToSpeed,
                            onClick = {
                                onUpdateSoundControl(
                                    soundControl.copy(linkPitchToSpeed = !soundControl.linkPitchToSpeed),
                                    currentSpeed
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = MikaIcons.Link,
                                    contentDescription = null,
                                    tint = if (soundControl.linkPitchToSpeed) accent else onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "Pitch",
                                    fontWeight = FontWeight.Bold,
                                    color = if (soundControl.linkPitchToSpeed) accent else onSurface
                                )
                            },
                            colors = chipColors,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = soundControl.linkPitchToSpeed,
                                borderColor = mikaColors.glassBorder,
                                selectedBorderColor = accent.copy(alpha = 0.65f)
                            )
                        )
                        MikaTooltipIconButton(
                            description = "Reset speed",
                            onClick = {
                                onUpdateSoundControl(soundControl.copy(linkPitchToSpeed = false), 1.0f)
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Refresh,
                                contentDescription = "Reset speed",
                                tint = onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NudgeCircleButton(icon = MikaIcons.ArrowLeft, label = "Decrease speed") {
                        val next = round2((currentSpeed - 0.05f).coerceIn(0.25f, 2.5f))
                        onUpdateSoundControl(soundControl, next)
                    }
                    MikaSleekSlider(
                        value = currentSpeed,
                        onValueChange = { onUpdateSoundControl(soundControl, round2(it.coerceIn(0.25f, 2.5f))) },
                        valueRange = 0.25f..2.5f,
                        accentColor = accent,
                        secondaryColor = secondary,
                        trackHeight = 6.dp,
                        thumbRadius = 8.dp,
                        modifier = Modifier.weight(1f)
                    )
                    NudgeCircleButton(icon = MikaIcons.ArrowRight, label = "Increase speed") {
                        val next = round2((currentSpeed + 0.05f).coerceIn(0.25f, 2.5f))
                        onUpdateSoundControl(soundControl, next)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 44.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("0.25x", style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                    Text("1.00x", style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                    Text("2.50x", style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                }
            }
        }

        // Pitch Card
        val is432Hz = abs(soundControl.pitchSemitones - (-0.3177f)) < 0.02f
        SoundPanelCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pitch (Semitones)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = onSurface
                        )
                        Text(
                            text = String.format(Locale.US, "%+.2f st", soundControl.pitchSemitones),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = is432Hz,
                            onClick = {
                                val nextPitch = if (is432Hz) 0f else -0.3177f
                                onUpdateSoundControl(
                                    soundControl.copy(pitchSemitones = nextPitch, linkPitchToSpeed = false),
                                    null
                                )
                            },
                            label = {
                                Text(
                                    text = "432Hz",
                                    fontWeight = FontWeight.Bold,
                                    color = if (is432Hz) accent else onSurface
                                )
                            },
                            colors = chipColors,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = is432Hz,
                                borderColor = mikaColors.glassBorder,
                                selectedBorderColor = accent.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier.testTag("sound_control_432hz")
                        )
                        MikaTooltipIconButton(
                            description = "Reset pitch",
                            onClick = {
                                onUpdateSoundControl(soundControl.copy(pitchSemitones = 0f), null)
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = MikaIcons.Refresh,
                                contentDescription = "Reset pitch",
                                tint = onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NudgeCircleButton(icon = MikaIcons.ArrowLeft, label = "Lower pitch") {
                        val next = (soundControl.pitchSemitones - 0.5f).coerceIn(-12f, 12f)
                        onUpdateSoundControl(soundControl.copy(pitchSemitones = next, linkPitchToSpeed = false), null)
                    }
                    MikaSleekSlider(
                        value = soundControl.pitchSemitones,
                        onValueChange = {
                            onUpdateSoundControl(
                                soundControl.copy(pitchSemitones = round2(it), linkPitchToSpeed = false),
                                null
                            )
                        },
                        valueRange = -12f..12f,
                        accentColor = accent,
                        secondaryColor = secondary,
                        trackHeight = 6.dp,
                        thumbRadius = 8.dp,
                        modifier = Modifier.weight(1f)
                    )
                    NudgeCircleButton(icon = MikaIcons.ArrowRight, label = "Raise pitch") {
                        val next = (soundControl.pitchSemitones + 0.5f).coerceIn(-12f, 12f)
                        onUpdateSoundControl(soundControl.copy(pitchSemitones = next, linkPitchToSpeed = false), null)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 44.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("-12 st", style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                    Text("0 st", style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                    Text("+12 st", style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                }
            }
        }

        // 5 Equal-Width Quick Speed Shortcut Chips (1.0x, 1.3x, 1.5x, 1.7x, 2.0x)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sound_control_speed_shortcuts_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickSpeedShortcuts.forEach { spd ->
                val isChipActive = abs(roundedSpeed - spd) < 0.005f
                Surface(
                    onClick = { onUpdateSoundControl(soundControl, spd) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isChipActive) accent else Color.Transparent,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isChipActive) accent else chipBorderColor
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("speed_shortcut_${String.format(Locale.US, "%.1f", spd)}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = String.format(Locale.US, "%.1fx", spd),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isChipActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (isChipActive) Color.White else onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Skip Silence Card
        SoundPanelCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleSkipSilence(!skipSilence) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background((if (skipSilence) accent else onSurfaceVariant).copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = MikaIcons.ForwardSkip,
                            contentDescription = null,
                            tint = if (skipSilence) accent else onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Skip Silence",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = onSurface
                        )
                        Text(
                            text = "Automatically jump past quiet gaps and dead air",
                            style = MaterialTheme.typography.bodySmall,
                            color = onSurfaceVariant
                        )
                    }
                }
                MikaSwitch(
                    checked = skipSilence,
                    onCheckedChange = onToggleSkipSilence,
                    modifier = Modifier.testTag("sound_control_skip_silence")
                )
            }
        }
    }
}

@Composable
private fun EqualizerTab(
    equalizerState: EqualizerState,
    eqCurveMode: Boolean,
    onToggleCurveMode: () -> Unit,
    accent: Color,
    secondary: Color,
    chipBorderColor: Color,
    chipColors: androidx.compose.material3.SelectableChipColors,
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(bottom = 24.dp + miniInset),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Master Equalizer Header, Visualizer & Preset Dropdown
        val eqStatusBg by animateColorAsState(
            targetValue = (if (equalizerState.enabled) accent else onSurfaceVariant).copy(alpha = 0.14f),
            animationSpec = tween(220),
            label = "master_eq_icon_bg"
        )
        val eqStatusTint by animateColorAsState(
            targetValue = if (equalizerState.enabled) accent else onSurfaceVariant,
            animationSpec = tween(220),
            label = "master_eq_icon_tint"
        )
        SoundPanelCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(eqStatusBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = MikaIcons.Equalizer,
                                contentDescription = null,
                                tint = eqStatusTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Master Equalizer",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = (if (equalizerState.enabled) Color(0xFF10B981) else onSurfaceVariant).copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(if (equalizerState.enabled) Color(0xFF10B981) else onSurfaceVariant)
                                        )
                                        Text(
                                            text = if (equalizerState.enabled) "ACTIVE" else "BYPASS",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (equalizerState.enabled) Color(0xFF10B981) else onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (equalizerState.enabled) {
                                    "${equalizerState.preset.label} · ${if (equalizerState.isSupported) "Hardware DSP" else "Software DSP"}"
                                } else {
                                    "Audio processing bypassed"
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onEqReset,
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, mikaColors.glassBorder),
                            modifier = Modifier.testTag("sound_control_eq_reset_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Refresh,
                                    contentDescription = "Reset equalizer",
                                    tint = onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelSmall,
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

                // Framed Response-Curve Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, if (equalizerState.enabled) accent.copy(alpha = 0.25f) else mikaColors.glassBorder.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EqFullVisualizerGraph(
                        bandLevelsMb = equalizerState.bandLevelsMb,
                        bandFrequenciesHz = equalizerState.bandFrequenciesHz,
                        minMb = equalizerState.minBandLevelMb,
                        maxMb = equalizerState.maxBandLevelMb,
                        curveMode = eqCurveMode,
                        enabled = equalizerState.enabled,
                        accent = accent,
                        secondary = secondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(192.dp)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("sound_control_eq_preview")
                    )
                }

                // Segmented Curve | Bars pill selector + quick preset chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, mikaColors.glassBorder.copy(alpha = 0.7f))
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
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) accent else Color.Transparent
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "${equalizerState.bandLevelsMb.size}-band · ${(equalizerState.minBandLevelMb / 100)} to +${(equalizerState.maxBandLevelMb / 100)} dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVariant
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(EqPreset.entries, key = { it.name }) { preset ->
                        val selected = equalizerState.preset == preset
                        Surface(
                            onClick = { onEqSelectPreset(preset) },
                            shape = RoundedCornerShape(50),
                            color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) accent.copy(alpha = 0.75f) else mikaColors.glassBorder.copy(alpha = 0.65f)
                            )
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) accent else onSurface,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                SettingsDropdownRow(
                    title = "Equalizer Preset",
                    selectedValue = equalizerState.preset,
                    options = EqPreset.entries.map { preset ->
                        SettingsDropdownOption(
                            value = preset,
                            label = preset.label,
                            icon = MikaIcons.Equalizer,
                            testTag = "sound_control_eq_preset_${preset.name.lowercase()}"
                        )
                    },
                    onSelect = onEqSelectPreset,
                    leadingIcon = MikaIcons.MagicPen,
                    rowTestTag = "sound_control_eq_preset_dropdown",
                    popupTestTag = "sound_control_eq_preset_popup"
                )
            }
        }

        // Frequency Bands — Side-by-Side Vertical Faders
        SoundPanelCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Frequency Bands",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = onSurface
                    )
                    Text(
                        text = "${Formatters.formatFrequencyHz(equalizerState.minBandLevelMb / 100)}".let {
                            if (equalizerState.enabled) "Drag faders · 0 dB center" else "Bypassed"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (equalizerState.enabled) accent else onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                        alpha = if (mikaColors.isDark) 0.55f else 0.72f
                    ),
                    border = BorderStroke(1.dp, mikaColors.glassBorder.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sound_control_frequency_bands")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        equalizerState.bandLevelsMb.forEachIndexed { idx, lvl ->
                            val hz = equalizerState.bandFrequenciesHz.getOrElse(idx) { 1000 }
                            SoundControlVerticalBandFader(
                                frequencyLabel = Formatters.formatFrequencyHz(hz),
                                levelMb = lvl,
                                minMb = equalizerState.minBandLevelMb,
                                maxMb = equalizerState.maxBandLevelMb,
                                enabled = equalizerState.enabled,
                                accent = accent,
                                secondary = secondary,
                                onLevelChange = { onEqBandChange(idx, it) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sound_control_eq_fader_$idx")
                            )
                        }
                    }
                }
            }
        }

        // Hardware Bass Boost & Virtualizer
        SoundPanelCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Spatial & Low-End Engine",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = onSurface
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(MikaIcons.Sound, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            Text("Bass Boost", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = "${(equalizerState.bassBoostStrength / 10)}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    MikaSleekSlider(
                        value = equalizerState.bassBoostStrength.toFloat(),
                        onValueChange = { onEqBassBoostChange(it.toInt().coerceIn(0, 1000)) },
                        valueRange = 0f..1000f,
                        accentColor = accent,
                        secondaryColor = secondary,
                        trackHeight = 6.dp,
                        thumbRadius = 8.dp
                    )
                }

                HorizontalDivider(color = mikaColors.glassBorder)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(MikaIcons.Radar, contentDescription = null, tint = secondary, modifier = Modifier.size(18.dp))
                            Text("Virtualizer Surround", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = "${(equalizerState.virtualizerStrength / 10)}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = secondary
                        )
                    }
                    MikaSleekSlider(
                        value = equalizerState.virtualizerStrength.toFloat(),
                        onValueChange = { onEqVirtualizerChange(it.toInt().coerceIn(0, 1000)) },
                        valueRange = 0f..1000f,
                        accentColor = secondary,
                        secondaryColor = accent,
                        trackHeight = 6.dp,
                        thumbRadius = 8.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun EffectsAndMixTab(
    soundControl: SoundControlSettings,
    equalizerState: EqualizerState,
    activeEffectsCount: Int,
    accent: Color,
    secondary: Color,
    onUpdateSoundControl: (SoundControlSettings, Float?) -> Unit,
    onEqBassBoostChange: (Int) -> Unit,
    onEqVirtualizerChange: (Int) -> Unit
) {
    val mikaColors = LocalMikaColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    val miniInset = LocalMikaMiniPlayerBottomInset.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(bottom = 24.dp + miniInset),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Output Stage: Volume, PreAmp & Mono
        SoundPanelCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Output & Gain Stage",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = onSurface
                )

                // Player Volume
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (soundControl.playerVolumePct <= 1f) MikaIcons.VolumeMute else MikaIcons.VolumeHigh,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Player Volume",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = onSurface
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${soundControl.playerVolumePct.toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            MikaTooltipIconButton(
                                description = "Reset volume",
                                onClick = { onUpdateSoundControl(soundControl.copy(playerVolumePct = 100f), null) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Refresh,
                                    contentDescription = "Reset volume",
                                    tint = onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    MikaSleekSlider(
                        value = soundControl.playerVolumePct,
                        onValueChange = { onUpdateSoundControl(soundControl.copy(playerVolumePct = it.coerceIn(0f, 100f)), null) },
                        valueRange = 0f..100f,
                        accentColor = accent,
                        secondaryColor = secondary,
                        trackHeight = 6.dp,
                        thumbRadius = 8.dp
                    )
                }

                HorizontalDivider(color = mikaColors.glassBorder)

                // Loudness Enhancer
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Loudness Enhancer (PreAmp)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = onSurface
                            )
                            Text(
                                text = String.format(Locale.US, "+%.1f dB gain boost", soundControl.preAmpDb),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (soundControl.loudnessEnhancerEnabled) accent else onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MikaTooltipIconButton(
                                description = "Reset preamp",
                                onClick = {
                                    onUpdateSoundControl(
                                        soundControl.copy(loudnessEnhancerEnabled = false, preAmpDb = 0f),
                                        null
                                    )
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Refresh,
                                    contentDescription = "Reset preamp",
                                    tint = onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            MikaSwitch(
                                checked = soundControl.loudnessEnhancerEnabled,
                                onCheckedChange = {
                                    val defaultDb = if (it && soundControl.preAmpDb < 0.2f) 3.5f else soundControl.preAmpDb
                                    onUpdateSoundControl(
                                        soundControl.copy(loudnessEnhancerEnabled = it, preAmpDb = defaultDb),
                                        null
                                    )
                                }
                            )
                        }
                    }
                    MikaSleekSlider(
                        value = soundControl.preAmpDb,
                        onValueChange = {
                            onUpdateSoundControl(
                                soundControl.copy(loudnessEnhancerEnabled = true, preAmpDb = it.coerceIn(0f, 15f)),
                                null
                            )
                        },
                        valueRange = 0f..15f,
                        accentColor = accent,
                        secondaryColor = secondary,
                        trackHeight = 6.dp,
                        thumbRadius = 8.dp
                    )
                }

                HorizontalDivider(color = mikaColors.glassBorder)

                // Mono Audio
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mono Audio Downmix",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = onSurface
                        )
                        Text(
                            text = "Merge left and right channels into a centered feed",
                            style = MaterialTheme.typography.bodySmall,
                            color = onSurfaceVariant
                        )
                    }
                    MikaSwitch(
                        checked = soundControl.monoAudio,
                        onCheckedChange = { onUpdateSoundControl(soundControl.copy(monoAudio = it), null) }
                    )
                }
            }
        }

        // DSP Sound Effects Grid
        SoundPanelCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(MikaIcons.AudioSquare, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                        Column {
                            Text(
                                text = "DSP Effects Matrix",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = onSurface
                            )
                            Text(
                                text = if (activeEffectsCount == 0) "No DSP modules active" else "$activeEffectsCount active modules",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (activeEffectsCount > 0) accent else onSurfaceVariant
                            )
                        }
                    }
                    if (activeEffectsCount > 0) {
                        TextButton(
                            onClick = {
                                onEqBassBoostChange(0)
                                onEqVirtualizerChange(0)
                                onUpdateSoundControl(
                                    soundControl.copy(
                                        reverbEnabled = false,
                                        eightDEnabled = false,
                                        instrumentalEnabled = false,
                                        compressorEnabled = false,
                                        crossfeedEnabled = false,
                                        echoEnabled = false,
                                        tubeWarmthEnabled = false,
                                        chorusEnabled = false
                                    ),
                                    null
                                )
                            }
                        ) {
                            Text("Clear FX", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = mikaColors.glassBorder)

                SoundEffectType.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { effect ->
                            val isActive = when (effect) {
                                SoundEffectType.BASS_ENHANCER -> equalizerState.enabled && equalizerState.bassBoostStrength > 0
                                SoundEffectType.VIRTUAL_SURROUND -> equalizerState.enabled && equalizerState.virtualizerStrength > 0
                                SoundEffectType.REVERB -> soundControl.reverbEnabled
                                SoundEffectType.EIGHT_D -> soundControl.eightDEnabled
                                SoundEffectType.INSTRUMENTAL -> soundControl.instrumentalEnabled
                                SoundEffectType.COMPRESSOR -> soundControl.compressorEnabled
                                SoundEffectType.CROSSFEED -> soundControl.crossfeedEnabled
                                SoundEffectType.ECHO -> soundControl.echoEnabled
                                SoundEffectType.TUBE_WARMTH -> soundControl.tubeWarmthEnabled
                                SoundEffectType.CHORUS -> soundControl.chorusEnabled
                            }
                            val (effectIcon, effectDesc) = when (effect) {
                                SoundEffectType.BASS_ENHANCER -> MikaIcons.Sound to "Deep sub punch"
                                SoundEffectType.VIRTUAL_SURROUND -> MikaIcons.Radar to "Wide 3D stage"
                                SoundEffectType.REVERB -> MikaIcons.Waveform to "Hall acoustic space"
                                SoundEffectType.EIGHT_D -> MikaIcons.Headphone to "Orbiting spatial pan"
                                SoundEffectType.INSTRUMENTAL -> MikaIcons.MusicNote to "Center vocal attenuate"
                                SoundEffectType.COMPRESSOR -> MikaIcons.SliderHorizontal to "Dynamic leveler"
                                SoundEffectType.CROSSFEED -> MikaIcons.Link to "Natural ear blend"
                                SoundEffectType.ECHO -> MikaIcons.Repeat to "Timed tap delay"
                                SoundEffectType.TUBE_WARMTH -> MikaIcons.MagicPen to "Warm harmonic saturation"
                                SoundEffectType.CHORUS -> MikaIcons.Equalizer to "Detuned stereo shimmer"
                            }
                            Surface(
                                onClick = {
                                    when (effect) {
                                        SoundEffectType.BASS_ENHANCER -> onEqBassBoostChange(if (isActive) 0 else 650)
                                        SoundEffectType.VIRTUAL_SURROUND -> onEqVirtualizerChange(if (isActive) 0 else 650)
                                        SoundEffectType.REVERB -> onUpdateSoundControl(soundControl.copy(reverbEnabled = !isActive), null)
                                        SoundEffectType.EIGHT_D -> onUpdateSoundControl(soundControl.copy(eightDEnabled = !isActive), null)
                                        SoundEffectType.INSTRUMENTAL -> onUpdateSoundControl(soundControl.copy(instrumentalEnabled = !isActive), null)
                                        SoundEffectType.COMPRESSOR -> onUpdateSoundControl(soundControl.copy(compressorEnabled = !isActive), null)
                                        SoundEffectType.CROSSFEED -> onUpdateSoundControl(soundControl.copy(crossfeedEnabled = !isActive), null)
                                        SoundEffectType.ECHO -> onUpdateSoundControl(soundControl.copy(echoEnabled = !isActive), null)
                                        SoundEffectType.TUBE_WARMTH -> onUpdateSoundControl(soundControl.copy(tubeWarmthEnabled = !isActive), null)
                                        SoundEffectType.CHORUS -> onUpdateSoundControl(soundControl.copy(chorusEnabled = !isActive), null)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isActive) {
                                    accent.copy(alpha = 0.20f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
                                },
                                contentColor = if (isActive) accent else onSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isActive) accent.copy(alpha = 0.68f) else mikaColors.glassBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sound_effect_${effect.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Icon(
                                            imageVector = effectIcon,
                                            contentDescription = null,
                                            tint = if (isActive) accent else onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isActive) accent else onSurfaceVariant.copy(alpha = 0.4f)
                                                )
                                        )
                                    }
                                    Text(
                                        text = effect.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isActive) accent else onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = effectDesc,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryStatPill(
    label: String,
    value: String,
    highlighted: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val mikaColors = LocalMikaColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) {
            accent.copy(alpha = if (mikaColors.isDark) 0.18f else 0.12f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = if (mikaColors.isDark) 0.45f else 0.72f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) accent.copy(alpha = 0.55f) else mikaColors.glassBorder
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlighted) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SoundPanelCard(content: @Composable () -> Unit) {
    val mikaColors = LocalMikaColors.current
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (mikaColors.isDark) 0.42f else 0.55f)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (mikaColors.isDark) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
private fun NudgeCircleButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val mikaColors = LocalMikaColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (mikaColors.isDark) 0.55f else 0.65f)
    MikaIconTooltip(description = label) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = onSurface,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = onSurface,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EqFullVisualizerGraph(
    bandLevelsMb: List<Int>,
    bandFrequenciesHz: List<Int>,
    minMb: Int,
    maxMb: Int,
    curveMode: Boolean,
    enabled: Boolean,
    accent: Color,
    secondary: Color,
    modifier: Modifier = Modifier
) {
    val mikaColors = LocalMikaColors.current
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.90f)
                    )
                )
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = String.format(Locale.US, "%+.0f dB", maxMb / 100f),
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVariant
            )
            Text(
                text = "0 dB",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (enabled) accent else onSurfaceVariant
            )
            Text(
                text = String.format(Locale.US, "%+.0f dB", minMb / 100f),
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVariant
            )
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val count = bandLevelsMb.size.coerceAtLeast(1)
            val range = (maxMb - minMb).coerceAtLeast(1).toFloat()
            val col = if (enabled) accent else Color.Gray.copy(alpha = 0.55f)
            val col2 = if (enabled) secondary else Color.Gray.copy(alpha = 0.40f)
            val midY = size.height / 2f
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))

            // Vertical band grid lines
            if (count > 1) {
                for (idx in 0 until count) {
                    val x = (idx.toFloat() / (count - 1)) * size.width
                    drawLine(
                        color = mikaColors.glassBorder.copy(alpha = 0.30f),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }
            }

            // Horizontal dB reference lines (+half, 0dB, -half)
            listOf(size.height * 0.14f, midY, size.height * 0.86f).forEachIndexed { lineIdx, yPos ->
                drawLine(
                    color = mikaColors.glassBorder.copy(alpha = if (lineIdx == 1) 0.90f else 0.45f),
                    start = Offset(0f, yPos),
                    end = Offset(size.width, yPos),
                    strokeWidth = if (lineIdx == 1) 1.4.dp.toPx() else 0.8.dp.toPx(),
                    pathEffect = if (lineIdx == 1) null else dashEffect
                )
            }

            if (curveMode) {
                val pts = bandLevelsMb.mapIndexed { idx, lvl ->
                    val x = if (count == 1) size.width / 2f else (idx.toFloat() / (count - 1)) * size.width
                    val norm = ((lvl - minMb) / range).coerceIn(0f, 1f)
                    val y = size.height * (1f - norm)
                    Offset(x, y)
                }
                val strokePath = Path()
                val fillPath = Path()
                pts.forEachIndexed { idx, pt ->
                    if (idx == 0) {
                        strokePath.moveTo(pt.x, pt.y)
                        fillPath.moveTo(pt.x, size.height)
                        fillPath.lineTo(pt.x, pt.y)
                    } else {
                        val prev = pts[idx - 1]
                        val cx = (prev.x + pt.x) / 2f
                        strokePath.cubicTo(cx, prev.y, cx, pt.y, pt.x, pt.y)
                        fillPath.cubicTo(cx, prev.y, cx, pt.y, pt.x, pt.y)
                    }
                }
                if (pts.isNotEmpty()) {
                    fillPath.lineTo(pts.last().x, size.height)
                    fillPath.close()
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(col.copy(alpha = 0.34f), col2.copy(alpha = 0.12f), Color.Transparent)
                        )
                    )
                }
                // Subtle glow stroke underneath main response curve
                drawPath(
                    path = strokePath,
                    brush = Brush.horizontalGradient(listOf(col.copy(alpha = 0.24f), col2.copy(alpha = 0.24f))),
                    style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = strokePath,
                    brush = Brush.horizontalGradient(listOf(col, col2)),
                    style = Stroke(width = 3.6.dp.toPx(), cap = StrokeCap.Round)
                )
                pts.forEach { pt ->
                    drawCircle(color = col.copy(alpha = 0.28f), radius = 9.dp.toPx(), center = pt)
                    drawCircle(color = Color.White, radius = 6.dp.toPx(), center = pt)
                    drawCircle(color = col, radius = 4.2.dp.toPx(), center = pt)
                }
            } else {
                val slot = size.width / count
                val barW = (slot * 0.48f).coerceIn(10.dp.toPx(), 28.dp.toPx())
                bandLevelsMb.forEachIndexed { idx, lvl ->
                    val norm = ((lvl - minMb) / range).coerceIn(0f, 1f)
                    val y = size.height * (1f - norm)
                    val top = minOf(y, midY)
                    val h = abs(y - midY).coerceAtLeast(5.dp.toPx())
                    val x = idx * slot + (slot - barW) / 2f
                    // Background track rail
                    drawRoundRect(
                        color = mikaColors.glassBorder.copy(alpha = 0.24f),
                        topLeft = Offset(x, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(col, col2)),
                        topLeft = Offset(x, top),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 4.dp.toPx(),
                        center = Offset(x + barW / 2f, y)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            bandFrequenciesHz.forEach { hz ->
                Text(
                    text = Formatters.formatFrequencyHz(hz),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SoundControlVerticalBandFader(
    frequencyLabel: String,
    levelMb: Int,
    minMb: Int,
    maxMb: Int,
    enabled: Boolean,
    accent: Color,
    secondary: Color,
    onLevelChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val range = (maxMb - minMb).coerceAtLeast(1).toFloat()
    val fraction = ((levelMb - minMb) / range).coerceIn(0f, 1f)
    val trackBg = onSurface.copy(alpha = 0.14f)
    val activeColor by animateColorAsState(
        targetValue = if (enabled) accent else onSurfaceVariant.copy(alpha = 0.65f),
        animationSpec = tween(180),
        label = "eq_fader_color"
    )
    val activeSecondary by animateColorAsState(
        targetValue = if (enabled) secondary else onSurfaceVariant.copy(alpha = 0.45f),
        animationSpec = tween(180),
        label = "eq_fader_secondary_color"
    )
    var isDragging by remember { mutableStateOf(false) }
    var trackHeightPx by remember { mutableFloatStateOf(1f) }
    val latestOnLevelChange by rememberUpdatedState(onLevelChange)

    fun valueFromY(y: Float): Int {
        val norm = (1f - (y / trackHeightPx.coerceAtLeast(1f))).coerceIn(0f, 1f)
        return (minMb + norm * range).roundToInt().coerceIn(minMb, maxMb)
    }

    val dbValue = levelMb / 100f
    val dbLabel = if (abs(dbValue) < 0.05f) {
        "0dB"
    } else if (abs(dbValue - dbValue.roundToInt()) < 0.05f) {
        String.format(Locale.US, "%+.0fdB", dbValue)
    } else {
        String.format(Locale.US, "%+.1fdB", dbValue)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = when {
                isDragging -> activeColor.copy(alpha = 0.22f)
                enabled && levelMb != 0 -> activeColor.copy(alpha = 0.12f)
                else -> Color.Transparent
            }
        ) {
            Text(
                text = dbLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isDragging || (enabled && levelMb != 0)) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isDragging || (enabled && levelMb != 0)) activeColor else onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(166.dp)
                .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(minMb, maxMb) {
                    detectTapGestures { offset ->
                        latestOnLevelChange(valueFromY(offset.y))
                    }
                }
                .pointerInput(minMb, maxMb) {
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            latestOnLevelChange(valueFromY(startOffset.y))
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            latestOnLevelChange(valueFromY(change.position.y))
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackW = 6.dp.toPx()
                val centerX = size.width / 2f
                val pad = 10.dp.toPx()
                val usableH = (size.height - pad * 2).coerceAtLeast(1f)
                val zeroY = pad + usableH * 0.5f
                val thumbY = pad + usableH * (1f - fraction)

                // Background rail
                drawRoundRect(
                    color = trackBg,
                    topLeft = Offset(centerX - trackW / 2f, pad),
                    size = Size(trackW, usableH),
                    cornerRadius = CornerRadius(trackW / 2f, trackW / 2f)
                )

                // 0 dB center tick line
                drawLine(
                    color = onSurface.copy(alpha = 0.28f),
                    start = Offset(centerX - 11.dp.toPx(), zeroY),
                    end = Offset(centerX + 11.dp.toPx(), zeroY),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Active gain/cut fill from 0 dB center
                val fillTop = minOf(thumbY, zeroY)
                val fillHeight = abs(zeroY - thumbY).coerceAtLeast(2.dp.toPx())
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(activeColor, activeSecondary)),
                    topLeft = Offset(centerX - trackW / 2f, fillTop),
                    size = Size(trackW, fillHeight),
                    cornerRadius = CornerRadius(trackW / 2f, trackW / 2f)
                )

                // Thumb halo & knob
                val thumbRadius = if (isDragging) 9.5.dp.toPx() else 8.dp.toPx()
                if (isDragging) {
                    drawCircle(
                        color = activeColor.copy(alpha = 0.24f),
                        radius = 15.dp.toPx(),
                        center = Offset(centerX, thumbY)
                    )
                }
                drawCircle(
                    color = Color.White,
                    radius = thumbRadius,
                    center = Offset(centerX, thumbY)
                )
                drawCircle(
                    color = activeColor,
                    radius = thumbRadius * 0.62f,
                    center = Offset(centerX, thumbY)
                )
            }
        }

        Text(
            text = frequencyLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}
