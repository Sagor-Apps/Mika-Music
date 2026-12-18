package dev.sagor.mika.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.mikaScaledIcon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Shared scroll-reactive state for the bottom-navigation global header.
 * Collapses upward (slide + fade) on downward content scroll, and reappears smoothly on upward scroll.
 */
@Stable
class MikaCollapsibleHeaderState(
    private val coroutineScope: CoroutineScope
) {
    var headerHeightPx by mutableFloatStateOf(0f)
        internal set

    var offsetPx by mutableFloatStateOf(0f)
        internal set

    internal var lockExpanded: Boolean = false
    private var snapJob: Job? = null

    val visibleFraction: Float
        get() = if (headerHeightPx <= 1f) 1f else (1f + offsetPx / headerHeightPx).coerceIn(0f, 1f)

    fun expandAnimated() {
        snapJob?.cancel()
        snapJob = coroutineScope.launch {
            animate(
                initialValue = offsetPx,
                targetValue = 0f,
                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
            ) { value, _ ->
                offsetPx = value
            }
        }
    }

    fun expandImmediate() {
        snapJob?.cancel()
        offsetPx = 0f
    }

    internal fun onMeasuredHeight(measuredHeightPx: Float) {
        if (headerHeightPx != measuredHeightPx) {
            headerHeightPx = measuredHeightPx
        }
        if (measuredHeightPx > 0f && offsetPx < -measuredHeightPx) {
            offsetPx = -measuredHeightPx
        }
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (lockExpanded || headerHeightPx <= 0f) return Offset.Zero
            val delta = available.y
            if (delta != 0f) {
                snapJob?.cancel()
                offsetPx = (offsetPx + delta).coerceIn(-headerHeightPx, 0f)
            }
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (lockExpanded || headerHeightPx <= 0f) return Velocity.Zero
            if (offsetPx < 0f && offsetPx > -headerHeightPx) {
                val target = when {
                    consumed.y < -150f -> -headerHeightPx
                    consumed.y > 150f -> 0f
                    offsetPx < -headerHeightPx * 0.48f -> -headerHeightPx
                    else -> 0f
                }
                snapJob?.cancel()
                snapJob = coroutineScope.launch {
                    animate(
                        initialValue = offsetPx,
                        targetValue = target,
                        animationSpec = tween(durationMillis = 175, easing = FastOutSlowInEasing)
                    ) { value, _ ->
                        offsetPx = value
                    }
                }
            }
            return Velocity.Zero
        }
    }
}

@Composable
fun rememberMikaCollapsibleHeaderState(
    lockExpanded: Boolean = false
): MikaCollapsibleHeaderState {
    val scope = rememberCoroutineScope()
    val state = remember(scope) { MikaCollapsibleHeaderState(scope) }
    state.lockExpanded = lockExpanded
    LaunchedEffect(lockExpanded) {
        if (lockExpanded) {
            state.expandImmediate()
        }
    }
    return state
}

/**
 * Global top header used across all bottom-navigation main pages (Home, Folders, Library, Playlists, Videos).
 * Displays the drawer grid button + fixed "Mika Player" title on the left, and Search + Settings on the right.
 */
@Composable
fun MikaGlobalCollapsibleHeader(
    headerState: MikaCollapsibleHeaderState,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onTitleClick: (() -> Unit)? = null,
    applyStatusBarsPadding: Boolean = true,
    backgroundColor: Color = MaterialTheme.colorScheme.background,
    drawerButtonTag: String = "global_header_drawer_button",
    searchButtonTag: String = "global_header_search_button",
    settingsButtonTag: String = "global_header_settings_button",
    titleTag: String = "global_header_title",
    selectionBar: (@Composable () -> Unit)? = null,
    pinnedContent: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .zIndex(2f)
            .testTag("mika_global_header")
    ) {
        if (applyStatusBarsPadding) {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(backgroundColor)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val measuredH = placeable.height.toFloat()
                    headerState.onMeasuredHeight(measuredH)
                    val clampedOffset = headerState.offsetPx.coerceIn(-placeable.height.toFloat(), 0f)
                    val visibleHeight = (placeable.height + clampedOffset)
                        .roundToInt()
                        .coerceIn(0, placeable.height)
                    layout(placeable.width, visibleHeight) {
                        placeable.placeRelative(0, clampedOffset.roundToInt())
                    }
                }
                .graphicsLayer {
                    alpha = if (selectionBar != null) 1f else headerState.visibleFraction
                }
        ) {
            if (selectionBar != null) {
                selectionBar()
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MikaTooltipIconButton(
                        description = "Open menu",
                        onClick = onOpenDrawer,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag(drawerButtonTag)
                    ) {
                        Icon(
                            imageVector = MikaIcons.DrawerMenu,
                            contentDescription = "Open menu",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(mikaScaledIcon(24.dp))
                        )
                    }
                    val titleModifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            if (onTitleClick != null) Modifier.clickable(onClick = onTitleClick) else Modifier
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag(titleTag)
                    Box(modifier = titleModifier) {
                        Text(
                            text = "Mika Player",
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
                        description = "Search",
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag(searchButtonTag)
                    ) {
                        Icon(
                            imageVector = MikaIcons.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(mikaScaledIcon(24.dp))
                        )
                    }
                    MikaTooltipIconButton(
                        description = "Settings",
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag(settingsButtonTag)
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
        }

        pinnedContent?.invoke()
    }
}
