package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.icons.MikaIcons

/**
 * Unified multi-selection contextual action bar used across Library, Home, Folders, Search,
 * Album, Artist, Genre, Playlist, and Collection screens.
 */
@Composable
fun MikaSelectionTopBar(
    selectedCount: Int,
    onClearSelection: () -> Unit,
    onSelectAllVisible: () -> Unit,
    onInvertSelection: (() -> Unit)? = null,
    onBulkFavorite: () -> Unit,
    onBulkEditTags: () -> Unit,
    onBulkAddToQueue: () -> Unit,
    onBulkAddToPlaylist: () -> Unit,
    onBulkCopyOrMove: (() -> Unit)? = null,
    onBulkHide: () -> Unit,
    onBulkMoveToTrash: () -> Unit,
    applyStatusBarsPadding: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("mika_selection_top_bar")
    ) {
        val rowMod = if (applyStatusBarsPadding) {
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp)
        }
        Row(
            modifier = rowMod,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MikaTooltipIconButton(
                description = "Cancel selection",
                onClick = onClearSelection,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("selection_clear_button")
            ) {
                Icon(MikaIcons.Close, contentDescription = "Cancel selection", modifier = Modifier.size(22.dp))
            }
            Text(
                text = "$selectedCount selected",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 6.dp)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MikaTooltipIconButton(
                    description = "Select all",
                    onClick = onSelectAllVisible,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(MikaIcons.SelectAll, contentDescription = "Select all", modifier = Modifier.size(22.dp))
                }
                if (onInvertSelection != null) {
                    MikaTooltipIconButton(
                        description = "Invert selection",
                        onClick = onInvertSelection,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("selection_invert_button")
                    ) {
                        Icon(MikaIcons.SwapHorizontal, contentDescription = "Invert selection", modifier = Modifier.size(22.dp))
                    }
                }
                MikaTooltipIconButton(
                    description = "Favorite selected",
                    onClick = onBulkFavorite,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(MikaIcons.HeartBold, contentDescription = "Favorite selected", modifier = Modifier.size(22.dp))
                }
                MikaTooltipIconButton(
                    description = "Edit tags",
                    onClick = onBulkEditTags,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("bulk_edit_tags_button")
                ) {
                    Icon(MikaIcons.TagEdit, contentDescription = "Edit tags for selected", modifier = Modifier.size(22.dp))
                }
                MikaTooltipIconButton(
                    description = "Add to queue",
                    onClick = onBulkAddToQueue,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(MikaIcons.Queue, contentDescription = "Add selected to queue", modifier = Modifier.size(22.dp))
                }
                MikaTooltipIconButton(
                    description = "Add to playlist",
                    onClick = onBulkAddToPlaylist,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(MikaIcons.PlaylistAdd, contentDescription = "Add selected to playlist", modifier = Modifier.size(22.dp))
                }
                if (onBulkCopyOrMove != null) {
                    MikaTooltipIconButton(
                        description = "Copy or move to folder",
                        onClick = onBulkCopyOrMove,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("bulk_copy_move_button")
                    ) {
                        Icon(MikaIcons.FolderAdd, contentDescription = "Copy or move selected to folder", modifier = Modifier.size(22.dp))
                    }
                }
                MikaTooltipIconButton(
                    description = "Hide selected",
                    onClick = onBulkHide,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("bulk_hide_button")
                ) {
                    Icon(MikaIcons.EyeSlash, contentDescription = "Hide selected", modifier = Modifier.size(22.dp))
                }
                MikaTooltipIconButton(
                    description = "Move to trash",
                    onClick = onBulkMoveToTrash,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        MikaIcons.Trash,
                        contentDescription = "Move selected to trash",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
