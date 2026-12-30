package dev.sagor.mika.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.ui.icons.MikaIcons

@Composable
fun MikaSecondaryTabRow(
    tabs: List<String>,
    selectedTabIndex: Int,
    tabScrollProgress: Float,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tabTestTagProvider: (Int, String) -> String = { index, _ -> "videos_tab_$index" },
    indicatorTestTag: String = "videos_tab_indicator"
) {
    val accent = MaterialTheme.colorScheme.primary
    val safeTabCount = tabs.size.coerceAtLeast(1)
    val clampedProgress = tabScrollProgress.coerceIn(0f, (safeTabCount - 1).toFloat())

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val tabWidth = maxWidth / safeTabCount
        val indicatorWidth = (tabWidth * 0.56f).coerceAtLeast(32.dp)
        val indicatorOffset = (tabWidth * clampedProgress) + ((tabWidth - indicatorWidth) / 2f)

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, title ->
                    val selected = index == selectedTabIndex
                    val textColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f)
                        },
                        animationSpec = tween(durationMillis = 160),
                        label = "secondary_tab_text_color_$index"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelectTab(index) }
                            )
                            .testTag(tabTestTagProvider(index, title))
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = textColor,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(indicatorWidth)
                        .height(3.dp)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(accent)
                        .testTag(indicatorTestTag)
                )
            }
        }
    }
}

/**
 * Reusable header for the video library view:
 * - Equal-width tabs ("Video", "Folder") with a 3dp animated sliding indicator.
 * - Live item count row on the left + baseline-aligned >=48dp view-mode & sort icon actions on the right.
 */
@Composable
fun VideoLibraryHeader(
    tabs: List<String> = listOf("Video", "Folder"),
    selectedTabIndex: Int = 0,
    tabScrollProgress: Float = 0f,
    onSelectTab: (Int) -> Unit = {},
    countLabel: String,
    isGridView: Boolean,
    onToggleGridView: () -> Unit,
    onOpenSort: () -> Unit,
    modifier: Modifier = Modifier,
    showTabs: Boolean = true,
    viewModeMenu: @Composable () -> Unit = {},
    sortMenu: @Composable () -> Unit = {},
    overflowAction: (@Composable () -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (showTabs && tabs.size > 1) {
            MikaSecondaryTabRow(
                tabs = tabs,
                selectedTabIndex = selectedTabIndex,
                tabScrollProgress = tabScrollProgress,
                onSelectTab = onSelectTab,
                tabTestTagProvider = { index, _ -> "videos_tab_$index" },
                indicatorTestTag = "videos_tab_indicator"
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                modifier = Modifier.testTag("videos_count_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = MikaIcons.VideoLinear,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("videos_count_label")
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Box {
                    IconButton(
                        onClick = onToggleGridView,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("videos_view_mode_toggle")
                    ) {
                        Icon(
                            imageVector = if (isGridView) MikaIcons.GridView else MikaIcons.ListView,
                            contentDescription = "Change video layout",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    viewModeMenu()
                }
                Box {
                    IconButton(
                        onClick = onOpenSort,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("videos_sort_button")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Sort,
                            contentDescription = "Sort videos",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    sortMenu()
                }
                overflowAction?.invoke()
            }
        }
    }
}
