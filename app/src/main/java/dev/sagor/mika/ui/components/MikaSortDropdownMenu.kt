package dev.sagor.mika.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.SortField
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.mikaScaledIcon

/**
 * Shared compact sort dropdown built on [MikaDropdownMenu].
 * Renders an inline Ascending / Descending toggle followed by the selectable sort fields.
 */
@Composable
fun <T> MikaSortDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    fields: List<T>,
    currentField: T,
    currentDirection: SortDirection,
    labelProvider: (T) -> String,
    onSelect: (T, SortDirection) -> Unit,
    modifier: Modifier = Modifier,
    iconProvider: ((T) -> ImageVector)? = null,
    alignEnd: Boolean = true,
    minWidth: Dp = 188.dp,
    maxWidth: Dp = 264.dp
) {
    val accent = MaterialTheme.colorScheme.primary
    MikaDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        alignEnd = alignEnd,
        minWidth = minWidth,
        maxWidth = maxWidth,
        contentPadding = PaddingValues(6.dp),
        modifier = modifier.testTag("mika_sort_dropdown")
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                SortDirection.entries.forEach { dir ->
                    val selected = dir == currentDirection
                    Surface(
                        onClick = { onSelect(currentField, dir) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) accent else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sort_direction_${dir.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (dir == SortDirection.ASCENDING) {
                                    MikaIcons.ArrowUp
                                } else {
                                    MikaIcons.ArrowDown
                                },
                                contentDescription = dir.label,
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = dir.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        MikaDropdownDivider()

        fields.forEach { field ->
            val selected = field == currentField
            val fieldLabel = labelProvider(field)
            val fieldTag = "sort_option_${fieldLabel.lowercase().replace(" ", "_")}"
            val leading = iconProvider?.invoke(field)
            MikaDropdownMenuItem(
                selected = selected,
                leadingIcon = leading?.let { vec ->
                    {
                        Icon(
                            imageVector = vec,
                            contentDescription = null,
                            modifier = Modifier.size(mikaScaledIcon(18.dp))
                        )
                    }
                },
                text = {
                    Text(
                        text = fieldLabel,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = if (selected) {
                    {
                        Icon(
                            imageVector = MikaIcons.Check,
                            contentDescription = "Selected",
                            modifier = Modifier.size(mikaScaledIcon(16.dp))
                        )
                    }
                } else null,
                onClick = {
                    onSelect(field, currentDirection)
                    onDismissRequest()
                },
                modifier = Modifier.testTag(fieldTag)
            )
        }
    }
}

@Composable
fun SongSortDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    currentField: SortField,
    currentDirection: SortDirection,
    onSelect: (SortField, SortDirection) -> Unit,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = true
) {
    MikaSortDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        fields = SortField.entries,
        currentField = currentField,
        currentDirection = currentDirection,
        labelProvider = { it.label },
        iconProvider = { field ->
            when (field) {
                SortField.TITLE -> MikaIcons.MusicNote
                SortField.ARTIST -> MikaIcons.User
                SortField.ALBUM -> MikaIcons.Disc
                SortField.GENRE -> MikaIcons.Category
                SortField.DURATION -> MikaIcons.Clock
                SortField.YEAR -> MikaIcons.Calendar
                SortField.TRACK_NUMBER -> MikaIcons.Sort
                SortField.FILE_SIZE -> MikaIcons.AudioSquare
                SortField.DATE_ADDED -> MikaIcons.AddCircle
                SortField.DATE_MODIFIED -> MikaIcons.Edit
                SortField.RATING -> MikaIcons.Star
                SortField.RECENTLY_PLAYED -> MikaIcons.Clock
                SortField.MOST_PLAYED -> MikaIcons.StatusUp
            }
        },
        onSelect = onSelect,
        alignEnd = alignEnd,
        modifier = modifier
    )
}
