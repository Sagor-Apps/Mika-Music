package dev.sagor.mika.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.icons.MikaIcons
import kotlin.math.abs

enum class QueueAddTrackMode(val label: String) {
    RANDOM("Random"),
    TIME_RANGE("Time Range"),
    MOOD("Mood"),
    RATINGS("Ratings"),
    SIMILAR_TRACKS("Similar Tracks"),
    RECOMMENDED("Recommended")
}

enum class QueueClearMode(val label: String) {
    DUPLICATED_TRACKS("Duplicated Tracks"),
    PREVIOUS("Previous"),
    NEXT("Next"),
    ALL("All")
}

object QueueSmartGenerator {

    fun pickRandomTracks(
        allSongs: List<Song>,
        queuedIds: Set<Long>,
        count: Int = 15
    ): List<Song> {
        val unqueued = allSongs.filter { it.id !in queuedIds }
        val pool = if (unqueued.isNotEmpty()) unqueued else allSongs
        return pool.shuffled().take(count.coerceAtLeast(1))
    }

    fun pickTracksByTimeRange(
        allSongs: List<Song>,
        playHistory: List<PlayHistoryEntity>,
        sinceEpochMs: Long,
        untilEpochMs: Long = Long.MAX_VALUE
    ): List<Song> {
        if (allSongs.isEmpty()) return emptyList()
        val songById = allSongs.associateBy { it.id }
        val fromHistory = playHistory
            .asSequence()
            .filter { it.playedAt in sinceEpochMs..untilEpochMs }
            .sortedByDescending { it.playedAt }
            .mapNotNull { songById[it.songId] }
            .distinctBy { it.id }
            .toList()
        if (fromHistory.isNotEmpty()) return fromHistory
        return allSongs
            .filter { it.lastPlayedAt in sinceEpochMs..untilEpochMs }
            .sortedByDescending { it.lastPlayedAt }
    }

    fun availableMoods(allSongs: List<Song>): List<String> =
        allSongs.mapNotNull { it.mood.trim().takeIf { m -> m.isNotEmpty() } }
            .distinctBy { it.lowercase() }
            .sorted()

    fun pickTracksByMood(allSongs: List<Song>, mood: String): List<Song> {
        val target = mood.trim()
        if (target.isEmpty()) return emptyList()
        return allSongs.filter { it.mood.trim().equals(target, ignoreCase = true) }
    }

    fun pickTracksByRating(allSongs: List<Song>, rating: Int): List<Song> {
        val clamped = rating.coerceIn(1, 5)
        return allSongs.filter { it.rating == clamped }
    }

