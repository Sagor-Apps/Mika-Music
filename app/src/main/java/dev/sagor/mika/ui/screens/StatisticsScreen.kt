package dev.sagor.mika.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.model.Album
import dev.sagor.mika.model.AnalyticsLeaderRow
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.FormatStat
import dev.sagor.mika.model.GenreItem
import dev.sagor.mika.model.LibraryStats
import dev.sagor.mika.model.ListeningAnalyticsData
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.isVideoTrack
import dev.sagor.mika.model.toLibrarySong
import dev.sagor.mika.ui.components.DayHourMatrixHeatmap
import dev.sagor.mika.ui.components.DaysHeatmapGrid
import dev.sagor.mika.ui.components.DonutSegmentItem
import dev.sagor.mika.ui.components.HourlyBarChart
import dev.sagor.mika.ui.components.ListeningClockRadialChart
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MonthsBarChart
import dev.sagor.mika.ui.components.MultiSegmentDonutCard
import dev.sagor.mika.ui.components.StatsCuteMetricCard
import dev.sagor.mika.ui.components.StatsGlassCard
import dev.sagor.mika.ui.components.StatsSectionReorderList
import dev.sagor.mika.ui.components.StatsSongRankRow
import dev.sagor.mika.ui.components.StatsSummaryTile
import dev.sagor.mika.ui.components.TotalListensAreaChart
import dev.sagor.mika.ui.components.WeekdayBarChart
import dev.sagor.mika.ui.components.WeeklyPulseBarChart
import dev.sagor.mika.ui.components.YearDistributionChart
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.Formatters
import java.util.Calendar
import java.util.Locale

private val MERGED_INTO_CHARTS = setOf(
    StatsSectionId.PULSE_STREAK_7D,
    StatsSectionId.TOTAL_LISTENS,
    StatsSectionId.DAYS,
    StatsSectionId.MONTHS
)

