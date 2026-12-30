package dev.sagor.mika.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AppBackgroundWallpaper
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BackgroundApplyTarget
import dev.sagor.mika.ui.components.AppWallpaperBackground
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaSliderSettingDialog
import dev.sagor.mika.ui.components.MikaSliderSettingRow
import dev.sagor.mika.ui.components.MikaSwitch
import dev.sagor.mika.ui.components.SliderPresetOption
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset
import dev.sagor.mika.ui.theme.mikaScaledIcon
import java.util.Locale

private enum class BackgroundFilterCategory(val label: String) {
    ALL("All"),
    GRADIENT("Gradient"),
    AMBIENT("Ambient"),
    GEOMETRIC("Geometric"),
    ISLAMIC("Islamic")
}

private fun classifyBackground(option: AppBackgroundWallpaper): BackgroundFilterCategory = when (option) {
    AppBackgroundWallpaper.GRADIENT_DAWN_MIST,
    AppBackgroundWallpaper.GRADIENT_OCEAN_BREEZE,
    AppBackgroundWallpaper.GRADIENT_LAVENDER_HAZE,
    AppBackgroundWallpaper.GRADIENT_PEACH_VELVET,
    AppBackgroundWallpaper.GRADIENT_SAGE_DEW,
    AppBackgroundWallpaper.GRADIENT_TWILIGHT_SILK,
    AppBackgroundWallpaper.GRADIENT_ROSE_QUARTZ,
    AppBackgroundWallpaper.GRADIENT_ARCTIC_SKY,
    AppBackgroundWallpaper.GRADIENT_AMBER_GLOW,
    AppBackgroundWallpaper.GRADIENT_MINT_CLOUD -> BackgroundFilterCategory.GRADIENT

    AppBackgroundWallpaper.ISLAMIC_RUB_EL_HIZB,
    AppBackgroundWallpaper.ISLAMIC_GIRIH_STAR,
    AppBackgroundWallpaper.ISLAMIC_ARABESQUE_ARCH,
    AppBackgroundWallpaper.ISLAMIC_ZELLIJ_TILE,
    AppBackgroundWallpaper.ISLAMIC_KUFIC_LATTICE,
    AppBackgroundWallpaper.ISLAMIC_MASHRABIYA,
    AppBackgroundWallpaper.ISLAMIC_MUQARNAS,
    AppBackgroundWallpaper.ISLAMIC_CRESCENT_NIGHT,
    AppBackgroundWallpaper.ISLAMIC_LOTUS_ROSETTE,
    AppBackgroundWallpaper.ISLAMIC_HEX_ROSETTE -> BackgroundFilterCategory.ISLAMIC

    AppBackgroundWallpaper.GEOMETRIC_MESH,
    AppBackgroundWallpaper.HEX_HIVE,
    AppBackgroundWallpaper.HALFTONE_GRADIENT,
    AppBackgroundWallpaper.DIAMOND_HALFTONE,
    AppBackgroundWallpaper.MAZE_CIRCUIT,
    AppBackgroundWallpaper.ART_DECO,
    AppBackgroundWallpaper.DOT_GRID,
    AppBackgroundWallpaper.ISOMETRIC_CUBES,
    AppBackgroundWallpaper.VORONOI_SHARDS,
    AppBackgroundWallpaper.SEIGAIHA_WAVES,
    AppBackgroundWallpaper.VINYL_GROOVES -> BackgroundFilterCategory.GEOMETRIC

    else -> BackgroundFilterCategory.AMBIENT
}

