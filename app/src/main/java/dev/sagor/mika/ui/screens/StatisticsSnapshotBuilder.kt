package dev.sagor.mika.ui.screens

import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.model.Album
import dev.sagor.mika.model.LibraryStats
import dev.sagor.mika.model.Song
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

internal enum class StatsPeriodFilter(val label: String, val days: Int?) {
    WEEK("Week", 7),
    MONTH("Month", 30),
    THREE_MONTHS("3 Months", 90),
    SIX_MONTHS("6 Months", 180),
    YEAR("Year", 365),
    ALL("All", null)
}

internal data class ComputedStatsSnapshot(
    val totalListens: Int,
    val totalListenMs: Long,
    val uniqueTrackCount: Int,
    val uniqueArtistCount: Int,
    val activeDaysCount: Int,
    val totalSpanDays: Int,
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val busiestDayText: String,
    val monthlyCounts: IntArray,
    val cumulativeCurve: List<Float>,
    val rangeStartLabel: String,
    val rangeMidLabel: String,
    val rangeEndLabel: String,
    val heatmapWeeks: List<IntArray>,
    val heatmapMonthHeaders: List<String>,
    val hourCounts: IntArray,
    val weekdayCounts: IntArray,
    val dayHourMatrix: Array<IntArray>,
    val peakHourLabel: String,
    val peakDayLabel: String,
    val repeatRatePct: Int,
    val tracksOver1: Int,
    val tracksOver10: Int,
    val libraryReachPct: Int,
    val unplayedCount: Int,
    val firstListenTimeLabel: String,
    val lastListenTimeLabel: String,
    val obsessionEntries: List<Pair<Song, Pair<Int, String>>>,
    val discoveryEntries: List<Pair<Song, Pair<Int, String>>>,
    val completedAlbums: List<Triple<String, Int, Int>>,
    val streakSong: Pair<Song, Int>?
)

