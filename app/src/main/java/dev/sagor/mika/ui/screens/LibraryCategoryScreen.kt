package dev.sagor.mika.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.SongRow
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaMiniPlayerBottomInset

enum class LibraryCategoryMode(val title: String, val emptyHint: String) {
    MOODS("Moods", "Assign moods to tracks from the player or song menu to group them here."),
    TAGS("Tags", "Tracks organized by genre, mood, and metadata tags appear here."),
    RATING("Rating", "Rate your tracks from 1 to 5 stars to browse them here."),
    COMPOSERS("Composers", "Tracks with composer metadata will appear grouped here."),
    YEARS("Years", "Tracks with release year metadata will appear grouped here.")
}

@Composable
fun LibraryCategoryScreen(
    mode: LibraryCategoryMode,
    allSongs: List<Song>,
    songComposersById: Map<Long, String> = emptyMap(),
    currentSongId: Long?,
    isPlaying: Boolean,
    showLyricsBadges: Boolean,
    onBack: () -> Unit,
    onPlayAll: (List<Song>, Boolean) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    onLyricsBadgeLongClick: ((Song) -> Unit)? = null,
    showLikeButton: Boolean = false,
    swipeLeftAction: TrackSwipeAction = TrackSwipeAction.NONE,
    swipeRightAction: TrackSwipeAction = TrackSwipeAction.NONE,
    onToggleFavorite: (Song) -> Unit = {},
    onExecuteSwipeAction: (Song, TrackSwipeAction) -> Unit = { _, _ -> },
    onRateAndMood: (Song) -> Unit = {}
) {
    val chips = remember(mode, allSongs, songComposersById) {
        when (mode) {
            LibraryCategoryMode.MOODS -> {
                val moods = allSongs
                    .mapNotNull { it.mood.trim().takeIf(String::isNotEmpty) }
                    .distinct()
                    .sorted()
                listOf("All") + moods
            }
            LibraryCategoryMode.TAGS -> {
                val tags = buildSet {
                    allSongs.forEach { song ->
                        song.genre.trim().takeIf { it.isNotEmpty() && !it.equals("<unknown>", ignoreCase = true) }?.let(::add)
                        song.mood.trim().takeIf { it.isNotEmpty() }?.let(::add)
                    }
                }.sorted()
                listOf("All") + tags
            }
            LibraryCategoryMode.RATING -> {
                listOf("All Rated", "5 ★", "4+ ★", "3+ ★", "2+ ★", "1+ ★")
            }
            LibraryCategoryMode.COMPOSERS -> {
                val composers = allSongs
                    .mapNotNull { songComposersById[it.id]?.trim()?.takeIf(String::isNotEmpty) }
                    .distinct()
                    .sorted()
                listOf("All") + composers
            }
            LibraryCategoryMode.YEARS -> {
                val years = allSongs
                    .mapNotNull { it.year.takeIf { y -> y > 0 }?.toString() }
                    .distinct()
                    .sortedDescending()
                listOf("All") + years
            }
        }
    }

    var selectedChip by remember(mode, chips) {
        mutableStateOf(chips.firstOrNull() ?: "All")
    }

    val filteredSongs = remember(mode, allSongs, songComposersById, selectedChip) {
        when (mode) {
            LibraryCategoryMode.MOODS -> {
                val tagged = allSongs.filter { it.mood.isNotBlank() }
                if (selectedChip == "All") tagged
                else tagged.filter { it.mood.trim().equals(selectedChip, ignoreCase = true) }
            }
            LibraryCategoryMode.TAGS -> {
                val tagged = allSongs.filter {
                    (it.genre.isNotBlank() && !it.genre.equals("<unknown>", ignoreCase = true)) || it.mood.isNotBlank()
                }
                if (selectedChip == "All") tagged
                else tagged.filter {
                    it.genre.trim().equals(selectedChip, ignoreCase = true) ||
                        it.mood.trim().equals(selectedChip, ignoreCase = true)
                }
            }
            LibraryCategoryMode.RATING -> {
                val minStars = when (selectedChip) {
                    "5 ★" -> 5
                    "4+ ★" -> 4
                    "3+ ★" -> 3
                    "2+ ★" -> 2
                    else -> 1
                }
                allSongs.filter { it.rating >= minStars }.sortedByDescending { it.rating }
            }
            LibraryCategoryMode.COMPOSERS -> {
                val withComposer = allSongs.filter { !songComposersById[it.id].isNullOrBlank() }
                if (selectedChip == "All") withComposer
                else withComposer.filter {
                    songComposersById[it.id]?.trim().equals(selectedChip, ignoreCase = true)
                }
            }
            LibraryCategoryMode.YEARS -> {
                val withYear = allSongs.filter { it.year > 0 }.sortedByDescending { it.year }
                if (selectedChip == "All") withYear
                else withYear.filter { it.year.toString() == selectedChip }
            }
        }
    }

    val emptyIcon = when (mode) {
        LibraryCategoryMode.MOODS -> MikaIcons.Mood
        LibraryCategoryMode.TAGS -> MikaIcons.TagEdit
        LibraryCategoryMode.RATING -> MikaIcons.Star
        LibraryCategoryMode.COMPOSERS -> MikaIcons.Edit
        LibraryCategoryMode.YEARS -> MikaIcons.Calendar
    }
    val miniInset = LocalMikaMiniPlayerBottomInset.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MikaScreenHeader(
                title = mode.title,
                onNavigationClick = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("library_category_screen_${mode.name.lowercase()}")
        ) {
            if (chips.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(chips, key = { it }) { chip ->
                        FilterChip(
                            selected = selectedChip == chip,
                            onClick = { selectedChip = chip },
                            label = { Text(chip, fontWeight = FontWeight.SemiBold, maxLines = 1) },
                            modifier = Modifier.testTag("category_chip_${chip.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            }

            if (filteredSongs.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp)
                        .testTag("library_category_empty"),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = emptyIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "No Tracks in ${mode.title}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = mode.emptyHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val listState = dev.sagor.mika.ui.components.rememberPersistentLazyListState("library_category_${mode.name}")
                MikaVerticalFastScroller(
                    listState = listState,
                    totalItems = filteredSongs.size + 1,
                    sectionLabelProvider = { idx ->
                        filteredSongs.getOrNull((idx - 1).coerceAtLeast(0))?.title?.trim()?.firstOrNull()?.uppercase()
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 10.dp,
                            end = 10.dp,
                            top = 4.dp,
                            bottom = 120.dp + miniInset
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        item(key = "category_actions") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = { onPlayAll(filteredSongs, false) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play All", fontWeight = FontWeight.Bold)
                                }
                                FilledTonalButton(
                                    onClick = { onPlayAll(filteredSongs, true) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(MikaIcons.Shuffle, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Shuffle", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        items(filteredSongs, key = { it.id }, contentType = { "song_row" }) { song ->
                            SongRow(
                                song = song,
                                isCurrentTrack = song.id == currentSongId,
                                isPlaying = isPlaying,
                                isSelectionMode = false,
                                isSelected = false,
                                showLyricsBadge = showLyricsBadges,
                                onClick = { onPlaySong(song, filteredSongs) },
                                onLongClick = {},
                                onMoreClick = { onSongMoreClick(song) },
                                onLyricsBadgeLongClick = onLyricsBadgeLongClick?.let { cb -> { cb(song) } },
                                showLikeButton = showLikeButton,
                                swipeLeftAction = swipeLeftAction,
                                swipeRightAction = swipeRightAction,
                                onToggleFavorite = onToggleFavorite,
                                onExecuteSwipeAction = onExecuteSwipeAction,
                                onRateAndMood = onRateAndMood
                            )
                        }
                    }
                }
            }
        }
    }
}
