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

internal enum class StatsPeriodFilter(val label: String, val fullLabel: String, val days: Int) {
    DAY("Day", "Today", 1),
    WEEK("Week", "Last 7 days", 7),
    THREE_MONTHS("3M", "Last 3 months", 90),
    SIX_MONTHS("6M", "Last 6 months", 180),
    YEAR("Year", "Last 12 months", 365)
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
    val avgDailyMinutes: Long,
    val busiestDayText: String,
    val weekDayLabels: List<String>,
    val weekDayCounts: IntArray,
    val todayHourCounts: IntArray,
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

private fun startOfDayMs(timeMs: Long): Long {
    val c = Calendar.getInstance().apply {
        timeInMillis = timeMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return c.timeInMillis
}

internal fun buildStatsSnapshot(
    stats: LibraryStats,
    songs: List<Song>,
    albums: List<Album>,
    history: List<PlayHistoryEntity>,
    period: StatsPeriodFilter
): ComputedStatsSnapshot {
    val nowMs = System.currentTimeMillis()
    val todayStartMs = startOfDayMs(nowMs)
    val cutoffMs = when (period) {
        StatsPeriodFilter.DAY -> todayStartMs
        StatsPeriodFilter.WEEK -> todayStartMs - 6L * 86_400_000L
        else -> todayStartMs - (period.days - 1).toLong() * 86_400_000L
    }

    val sortedAllHistory = history.sortedBy { it.playedAt }
    val filteredHistory = sortedAllHistory.filter { it.playedAt >= cutoffMs }

    val songMap = songs.associateBy { it.id }
    val dateFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
    val timeFmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
    val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val shortDayFmt = SimpleDateFormat("EEE", Locale.getDefault())
    val monthFmt = SimpleDateFormat("MMM", Locale.getDefault())

    val cal = Calendar.getInstance()
    val currentYear = cal.get(Calendar.YEAR)

    val monthlyCounts = IntArray(12)
    val hourCounts = IntArray(24)
    val todayHourCounts = IntArray(24)
    val weekdayCounts = IntArray(7)
    val dayHourMatrix = Array(7) { IntArray(24) }
    val dayPlayCounts = linkedMapOf<String, Int>()
    val allDayPlayCounts = linkedMapOf<String, Int>()
    val songPlayCountsFromHistory = HashMap<Long, Int>()
    val songFirstPlayAt = HashMap<Long, Long>()

    // Populate all-time day buckets for accurate streaks
    sortedAllHistory.forEach { entry ->
        val dayKey = dayKeyFmt.format(Date(entry.playedAt))
        allDayPlayCounts[dayKey] = (allDayPlayCounts[dayKey] ?: 0) + 1
        songFirstPlayAt.putIfAbsent(entry.songId, entry.playedAt)
        if (entry.playedAt >= todayStartMs) {
            cal.timeInMillis = entry.playedAt
            todayHourCounts[cal.get(Calendar.HOUR_OF_DAY)]++
        }
    }

    // Build exact trailing 7-day pulse from real history
    val weekDayLabels = mutableListOf<String>()
    val weekDayCounts = IntArray(7)
    for (offset in 6 downTo 0) {
        val dStart = todayStartMs - offset * 86_400_000L
        val key = dayKeyFmt.format(Date(dStart))
        weekDayLabels.add(shortDayFmt.format(Date(dStart)))
        weekDayCounts[6 - offset] = allDayPlayCounts[key] ?: 0
    }

    // Populate period-filtered aggregates
    var periodListenMs = 0L
    filteredHistory.forEach { entry ->
        cal.timeInMillis = entry.playedAt
        if (period != StatsPeriodFilter.YEAR || entry.playedAt >= cutoffMs) {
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
        periodListenMs += songMap[entry.songId]?.durationMs?.coerceAtLeast(0L) ?: 0L
    }

    // Fallback to Song.lastPlayedAt / playCount only when the entire play_history table is empty
    val useSongFallback = sortedAllHistory.isEmpty()
    if (useSongFallback) {
        songs.filter { it.playCount > 0 }.forEach { song ->
            val ts = if (song.lastPlayedAt > 0L) song.lastPlayedAt else song.dateAddedSec * 1000L
            val dayKey = dayKeyFmt.format(Date(ts))
            allDayPlayCounts[dayKey] = (allDayPlayCounts[dayKey] ?: 0) + song.playCount
            if (ts >= cutoffMs) {
                cal.timeInMillis = ts
                if (cal.get(Calendar.YEAR) == currentYear || period == StatsPeriodFilter.YEAR) {
                    monthlyCounts[cal.get(Calendar.MONTH)] += song.playCount
                }
                val hour = cal.get(Calendar.HOUR_OF_DAY)
                val dow = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
                hourCounts[hour] += song.playCount
                weekdayCounts[dow] += song.playCount
                dayHourMatrix[dow][hour] += song.playCount
                dayPlayCounts[dayKey] = (dayPlayCounts[dayKey] ?: 0) + song.playCount
                songPlayCountsFromHistory[song.id] = (songPlayCountsFromHistory[song.id] ?: 0) + song.playCount
                periodListenMs += song.durationMs.coerceAtLeast(0L) * song.playCount
                if (ts >= todayStartMs) {
                    todayHourCounts[hour] += song.playCount
                }
            }
        }
        for (offset in 6 downTo 0) {
            val dStart = todayStartMs - offset * 86_400_000L
            val key = dayKeyFmt.format(Date(dStart))
            weekDayCounts[6 - offset] = allDayPlayCounts[key] ?: 0
        }
    }

    // Build real cumulative curve (12 buckets across the selected period)
    val curveBuckets = 12
    val spanMs = (nowMs - cutoffMs).coerceAtLeast(1L)
    val bucketCounts = IntArray(curveBuckets)
    if (filteredHistory.isNotEmpty()) {
        filteredHistory.forEach { e ->
            val idx = (((e.playedAt - cutoffMs).toDouble() / spanMs) * (curveBuckets - 1)).toInt().coerceIn(0, curveBuckets - 1)
            bucketCounts[idx]++
        }
    } else if (useSongFallback) {
        songs.filter { it.playCount > 0 }.forEach { song ->
            val ts = if (song.lastPlayedAt > 0L) song.lastPlayedAt else song.dateAddedSec * 1000L
            if (ts >= cutoffMs) {
                val idx = (((ts - cutoffMs).toDouble() / spanMs) * (curveBuckets - 1)).toInt().coerceIn(0, curveBuckets - 1)
                bucketCounts[idx] += song.playCount
            }
        }
    }
    var running = 0f
    val cumulativeCurve = bucketCounts.map {
        running += it
        running
    }

    // Build heatmap grid tailored to selected range (13w for 3M, 26w for 6M, 18w otherwise)
    val weekCount = when (period) {
        StatsPeriodFilter.THREE_MONTHS -> 13
        StatsPeriodFilter.SIX_MONTHS -> 26
        StatsPeriodFilter.YEAR -> 26
        else -> 13
    }
    val heatmapCal = Calendar.getInstance().apply {
        timeInMillis = todayStartMs
        val dowOffset = get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        add(Calendar.DAY_OF_YEAR, -dowOffset - (weekCount - 1) * 7)
    }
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
            val v = allDayPlayCounts[key] ?: 0
            heatmapCal.add(Calendar.DAY_OF_YEAR, 1)
            v
        }
    }

    // Accurate longest streak & current streak anchored to today/yesterday
    val sortedAllDays = allDayPlayCounts.keys.sorted()
    var longestStreak = if (sortedAllDays.isEmpty()) 0 else 1
    var runStreak = 1
    for (i in 1 until sortedAllDays.size) {
        val d1 = dayKeyFmt.parse(sortedAllDays[i - 1])?.time ?: 0L
        val d2 = dayKeyFmt.parse(sortedAllDays[i])?.time ?: 0L
        if (d2 - d1 in 80_000_000L..92_000_000L) {
            runStreak++
            if (runStreak > longestStreak) longestStreak = runStreak
        } else {
            runStreak = 1
        }
    }
    var currentStreak = 0
    val todayKey = dayKeyFmt.format(Date(todayStartMs))
    val yesterdayKey = dayKeyFmt.format(Date(todayStartMs - 86_400_000L))
    var streakOffset = when {
        allDayPlayCounts.containsKey(todayKey) -> 0
        allDayPlayCounts.containsKey(yesterdayKey) -> 1
        else -> -1
    }
    if (streakOffset >= 0) {
        while (streakOffset < 366) {
            val k = dayKeyFmt.format(Date(todayStartMs - streakOffset * 86_400_000L))
            if (allDayPlayCounts.containsKey(k)) {
                currentStreak++
                streakOffset++
            } else {
                break
            }
        }
    }

    val busiestEntry = dayPlayCounts.maxByOrNull { it.value } ?: allDayPlayCounts.maxByOrNull { it.value }
    val busiestDayText = busiestEntry?.let { "${it.key} (${it.value})" } ?: "No sessions"

    val activeHourSource = if (period == StatsPeriodFilter.DAY) todayHourCounts else hourCounts
    val peakHour = activeHourSource.indices.maxByOrNull { activeHourSource[it] } ?: 20
    val peakHourLabel = when {
        activeHourSource.all { it == 0 } -> "—"
        peakHour == 0 -> "12 AM"
        peakHour < 12 -> "$peakHour AM"
        peakHour == 12 -> "12 PM"
        else -> "${peakHour - 12} PM"
    }
    val dayNames = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val peakDow = weekdayCounts.indices.maxByOrNull { weekdayCounts[it] } ?: 0
    val peakDayLabel = if (weekdayCounts.all { it == 0 }) "—" else dayNames[peakDow]

    val topTrackPairs = songPlayCountsFromHistory.entries
        .mapNotNull { (id, cnt) -> songMap[id]?.let { it to cnt } }
        .sortedByDescending { it.second }

    // Library-wide habits (combined audio + video)
    val playedMediaCount = songs.count { s ->
        s.playCount > 0 || (songPlayCountsFromHistory[s.id] ?: 0) > 0 || sortedAllHistory.any { it.songId == s.id }
    }
    val unplayedCount = (songs.size - playedMediaCount).coerceAtLeast(0)
    val repeatTracks = songs.count { s ->
        val histCount = sortedAllHistory.count { it.songId == s.id }
        maxOf(s.playCount, histCount) > 1
    }
    val heavyTracks = songs.count { s ->
        val histCount = sortedAllHistory.count { it.songId == s.id }
        maxOf(s.playCount, histCount) >= 10
    }

    val totalPeriodPlays = if (useSongFallback) {
        songPlayCountsFromHistory.values.sum()
    } else {
        filteredHistory.size
    }
    val repeatRate = if (totalPeriodPlays > 0 && topTrackPairs.isNotEmpty()) {
        (((totalPeriodPlays - topTrackPairs.size).coerceAtLeast(0).toFloat() / totalPeriodPlays.toFloat()) * 100f).roundToInt()
    } else 0
    val libraryReach = if (songs.isNotEmpty()) {
        ((playedMediaCount.toFloat() / songs.size.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    } else 0

    val activeDaysCount = dayPlayCounts.size
    val avgDailyMinutes = if (activeDaysCount > 0) {
        (periodListenMs / 60_000L) / activeDaysCount
    } else 0L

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

    val startLabel = dateFmt.format(Date(cutoffMs))
    val endLabel = if (period == StatsPeriodFilter.DAY) "Now" else "Today"
    val midLabel = dateFmt.format(Date((cutoffMs + nowMs) / 2L))

    val uniqueArtistCount = topTrackPairs.map { it.first.artist.ifBlank { "Unknown" } }.distinct().size
    val allTimeListenMs = maxOf(
        periodListenMs,
        songs.sumOf { s -> s.durationMs.coerceAtLeast(0L) * s.playCount },
        stats.estimatedListeningMs
    )

    return ComputedStatsSnapshot(
        totalListens = totalPeriodPlays,
        totalListenMs = periodListenMs.takeIf { it > 0L || period != StatsPeriodFilter.YEAR } ?: allTimeListenMs,
        uniqueTrackCount = topTrackPairs.size,
        uniqueArtistCount = uniqueArtistCount,
        activeDaysCount = activeDaysCount,
        totalSpanDays = period.days,
        currentStreakDays = currentStreak,
        longestStreakDays = longestStreak,
        avgDailyMinutes = avgDailyMinutes,
        busiestDayText = busiestDayText,
        weekDayLabels = weekDayLabels,
        weekDayCounts = weekDayCounts,
        todayHourCounts = todayHourCounts,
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
        peakDayLabel = peakDayLabel,
        repeatRatePct = repeatRate,
        tracksOver1 = repeatTracks,
        tracksOver10 = heavyTracks,
        libraryReachPct = libraryReach,
        unplayedCount = unplayedCount,
        firstListenTimeLabel = filteredHistory.firstOrNull()?.let { timeFmt.format(Date(it.playedAt)) } ?: "—",
        lastListenTimeLabel = filteredHistory.lastOrNull()?.let { timeFmt.format(Date(it.playedAt)) } ?: "—",
        obsessionEntries = obsessionList,
        discoveryEntries = discoveryList,
        completedAlbums = albumStats,
        streakSong = topTrackPairs.firstOrNull()
    )
}

internal fun formatHoursMinutes(durationMs: Long): String {
    val totalMin = (durationMs / 60_000L).coerceAtLeast(0L)
    val hrs = totalMin / 60L
    val mins = totalMin % 60L
    return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
}