private fun resolveMediaFormatLabel(song: Song): String {
    val pathExt = song.filePath.substringAfterLast('.', "").uppercase(Locale.US)
    if (pathExt.isNotBlank() && pathExt.length <= 5 && pathExt.all { it.isLetterOrDigit() }) {
        return pathExt
    }
    val uriExt = song.contentUri.substringBefore('?').substringAfterLast('.', "").uppercase(Locale.US)
    if (uriExt.isNotBlank() && uriExt.length <= 5 && uriExt.all { it.isLetterOrDigit() }) {
        return uriExt
    }
    val mimeSub = song.mimeType.substringAfterLast('/', "").uppercase(Locale.US)
    return when {
        mimeSub == "MPEG" -> "MP3"
        mimeSub == "X-MATROSKA" -> "MKV"
        mimeSub == "QUICKTIME" -> "MOV"
        mimeSub == "X-MSVIDEO" -> "AVI"
        mimeSub == "X-FLAC" -> "FLAC"
        mimeSub == "X-WAV" -> "WAV"
        mimeSub == "X-M4A" -> "M4A"
        mimeSub.isNotBlank() -> mimeSub
        song.isVideoTrack() -> "VIDEO"
        else -> "AUDIO"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    stats: LibraryStats,
    rawSongs: List<Song> = emptyList(),
    albums: List<Album> = emptyList(),
    playHistory: List<PlayHistoryEntity> = emptyList(),
    videos: List<VideoItem> = emptyList(),
    settings: AppSettings = AppSettings(),
    analytics: ListeningAnalyticsData = ListeningAnalyticsData(),
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onPlayTopMix: () -> Unit,
    onOpenGenres: () -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenBackup: () -> Unit,
    onOpenTrash: () -> Unit,
    onToggleSectionHidden: (StatsSectionId) -> Unit = {},
    onMoveSection: (StatsSectionId, Int) -> Unit = { _, _ -> },
    onReorderSections: (List<StatsSectionId>) -> Unit = {},
    onResetSectionLayout: () -> Unit = {}
) {
    val accent = MaterialTheme.colorScheme.primary
    val secondaryAccent = LocalMikaColors.current.accentSecondary
    val tertiaryAccent = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error

    val chartPalette = remember(accent, secondaryAccent, tertiaryAccent) {
        listOf(
            accent,
            secondaryAccent,
            tertiaryAccent,
            lerp(accent, secondaryAccent, 0.5f),
            lerp(accent, tertiaryAccent, 0.5f),
            lerp(secondaryAccent, tertiaryAccent, 0.5f)
        )
    }

    var selectedPeriod by remember { mutableStateOf(StatsPeriodFilter.WEEK) }
    var showReorderSheet by remember { mutableStateOf(false) }

    var chartReveal by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { chartReveal = true }
    val chartProgress by animateFloatAsState(
        targetValue = if (chartReveal) 1f else 0f,
        animationSpec = tween(durationMillis = 680),
        label = "stats_chart_reveal"
    )

    // Combine audio + video once so every metric, chart, and format breakdown is consistent
    val combinedMedia = remember(rawSongs, videos) {
        val seenKeys = HashSet<String>(rawSongs.size + videos.size)
        buildList(rawSongs.size + videos.size) {
            rawSongs.forEach { song ->
                val key = song.contentUri.ifBlank { "a:${song.id}" }
                if (seenKeys.add(key)) add(song)
            }
            videos.forEach { video ->
                val vSong = video.toLibrarySong()
                val key = vSong.contentUri.ifBlank { "v:${vSong.id}" }
                if (seenKeys.add(key)) add(vSong)
            }
        }
    }

    val totalAudioCount = rawSongs.size.coerceAtLeast(stats.totalSongs)
    val totalVideoCount = videos.size
    val totalMediaCount = combinedMedia.size.coerceAtLeast(totalAudioCount + totalVideoCount)
    val totalMediaDurationMs = remember(combinedMedia, stats.totalDurationMs, videos) {
        val computed = combinedMedia.sumOf { it.durationMs.coerceAtLeast(0L) }
        maxOf(computed, stats.totalDurationMs + videos.sumOf { it.durationMs.coerceAtLeast(0L) })
    }
    val totalMediaSizeBytes = remember(combinedMedia, stats.totalSizeBytes, videos) {
        val computed = combinedMedia.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        maxOf(computed, stats.totalSizeBytes + videos.sumOf { it.sizeBytes.coerceAtLeast(0L) })
    }

    val combinedFormatBreakdown = remember(combinedMedia, stats.formatBreakdown) {
        if (combinedMedia.isEmpty()) {
            stats.formatBreakdown
        } else {
            combinedMedia
                .groupBy { resolveMediaFormatLabel(it) }
                .map { (fmt, items) ->
                    FormatStat(
                        format = fmt,
                        trackCount = items.size,
                        sizeBytes = items.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                    )
                }
                .sortedByDescending { it.trackCount }
        }
    }

    val combinedTopGenres = remember(combinedMedia, stats.topGenres) {
        if (combinedMedia.isEmpty()) {
            stats.topGenres
        } else {
            combinedMedia
                .groupBy { s ->
                    when {
                        s.genre.isNotBlank() -> s.genre.trim()
                        s.isVideoTrack() -> "Video"
                        else -> "Untagged"
                    }
                }
                .map { (name, items) ->
                    GenreItem(
                        name = name,
                        songCount = items.size,
                        totalDurationMs = items.sumOf { it.durationMs.coerceAtLeast(0L) },
                        representativeSong = items.firstOrNull()
                    )
                }
                .sortedByDescending { it.songCount }
                .take(6)
        }
    }

    val combinedGenresCount = remember(combinedMedia, stats.genresCount) {
        if (combinedMedia.isEmpty()) {
            stats.genresCount
        } else {
            val distinct = combinedMedia.map { s ->
                when {
                    s.genre.isNotBlank() -> s.genre.trim()
                    s.isVideoTrack() -> "Video"
                    else -> "Untagged"
                }
            }.distinct()
            distinct.count { it != "Untagged" }.coerceAtLeast(if (distinct.isNotEmpty()) 1 else 0)
        }
    }

    val snapshot = remember(combinedMedia, albums, playHistory, stats, selectedPeriod) {
        buildStatsSnapshot(
            stats = stats,
            songs = combinedMedia,
            albums = albums,
            history = playHistory,
            period = selectedPeriod
        )
    }

    val allTimeListenMs = remember(combinedMedia, playHistory, stats.estimatedListeningMs) {
        val byId = combinedMedia.associateBy { it.id }
        val fromHistory = playHistory.sumOf { byId[it.songId]?.durationMs?.coerceAtLeast(0L) ?: 0L }
        val fromCounts = combinedMedia.sumOf { it.durationMs.coerceAtLeast(0L) * it.playCount.coerceAtLeast(0) }
        maxOf(fromHistory, fromCounts, stats.estimatedListeningMs)
    }

    val decadeCounts = remember(combinedMedia) {
        val buckets = linkedMapOf("1990s" to 0, "2000s" to 0, "2010s" to 0, "2020s" to 0)
        combinedMedia.forEach { item ->
            when (item.year) {
                in 1990..1999 -> buckets["1990s"] = (buckets["1990s"] ?: 0) + 1
                in 2000..2009 -> buckets["2000s"] = (buckets["2000s"] ?: 0) + 1
                in 2010..2019 -> buckets["2010s"] = (buckets["2010s"] ?: 0) + 1
                in 2020..2035 -> buckets["2020s"] = (buckets["2020s"] ?: 0) + 1
            }
        }
        buckets.entries.map { it.key to it.value }
    }

    // Merge audio + video into analytics cards (Discovery & Curation + Leaderboard)
    val effectiveAnalytics = remember(analytics, combinedMedia, snapshot, playHistory) {
        val histCountBySong = HashMap<Long, Int>()
        playHistory.forEach { histCountBySong[it.songId] = (histCountBySong[it.songId] ?: 0) + 1 }
        val totalMedia = combinedMedia.size
        val playedCount = combinedMedia.count { maxOf(it.playCount, histCountBySong[it.id] ?: 0) > 0 }
        val unplayedCount = (totalMedia - playedCount).coerceAtLeast(0)
        val coveragePct = if (totalMedia > 0) ((playedCount * 100f) / totalMedia).toInt().coerceIn(0, 100) else 0
        val totalPlays = combinedMedia.sumOf { maxOf(it.playCount, histCountBySong[it.id] ?: 0) }
        val repeatLoyalty = if (playedCount > 0) totalPlays.toFloat() / playedCount.toFloat() else 0f
        val ratedCount = combinedMedia.count { it.rating > 0 }
        val moodCount = combinedMedia.count { it.mood.isNotBlank() }

        val topTracksCombined = combinedMedia
            .map { s -> s to maxOf(s.playCount, histCountBySong[s.id] ?: 0) }
            .sortedWith(compareByDescending<Pair<Song, Int>> { it.second }.thenByDescending { it.first.lastPlayedAt })
            .take(8)
            .map { (s, plays) ->
                val kind = if (s.isVideoTrack()) "Video" else s.album.ifBlank { "Single" }
                AnalyticsLeaderRow(
                    title = s.title,
                    subtitle = "${s.artist.ifBlank { "Unknown" }} · $kind",
                    playCount = plays,
                    durationMs = plays.toLong().coerceAtLeast(1L) * s.durationMs,
                    representativeSong = s
                )
            }

        val topGenresCombined = combinedMedia
            .groupBy { s ->
                when {
                    s.genre.isNotBlank() -> s.genre.trim()
                    s.isVideoTrack() -> "Video"
                    else -> "Other / Untagged"
                }
            }
            .map { (genre, list) ->
                val plays = list.sumOf { maxOf(it.playCount, histCountBySong[it.id] ?: 0) }
                val dur = list.sumOf { maxOf(it.playCount, histCountBySong[it.id] ?: 0).toLong() * it.durationMs }
                AnalyticsLeaderRow(
                    title = genre,
                    subtitle = "${list.size} items",
                    playCount = plays,
                    durationMs = dur,
                    representativeSong = list.maxByOrNull { maxOf(it.playCount, histCountBySong[it.id] ?: 0) } ?: list.firstOrNull()
                )
            }
            .sortedWith(compareByDescending<AnalyticsLeaderRow> { it.playCount }.thenByDescending { it.durationMs })
            .take(8)

        analytics.copy(
            totalEventsLast7Days = snapshot.weekDayCounts.sum(),
            activeDaysLast7 = snapshot.weekDayCounts.count { it > 0 },
            currentStreakDays = snapshot.currentStreakDays,
            avgDailyMinutes = snapshot.avgDailyMinutes,
            discoveryCoveragePct = coveragePct,
            unplayedTrackCount = unplayedCount,
            repeatLoyaltyRatio = repeatLoyalty,
            ratedTracksCount = ratedCount,
            moodTaggedCount = moodCount,
            topTracksTable = if (topTracksCombined.isNotEmpty()) topTracksCombined else analytics.topTracksTable,
            topGenresTable = if (topGenresCombined.isNotEmpty()) topGenresCombined else analytics.topGenresTable
        )
    }

    val fullSectionOrder = remember(settings.statsSectionOrder) {
        (settings.statsSectionOrder + StatsSectionId.entries)
            .distinct()
            .filter { it !in MERGED_INTO_CHARTS }
    }
    val orderedSections = remember(fullSectionOrder, settings.hiddenStatsSections) {
        fullSectionOrder.filter { it !in settings.hiddenStatsSections }
    }

    if (showReorderSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showReorderSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 22.dp)
                    .testTag("stats_reorder_sheet"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reorder Statistics Cards",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Drag handles or long-press to reorder, or toggle visibility",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onResetSectionLayout,
                        modifier = Modifier.testTag("stats_reorder_reset")
                    ) {
                        Text("Reset", fontWeight = FontWeight.Bold)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 12.dp)
                ) {
                    StatsSectionReorderList(
                        orderedSections = fullSectionOrder,
                        hiddenSections = settings.hiddenStatsSections,
                        accent = accent,
                        useCheckboxVisibilityToggle = false,
                        onToggleSectionHidden = onToggleSectionHidden,
                        onReorderSections = { newOrder ->
                            onReorderSections(newOrder)
                        }
                    )
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MikaScreenHeader(
                title = "Statistics",
                onNavigationClick = onBack,
                actions = {
                    MikaTooltipIconButton(
                        description = "Statistics reordering",
                        onClick = { showReorderSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("stats_reorder_shortcut")
                    ) {
                        Icon(
                            imageVector = MikaIcons.DragHandle,
                            contentDescription = "Statistics reordering",
                            tint = accent,
                            modifier = Modifier.size(mikaScaledIcon(22.dp))
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("statistics_screen"),
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            orderedSections.forEach { sectionId ->
                when (sectionId) {
                    StatsSectionId.OVERVIEW -> {
                        item(key = sectionId.name) {
                            StatsGlassCard(
                                title = "Library Overview",
                                subtitle = "$totalMediaCount total media items",
                                icon = MikaIcons.Chart,
                                accent = accent
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatsSummaryTile(
                                        value = "$totalMediaCount",
                                        label = "All Media",
                                        icon = MikaIcons.Chart,
                                        tint = accent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsSummaryTile(
                                        value = "$totalAudioCount",
                                        label = "Audio",
                                        icon = MikaIcons.MusicNote,
                                        tint = secondaryAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsSummaryTile(
                                        value = "$totalVideoCount",
                                        label = "Videos",
                                        icon = MikaIcons.VideoLinear,
                                        tint = tertiaryAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatsCuteMetricCard(
                                        value = "${stats.albumsCount}",
                                        label = "Albums",
                                        icon = MikaIcons.Disc,
                                        tint = secondaryAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsCuteMetricCard(
                                        value = "${stats.artistsCount}",
                                        label = "Artists",
                                        icon = MikaIcons.User,
                                        tint = accent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsCuteMetricCard(
                                        value = "$combinedGenresCount",
                                        label = "Genres",
                                        icon = MikaIcons.Category,
                                        tint = tertiaryAccent,
                                        onClick = onOpenGenres,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatsCuteMetricCard(
                                        value = formatHoursMinutes(totalMediaDurationMs),
                                        label = "Total Length",
                                        icon = MikaIcons.Clock,
                                        tint = accent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsCuteMetricCard(
                                        value = Formatters.formatFileSize(totalMediaSizeBytes),
                                        label = "Total Size",
                                        icon = MikaIcons.Disc,
                                        tint = secondaryAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsCuteMetricCard(
                                        value = formatHoursMinutes(allTimeListenMs),
                                        label = "Listened",
                                        icon = MikaIcons.PlayBold,
                                        tint = tertiaryAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatsSummaryTile(
                                        value = "${stats.hiddenCount}",
                                        label = "Hidden",
                                        icon = MikaIcons.EyeSlash,
                                        tint = secondaryAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsSummaryTile(
                                        value = "${snapshot.unplayedCount}",
                                        label = "Unplayed",
                                        icon = MikaIcons.MusicNote,
                                        tint = accent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsSummaryTile(
                                        value = "${stats.trashedCount}",
                                        label = "Trashed",
                                        icon = MikaIcons.Trash,
                                        tint = errorColor,
                                        onClick = onOpenTrash,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (stats.topPlayedSongs.isNotEmpty() || rawSongs.isNotEmpty()) {
                                        Button(
                                            onClick = onPlayTopMix,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(MikaIcons.PlayBold, null, modifier = Modifier.size(mikaScaledIcon(16.dp)))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Top Mix", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = onOpenBackup,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(MikaIcons.BackupUpload, null, modifier = Modifier.size(mikaScaledIcon(16.dp)))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Backup", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    StatsSectionId.CHARTS -> item(key = sectionId.name) {
                        val chartSubtitle = when (selectedPeriod) {
                            StatsPeriodFilter.DAY -> "Today's hourly activity · Peak ${snapshot.peakHourLabel}"
                            StatsPeriodFilter.WEEK -> "Last 7 days · Streak ${snapshot.currentStreakDays}d"
                            StatsPeriodFilter.THREE_MONTHS -> "${snapshot.rangeStartLabel} → ${snapshot.rangeEndLabel}"
                            StatsPeriodFilter.SIX_MONTHS -> "Longest streak ${snapshot.longestStreakDays}d · ${snapshot.busiestDayText}"
                            StatsPeriodFilter.YEAR -> "${Calendar.getInstance().get(Calendar.YEAR)} monthly breakdown"
                        }
                        StatsGlassCard(
                            title = "Charts",
                            subtitle = chartSubtitle,
                            icon = MikaIcons.StatusUp,
                            accent = accent,
                            modifier = Modifier.testTag("stats_charts_card")
                        ) {
                            // Unified 5-segment range switcher
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    StatsPeriodFilter.entries.forEach { period ->
                                        val selected = selectedPeriod == period
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (selected) accent else MaterialTheme.colorScheme.surface.copy(alpha = 0f))
                                                .clickable { selectedPeriod = period }
                                                .testTag("stats_period_${period.name.lowercase(Locale.US)}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = period.label,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // KPI summary row (theme-consistent)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatsCuteMetricCard(
                                    value = "${snapshot.totalListens}",
                                    label = "Listens",
                                    icon = MikaIcons.PlayLinear,
                                    tint = accent,
                                    modifier = Modifier.weight(1f)
                                )
                                StatsCuteMetricCard(
                                    value = formatHoursMinutes(snapshot.totalListenMs),
                                    label = "Time",
                                    icon = MikaIcons.Clock,
                                    tint = secondaryAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                StatsCuteMetricCard(
                                    value = "${snapshot.uniqueTrackCount}",
                                    label = "Items",
                                    icon = MikaIcons.MusicNote,
                                    tint = tertiaryAccent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatsCuteMetricCard(
                                    value = "${snapshot.uniqueArtistCount}",
                                    label = "Artists",
                                    icon = MikaIcons.User,
                                    tint = secondaryAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                StatsCuteMetricCard(
                                    value = "${snapshot.activeDaysCount}/${snapshot.totalSpanDays}",
                                    label = "Active Days",
                                    icon = MikaIcons.Changelog,
                                    tint = accent,
                                    modifier = Modifier.weight(1f)
                                )
                                StatsCuteMetricCard(
                                    value = "${snapshot.currentStreakDays}d",
                                    label = "Streak",
                                    icon = MikaIcons.TrendUp,
                                    tint = tertiaryAccent,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
                            )

                            // Dynamic chart view per selected range
                            AnimatedContent(
                                targetState = selectedPeriod,
                                transitionSpec = {
                                    fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                                },
                                label = "stats_period_chart"
                            ) { period ->
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    when (period) {
                                        StatsPeriodFilter.DAY -> {
                                            HourlyBarChart(
                                                hourCounts = snapshot.todayHourCounts,
                                                accent = accent,
                                                secondaryAccent = secondaryAccent,
                                                progress = chartProgress
                                            )
                                        }

                                        StatsPeriodFilter.WEEK -> {
                                            WeeklyPulseBarChart(
                                                dayLabels = snapshot.weekDayLabels,
                                                dayCounts = snapshot.weekDayCounts,
                                                accent = accent,
                                                secondaryAccent = secondaryAccent,
                                                progress = chartProgress
                                            )
                                        }

                                        StatsPeriodFilter.THREE_MONTHS -> {
                                            TotalListensAreaChart(
                                                points = snapshot.cumulativeCurve,
                                                startLabel = snapshot.rangeStartLabel,
                                                midLabel = snapshot.rangeMidLabel,
                                                endLabel = snapshot.rangeEndLabel,
                                                accent = accent,
                                                secondaryAccent = secondaryAccent,
                                                progress = chartProgress
                                            )
                                            DaysHeatmapGrid(
                                                weeks = snapshot.heatmapWeeks,
                                                monthHeaders = snapshot.heatmapMonthHeaders,
                                                accent = accent
                                            )
                                        }

                                        StatsPeriodFilter.SIX_MONTHS -> {
                                            DaysHeatmapGrid(
                                                weeks = snapshot.heatmapWeeks,
                                                monthHeaders = snapshot.heatmapMonthHeaders,
                                                accent = accent
                                            )
                                            TotalListensAreaChart(
                                                points = snapshot.cumulativeCurve,
                                                startLabel = snapshot.rangeStartLabel,
                                                midLabel = snapshot.rangeMidLabel,
                                                endLabel = snapshot.rangeEndLabel,
                                                accent = accent,
                                                secondaryAccent = secondaryAccent,
                                                progress = chartProgress
                                            )
                                        }

                                        StatsPeriodFilter.YEAR -> {
                                            MonthsBarChart(
                                                monthlyCounts = snapshot.monthlyCounts,
                                                accent = accent,
                                                secondaryAccent = secondaryAccent,
                                                progress = chartProgress
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    StatsSectionId.FORMATS -> if (combinedFormatBreakdown.isNotEmpty()) {
                        val totalFilesForPct = combinedFormatBreakdown.sumOf { it.trackCount }.coerceAtLeast(1)
                        val segments = combinedFormatBreakdown.take(5).mapIndexed { i, f ->
                            val pct = ((f.trackCount * 100f) / totalFilesForPct).toInt()
                            DonutSegmentItem(
                                label = f.format,
                                count = f.trackCount,
                                color = chartPalette[i % chartPalette.size],
                                detail = "$pct% (${f.trackCount})"
                            )
                        }
                        item(key = sectionId.name) {
                            MultiSegmentDonutCard(
                                title = "Formats",
                                subtitle = "Audio & video files",
                                centerValue = "$totalMediaCount",
                                centerLabel = "files",
                                segments = segments,
                                icon = MikaIcons.AudioFile,
                                progress = chartProgress,
                                footerContent = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        combinedFormatBreakdown.take(6).forEachIndexed { idx, fmt ->
                                            val barColor = chartPalette[idx % chartPalette.size]
                                            val ratio = (fmt.trackCount.toFloat() / totalFilesForPct.toFloat()).coerceIn(0.03f, 1f) * chartProgress
                                            val sizeText = Formatters.formatFileSize(fmt.sizeBytes)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(barColor.copy(alpha = 0.14f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = MikaIcons.AudioFile,
                                                        contentDescription = fmt.format,
                                                        tint = barColor,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = fmt.format,
                                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = "${fmt.trackCount} files · $sizeText",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    LinearProgressIndicator(
                                                        progress = { ratio },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(5.dp)
                                                            .clip(RoundedCornerShape(50)),
                                                        color = barColor,
                                                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }

                    StatsSectionId.LISTENING_CLOCK -> item(key = sectionId.name) {
                        val clockContext = LocalContext.current
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("listening_clock_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.Clock,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Text(
                                            text = "Listening Clock",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val shareText = "My Listening Clock — Top hour: ${snapshot.peakHourLabel}, busiest day: ${snapshot.peakDayLabel}."
                                            val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                                            }
                                            runCatching {
                                                clockContext.startActivity(android.content.Intent.createChooser(sendIntent, "Share Listening Clock"))
                                            }
                                        },
                                        modifier = Modifier.testTag("listening_clock_share_button")
                                    ) {
                                        Icon(
                                            imageVector = MikaIcons.Share,
                                            contentDescription = "Share Listening Clock",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                ListeningClockRadialChart(
                                    hourCounts = snapshot.hourCounts,
                                    peakHourLabel = snapshot.peakHourLabel,
                                    peakDayLabel = snapshot.peakDayLabel,
                                    accent = accent,
                                    secondaryAccent = secondaryAccent,
                                    progress = chartProgress
                                )

                                WeekdayBarChart(
                                    weekdayCounts = snapshot.weekdayCounts,
                                    accent = accent,
                                    secondaryAccent = secondaryAccent,
                                    progress = chartProgress
                                )

                                DayHourMatrixHeatmap(
                                    matrix = snapshot.dayHourMatrix,
                                    accent = accent
                                )
                            }
                        }
                    }

                    StatsSectionId.HABITS -> item(key = sectionId.name) {
                        StatsGlassCard(
                            title = "Habits",
                            subtitle = "Replay & exploration depth",
                            icon = MikaIcons.Repeat,
                            accent = accent
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatsCuteMetricCard("${snapshot.repeatRatePct}%", "Repeat Rate", MikaIcons.Repeat, accent, modifier = Modifier.weight(1f))
                                StatsCuteMetricCard("${snapshot.tracksOver1}", "Listens > 1", MikaIcons.MusicNote, secondaryAccent, modifier = Modifier.weight(1f))
                                StatsCuteMetricCard("${snapshot.tracksOver10}", "Listens ≥ 10", MikaIcons.Star, tertiaryAccent, modifier = Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatsCuteMetricCard("${snapshot.libraryReachPct}%", "Library Reach", MikaIcons.Chart, tertiaryAccent, modifier = Modifier.weight(1f))
                                StatsCuteMetricCard(snapshot.firstListenTimeLabel, "First Play", MikaIcons.Clock, accent, modifier = Modifier.weight(1f))
                                StatsCuteMetricCard(snapshot.lastListenTimeLabel, "Last Play", MikaIcons.Clock, secondaryAccent, modifier = Modifier.weight(1f))
                            }
                            snapshot.streakSong?.let { (song, plays) ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                Text(
                                    text = "Top Favorite · Longest Streak ${snapshot.longestStreakDays}d",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                StatsSongRankRow(
                                    rank = null,
                                    song = song,
                                    trailingText = "$plays plays",
                                    accent = accent,
                                    onClick = { onPlaySong(song, combinedMedia) }
                                )
                            }
                        }
                    }

                    StatsSectionId.GENRE_BREAKDOWN -> if (combinedTopGenres.isNotEmpty()) {
                        val segments = combinedTopGenres.take(6).mapIndexed { i, g ->
                            DonutSegmentItem(g.name, g.songCount, chartPalette[i % chartPalette.size])
                        }
                        item(key = sectionId.name) {
                            MultiSegmentDonutCard(
                                title = "Library by Genre",
                                subtitle = "$combinedGenresCount Genres",
                                centerValue = "$totalMediaCount",
                                centerLabel = "Items",
                                segments = segments,
                                icon = MikaIcons.Category,
                                progress = chartProgress
                            )
                        }
                    }

                    StatsSectionId.YEAR_DISTRIBUTION -> if (decadeCounts.any { it.second > 0 }) {
                        item(key = sectionId.name) {
                            StatsGlassCard(
                                title = "Year",
                                subtitle = "Media by release decade",
                                icon = MikaIcons.Changelog,
                                accent = accent
                            ) {
                                YearDistributionChart(
                                    decadeCounts = decadeCounts,
                                    accent = accent,
                                    secondaryAccent = secondaryAccent,
                                    progress = chartProgress
                                )
                            }
                        }
                    }

                    StatsSectionId.DISCOVERY_CURATION -> item(key = sectionId.name) {
                        DiscoveryCurationAnalyticsCard(
                            analytics = effectiveAnalytics,
                            accent = accent,
                            secondaryAccent = secondaryAccent
                        )
                    }

                    StatsSectionId.LISTENING_LEADERBOARD -> item(key = sectionId.name) {
                        ListeningLeaderboardAnalyticsCard(
                            analytics = effectiveAnalytics,
                            accent = accent,
                            onPlaySong = { song -> onPlaySong(song, combinedMedia) }
                        )
                    }

                    // Merged into StatsSectionId.CHARTS — keep enum branches for exhaustive when
                    StatsSectionId.PULSE_STREAK_7D,
                    StatsSectionId.TOTAL_LISTENS,
                    StatsSectionId.DAYS,
                    StatsSectionId.MONTHS -> Unit
                }
            }
        }
    }
}
