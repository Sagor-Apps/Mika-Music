package dev.sagor.mika.ui.screens.settings.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LyricsAnimationEffect
import dev.sagor.mika.model.LyricsBaseStyle
import dev.sagor.mika.model.LyricsCustomizationConfig
import dev.sagor.mika.model.LyricsViewStyleConfig
import dev.sagor.mika.ui.screens.settings.SettingsSectionCard

internal fun LazyListScope.settingsLyricsCategoryItems(
    settings: AppSettings,
    accent: Color,
    activeHighlightKey: String?,
    onSetLyricsConfig: (LyricsCustomizationConfig) -> Unit
) {
    val config = settings.lyricsConfig

    item {
        SettingsSectionCard(
            title = "Simple line",
            highlighted = activeHighlightKey == "lyrics_simple_line"
        ) {
            LyricsSubsectionEditor(
                description = "Single-line lyric strip shown inside the player screen.",
                styleConfig = config.simpleLine,
                availableEffects = LyricsAnimationEffect.simpleLineEntries,
                accent = accent,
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

    item {
        SettingsSectionCard(
            title = "Normal view",
            highlighted = activeHighlightKey == "lyrics_normal_view"
        ) {
            LyricsSubsectionEditor(
                description = "Embedded multi-line lyrics panel inside the full player.",
                styleConfig = config.normalView,
                availableEffects = LyricsAnimationEffect.fullViewEntries,
                accent = accent,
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

    item {
        SettingsSectionCard(
            title = "Expanded view",
            highlighted = activeHighlightKey == "lyrics_expanded_view"
        ) {
            LyricsSubsectionEditor(
                description = "Dedicated full-screen synced lyrics view.",
                styleConfig = config.expandedView,
                availableEffects = LyricsAnimationEffect.fullViewEntries,
                accent = accent,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LyricsSubsectionEditor(
    description: String,
    styleConfig: LyricsViewStyleConfig,
    availableEffects: List<LyricsAnimationEffect>,
    accent: Color,
    tagPrefix: String,
    onSelectBaseStyle: (LyricsBaseStyle) -> Unit,
    onToggleEffect: (LyricsAnimationEffect, Boolean) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                Text(
                    text = styleConfig.baseStyle.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LyricsBaseStyle.entries.forEach { style ->
                    val selected = styleConfig.baseStyle == style
                    Surface(
                        onClick = { onSelectBaseStyle(style) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) {
                            accent.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("${tagPrefix}_base_${style.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Text(
                text = styleConfig.baseStyle.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Animation effects",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${styleConfig.enabledEffects.count { styleConfig.isEffectActive(it) }}/${availableEffects.size} active",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                availableEffects.forEach { effect ->
                    val active = styleConfig.isEffectActive(effect)
                    FilterChip(
                        selected = active,
                        onClick = { onToggleEffect(effect, !active) },
                        label = {
                            Text(
                                text = effect.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.16f),
                            selectedLabelColor = accent
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = active,
                            selectedBorderColor = accent,
                            selectedBorderWidth = 1.2.dp
                        ),
                        modifier = Modifier.testTag("${tagPrefix}_effect_${effect.name.lowercase()}")
                    )
                }
            }
        }
    }
}