internal fun buildStatsSnapshot(
    stats: LibraryStats,
    songs: List<Song>,
    albums: List<Album>,
    history: List<PlayHistoryEntity>,
    period: StatsPeriodFilter
): ComputedStatsSnapshot {
    val nowMs = System.currentTimeMillis()
    val cutoffMs = period.days?.let { nowMs - it * 86_400_000L } ?: 0L
    val filteredHistory = history
        .filter { it.playedAt >= cutoffMs }
        .sortedBy { it.playedAt }

    val songMap = songs.associateBy { it.id }
    val dateFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
    val timeFmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
    val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    val cal = Calendar.getInstance()
    val currentYear = cal.get(Calendar.YEAR)

    val monthlyCounts = IntArray(12)
    val hourCounts = IntArray(24)
    val weekdayCounts = IntArray(7)
    val dayHourMatrix = Array(7) { IntArray(24) }
    val dayPlayCounts = linkedMapOf<String, Int>()
    val songPlayCountsFromHistory = HashMap<Long, Int>()
    val songFirstPlayAt = HashMap<Long, Long>()

    filteredHistory.forEach { entry ->
        cal.timeInMillis = entry.playedAt
        if (cal.get(Calendar.YEAR) == currentYear || period != StatsPeriodFilter.ALL) {
            monthlyCounts[cal.get(Calendar.MONTH)]++
        }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val dow = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
        hourCounts[hour]++
        weekdayCounts[dow]++
        dayHourMatrix[dow][hour]++

        val dayKey = dayKeyFmt.format(Date(entry.playedAt))
        dayPlayCounts[dayKey] = (dayPlayCounts[dayKey] ?: 0) + 1
        songPlayCountsFromHistory[entry.songId] = (songPlayCountsFromHistory[entry.songId] ?: 0) + 1
        songFirstPlayAt.putIfAbsent(entry.songId, entry.playedAt)
    }

    // Fallback to Song.lastPlayedAt / playCount when play_history table is empty
    if (filteredHistory.isEmpty()) {
        songs.filter { it.playCount > 0 }.forEach { song ->
            val ts = if (song.lastPlayedAt > 0L) song.lastPlayedAt else song.dateAddedSec * 1000L
            cal.timeInMillis = ts
            monthlyCounts[cal.get(Calendar.MONTH)] += song.playCount
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val dow = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
            hourCounts[hour] += song.playCount
            weekdayCounts[dow] += song.playCount
            dayHourMatrix[dow][hour] += song.playCount
            val dayKey = dayKeyFmt.format(Date(ts))
            dayPlayCounts[dayKey] = (dayPlayCounts[dayKey] ?: 0) + song.playCount
        }
    }

    // Build cumulative curve (12 buckets)
    val totalHistoryPlays = filteredHistory.size.takeIf { it > 0 } ?: maxOf(stats.totalPlayEvents, stats.totalPlayCountSum)
    val cumulativeCurve = if (filteredHistory.size >= 2) {
        val buckets = 12
        val minT = filteredHistory.first().playedAt
        val spanT = (filteredHistory.last().playedAt - minT).coerceAtLeast(1L)
        val counts = IntArray(buckets)
        filteredHistory.forEach { e ->
            val b = (((e.playedAt - minT).toDouble() / spanT) * (buckets - 1)).toInt().coerceIn(0, buckets - 1)
            counts[b]++
        }
        var running = 0f
        counts.map {
            running += it
            running
        }
    } else {
        listOf(0f, totalHistoryPlays * 0.2f, totalHistoryPlays * 0.55f, totalHistoryPlays.toFloat())
    }

    // Build 18-week trailing heatmap grid
    val weekCount = 18
    val heatmapCal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        val dowOffset = get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        add(Calendar.DAY_OF_YEAR, -dowOffset - (weekCount - 1) * 7)
    }
    val monthFmt = SimpleDateFormat("MMM", Locale.getDefault())
    var prevMonth = -1
    val monthHeaders = mutableListOf<String>()
    val heatmapWeeks = List(weekCount) {
        val m = heatmapCal.get(Calendar.MONTH)
        if (m != prevMonth) {
            monthHeaders.add(monthFmt.format(heatmapCal.time))
            prevMonth = m
        } else {
            monthHeaders.add("")
        }
        IntArray(7) {
            val key = dayKeyFmt.format(heatmapCal.time)
            val v = dayPlayCounts[key] ?: 0
            heatmapCal.add(Calendar.DAY_OF_YEAR, 1)
            v
        }
    }

    // Streaks
    val sortedDays = dayPlayCounts.keys.sorted()
    var longestStreak = if (sortedDays.isEmpty()) 0 else 1
    var runStreak = 1
    for (i in 1 until sortedDays.size) {
        val d1 = dayKeyFmt.parse(sortedDays[i - 1])?.time ?: 0L
        val d2 = dayKeyFmt.parse(sortedDays[i])?.time ?: 0L
        if (d2 - d1 in 80_000_000L..92_000_000L) {
            runStreak++
            if (runStreak > longestStreak) longestStreak = runStreak
        } else {
            runStreak = 1
        }
    }
    val currentStreak = runStreak.takeIf { sortedDays.isNotEmpty() } ?: 0
    val busiestEntry = dayPlayCounts.maxByOrNull { it.value }
    val busiestDayText = busiestEntry?.let { "${it.key} (${it.value})" } ?: "No sessions"

    val peakHour = hourCounts.indices.maxByOrNull { hourCounts[it] } ?: 20
    val peakHourLabel = when {
        peakHour == 0 -> "12 AM"
        peakHour < 12 -> "$peakHour AM"
        peakHour == 12 -> "12 PM"
        else -> "${peakHour - 12} PM"
    }
    val dayNames = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val peakDow = weekdayCounts.indices.maxByOrNull { weekdayCounts[it] } ?: 4

    val topTrackPairs = if (songPlayCountsFromHistory.isNotEmpty()) {
        songPlayCountsFromHistory.entries
            .mapNotNull { (id, cnt) -> songMap[id]?.let { it to cnt } }
            .sortedByDescending { it.second }
    } else {
        songs.filter { it.playCount > 0 }
            .sortedByDescending { it.playCount }
            .map { it to it.playCount }
            .ifEmpty { stats.topPlayedSongs.map { it to it.playCount } }
    }

    val repeatTracks = songs.count { it.playCount > 1 }
    val heavyTracks = songs.count { it.playCount >= 10 }
    val totalPlaysSum = topTrackPairs.sumOf { it.second }.coerceAtLeast(stats.totalPlayCountSum)
    val repeatRate = if (totalPlaysSum > 0 && topTrackPairs.isNotEmpty()) {
        (((totalPlaysSum - topTrackPairs.size).coerceAtLeast(0).toFloat() / totalPlaysSum.toFloat()) * 100f).roundToInt()
    } else 0
    val libraryReach = if (songs.isNotEmpty()) {
        ((songs.count { it.playCount > 0 }.toFloat() / songs.size.toFloat()) * 100f).roundToInt()
    } else 0

    val albumStats = albums
        .map { alb ->
            val albumSongs = songs.filter { it.albumId == alb.id }
            Triple(alb.name.ifBlank { "Unknown Album" }, alb.trackCount, albumSongs.sumOf { it.playCount })
        }
        .sortedByDescending { maxOf(it.third, it.second) }

    val obsessionList = topTrackPairs.take(15).map { (song, cnt) ->
        val d = if (song.lastPlayedAt > 0L) dateFmt.format(Date(song.lastPlayedAt)) else "Library"
        song to (cnt to d)
    }
    val discoveryList = songs
        .sortedByDescending { songFirstPlayAt[it.id] ?: (it.dateAddedSec * 1000L) }
        .take(8)
        .map { song ->
            val ts = songFirstPlayAt[song.id] ?: (song.dateAddedSec * 1000L)
            val d = if (ts > 0L) dateFmt.format(Date(ts)) else "New"
            song to (song.playCount.coerceAtLeast(1) to d)
        }

    val startLabel = filteredHistory.firstOrNull()?.let { dateFmt.format(Date(it.playedAt)) } ?: "Start"
    val endLabel = filteredHistory.lastOrNull()?.let { dateFmt.format(Date(it.playedAt)) } ?: "Today"
    val midLabel = if (filteredHistory.size >= 2) {
        dateFmt.format(Date((filteredHistory.first().playedAt + filteredHistory.last().playedAt) / 2L))
    } else ""

    val listenMs = topTrackPairs.sumOf { (s, c) -> s.durationMs.coerceAtLeast(0L) * c }

    return ComputedStatsSnapshot(
        totalListens = totalPlaysSum,
        totalListenMs = listenMs,
        uniqueTrackCount = topTrackPairs.size.takeIf { it > 0 } ?: stats.songsPlayedCount,
        uniqueArtistCount = topTrackPairs.map { it.first.artist }.distinct().size.takeIf { it > 0 } ?: stats.artistsCount,
        activeDaysCount = dayPlayCounts.size,
        totalSpanDays = (period.days ?: 365).coerceAtLeast(dayPlayCounts.size),
        currentStreakDays = currentStreak,
        longestStreakDays = longestStreak,
        busiestDayText = busiestDayText,
        monthlyCounts = monthlyCounts,
        cumulativeCurve = cumulativeCurve,
        rangeStartLabel = startLabel,
        rangeMidLabel = midLabel,
        rangeEndLabel = endLabel,
        heatmapWeeks = heatmapWeeks,
        heatmapMonthHeaders = monthHeaders,
        hourCounts = hourCounts,
        weekdayCounts = weekdayCounts,
        dayHourMatrix = dayHourMatrix,
        peakHourLabel = peakHourLabel,
        peakDayLabel = dayNames[peakDow],
        repeatRatePct = repeatRate,
        tracksOver1 = repeatTracks,
        tracksOver10 = heavyTracks,
        libraryReachPct = libraryReach,
        unplayedCount = (stats.totalSongs - stats.songsPlayedCount).coerceAtLeast(0),
        firstListenTimeLabel = filteredHistory.firstOrNull()?.let { timeFmt.format(Date(it.playedAt)) } ?: "—",
        lastListenTimeLabel = filteredHistory.lastOrNull()?.let { timeFmt.format(Date(it.playedAt)) } ?: "—",
        obsessionEntries = obsessionList,
        discoveryEntries = discoveryList,
        completedAlbums = albumStats,
        streakSong = topTrackPairs.firstOrNull()
    )
}

internal fun formatStatsHoursMinutes(durationMs: Long): String {
    val totalMin = (durationMs / 60_000L).coerceAtLeast(0L)
    val hrs = totalMin / 60L
    val mins = totalMin % 60L
    return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
}