    fun pickSimilarTracks(
        allSongs: List<Song>,
        seed: Song,
        queuedIds: Set<Long>,
        limit: Int = 20
    ): List<Song> {
        val seedArtist = seed.artist.trim().lowercase()
        val seedAlbum = seed.album.trim().lowercase()
        val seedGenre = seed.genre.trim().lowercase()
        val seedMood = seed.mood.trim().lowercase()

        return allSongs
            .asSequence()
            .filter { it.id != seed.id }
            .mapNotNull { candidate ->
                var score = 0
                if (seedArtist.isNotEmpty() && candidate.artist.trim().lowercase() == seedArtist) score += 4
                if (seedAlbum.isNotEmpty() && candidate.album.trim().lowercase() == seedAlbum) score += 3
                if (seedGenre.isNotEmpty() && candidate.genre.trim().lowercase() == seedGenre) score += 3
                if (seedMood.isNotEmpty() && candidate.mood.trim().lowercase() == seedMood) score += 2
                if (score > 0 && seed.durationMs > 0L && candidate.durationMs > 0L) {
                    val diff = abs(seed.durationMs - candidate.durationMs)
                    if (diff <= 60_000L) score += 1
                }
                if (score > 0) {
                    val unqueuedBonus = if (candidate.id !in queuedIds) 1 else 0
                    candidate to (score * 10 + unqueuedBonus)
                } else {
                    null
                }
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(limit)
            .toList()
    }

    /**
     * Finds tracks most frequently listened to within the same session window as [seed],
     * falling back to affinity scoring when history co-occurrences are sparse.
     */
    fun pickRecommendedTracks(
        allSongs: List<Song>,
        seed: Song,
        playHistory: List<PlayHistoryEntity>,
        queuedIds: Set<Long>,
        sessionWindowMs: Long = 30L * 60L * 1000L,
        limit: Int = 20
    ): List<Song> {
        val songById = allSongs.associateBy { it.id }
        val seedTimestamps = playHistory
            .filter { it.songId == seed.id }
            .map { it.playedAt }

        val coOccurrenceCounts = HashMap<Long, Int>()
        if (seedTimestamps.isNotEmpty()) {
            for (entry in playHistory) {
                if (entry.songId == seed.id || entry.songId !in songById) continue
                if (seedTimestamps.any { ts -> abs(entry.playedAt - ts) <= sessionWindowMs }) {
                    coOccurrenceCounts[entry.songId] = (coOccurrenceCounts[entry.songId] ?: 0) + 1
                }
            }
        }

        val fromHistory = coOccurrenceCounts.entries
            .sortedWith(
                compareByDescending<Map.Entry<Long, Int>> { it.value }
                    .thenBy { if (it.key !in queuedIds) 0 else 1 }
            )
            .mapNotNull { songById[it.key] }
            .take(limit)

        if (fromHistory.size >= limit) return fromHistory

        val chosenIds = fromHistory.map { it.id }.toMutableSet().apply { add(seed.id) }
        val fallback = pickSimilarTracks(allSongs, seed, queuedIds, limit = limit * 2)
            .filter { it.id !in chosenIds }
        val combined = (fromHistory + fallback).toMutableList()
        if (combined.size < limit) {
            combined.forEach { chosenIds.add(it.id) }
            val popular = allSongs
                .filter { it.id !in chosenIds }
                .sortedWith(
                    compareByDescending<Song> { it.playCount }
                        .thenByDescending { it.rating }
                        .thenByDescending { it.isFavorite }
                )
                .take(limit - combined.size)
            combined.addAll(popular)
        }
        return combined.take(limit)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QueueAddTracksMenuDialog(
    mode: QueueAddTrackMode,
    allSongs: List<Song>,
    currentSong: Song?,
    playHistory: List<PlayHistoryEntity>,
    queuedIds: Set<Long>,
    onAddSongs: (List<Song>, String) -> Unit,
    onDismiss: () -> Unit
) {
    when (mode) {
        QueueAddTrackMode.RANDOM -> {
            var count by remember { mutableIntStateOf(15) }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Add Random Tracks", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Pick random tracks from your library to append to the queue.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15, 25, 50).forEach { n ->
                                FilterChip(
                                    selected = count == n,
                                    onClick = { count = n },
                                    label = { Text("$n tracks", fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.testTag("queue_add_random_$n")
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val picked = QueueSmartGenerator.pickRandomTracks(allSongs, queuedIds, count)
                            onAddSongs(picked, "random tracks")
                            onDismiss()
                        },
                        enabled = allSongs.isNotEmpty(),
                        modifier = Modifier.testTag("queue_add_random_confirm")
                    ) {
                        Text("Add", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Cancel", fontWeight = FontWeight.Bold) }
                },
                modifier = Modifier.testTag("queue_add_random_dialog")
            )
        }

        QueueAddTrackMode.TIME_RANGE -> {
            var selectedDays by remember { mutableIntStateOf(7) }
            var customDaysText by remember { mutableStateOf("") }
            val effectiveDays = customDaysText.toIntOrNull()?.coerceIn(1, 3650) ?: selectedDays
            val matchedSongs = remember(allSongs, playHistory, effectiveDays) {
                val since = System.currentTimeMillis() - effectiveDays.toLong() * 86_400_000L
                QueueSmartGenerator.pickTracksByTimeRange(allSongs, playHistory, since)
            }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Add by Time Range", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Tracks listened to in the selected window.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "Today" to 1,
                                "7 days" to 7,
                                "30 days" to 30,
                                "90 days" to 90,
                                "1 year" to 365
                            ).forEach { (label, days) ->
                                FilterChip(
                                    selected = customDaysText.isBlank() && selectedDays == days,
                                    onClick = {
                                        customDaysText = ""
                                        selectedDays = days
                                    },
                                    label = { Text(label, fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.testTag("queue_time_range_${days}d")
                                )
                            }
                        }
                        OutlinedTextField(
                            value = customDaysText,
                            onValueChange = { input -> customDaysText = input.filter { it.isDigit() }.take(4) },
                            singleLine = true,
                            label = { Text("Custom days (e.g. 14)") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("queue_time_range_custom_input")
                        )
                        Text(
                            text = if (matchedSongs.isEmpty()) {
                                "No listening history found in the last $effectiveDays day(s)."
                            } else {
                                "${matchedSongs.size} matching track(s) found."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onAddSongs(matchedSongs, "last $effectiveDays day(s)")
                            onDismiss()
                        },
                        enabled = matchedSongs.isNotEmpty(),
                        modifier = Modifier.testTag("queue_time_range_confirm")
                    ) {
                        Text("Add", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Cancel", fontWeight = FontWeight.Bold) }
                },
                modifier = Modifier.testTag("queue_add_time_range_dialog")
            )
        }

        QueueAddTrackMode.MOOD -> {
            val moods = remember(allSongs) { QueueSmartGenerator.availableMoods(allSongs) }
            var selectedMood by remember(moods) { mutableStateOf(moods.firstOrNull().orEmpty()) }
            val matchedSongs = remember(allSongs, selectedMood) {
                QueueSmartGenerator.pickTracksByMood(allSongs, selectedMood)
            }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Add by Mood", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (moods.isEmpty()) {
                            Text(
                                text = "No moods are assigned to library tracks yet. Add a mood to a track to build mood queues.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                moods.forEach { mood ->
                                    FilterChip(
                                        selected = selectedMood.equals(mood, ignoreCase = true),
                                        onClick = { selectedMood = mood },
                                        label = { Text(mood, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.testTag("queue_mood_chip_${mood.lowercase().replace(" ", "_")}")
                                    )
                                }
                            }
                            Text(
                                text = "${matchedSongs.size} track(s) match \"$selectedMood\".",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onAddSongs(matchedSongs, "$selectedMood mood")
                            onDismiss()
                        },
                        enabled = matchedSongs.isNotEmpty(),
                        modifier = Modifier.testTag("queue_mood_confirm")
                    ) {
                        Text("Add", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Close", fontWeight = FontWeight.Bold) }
                },
                modifier = Modifier.testTag("queue_add_mood_dialog")
            )
        }

        QueueAddTrackMode.RATINGS -> {
            var selectedRating by remember { mutableIntStateOf(5) }
            val matchedSongs = remember(allSongs, selectedRating) {
                QueueSmartGenerator.pickTracksByRating(allSongs, selectedRating)
            }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Add by Rating", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (5 downTo 1).forEach { stars ->
                                FilterChip(
                                    selected = selectedRating == stars,
                                    onClick = { selectedRating = stars },
                                    label = { Text("$stars ★", fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.testTag("queue_rating_chip_$stars")
                                )
                            }
                        }
                        Text(
                            text = if (matchedSongs.isEmpty()) {
                                "No tracks rated $selectedRating star(s)."
                            } else {
                                "${matchedSongs.size} track(s) rated $selectedRating star(s)."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onAddSongs(matchedSongs, "$selectedRating-star tracks")
                            onDismiss()
                        },
                        enabled = matchedSongs.isNotEmpty(),
                        modifier = Modifier.testTag("queue_rating_confirm")
                    ) {
                        Text("Add", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Cancel", fontWeight = FontWeight.Bold) }
                },
                modifier = Modifier.testTag("queue_add_ratings_dialog")
            )
        }

        QueueAddTrackMode.SIMILAR_TRACKS,
        QueueAddTrackMode.RECOMMENDED -> {
            val isRecommended = mode == QueueAddTrackMode.RECOMMENDED
            var seedSong by remember(currentSong, allSongs) {
                mutableStateOf(currentSong ?: allSongs.firstOrNull())
            }
            var pickingSeed by remember { mutableStateOf(false) }
            val candidates = remember(allSongs, seedSong, playHistory, queuedIds, isRecommended) {
                val seed = seedSong ?: return@remember emptyList()
                if (isRecommended) {
                    QueueSmartGenerator.pickRecommendedTracks(allSongs, seed, playHistory, queuedIds)
                } else {
                    QueueSmartGenerator.pickSimilarTracks(allSongs, seed, queuedIds)
                }
            }

            if (pickingSeed) {
                AlertDialog(
                    onDismissRequest = { pickingSeed = false },
                    title = { Text("Choose Seed Track", fontWeight = FontWeight.Bold) },
                    text = {
                        LazyColumn(modifier = Modifier.height(320.dp)) {
                            items(allSongs.take(80), key = { it.id }) { song ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            seedSong = song
                                            pickingSeed = false
                                        }
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TrackArtwork(song = song, cornerRadius = 8.dp, modifier = Modifier.size(38.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                        Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { pickingSeed = false }) { Text("Close", fontWeight = FontWeight.Bold) }
                    }
                )
            } else {
                AlertDialog(
                    onDismissRequest = onDismiss,
                    title = {
                        Text(
                            if (isRecommended) "Add Recommended Tracks" else "Add Similar Tracks",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isRecommended) {
                                    "Tracks usually listened to alongside the selected track."
                                } else {
                                    "Tracks matching the selected track's artist, album, genre, or mood."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            seedSong?.let { seed ->
                                Surface(
                                    onClick = { pickingSeed = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("queue_seed_track_picker")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TrackArtwork(song = seed, cornerRadius = 8.dp, modifier = Modifier.size(40.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(seed.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                                            Text("Tap to change seed track", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Icon(MikaIcons.ArrowRight, contentDescription = "Change seed track", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Text(
                                text = if (candidates.isEmpty()) {
                                    "No matching tracks found."
                                } else {
                                    "${candidates.size} track(s) ready to add."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val seedTitle = seedSong?.title ?: "selection"
                                onAddSongs(
                                    candidates,
                                    if (isRecommended) "recommended for $seedTitle" else "similar to $seedTitle"
                                )
                                onDismiss()
                            },
                            enabled = candidates.isNotEmpty(),
                            modifier = Modifier.testTag(if (isRecommended) "queue_recommended_confirm" else "queue_similar_confirm")
                        ) {
                            Text("Add", fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = onDismiss) { Text("Cancel", fontWeight = FontWeight.Bold) }
                    },
                    modifier = Modifier.testTag(if (isRecommended) "queue_add_recommended_dialog" else "queue_add_similar_dialog")
                )
            }
        }
    }
}