@Composable
fun BackgroundsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onSelectWallpaper: (AppBackgroundWallpaper) -> Unit,
    onSetApplyTarget: (BackgroundApplyTarget) -> Unit,
    onSetBlurEnabled: (Boolean) -> Unit,
    onSetBlurIntensity: (Float) -> Unit,
    onSetAnimated: (Boolean) -> Unit,
    onSetAnimationSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val miniInset = LocalMikaMiniPlayerBottomInset.current
    var selectedCategory by remember { mutableStateOf(BackgroundFilterCategory.ALL) }
    var showBlurDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }

    val filteredOptions = remember(selectedCategory) {
        if (selectedCategory == BackgroundFilterCategory.ALL) {
            AppBackgroundWallpaper.entries
        } else {
            listOf(AppBackgroundWallpaper.NONE) +
                AppBackgroundWallpaper.entries.filter {
                    it != AppBackgroundWallpaper.NONE && classifyBackground(it) == selectedCategory
                }
        }
    }

    if (showBlurDialog) {
        MikaSliderSettingDialog(
            title = "Blur intensity",
            subtitle = "Softness applied to wallpaper background",
            value = settings.appBackgroundBlurIntensity,
            valueRange = 0f..1f,
            defaultValue = 0.35f,
            formatValue = { "${(it * 100).toInt()}%" },
            presets = listOf(
                SliderPresetOption("Subtle", 0.2f),
                SliderPresetOption("Medium", 0.5f),
                SliderPresetOption("Heavy", 0.85f)
            ),
            icon = MikaIcons.Brush,
            accentColor = accent,
            onConfirm = onSetBlurIntensity,
            onDismiss = { showBlurDialog = false },
            testTagPrefix = "bg_page_blur_dialog"
        )
    }

    if (showSpeedDialog) {
        MikaSliderSettingDialog(
            title = "Animation speed",
            subtitle = "Speed of seamless ambient motion",
            value = settings.appBackgroundAnimationSpeed,
            valueRange = 0.3f..2.5f,
            defaultValue = 1.0f,
            formatValue = { String.format(Locale.US, "%.1fx", it) },
            presets = listOf(
                SliderPresetOption("Calm", 0.5f),
                SliderPresetOption("Normal", 1.0f),
                SliderPresetOption("Lively", 1.8f)
            ),
            icon = MikaIcons.MagicPen,
            accentColor = accent,
            onConfirm = onSetAnimationSpeed,
            onDismiss = { showSpeedDialog = false },
            testTagPrefix = "bg_page_speed_dialog"
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MikaScreenHeader(
                title = "Backgrounds",
                onNavigationClick = onBack
            )
        },
        modifier = modifier.testTag("backgrounds_screen")
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            contentPadding = PaddingValues(
                start = 10.dp,
                end = 10.dp,
                top = 8.dp,
                bottom = 32.dp + miniInset
            ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BackgroundFilterCategory.entries.forEach { cat ->
                        val active = selectedCategory == cat
                        Surface(
                            onClick = { selectedCategory = cat },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("bg_category_${cat.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (active) accent else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (settings.appBackgroundWallpaper != AppBackgroundWallpaper.NONE) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Apply background to",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BackgroundApplyTarget.entries.forEach { target ->
                                    val isSelected = settings.appBackgroundApplyTarget == target
                                    Surface(
                                        onClick = { onSetApplyTarget(target) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("bg_page_target_${target.name.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = target.label,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSetBlurEnabled(!settings.appBackgroundBlurEnabled) }
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Blur background",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                MikaSwitch(
                                    checked = settings.appBackgroundBlurEnabled,
                                    onCheckedChange = onSetBlurEnabled
                                )
                            }
                            AnimatedVisibility(visible = settings.appBackgroundBlurEnabled) {
                                MikaSliderSettingRow(
                                    title = "Blur intensity",
                                    valueText = "${(settings.appBackgroundBlurIntensity * 100).toInt()}%",
                                    icon = MikaIcons.Brush,
                                    accentColor = accent,
                                    onClick = { showBlurDialog = true }
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSetAnimated(!settings.appBackgroundAnimated) }
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Seamless animated motion",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                MikaSwitch(
                                    checked = settings.appBackgroundAnimated,
                                    onCheckedChange = onSetAnimated
                                )
                            }
                            AnimatedVisibility(visible = settings.appBackgroundAnimated) {
                                MikaSliderSettingRow(
                                    title = "Animation speed",
                                    valueText = String.format(Locale.US, "%.1fx", settings.appBackgroundAnimationSpeed),
                                    icon = MikaIcons.MagicPen,
                                    accentColor = accent,
                                    onClick = { showSpeedDialog = true }
                                )
                            }
                        }
                    }
                }
            }

            items(filteredOptions, key = { it.name }) { option ->
                val selected = settings.appBackgroundWallpaper == option
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectWallpaper(option) }
                        .padding(2.dp)
                        .testTag("bg_grid_item_${option.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.76f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(
                                width = if (selected) 2.2.dp else 1.dp,
                                color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (option == AppBackgroundWallpaper.NONE) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = MikaIcons.Close,
                                    contentDescription = "No background",
                                    tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(mikaScaledIcon(22.dp))
                                )
                                Text(
                                    text = "Off",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            AppWallpaperBackground(
                                wallpaper = option,
                                blurEnabled = settings.appBackgroundBlurEnabled,
                                blurIntensity = settings.appBackgroundBlurIntensity,
                                isPreview = true,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (selected) {
                            Surface(
                                shape = CircleShape,
                                color = accent,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = MikaIcons.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
