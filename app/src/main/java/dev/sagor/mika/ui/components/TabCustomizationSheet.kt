package dev.sagor.mika.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.BottomNavMode
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.TabLongPressAction
import dev.sagor.mika.model.TabTapAction
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon
import kotlinx.coroutines.delay
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryTabsCustomizationSheet(
    settings: AppSettings,
    onToggleTabEnabled: (MainTab) -> Unit,
    onMoveTab: (MainTab, Int) -> Unit,
    onSetDefaultTab: (MainTab) -> Unit,
    onDismiss: () -> Unit,
    onReorderEnabledTabs: ((List<MainTab>) -> Unit)? = null,
    onSetTabActions: ((TabTapAction?, TabLongPressAction?) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = MaterialTheme.colorScheme.primary
    val mikaColors = LocalMikaColors.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val density = LocalDensity.current

    val canonicalTabs = remember(settings.enabledTabs) {
        (settings.enabledTabs + MainTab.entries).distinct()
    }
    var draggingTab by remember { mutableStateOf<MainTab?>(null) }
    var pendingCommitEnabledTabs by remember { mutableStateOf<List<MainTab>?>(null) }
    var pendingCommitDeadlineMs by remember { mutableLongStateOf(0L) }
    val draftTabs = remember {
        mutableStateListOf<MainTab>().apply { addAll(canonicalTabs) }
    }
    LaunchedEffect(canonicalTabs, draggingTab) {
        if (draggingTab != null) return@LaunchedEffect
        val pending = pendingCommitEnabledTabs
        if (pending != null) {
            if (settings.enabledTabs == pending) {
                pendingCommitEnabledTabs = null
                return@LaunchedEffect
            }
            val remainingMs = pendingCommitDeadlineMs - SystemClock.elapsedRealtime()
            if (remainingMs > 0L) {
                delay(remainingMs)
                if (draggingTab == null && pendingCommitEnabledTabs != null) {
                    pendingCommitEnabledTabs = null
                    if (draftTabs.toList() != canonicalTabs) {
                        draftTabs.clear()
                        draftTabs.addAll(canonicalTabs)
                    }
                }
                return@LaunchedEffect
            } else {
                pendingCommitEnabledTabs = null
            }
        }
        if (draftTabs.toList() != canonicalTabs) {
            draftTabs.clear()
            draftTabs.addAll(canonicalTabs)
        }
    }
    val latestEnabledTabs by rememberUpdatedState(settings.enabledTabs)
    val latestOnReorderTabs by rememberUpdatedState(onReorderEnabledTabs)
    val latestOnMoveTab by rememberUpdatedState(onMoveTab)
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragStartEnabledIdx by remember { mutableIntStateOf(-1) }
    var itemHeightPx by remember { mutableFloatStateOf(150f) }
    val tabSpacingPx = with(density) { 8.dp.toPx() }

    LaunchedEffect(draggingTab) {
        val activeTab = draggingTab ?: return@LaunchedEffect
        val key = activeTab.name
        val edgeThresholdPx = with(density) { 48.dp.toPx() }
        val maxScrollPerFramePx = with(density) { 9.dp.toPx() }
        while (draggingTab == activeTab) {
            val layoutInfo = listState.layoutInfo
            val activeInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
            if (activeInfo != null) {
                val viewportStart = layoutInfo.viewportStartOffset.toFloat()
                val viewportEnd = layoutInfo.viewportEndOffset.toFloat()
                val visualTop = activeInfo.offset + dragOffsetY
                val visualBottom = visualTop + activeInfo.size
                val delta = when {
                    visualBottom > viewportEnd - edgeThresholdPx -> {
                        val ratio = ((visualBottom - (viewportEnd - edgeThresholdPx)) / edgeThresholdPx).coerceIn(0f, 1.5f)
                        maxScrollPerFramePx * ratio
                    }
                    visualTop < viewportStart + edgeThresholdPx -> {
                        val ratio = (((viewportStart + edgeThresholdPx) - visualTop) / edgeThresholdPx).coerceIn(0f, 1.5f)
                        -maxScrollPerFramePx * ratio
                    }
                    else -> 0f
                }
                if (abs(delta) > 0.5f) {
                    listState.scrollBy(delta)
                }
            }
            delay(16L)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        modifier = Modifier.testTag("library_tab_customizer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customize Library Tabs",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Drag handles to reorder or pick tap & hold actions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("library_tab_customizer_done")
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }

            if (onSetTabActions != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Tab Tap Action",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TabTapAction.entries.forEach { action ->
                        val selected = settings.tabTapAction == action
                        Surface(
                            onClick = { onSetTabActions(action, null) },
                            shape = RoundedCornerShape(50),
                            color = if (selected) accent else mikaColors.surfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Tab Long-Press Action",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TabLongPressAction.entries.forEach { action ->
                        val selected = settings.tabLongPressAction == action
                        Surface(
                            onClick = { onSetTabActions(null, action) },
                            shape = RoundedCornerShape(50),
                            color = if (selected) accent else mikaColors.surfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                state = listState,
                userScrollEnabled = draggingTab == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(draftTabs, key = { _, tab -> tab.name }) { _, tab ->
                    val enabled = tab in settings.enabledTabs
                    val isDefault = settings.defaultTab == tab
                    val isDragging = draggingTab == tab

                    MikaGlassSurface(
                        shape = RoundedCornerShape(12.dp),
                        tintColor = if (isDragging || enabled) accent else MaterialTheme.colorScheme.outline,
                        tintStrength = if (isDragging) 0.22f else if (isDefault) 0.14f else 0.05f,
                        frostedAlpha = if (enabled) 0.96f else 0.72f,
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = null,
                                fadeOutSpec = null,
                                placementSpec = spring(
                                    stiffness = Spring.StiffnessMediumLow,
                                    dampingRatio = Spring.DampingRatioNoBouncy
                                )
                            )
                            .zIndex(if (isDragging) 10f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = dragOffsetY
                                    scaleX = 1.02f
                                    scaleY = 1.02f
                                    shadowElevation = 12f
                                }
                            }
                            .onSizeChanged { s ->
                                if (s.height > 0) itemHeightPx = s.height.toFloat()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = enabled,
                                onCheckedChange = { onToggleTabEnabled(tab) },
                                enabled = !enabled || settings.enabledTabs.size > 1,
                                colors = CheckboxDefaults.colors(checkedColor = accent),
                                modifier = Modifier.testTag("customizer_tab_toggle_${tab.name.lowercase()}")
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (enabled) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        isDefault -> "Default tab"
                                        enabled -> "Visible · drag handle to reorder"
                                        else -> "Hidden (in drawer)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDefault) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (enabled) {
                                Surface(
                                    onClick = { onSetDefaultTab(tab) },
                                    shape = RoundedCornerShape(50),
                                    color = if (isDefault) accent else mikaColors.surfaceElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDefault) accent else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.testTag("customizer_tab_default_${tab.name.lowercase()}")
                                ) {
                                    Text(
                                        text = if (isDefault) "Default" else "Set",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isDefault) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .pointerInput(tab) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                down.consume()
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                draggingTab = tab
                                                dragStartEnabledIdx = draftTabs.filter { it in latestEnabledTabs }.indexOf(tab)
                                                dragOffsetY = 0f
                                                var lastY = down.position.y
                                                try {
                                                    while (true) {
                                                        val event = awaitPointerEvent()
                                                        val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                                                        if (!change.pressed) break
                                                        val dy = change.position.y - lastY
                                                        lastY = change.position.y
                                                        change.consume()
                                                        dragOffsetY += dy
                                                        val maxEnabledIdx = draftTabs.indexOfLast { it in latestEnabledTabs }.coerceAtLeast(0)
                                                        val visible = listState.layoutInfo.visibleItemsInfo
                                                        val cInfo = visible.firstOrNull { it.key == tab.name }
                                                        if (cInfo != null) {
                                                            while (true) {
                                                                val cur = draftTabs.indexOf(tab)
                                                                if (cur !in 0 until maxEnabledIdx) break
                                                                val curLayout = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == tab.name } ?: cInfo
                                                                val nextLayout = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == cur + 1 } ?: break
                                                                val center = curLayout.offset + dragOffsetY + curLayout.size / 2f
                                                                if (center > nextLayout.offset + nextLayout.size / 2f) {
                                                                    draftTabs.add(cur + 1, draftTabs.removeAt(cur))
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    dragOffsetY -= (nextLayout.offset - curLayout.offset).toFloat().coerceAtLeast(1f)
                                                                } else break
                                                            }
                                                            while (true) {
                                                                val cur = draftTabs.indexOf(tab)
                                                                if (cur <= 0) break
                                                                val curLayout = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == tab.name } ?: cInfo
                                                                val prevLayout = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == cur - 1 } ?: break
                                                                val center = curLayout.offset + dragOffsetY + curLayout.size / 2f
                                                                if (center < prevLayout.offset + prevLayout.size / 2f) {
                                                                    draftTabs.add(cur - 1, draftTabs.removeAt(cur))
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    dragOffsetY += (curLayout.offset - prevLayout.offset).toFloat().coerceAtLeast(1f)
                                                                } else break
                                                            }
                                                        } else {
                                                            val fullItemPx = (itemHeightPx + tabSpacingPx).coerceAtLeast(48f)
                                                            val step = (fullItemPx * 0.52f).coerceAtLeast(32f)
                                                            while (dragOffsetY > step) {
                                                                val cur = draftTabs.indexOf(tab)
                                                                if (cur in 0 until maxEnabledIdx) {
                                                                    draftTabs.add(cur + 1, draftTabs.removeAt(cur))
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    dragOffsetY -= fullItemPx
                                                                } else break
                                                            }
                                                            while (dragOffsetY < -step) {
                                                                val cur = draftTabs.indexOf(tab)
                                                                if (cur > 0) {
                                                                    draftTabs.add(cur - 1, draftTabs.removeAt(cur))
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    dragOffsetY += fullItemPx
                                                                } else break
                                                            }
                                                        }
                                                    }
                                                } finally {
                                                    val nextEnabled = draftTabs.filter { it in latestEnabledTabs }
                                                    val newIdx = nextEnabled.indexOf(tab)
                                                    val startIdx = dragStartEnabledIdx
                                                    draggingTab = null
                                                    dragStartEnabledIdx = -1
                                                    dragOffsetY = 0f
                                                    if (nextEnabled.isNotEmpty() && startIdx >= 0 && newIdx >= 0 && startIdx != newIdx) {
                                                        pendingCommitEnabledTabs = nextEnabled
                                                        pendingCommitDeadlineMs = SystemClock.elapsedRealtime() + 650L
                                                        latestOnReorderTabs?.invoke(nextEnabled)
                                                            ?: latestOnMoveTab(tab, newIdx - startIdx)
                                                    }
                                                }
                                            }
                                        }
                                        .testTag("customizer_tab_drag_${tab.name.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.DragHandle,
                                        contentDescription = "Drag to reorder ${tab.label}",
                                        tint = if (isDragging) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(mikaScaledIcon(20.dp))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomNavCustomizationSheet(
    settings: AppSettings,
    onToggleShowBar: (Boolean) -> Unit,
    onMoveDest: (BottomNavDest, Int) -> Unit,
    onToggleDestHidden: (BottomNavDest) -> Unit,
    onDismiss: () -> Unit,
    onReorderDests: ((List<BottomNavDest>) -> Unit)? = null,
    onSetBottomNavMode: (BottomNavMode) -> Unit = {},
    onSetHideTopLibraryTabs: (Boolean) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = MaterialTheme.colorScheme.primary
    val haptic = LocalHapticFeedback.current
    val destListState = rememberLazyListState()
    val density = LocalDensity.current

    val canonicalDests = remember(settings.bottomNavOrder) {
        (settings.bottomNavOrder + BottomNavDest.entries).distinct()
    }
    var draggingDest by remember { mutableStateOf<BottomNavDest?>(null) }
    var pendingCommitDests by remember { mutableStateOf<List<BottomNavDest>?>(null) }
    var pendingCommitDeadlineMs by remember { mutableLongStateOf(0L) }
    val draftDests = remember {
        mutableStateListOf<BottomNavDest>().apply { addAll(canonicalDests) }
    }
    LaunchedEffect(canonicalDests, draggingDest) {
        if (draggingDest != null) return@LaunchedEffect
        val pending = pendingCommitDests
        if (pending != null) {
            if (canonicalDests == pending) {
                pendingCommitDests = null
                return@LaunchedEffect
            }
            val remainingMs = pendingCommitDeadlineMs - SystemClock.elapsedRealtime()
            if (remainingMs > 0L) {
                delay(remainingMs)
                if (draggingDest == null && pendingCommitDests != null) {
                    pendingCommitDests = null
                    if (draftDests.toList() != canonicalDests) {
                        draftDests.clear()
                        draftDests.addAll(canonicalDests)
                    }
                }
                return@LaunchedEffect
            } else {
                pendingCommitDests = null
            }
        }
        if (draftDests.toList() != canonicalDests) {
            draftDests.clear()
            draftDests.addAll(canonicalDests)
        }
    }
    val latestOnReorderDests by rememberUpdatedState(onReorderDests)
    val latestOnMoveDest by rememberUpdatedState(onMoveDest)
    val visibleCount = remember(settings.hiddenBottomNavItems) {
        BottomNavDest.entries.count { it !in settings.hiddenBottomNavItems }
    }
    var dragStartDestIdx by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var itemHeightPx by remember { mutableFloatStateOf(148f) }
    val destSpacingPx = with(density) { 10.dp.toPx() }

    LaunchedEffect(draggingDest) {
        val activeDest = draggingDest ?: return@LaunchedEffect
        val key = activeDest.name
        val edgeThresholdPx = with(density) { 44.dp.toPx() }
        val maxScrollPerFramePx = with(density) { 8.dp.toPx() }
        while (draggingDest == activeDest) {
            val layoutInfo = destListState.layoutInfo
            val activeInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
            if (activeInfo != null) {
                val viewportStart = layoutInfo.viewportStartOffset.toFloat()
                val viewportEnd = layoutInfo.viewportEndOffset.toFloat()
                val visualTop = activeInfo.offset + dragOffsetY
                val visualBottom = visualTop + activeInfo.size
                val delta = when {
                    visualBottom > viewportEnd - edgeThresholdPx -> {
                        val ratio = ((visualBottom - (viewportEnd - edgeThresholdPx)) / edgeThresholdPx).coerceIn(0f, 1.5f)
                        maxScrollPerFramePx * ratio
                    }
                    visualTop < viewportStart + edgeThresholdPx -> {
                        val ratio = (((viewportStart + edgeThresholdPx) - visualTop) / edgeThresholdPx).coerceIn(0f, 1.5f)
                        -maxScrollPerFramePx * ratio
                    }
                    else -> 0f
                }
                if (abs(delta) > 0.5f) {
                    destListState.scrollBy(delta)
                }
            }
            delay(16L)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        modifier = Modifier.testTag("bottom_nav_customizer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState(), enabled = draggingDest == null)
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customize Navigation Bar",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (settings.bottomNavMode == BottomNavMode.LIBRARY_TABS) {
                            "Showing your Library tabs in the bottom bar"
                        } else {
                            "Drag handles to reorder destinations"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("bottom_nav_customizer_done")
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }

            MikaGlassSurface(
                shape = RoundedCornerShape(12.dp),
                tintStrength = 0.08f
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show Bottom Navigation Bar",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = settings.bottomNavMode.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = settings.showBottomNavBar,
                        onCheckedChange = onToggleShowBar,
                        modifier = Modifier.testTag("bottom_nav_show_bar_switch")
                    )
                }
            }

            MikaGlassSurface(
                shape = RoundedCornerShape(12.dp),
                tintStrength = 0.06f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Bottom Bar Items",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BottomNavMode.entries.forEach { mode ->
                            val selected = settings.bottomNavMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onSetBottomNavMode(mode) },
                                label = { Text(mode.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sheet_bottom_nav_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hide Top Library Tabs",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Remove Library tabs from the top bar",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = settings.hideTopLibraryTabs,
                            onCheckedChange = onSetHideTopLibraryTabs,
                            modifier = Modifier.testTag("sheet_hide_top_library_tabs_switch")
                        )
                    }
                }
            }

            if (settings.bottomNavMode == BottomNavMode.DESTINATIONS) {
                LazyColumn(
                    state = destListState,
                    userScrollEnabled = draggingDest == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .testTag("bottom_nav_dest_list"),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(draftDests, key = { _, dest -> dest.name }) { _, dest ->
                        val isVisible = dest !in settings.hiddenBottomNavItems
                        val canHide = !isVisible || visibleCount > 1
                        val isDragging = draggingDest == dest

                        val destIcon = when (dest) {
                            BottomNavDest.HOME -> MikaIcons.HomeLinear
                            BottomNavDest.FOLDERS -> MikaIcons.Folder
                            BottomNavDest.LIBRARY -> MikaIcons.MusicNote
                            BottomNavDest.PLAYLISTS -> MikaIcons.Playlist
                            BottomNavDest.VIDEOS -> MikaIcons.VideoLinear
                            BottomNavDest.YOUTUBE -> Icons.Outlined.SmartDisplay
                        }

                        MikaGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            tintColor = if (isDragging || isVisible) accent else MaterialTheme.colorScheme.outline,
                            tintStrength = if (isDragging) 0.22f else if (isVisible) 0.08f else 0.03f,
                            frostedAlpha = if (isVisible) 0.96f else 0.72f,
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = null,
                                    fadeOutSpec = null,
                                    placementSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow,
                                        dampingRatio = Spring.DampingRatioNoBouncy
                                    )
                                )
                                .zIndex(if (isDragging) 10f else 0f)
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationY = dragOffsetY
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                        shadowElevation = 12f
                                    }
                                }
                                .onSizeChanged { s ->
                                    if (s.height > 0) itemHeightPx = s.height.toFloat()
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isVisible,
                                    onCheckedChange = { onToggleDestHidden(dest) },
                                    enabled = canHide,
                                    colors = CheckboxDefaults.colors(checkedColor = accent),
                                    modifier = Modifier.testTag("customizer_bnav_toggle_${dest.name.lowercase()}")
                                )
                                Box(
                                    modifier = Modifier.padding(end = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = destIcon,
                                        contentDescription = null,
                                        tint = if (isVisible) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(mikaScaledIcon(20.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when (dest) {
                                            BottomNavDest.HOME -> "Global Audio & Video hub"
                                            BottomNavDest.FOLDERS -> "Device folders & hierarchy"
                                            BottomNavDest.LIBRARY -> "Music library tabs"
                                            BottomNavDest.PLAYLISTS -> "Your playlists & smart lists"
                                            BottomNavDest.VIDEOS -> "Offline video player hub"
                                            BottomNavDest.YOUTUBE -> "YouTube videos, channels & playlists"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .pointerInput(dest) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                down.consume()
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                draggingDest = dest
                                                dragStartDestIdx = draftDests.indexOf(dest)
                                                dragOffsetY = 0f
                                                var lastY = down.position.y
                                                try {
                                                    while (true) {
                                                        val event = awaitPointerEvent()
                                                        val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                                                        if (!change.pressed) break
                                                        val dy = change.position.y - lastY
                                                        lastY = change.position.y
                                                        change.consume()
                                                        dragOffsetY += dy
                                                        val visible = destListState.layoutInfo.visibleItemsInfo
                                                        val cInfo = visible.firstOrNull { it.key == dest.name }
                                                        if (cInfo != null) {
                                                            while (true) {
                                                                val cur = draftDests.indexOf(dest)
                                                                if (cur !in 0 until draftDests.lastIndex) break
                                                                val curLayout = destListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == dest.name } ?: cInfo
                                                                val nextLayout = destListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == cur + 1 } ?: break
                                                                val center = curLayout.offset + dragOffsetY + curLayout.size / 2f
                                                                if (center > nextLayout.offset + nextLayout.size / 2f) {
                                                                    draftDests.add(cur + 1, draftDests.removeAt(cur))
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    dragOffsetY -= (nextLayout.offset - curLayout.offset).toFloat().coerceAtLeast(1f)
                                                                } else break
                                                            }
                                                            while (true) {
                                                                val cur = draftDests.indexOf(dest)
                                                                if (cur <= 0) break
                                                                val curLayout = destListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == dest.name } ?: cInfo
                                                                val prevLayout = destListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == cur - 1 } ?: break
                                                                val center = curLayout.offset + dragOffsetY + curLayout.size / 2f
                                                                if (center < prevLayout.offset + prevLayout.size / 2f) {
                                                                    draftDests.add(cur - 1, draftDests.removeAt(cur))
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    dragOffsetY += (curLayout.offset - prevLayout.offset).toFloat().coerceAtLeast(1f)
                                                                } else break
                                                            }
                                                        } else {
                                                            val fullItemPx = (itemHeightPx + destSpacingPx).coerceAtLeast(48f)
                                                            val step = (fullItemPx * 0.52f).coerceAtLeast(32f)
                                                            while (dragOffsetY > step) {
                                                                val cur = draftDests.indexOf(dest)
                                                                if (cur in 0 until draftDests.lastIndex) {
                                                                    draftDests.add(cur + 1, draftDests.removeAt(cur))
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    dragOffsetY -= fullItemPx
                                                                } else break
                                                            }
                                                            while (dragOffsetY < -step) {
                                                                val cur = draftDests.indexOf(dest)
                                                                if (cur > 0) {
                                                                    draftDests.add(cur - 1, draftDests.removeAt(cur))
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    dragOffsetY += fullItemPx
                                                                } else break
                                                            }
                                                        }
                                                    }
                                                } finally {
                                                    val nextList = draftDests.toList()
                                                    val endIdx = nextList.indexOf(dest)
                                                    val startIdx = dragStartDestIdx
                                                    draggingDest = null
                                                    dragStartDestIdx = -1
                                                    dragOffsetY = 0f
                                                    if (startIdx >= 0 && endIdx >= 0 && startIdx != endIdx) {
                                                        pendingCommitDests = nextList
                                                        pendingCommitDeadlineMs = SystemClock.elapsedRealtime() + 650L
                                                        latestOnReorderDests?.invoke(nextList)
                                                            ?: latestOnMoveDest(dest, endIdx - startIdx)
                                                    }
                                                }
                                            }
                                        }
                                        .testTag("customizer_bnav_drag_${dest.name.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.DragHandle,
                                        contentDescription = "Drag to reorder ${dest.label}",
                                        tint = if (isDragging) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(mikaScaledIcon(20.dp))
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
