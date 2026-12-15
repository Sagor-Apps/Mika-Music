package dev.sagor.mika.ui.screens.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon

@Immutable
data class SettingsDropdownOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val testTag: String? = null
)

@Composable
fun <T> SettingsDropdownRow(
    title: String,
    selectedValue: T,
    options: List<SettingsDropdownOption<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    rowTestTag: String? = null,
    popupTestTag: String? = null,
    selectedLabelOverride: String? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
) {
    val accent = MaterialTheme.colorScheme.primary
    val mikaColors = LocalMikaColors.current
    val density = LocalDensity.current

    var expanded by remember { mutableStateOf(false) }
    val transitionState = remember { MutableTransitionState(false) }
    LaunchedEffect(expanded) {
        transitionState.targetState = expanded
    }

    var rowHeightPx by remember { mutableIntStateOf(0) }
    val fallbackOffsetPx = with(density) { 48.dp.roundToPx() }
    val popupOffsetY = (rowHeightPx.takeIf { it > 0 } ?: fallbackOffsetPx) + with(density) { 4.dp.roundToPx() }

    val selectedOption = options.firstOrNull { it.value == selectedValue }
    val selectedText = selectedLabelOverride ?: selectedOption?.label ?: selectedValue.toString()

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "settings_dropdown_chevron"
    )

    val cardShape = RoundedCornerShape(16.dp)
    val baseSurface = when {
        mikaColors.isDark && mikaColors.usePitchBlack -> Color(0xFF0C0E15)
        mikaColors.isDark -> mikaColors.surfaceElevated
        else -> MaterialTheme.colorScheme.surface
    }
    val gradientBrush = mikaColors.surfaceBrush(
        baseColor = baseSurface,
        alphaScale = if (mikaColors.isDark && mikaColors.usePitchBlack) 0.42f else 0.72f
    )
    val borderStroke = BorderStroke(
        width = 1.dp,
        color = accent.copy(alpha = if (mikaColors.isDark) 0.42f else 0.30f)
    )

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { rowHeightPx = it.height }
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = !expanded }
                .padding(contentPadding)
                .let { if (rowTestTag != null) it.testTag(rowTestTag) else it },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = leadingIconTint,
                    modifier = Modifier.size(mikaScaledIcon(21.dp))
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.widthIn(max = 170.dp)
            ) {
                Text(
                    text = selectedText,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = MikaIcons.ArrowDown,
                    contentDescription = "Select $title",
                    tint = accent,
                    modifier = Modifier
                        .size(mikaScaledIcon(16.dp))
                        .rotate(chevronRotation)
                )
            }
        }

        if (transitionState.currentState || transitionState.targetState) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, popupOffsetY),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true)
            ) {
                AnimatedVisibility(
                    visibleState = transitionState,
                    enter = fadeIn(tween(150)) + scaleIn(
                        animationSpec = tween(170),
                        initialScale = 0.92f,
                        transformOrigin = TransformOrigin(0.92f, 0f)
                    ),
                    exit = fadeOut(tween(110)) + scaleOut(
                        animationSpec = tween(120),
                        targetScale = 0.95f,
                        transformOrigin = TransformOrigin(0.92f, 0f)
                    )
                ) {
                    val scrollState = rememberScrollState()
                    Box(
                        modifier = Modifier
                            .widthIn(min = 216.dp, max = 300.dp)
                            .heightIn(max = 320.dp)
                            .shadow(
                                elevation = 12.dp,
                                shape = cardShape,
                                ambientColor = accent.copy(alpha = 0.24f),
                                spotColor = accent.copy(alpha = 0.24f)
                            )
                            .clip(cardShape)
                            .background(baseSurface)
                            .background(gradientBrush)
                            .border(borderStroke, cardShape)
                            .let { if (popupTestTag != null) it.testTag(popupTestTag) else it }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            options.forEach { option ->
                                val isSelected = option.value == selectedValue
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isSelected) {
                                                accent.copy(alpha = if (mikaColors.isDark) 0.20f else 0.13f)
                                            } else {
                                                Color.Transparent
                                            }
                                        )
                                        .clickable {
                                            expanded = false
                                            onSelect(option.value)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                        .let { if (option.testTag != null) it.testTag(option.testTag) else it },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (option.icon != null) {
                                        Icon(
                                            imageVector = option.icon,
                                            contentDescription = null,
                                            tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(mikaScaledIcon(19.dp))
                                        )
                                    }
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = MikaIcons.Check,
                                            contentDescription = "Selected",
                                            tint = accent,
                                            modifier = Modifier.size(mikaScaledIcon(17.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
