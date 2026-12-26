package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LyricsAnimationEffect
import dev.sagor.mika.model.LyricsBaseStyle
import dev.sagor.mika.model.LyricsCustomizationConfig
import dev.sagor.mika.model.LyricsViewStyleConfig
import dev.sagor.mika.model.defaultLyricsEffectsFor
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon

internal fun LazyListScope.settingsLyricsCategoryItems(
    settings: AppSettings,
    accent: Color,
    activeHighlightKey: String?,
    onSetLyricsConfig: (LyricsCustomizationConfig) -> Unit
) {
    val config = settings.lyricsConfig

    item(key = "lyrics_overview_hero") {
        LyricsOverviewHeroCard(
            config = config,
            accent = accent
        )
    }

    item(key = "lyrics_simple_line_card") {
        SettingsSectionCard(
            title = "Simple line",
            highlighted = activeHighlightKey == "lyrics_simple_line"
        ) {
            LyricsSubsectionEditor(
                viewTitle = "Player Strip",
                icon = MikaIcons.MusicNote,
                description = "Single-line lyric ticker shown directly inside the player screen.",
                styleConfig = config.simpleLine,
                availableEffects = LyricsAnimationEffect.simpleLineEntries,
                accent = accent,
                isSimpleLine = true,
                tagPrefix = "lyrics_simple",
                onSelectBaseStyle = { style ->
                    onSetLyricsConfig(
                        config.copy(
                            simpleLine = config.simpleLine.withBaseStyle(style, isSimpleLine = true)
                        )
                    )
                },
                onToggleEffect = { effect, enabled ->
                    onSetLyricsConfig(
                        config.copy(
                            simpleLine = config.simpleLine.withToggledEffect(
                                effect = effect,
                                enabled = enabled,
                                isSimpleLine = true
                            )
                        )
                    )
                }
            )
        }
    }

    item(key = "lyrics_normal_view_card") {
        SettingsSectionCard(
            title = "Normal view",
            highlighted = activeHighlightKey == "lyrics_normal_view"
        ) {
            LyricsSubsectionEditor(
                viewTitle = "Embedded Panel",
                icon = MikaIcons.Lyrics,
                description = "Multi-line synced lyrics card inside the full player view.",
                styleConfig = config.normalView,
                availableEffects = LyricsAnimationEffect.fullViewEntries,
                accent = accent,
                isSimpleLine = false,
                tagPrefix = "lyrics_normal",
                onSelectBaseStyle = { style ->
                    onSetLyricsConfig(
                        config.copy(
                            normalView = config.normalView.withBaseStyle(style, isSimpleLine = false)
                        )
                    )
                },
                onToggleEffect = { effect, enabled ->
                    onSetLyricsConfig(
                        config.copy(
                            normalView = config.normalView.withToggledEffect(
                                effect = effect,
                                enabled = enabled,
                                isSimpleLine = false
                            )
                        )
                    )
                }
            )
        }
    }

    item(key = "lyrics_expanded_view_card") {
        SettingsSectionCard(
            title = "Expanded view",
            highlighted = activeHighlightKey == "lyrics_expanded_view"
        ) {
            LyricsSubsectionEditor(
                viewTitle = "Full-Screen Lyrics",
                icon = MikaIcons.Fullscreen,
                description = "Dedicated edge-to-edge karaoke and synced lyrics experience.",
                styleConfig = config.expandedView,
                availableEffects = LyricsAnimationEffect.fullViewEntries,
                accent = accent,
                isSimpleLine = false,
                tagPrefix = "lyrics_expanded",
                onSelectBaseStyle = { style ->
                    onSetLyricsConfig(
                        config.copy(
                            expandedView = config.expandedView.withBaseStyle(style, isSimpleLine = false)
                        )
                    )
                },
                onToggleEffect = { effect, enabled ->
                    onSetLyricsConfig(
                        config.copy(
                            expandedView = config.expandedView.withToggledEffect(
                                effect = effect,
                                enabled = enabled,
                                isSimpleLine = false
                            )
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun LyricsOverviewHeroCard(
    config: LyricsCustomizationConfig,
    accent: Color
) {
    val isDark = LocalMikaColors.current.isDark
    val secondary = MaterialTheme.colorScheme.secondary
    val heroShape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = if (isDark) 0.18f else 0.12f),
                        secondary.copy(alpha = if (isDark) 0.10f else 0.06f),
                        MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            )
            .border(
                width = 1.dp,
                color = accent.copy(alpha = if (isDark) 0.30f else 0.22f),
                shape = heroShape
            )
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.20f))
                        .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = MikaIcons.Lyrics,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(mikaScaledIcon(22.dp))
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Lyrics Motion & Style",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tune readability, glow, and animation independently for every lyrics view.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LyricsStatusPill(
                    label = "Simple",
                    value = config.simpleLine.baseStyle.label,
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                LyricsStatusPill(
                    label = "Normal",
                    value = config.normalView.baseStyle.label,
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                LyricsStatusPill(
                    label = "Expanded",
                    value = config.expandedView.baseStyle.label,
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun LyricsStatusPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.56f),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LyricsSubsectionEditor(
    viewTitle: String,
    icon: ImageVector,
    description: String,
    styleConfig: LyricsViewStyleConfig,
    availableEffects: List<LyricsAnimationEffect>,
    accent: Color,
    isSimpleLine: Boolean,
    tagPrefix: String,
    onSelectBaseStyle: (LyricsBaseStyle) -> Unit,
    onToggleEffect: (LyricsAnimationEffect, Boolean) -> Unit
) {
    val activeCount = styleConfig.enabledEffects.count { styleConfig.isEffectActive(it) }
    val defaultEffects = defaultLyricsEffectsFor(styleConfig.baseStyle, isSimpleLine)
    val isCustomized = styleConfig.enabledEffects != defaultEffects

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(mikaScaledIcon(16.dp))
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = viewTitle,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Visual mini-preview reflecting the selected base style and active effects
        LyricsStylePreviewStrip(
            styleConfig = styleConfig,
            accent = accent,
            isSimpleLine = isSimpleLine
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Base style",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = styleConfig.baseStyle.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LyricsBaseStyle.entries.forEach { style ->
                    val selected = styleConfig.baseStyle == style
                    val bgColor by animateColorAsState(
                        targetValue = if (selected) accent.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.44f),
                        animationSpec = tween(180),
                        label = "lyrics_base_bg"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (selected) accent
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        animationSpec = tween(180),
                        label = "lyrics_base_border"
                    )
                    Surface(
                        onClick = { onSelectBaseStyle(style) },
                        shape = RoundedCornerShape(12.dp),
                        color = bgColor,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = borderColor
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("${tagPrefix}_base_${style.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) accent
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                    )
                            )
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Text(
                text = styleConfig.baseStyle.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f)
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Animation effects",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                    ) {
                        Text(
                            text = "$activeCount/${availableEffects.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (activeCount > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                if (isCustomized) {
                    TextButton(
                        onClick = { onSelectBaseStyle(styleConfig.baseStyle) },
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent
                        )
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                availableEffects.chunked(2).forEach { rowEffects ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowEffects.forEach { effect ->
                            val active = styleConfig.isEffectActive(effect)
                            val chipShape = RoundedCornerShape(11.dp)
                            Surface(
                                onClick = { onToggleEffect(effect, !active) },
                                shape = chipShape,
                                color = if (active) {
                                    accent.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f)
                                },
                                border = BorderStroke(
                                    width = if (active) 1.25.dp else 0.9.dp,
                                    color = if (active) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("${tagPrefix}_effect_${effect.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (active) {
                                        Icon(
                                            imageVector = MikaIcons.Check,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
                                        )
                                    }
                                    Text(
                                        text = effect.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (rowEffects.size < 2) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsStylePreviewStrip(
    styleConfig: LyricsViewStyleConfig,
    accent: Color,
    isSimpleLine: Boolean
) {
    val isDark = LocalMikaColors.current.isDark
    val hasGlow = styleConfig.isEffectActive(LyricsAnimationEffect.GLOW)
    val hasTint = styleConfig.isEffectActive(LyricsAnimationEffect.ACCENT_TINT)
    val hasBlur = styleConfig.isEffectActive(LyricsAnimationEffect.DEPTH_BLUR)
    val hasFocal = styleConfig.isEffectActive(LyricsAnimationEffect.FOCAL_SCALE)
    val hasDots = styleConfig.isEffectActive(LyricsAnimationEffect.INTERLUDE_DOTS)
    val activeColor = if (hasTint) accent else MaterialTheme.colorScheme.onSurface

    val previewShape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(previewShape)
            .background(
                if (hasGlow) {
                    Brush.radialGradient(
                        listOf(
                            accent.copy(alpha = if (isDark) 0.24f else 0.14f),
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                        )
                    )
                } else {
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.68f),
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                        )
                    )
                }
            )
            .border(
                width = 0.85.dp,
                color = if (hasGlow) accent.copy(alpha = 0.34f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f),
                shape = previewShape
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isSimpleLine) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasTint || hasGlow) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
                Text(
                    text = "Dancing slowly through the night",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (hasFocal) 14.5.sp else 13.5.sp
                    ),
                    color = activeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Echoes fading in the breeze",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.alpha(if (hasBlur) 0.38f else 0.62f),
                    maxLines = 1
                )
                Text(
                    text = "Feel the melody take flight",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (hasFocal) 16.5.sp else 15.sp
                    ),
                    color = activeColor,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.alpha(if (hasBlur) 0.34f else 0.56f)
                ) {
                    Text(
                        text = "Underneath the neon sky",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (hasDots) {
                        Spacer(Modifier.width(2.dp))
                        repeat(3) { idx ->
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .alpha(0.4f + idx * 0.28f)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                        }
                    }
                }
            }
        }
    }
}
