package dev.sagor.mika.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.ui.icons.MikaIcons

/**
 * Shared drag-and-drop reorderable list for Statistics sections backed by [MikaReorderableColumn].
 */
@Composable
fun StatsSectionReorderList(
    orderedSections: List<StatsSectionId>,
    hiddenSections: Set<StatsSectionId>,
    accent: Color,
    useCheckboxVisibilityToggle: Boolean,
    rowTestTagPrefix: String? = null,
    onToggleSectionHidden: (StatsSectionId) -> Unit,
    onReorderSections: (List<StatsSectionId>) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleCount = remember(orderedSections, hiddenSections) {
        orderedSections.count { it !in hiddenSections }
    }

    MikaReorderableColumn(
        items = orderedSections,
        keySelector = { it.name },
        accent = accent,
        spacing = 6.dp,
        allowLongPressDrag = true,
        rowShape = RoundedCornerShape(12.dp),
        onReorder = onReorderSections,
        modifier = modifier,
        rowContainerColor = { sectionId, isDragging ->
            val isVisible = sectionId !in hiddenSections
            when {
                isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                !isVisible -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
        },
        rowBorder = { sectionId, isDragging ->
            val isVisible = sectionId !in hiddenSections
            BorderStroke(
                width = if (isDragging) 1.5.dp else 1.dp,
                color = if (isDragging) {
                    accent.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isVisible) 0.5f else 0.25f)
                }
            )
        },
        rowModifier = { sectionId, _ ->
            Modifier
                .heightIn(min = 50.dp)
                .then(
                    if (rowTestTagPrefix != null) {
                        Modifier.testTag("${rowTestTagPrefix}${sectionId.name.lowercase()}")
                    } else {
                        Modifier
                    }
                )
        }
    ) { sectionId, _, isDragging, handleModifier ->
        val isVisible = sectionId !in hiddenSections
        val isLastVisible = isVisible && visibleCount <= 1

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isLastVisible) { onToggleSectionHidden(sectionId) }
                .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .then(handleModifier)
                    .testTag("stats_drag_handle_${sectionId.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = MikaIcons.DragHandle,
                    contentDescription = "Drag to reorder ${sectionId.label}",
                    tint = if (isDragging) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = sectionId.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isVisible) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (useCheckboxVisibilityToggle) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Checkbox(
                        checked = isVisible,
                        enabled = !isLastVisible,
                        onCheckedChange = { if (!isLastVisible) onToggleSectionHidden(sectionId) }
                    )
                }
            } else {
                IconButton(
                    onClick = { if (!isLastVisible) onToggleSectionHidden(sectionId) },
                    enabled = !isLastVisible,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isVisible) MikaIcons.Eye else MikaIcons.EyeSlash,
                        contentDescription = if (isVisible) "Hide ${sectionId.label}" else "Show ${sectionId.label}",
                        tint = if (isVisible) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
