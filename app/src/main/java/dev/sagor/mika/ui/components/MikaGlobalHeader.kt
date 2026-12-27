package dev.sagor.mika.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import dev.sagor.mika.model.AppIconPreset
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaAppIconPreset
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.mikaScaledIcon
import kotlin.math.roundToInt

/**
 * Scroll state controller for [MikaAutoHideHeaderContainer].
 * Smoothly slides and fades the global header up on scroll-down,
 * and brings it back into view on scroll-up.
 */
@Stable
class MikaAutoHideHeaderState {
    var heightPx by mutableFloatStateOf(0f)
        internal set

    var offsetPx by mutableFloatStateOf(0f)
        internal set

    val visibleFraction: Float
        get() = if (heightPx <= 1f) 1f else (1f + offsetPx / heightPx).coerceIn(0f, 1f)

    fun show() {
        offsetPx = 0f
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val h = heightPx
            if (h <= 1f) return Offset.Zero
            val dy = available.y
            if (dy == 0f) return Offset.Zero
            // Consume only vertical delta that actually shifts the header so nested scrolling stays responsive.
            val prevOffset = offsetPx.coerceIn(-h, 0f)
            val nextOffset = (prevOffset + dy).coerceIn(-h, 0f)
            val consumedY = nextOffset - prevOffset
            if (consumedY != 0f) {
                offsetPx = nextOffset
                // On scroll-down (dy < 0) collapse header first; on scroll-up (dy > 0) reveal smoothly without blocking list scroll.
                return if (dy < 0f) Offset(0f, consumedY) else Offset.Zero
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            val h = heightPx
            if (h <= 1f) return Offset.Zero
            // Catch scroll-up at the top boundary or scroll-down residual deltas that child containers did not consume.
            val dy = if (consumed.y != 0f) consumed.y else available.y
            if (dy == 0f) return Offset.Zero
            val prevOffset = offsetPx.coerceIn(-h, 0f)
            if (dy > 0f && prevOffset < 0f) {
                offsetPx = (prevOffset + dy).coerceIn(-h, 0f)
            } else if (dy < 0f && prevOffset > -h && available.y == 0f) {
                offsetPx = (prevOffset + dy).coerceIn(-h, 0f)
            }
            return Offset.Zero
        }
    }
}

@Composable
fun rememberMikaAutoHideHeaderState(): MikaAutoHideHeaderState =
    remember { MikaAutoHideHeaderState() }

/**
 * Collapsing container that clips and shrinks its layout height smoothly as
 * [state.offsetPx] slides from 0f (expanded) to `-heightPx` (hidden).
 */
@Composable
fun MikaAutoHideHeaderContainer(
    state: MikaAutoHideHeaderState,
    modifier: Modifier = Modifier,
    forceVisible: Boolean = false,
    content: @Composable () -> Unit
) {
    val activeFraction = if (forceVisible) 1f else state.visibleFraction
    val activeOffset = if (forceVisible) 0f else state.offsetPx

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0))
                val measuredHeight = placeable.height.toFloat()
                if (measuredHeight > 0f && state.heightPx != measuredHeight) {
                    state.heightPx = measuredHeight
                    state.offsetPx = state.offsetPx.coerceIn(-measuredHeight, 0f)
                }
                val visibleHeight = if (forceVisible || measuredHeight <= 0f) {
                    placeable.height
                } else {
                    (measuredHeight + activeOffset).roundToInt().coerceIn(0, placeable.height)
                }
                layout(placeable.width, visibleHeight) {
                    placeable.placeRelative(0, activeOffset.roundToInt())
                }
            }
            .graphicsLayer {
                alpha = activeFraction
            }
    ) {
        content()
    }
}

/**
 * Shared global header used across all bottom-navigation main pages (Home, Folders,
 * Tracks, Playlists, Videos). Excludes Settings and Search.
 *
 * Content: Active app icon on the left (opens navigation drawer), title text (defaults to "Mika Player"),
 * and Search + Settings icons on the right.
 */
@Composable
fun MikaGlobalHeader(
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    appIconPreset: AppIconPreset = LocalMikaAppIconPreset.current,
    onTitleClick: (() -> Unit)? = null,
    drawerButtonTestTag: String = "global_drawer_button",
    titleTestTag: String = "global_header_title",
    searchButtonTestTag: String = "global_search_button",
    settingsButtonTestTag: String = "global_settings_button",
    searchActive: Boolean = false,
    searchDescription: String = "Search",
    searchIconOverride: Boolean = false,
    titleText: String = "Mika Player"
) {
    val accent = MaterialTheme.colorScheme.primary
    val iconRes = when (appIconPreset) {
        AppIconPreset.DEFAULT -> R.drawable.ic_app_preset_default
        AppIconPreset.BOY -> R.drawable.ic_app_preset_boy
        AppIconPreset.GIRL -> R.drawable.ic_app_preset_girl
        AppIconPreset.BLACK -> R.drawable.ic_app_preset_black
        AppIconPreset.MI -> R.drawable.ic_app_preset_mi
        AppIconPreset.HEADPHONE_M -> R.drawable.ic_app_preset_headphone
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("mika_global_header"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MikaTooltipIconButton(
            description = "Open navigation menu",
            onClick = onOpenDrawer,
            modifier = Modifier
                .size(48.dp)
                .testTag(drawerButtonTestTag)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier
                    .size(32.dp)
                    .testTag("global_header_app_icon")
            ) {
                Image(
                    painter = painterResource(id = iconRes),
                    contentDescription = "Open navigation menu",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (onTitleClick != null) {
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onTitleClick)
                    } else Modifier
                )
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .testTag(titleTestTag)
        ) {
            Text(
                text = titleText,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = LocalMikaHeadingFontFamily.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        MikaTooltipIconButton(
            description = searchDescription,
            onClick = onOpenSearch,
            modifier = Modifier
                .size(48.dp)
                .testTag(searchButtonTestTag)
        ) {
            Icon(
                imageVector = if (searchIconOverride && searchActive) MikaIcons.Close else MikaIcons.Search,
                contentDescription = searchDescription,
                tint = if (searchActive) accent else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(mikaScaledIcon(24.dp))
            )
        }

        MikaTooltipIconButton(
            description = "Settings",
            onClick = onOpenSettings,
            modifier = Modifier
                .size(48.dp)
                .testTag(settingsButtonTestTag)
        ) {
            Icon(
                imageVector = MikaIcons.Settings,
                contentDescription = "Settings",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(mikaScaledIcon(24.dp))
            )
        }
    }
}
