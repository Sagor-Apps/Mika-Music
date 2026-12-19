package dev.sagor.mika.ui.screens

import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.model.Album
import dev.sagor.mika.model.Artist
import dev.sagor.mika.model.Song

internal fun formatRelativeBadge(elapsedMs: Long): String {
    val sec = (elapsedMs / 1000L).coerceAtLeast(0L)
    return when {
        sec < 45L -> "a few seconds"
        sec < 90L -> "a minute"
        sec < 3600L -> "${sec / 60L} min"
        sec < 86_400L -> "${sec / 3600L} hours"
        else -> "${sec / 86_400L} days"
    }
}

internal fun formatDaysAgoBadge(elapsedMs: Long): String {
    val days = (elapsedMs / 86_400_000L).coerceAtLeast(0L)
    return when {
        days == 0L -> "today"
        days == 1L -> "1 day"
        else -> "$days days"
    }
}

internal fun computeRandomSongs(
    allSongs: List<Song>,
    seed: Long,
    limit: Int = 18
): List<Song> {
    if (allSongs.isEmpty() || limit <= 0) return emptyList()
    return allSongs.shuffled(kotlin.random.Random(seed)).take(limit)
}

internal fun computeUnplayedSongs(
    allSongs: List<Song>,
    limit: Int = 18
): List<Song> {
    if (allSongs.isEmpty() || limit <= 0) return emptyList()
    return allSongs
        .filter { it.playCount <= 0 && it.lastPlayedAt <= 0L }
        .sortedByDescending { it.dateAddedSec }
        .take(limit)
}

internal fun computeMostPlayedSongs(
    allSongs: List<Song>,
    playHistory: List<PlayHistoryEntity>,
    mostPlayedFallback: List<Song>,
    dayWindow: Int?,
    nowMs: Long,
    limit: Int = 18
): List<Song> {
    if (allSongs.isEmpty() || limit <= 0) return emptyList()
    if (dayWindow == null) {
        val ranked = allSongs
            .filter { it.playCount > 0 }
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.lastPlayedAt })
        return ranked.ifEmpty { mostPlayedFallback }.take(limit)
    }
    val songMap = allSongs.associateBy { it.id }
    val cutoffMs = nowMs - dayWindow * 86_400_000L
    val fromHistory = playHistory
        .filter { it.playedAt >= cutoffMs }
        .groupBy { it.songId }
        .entries
        .mapNotNull { (id, entries) -> songMap[id]?.let { it to entries.size } }
        .sortedByDescending { it.second }
        .map { (song, cnt) -> song.copy(playCount = maxOf(song.playCount, cnt)) }

    if (fromHistory.isNotEmpty()) {
        return fromHistory.take(limit)
    }
    val playedInWindow = allSongs
        .filter { it.playCount > 0 && (it.lastPlayedAt == 0L || it.lastPlayedAt >= cutoffMs) }
        .sortedByDescending { it.playCount }
    return playedInWindow.ifEmpty { mostPlayedFallback }.take(limit)
}

internal fun computeTopArtists(
    artists: List<Artist>,
    allSongs: List<Song>,
    playHistory: List<PlayHistoryEntity>,
    limit: Int = 15
): List<Artist> {
    if (artists.isEmpty() || limit <= 0) return emptyList()
    val historyBySong = playHistory.groupingBy { it.songId }.eachCount()
    val playsByArtistId = HashMap<Long, Int>()
    allSongs.forEach { song ->
        val plays = maxOf(song.playCount, historyBySong[song.id] ?: 0)
        playsByArtistId[song.artistId] = (playsByArtistId[song.artistId] ?: 0) + plays
    }
    return artists
        .filter { it.songCount > 0 }
        .sortedWith(
            compareByDescending<Artist> { playsByArtistId[it.id] ?: 0 }
                .thenByDescending { it.songCount }
                .thenBy { it.name.lowercase() }
        )
        .take(limit)
}

internal fun computeTopAlbums(
    albums: List<Album>,
    allSongs: List<Song>,
    playHistory: List<PlayHistoryEntity>,
    limit: Int = 15
): List<Album> {
    if (albums.isEmpty() || limit <= 0) return emptyList()
    val historyBySong = playHistory.groupingBy { it.songId }.eachCount()
    val playsByAlbumId = HashMap<Long, Int>()
    allSongs.forEach { song ->
        val plays = maxOf(song.playCount, historyBySong[song.id] ?: 0)
        playsByAlbumId[song.albumId] = (playsByAlbumId[song.albumId] ?: 0) + plays
    }
    return albums
        .filter { it.trackCount > 0 }
        .sortedWith(
            compareByDescending<Album> { playsByAlbumId[it.id] ?: 0 }
                .thenByDescending { it.trackCount }
                .thenBy { it.name.lowercase() }
        )
        .take(limit)
}

internal fun computeMoodSongs(
    allSongs: List<Song>,
    selectedMood: String = "All",
    limit: Int = 18
): List<Song> {
    if (allSongs.isEmpty() || limit <= 0) return emptyList()
    val tagged = allSongs.filter { it.mood.isNotBlank() }
    val filtered = if (selectedMood.equals("All", ignoreCase = true)) {
        tagged.sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.rating })
    } else {
        tagged.filter { it.mood.trim().equals(selectedMood.trim(), ignoreCase = true) }
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.rating })
    }
    return filtered.take(limit)
}

internal fun computeRatedSongs(
    allSongs: List<Song>,
    minRating: Int = 1,
    limit: Int = 18
): List<Song> {
    if (allSongs.isEmpty() || limit <= 0) return emptyList()
    val threshold = minRating.coerceAtLeast(1)
    return allSongs
        .filter { it.rating >= threshold }
        .sortedWith(compareByDescending<Song> { it.rating }.thenByDescending { it.playCount })
        .take(limit)
}
