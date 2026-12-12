package dev.sagor.mika.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.model.Album
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LibraryStats
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.ui.components.DayHourMatrixHeatmap
import dev.sagor.mika.ui.components.DaysHeatmapGrid
import dev.sagor.mika.ui.components.DonutSegmentItem
import dev.sagor.mika.ui.components.ListenTimeGaugeCard
import dev.sagor.mika.ui.components.ListeningClockRadialChart
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MonthsBarChart
import dev.sagor.mika.ui.components.MultiSegmentDonutCard
import dev.sagor.mika.ui.components.StatsCuteMetricCard
import dev.sagor.mika.ui.components.StatsGlassCard
import dev.sagor.mika.ui.components.StatsSongRankRow
import dev.sagor.mika.ui.components.StatsSummaryTile
import dev.sagor.mika.ui.components.TotalListensAreaChart
import dev.sagor.mika.ui.components.WeekdayBarChart
import dev.sagor.mika.ui.components.YearDistributionChart
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.BrandDisplayFontFamily
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.Formatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class StatsPeriodFilter(val label: String, val days: Int?) {
    WEEK("Week", 7),
    MONTH("Month", 30),
    THREE_MONTHS("3 Months", 90),
    SIX_MONTHS("6 Months", 180),
    YEAR("Year", 365),
    ALL("All", null)
}

private data class ComputedStatsSnapshot(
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
    val topTracks: List<Pair<Song, Int>>,
    val topArtists: List<Triple<String, Int, Int>>,
    val completedAlbums: List<Triple<String, Int, Int>>,
    val streakSong: Pair<Song, Int>?
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatisticsScreen(
    stats: LibraryStats,
    rawSongs: List<Song> = emptyList(),
    albums: List<Album> = emptyList(),
    playHistory: List<PlayHistoryEntity> = emptyList(),
    videos: List<VideoItem> = emptyList(),
    settings: AppSettings = AppSettings(),
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onPlayTopMix: () -> Unit,
    onOpenGenres: () -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenBackup: () -> Unit,
    onOpenTrash: () -> Unit,
    onToggleSectionHidden: (StatsSectionId) -> Unit = {},
    onMoveSection: (StatsSectionId, Int) -> Unit = { _, _ -> },
    onResetSectionLayout: () -> Unit = {}
) {
    val accent = MaterialTheme.colorScheme.primary
    val secondaryAccent = LocalMikaColors.current.accentSecondary
    var selectedPeriod by remember { mutableStateOf(StatsPeriodFilter.ALL) }
    var showAllObsessions by remember { mutableStateOf(false) }
    var showAllTopTracks by remember { mutableStateOf(false) }
    var showAllArtists by remember { mutableStateOf(false) }
    var showAllAlbums by remember { mutableStateOf(false) }
    var showReorderSheet by remember { mutableStateOf(false) }

    var chartReveal by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { chartReveal = true }
    val chartProgress by animateFloatAsState(
        targetValue = if (chartReveal) 1f else 0f,
        animationSpec = tween(durationMillis = 720),
        label = "stats_chart_reveal"
    )

    val snapshot = remember(rawSongs, albums, playHistory, stats, selectedPeriod) {
        buildStatsSnapshot(
            stats = stats,
            songs = rawSongs,
            albums = albums,
            history = playHistory,
            period = selectedPeriod
        )
    }

    val totalVideoDurationMs = remember(videos) { videos.sumOf { it.durationMs } }
    val totalVideoSizeBytes = remember(videos) { videos.sumOf { it.sizeBytes } }
    val overallListenMs = maxOf(
        snapshot.totalListenMs,
        if (stats.estimatedListeningMs > 0L) stats.estimatedListeningMs else 0L
    )
    val decadeCounts = remember(rawSongs) {
        val buckets = linkedMapOf("1990s" to 0, "2000s" to 0, "2010s" to 0, "2020s" to 0)
        rawSongs.forEach { song ->
            when (song.year) {
                in 1990..1999 -> buckets["1990s"] = (buckets["1990s"] ?: 0) + 1
                in 2000..2009 -> buckets["2000s"] = (buckets["2000s"] ?: 0) + 1
                in 2010..2019 -> buckets["2010s"] = (buckets["2010s"] ?: 0) + 1
                in 2020..2035 -> buckets["2020s"] = (buckets["2020s"] ?: 0) + 1
            }
        }
        buckets.entries.map { it.key to it.value }
    }

    val fullSectionOrder = remember(settings.statsSectionOrder) {
        (settings.statsSectionOrder + StatsSectionId.entries).distinct()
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
                            text = "Move sections up or down, or toggle visibility",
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

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(fullSectionOrder, key = { it.name }) { sectionId ->
                        val index = fullSectionOrder.indexOf(sectionId)
                        val isHidden = sectionId in settings.hiddenStatsSections
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isHidden) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isHidden) 0.25f else 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = sectionId.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isHidden) FontWeight.Normal else FontWeight.SemiBold,
                                    color = if (isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onMoveSection(sectionId, -1) },
                                    enabled = index > 0,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.ArrowUp,
                                        contentDescription = "Move ${sectionId.label} up",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveSection(sectionId, 1) },
                                    enabled = index < fullSectionOrder.lastIndex,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = MikaIcons.ArrowDown,
                                        contentDescription = "Move ${sectionId.label} down",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleSectionHidden(sectionId) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isHidden) MikaIcons.EyeSlash else MikaIcons.Eye,
                                        contentDescription = if (isHidden) "Show ${sectionId.label}" else "Hide ${sectionId.label}",
                                        tint = if (isHidden) MaterialTheme.colorScheme.onSurfaceVariant else accent,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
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
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            orderedSections.forEach { sectionId ->
                when (sectionId) {
                    StatsSectionId.OVERVIEW -> {
                        item(key = sectionId.name) {
                            StatsGlassCard(
                                title = "Library Overview",
                                icon = MikaIcons.Chart,
                                accent = accent
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatsSummaryTile(
                                        value = "${stats.totalSongs}",
                                        label = "Tracks",
                                        icon = MikaIcons.MusicNote,
                                        tint = accent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsSummaryTile(
                                        value = "${stats.albumsCount}",
                                        label = "Albums",
                                        icon = MikaIcons.Disc,
                                        tint = secondaryAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsSummaryTile(
                                        value = "${stats.artistsCount}",
                                        label = "Artists",
                                        icon = MikaIcons.User,
                                        tint = Color(0xFF8B5CF6),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatsCuteMetricCard(
                                        value = "${stats.genresCount}",
                                        label = "Genres",
                                        icon = MikaIcons.Category,
                                        tint = Color(0xFF14B8A6),
                                        onClick = onOpenGenres,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsCuteMetricCard(
                                        value = formatHoursMinutes(stats.totalDurationMs),
                                        label = "Audio Length",
                                        icon = MikaIcons.Clock,
                                        tint = accent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsCuteMetricCard(
                                        value = formatHoursMinutes(overallListenMs),
                                        label = "Listened",
                                        icon = MikaIcons.PlayBold,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatsCuteMetricCard(
                                        value = "${videos.size}",
                                        label = "Videos",
                                        icon = MikaIcons.VideoLinear,
                                        tint = accent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsCuteMetricCard(
                                        value = formatHoursMinutes(totalVideoDurationMs),
                                        label = "Video Length",
                                        icon = MikaIcons.Clock,
                                        tint = secondaryAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatsCuteMetricCard(
                                        value = Formatters.formatFileSize(totalVideoSizeBytes),
                                        label = "Video Size",
                                        icon = MikaIcons.Disc,
                                        tint = Color(0xFF10B981),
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
                                        tint = Color(0xFF8B5CF6),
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
                                        tint = Color(0xFFEF4444),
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

                    StatsSectionId.FORMATS -> if (stats.formatBreakdown.isNotEmpty()) {
                        val formatPalette = listOf(
                            accent,
                            secondaryAccent,
                            Color(0xFF10B981),
                            Color(0xFFF59E0B),
                            Color(0xFF8B5CF6)
                        )
                        val totalTracksForPct = stats.formatBreakdown.sumOf { it.trackCount }.coerceAtLeast(1)
                        val segments = stats.formatBreakdown.take(5).mapIndexed { i, f ->
                            val pct = ((f.trackCount * 100f) / totalTracksForPct).toInt()
                            DonutSegmentItem(
                                label = f.format,
                                count = f.trackCount,
                                color = formatPalette[i % formatPalette.size],
                                detail = "$pct% (${f.trackCount})"
                            )
                        }
                        item(key = sectionId.name) {
                            MultiSegmentDonutCard(
                                title = "Formats",
                                subtitle = "",
                                centerValue = "${stats.totalSongs}",
                                centerLabel = "tracks",
                                segments = segments,
                                icon = MikaIcons.AudioFile,
                                progress = chartProgress,
                                footerContent = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        stats.formatBreakdown.take(5).forEachIndexed { idx, fmt ->
                                            val barColor = formatPalette[idx % formatPalette.size]
                                            val ratio = (fmt.trackCount.toFloat() / totalTracksForPct.toFloat()).coerceIn(0.03f, 1f) * chartProgress
                                            val sizeMb = String.format(Locale.US, "%.1f MB", fmt.sizeBytes / (1024f * 1024f))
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
                                                            text = "${fmt.trackCount} files · $sizeMb",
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

                    StatsSectionId.CHARTS -> item(key = sectionId.name) {
                        StatsGlassCard(
                            title = "Charts",
                            subtitle = "${selectedPeriod.label} activity insights",
                            icon = MikaIcons.StatusUp,
                            accent = accent
                        ) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(StatsPeriodFilter.entries) { period ->
                                    val selected = selectedPeriod == period
                                    Surface(
                                        onClick = { selectedPeriod = period },
                                        shape = RoundedCornerShape(50),
                                        color = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        )
                                    ) {
                                        Text(
                                            text = period.label,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatsCuteMetricCard("${snapshot.totalListens}", "Total Listens", MikaIcons.PlayLinear, accent, modifier = Modifier.weight(1f))
                                StatsCuteMetricCard(formatHoursMinutes(snapshot.totalListenMs), "Listen Time", MikaIcons.Clock, secondaryAccent, modifier = Modifier.weight(1f))
                                StatsCuteMetricCard("${snapshot.uniqueTrackCount}", "Tracks", MikaIcons.MusicNote, Color(0xFF10B981), modifier = Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatsCuteMetricCard("${snapshot.uniqueArtistCount}", "Artists", MikaIcons.User, Color(0xFF8B5CF6), modifier = Modifier.weight(1f))
                                StatsCuteMetricCard("${snapshot.activeDaysCount}/${snapshot.totalSpanDays}", "Days Active", MikaIcons.Changelog, Color(0xFFF59E0B), modifier = Modifier.weight(1f))
                                StatsCuteMetricCard("${snapshot.currentStreakDays} Days", "Streak", MikaIcons.HeartBold, Color(0xFFF43F5E), modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    StatsSectionId.MONTHS -> item(key = sectionId.name) {
                        StatsGlassCard(
                            title = "Months",
                            subtitle = "${Calendar.getInstance().get(Calendar.YEAR)} monthly listening breakdown",
                            icon = MikaIcons.Chart,
                            accent = accent
                        ) {
                            MonthsBarChart(
                                monthlyCounts = snapshot.monthlyCounts,
                                accent = accent,
                                secondaryAccent = secondaryAccent,
                                progress = chartProgress
                            )
                        }
                    }

                    StatsSectionId.TOTAL_LISTENS -> item(key = sectionId.name) {
                        StatsGlassCard(
                            title = "Total Listens",
                            subtitle = "${snapshot.rangeStartLabel} → ${snapshot.rangeEndLabel}",
                            icon = MikaIcons.Chart,
                            accent = accent
                        ) {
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
                    }

                    StatsSectionId.DAYS -> item(key = sectionId.name) {
                        StatsGlassCard(
                            title = "Days",
                            subtitle = "Longest Streak: ${snapshot.longestStreakDays}d · Busiest: ${snapshot.busiestDayText}",
                            icon = MikaIcons.Changelog,
                            accent = accent
                        ) {
                            DaysHeatmapGrid(
                                weeks = snapshot.heatmapWeeks,
                                monthHeaders = snapshot.heatmapMonthHeaders,
                                accent = accent
                            )
                        }
                    }

                    StatsSectionId.LISTENING_CLOCK -> item(key = sectionId.name) {
                        StatsGlassCard(
                            title = "Listening Clock",
                            subtitle = "Peak at ${snapshot.peakHourLabel} on ${snapshot.peakDayLabel}",
                            icon = MikaIcons.Clock,
                            accent = accent
                        ) {
                            ListeningClockRadialChart(
                                hourCounts = snapshot.hourCounts,
                                peakHourLabel = snapshot.peakHourLabel,
                                peakDayLabel = snapshot.peakDayLabel,
                                accent = accent,
                                secondaryAccent = secondaryAccent,
                                progress = chartProgress
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            WeekdayBarChart(
                                weekdayCounts = snapshot.weekdayCounts,
                                accent = accent,
                                secondaryAccent = secondaryAccent,
                                progress = chartProgress
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            DayHourMatrixHeatmap(
                                matrix = snapshot.dayHourMatrix,
                                accent = accent
                            )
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
                                StatsCuteMetricCard("${snapshot.tracksOver10}", "Listens ≥ 10", MikaIcons.Star, Color(0xFFF59E0B), modifier = Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatsCuteMetricCard("${snapshot.libraryReachPct}%", "Library Reach", MikaIcons.Chart, Color(0xFF10B981), modifier = Modifier.weight(1f))
                                StatsCuteMetricCard(snapshot.firstListenTimeLabel, "First Listen", MikaIcons.Clock, accent, modifier = Modifier.weight(1f))
                                StatsCuteMetricCard(snapshot.lastListenTimeLabel, "Last Listen", MikaIcons.Clock, secondaryAccent, modifier = Modifier.weight(1f))
                            }
                            snapshot.streakSong?.let { (song, plays) ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                Text(
                                    text = "Streak Favorite · ${snapshot.longestStreakDays} Days",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                StatsSongRankRow(
                                    rank = null,
                                    song = song,
                                    trailingText = "$plays plays",
                                    accent = accent,
                                    onClick = { onPlaySong(song, rawSongs) }
                                )
                            }
                        }
                    }

                    StatsSectionId.OBSESSION -> if (snapshot.obsessionEntries.isNotEmpty()) {
                        val visibleObsessions = if (showAllObsessions) snapshot.obsessionEntries else snapshot.obsessionEntries.take(5)
                        item(key = sectionId.name) {
                            StatsGlassCard(
                                title = "Obsession",
                                subtitle = "Top repeated tracks",
                                icon = MikaIcons.HeartBold,
                                accent = Color(0xFFF43F5E)
                            ) {
                                visibleObsessions.forEachIndexed { idx, (song, meta) ->
                                    StatsSongRankRow(
                                        rank = null,
                                        song = song,
                                        trailingText = "${meta.first} · ${meta.second}",
                                        accent = accent,
                                        onClick = { onPlaySong(song, snapshot.obsessionEntries.map { it.first }) }
                                    )
                                    if (idx < visibleObsessions.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                    }
                                }
                                if (snapshot.obsessionEntries.size > 5) {
                                    TextButton(
                                        onClick = { showAllObsessions = !showAllObsessions },
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    ) {
                                        Text(if (showAllObsessions) "Show less" else "Show more", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    StatsSectionId.DISCOVERIES -> if (snapshot.discoveryEntries.isNotEmpty()) {
                        item(key = sectionId.name) {
                            StatsGlassCard(
                                title = "Discoveries",
                                subtitle = "Recent additions & newly spun tracks",
                                icon = MikaIcons.Star,
                                accent = secondaryAccent
                            ) {
                                snapshot.discoveryEntries.take(5).forEachIndexed { idx, (song, meta) ->
                                    StatsSongRankRow(
                                        rank = null,
                                        song = song,
                                        trailingText = "${meta.first} · ${meta.second}",
                                        accent = secondaryAccent,
                                        onClick = { onPlaySong(song, snapshot.discoveryEntries.map { it.first }) }
                                    )
                                    if (idx < 4 && idx < snapshot.discoveryEntries.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                    }
                                }
                            }
                        }
                    }

                    StatsSectionId.TOP_TRACKS -> if (snapshot.topTracks.isNotEmpty()) {
                        val visibleTop = if (showAllTopTracks) snapshot.topTracks else snapshot.topTracks.take(10)
                        item(key = sectionId.name) {
                            StatsGlassCard(
                                title = "Top Tracks",
                                subtitle = "Most played in library",
                                icon = MikaIcons.MusicNote,
                                accent = accent
                            ) {
                                visibleTop.forEachIndexed { idx, (song, count) ->
                                    StatsSongRankRow(
                                        rank = idx + 1,
                                        song = song,
                                        trailingText = "$count",
                                        accent = accent,
                                        onClick = { onPlaySong(song, snapshot.topTracks.map { it.first }) }
                                    )
                                    if (idx < visibleTop.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                    }
                                }
                                if (snapshot.topTracks.size > 10) {
                                    TextButton(
                                        onClick = { showAllTopTracks = !showAllTopTracks },
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    ) {
                                        Text(if (showAllTopTracks) "Show less" else "Show more", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    StatsSectionId.MOST_PLAYED -> item(key = sectionId.name) {
                        val topArtist = snapshot.topArtists.firstOrNull()
                        val topAlbum = snapshot.completedAlbums.firstOrNull()
                        val topGenre = stats.topGenres.firstOrNull()
                        StatsGlassCard(
                            title = "Most Played",
                            subtitle = "Top champions across your library",
                            icon = MikaIcons.Star,
                            accent = Color(0xFFF59E0B)
                        ) {
                            SpotlightRow("Artist", topArtist?.first ?: "—", topArtist?.third ?: 0, MikaIcons.User, accent)
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            SpotlightRow("Album", topAlbum?.first ?: "—", topAlbum?.third ?: 0, MikaIcons.Disc, secondaryAccent)
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            SpotlightRow(
                                label = "Genre",
                                name = topGenre?.name ?: "—",
                                count = topGenre?.songCount ?: 0,
                                icon = MikaIcons.Category,
                                tint = Color(0xFF14B8A6),
                                onClick = topGenre?.let { { onOpenGenre(it.name) } }
                            )
                        }
                    }

                    StatsSectionId.TOP_ARTISTS -> if (snapshot.topArtists.isNotEmpty()) {
                        val visibleArtists = if (showAllArtists) snapshot.topArtists else snapshot.topArtists.take(10)
                        val maxArtistScore = snapshot.topArtists.maxOfOrNull { maxOf(it.third, it.second) }?.coerceAtLeast(1) ?: 1
                        item(key = sectionId.name) {
                            StatsGlassCard(
                                title = "Top Artists",
                                subtitle = "${snapshot.topArtists.size} artists ranked",
                                icon = MikaIcons.User,
                                accent = accent
                            ) {
                                visibleArtists.forEachIndexed { idx, (name, trackCount, plays) ->
                                    val score = if (plays > 0) plays else trackCount
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (idx < 3) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(22.dp)
                                        )
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        LinearProgressIndicator(
                                            progress = { (score.toFloat() / maxArtistScore.toFloat()).coerceIn(0.06f, 1f) * chartProgress },
                                            modifier = Modifier
                                                .width(86.dp)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = accent,
                                            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                                        )
                                        Text(
                                            text = if (plays > 0) "$plays" else "$trackCount trk",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (snapshot.topArtists.size > 10) {
                                    TextButton(
                                        onClick = { showAllArtists = !showAllArtists },
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    ) {
                                        Text(if (showAllArtists) "Show less" else "Show more", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    StatsSectionId.COMPLETED_ALBUMS -> if (snapshot.completedAlbums.isNotEmpty()) {
                        val visibleAlbums = if (showAllAlbums) snapshot.completedAlbums else snapshot.completedAlbums.take(8)
                        item(key = sectionId.name) {
                            StatsGlassCard(
                                title = "Completed Albums",
                                subtitle = "${snapshot.completedAlbums.size} Albums",
                                icon = MikaIcons.Disc,
                                accent = secondaryAccent
                            ) {
                                visibleAlbums.forEachIndexed { idx, (albumName, tracks, plays) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(MikaIcons.Disc, null, tint = secondaryAccent, modifier = Modifier.size(mikaScaledIcon(18.dp)))
                                        Text(
                                            text = albumName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "$tracks Tracks · $plays",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    if (idx < visibleAlbums.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                    }
                                }
                                if (snapshot.completedAlbums.size > 8) {
                                    TextButton(
                                        onClick = { showAllAlbums = !showAllAlbums },
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    ) {
                                        Text(if (showAllAlbums) "Show less" else "Show more", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    StatsSectionId.GENRE_BREAKDOWN -> if (stats.topGenres.isNotEmpty()) {
                        val palette = listOf(accent, secondaryAccent, Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFF8B5CF6), Color(0xFFF43F5E))
                        val segments = stats.topGenres.take(6).mapIndexed { i, g ->
                            DonutSegmentItem(g.name, g.songCount, palette[i % palette.size])
                        }
                        item(key = sectionId.name) {
                            MultiSegmentDonutCard(
                                title = "Total Listens by Genre",
                                subtitle = "${stats.genresCount} Genres",
                                centerValue = "${stats.totalSongs}",
                                centerLabel = "Tracks",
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
                                subtitle = "Tracks by release decade",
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
                }
            }
        }
    }
}

@Composable
private fun SpotlightRow(
    label: String,
    name: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(mikaScaledIcon(18.dp)))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(56.dp)
        )
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = tint
        )
    }
}

private fun buildStatsSnapshot(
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

    val artistStats = songs
        .groupBy { it.artist.ifBlank { "Unknown Artist" } }
        .map { (name, list) -> Triple(name, list.size, list.sumOf { it.playCount }) }
        .sortedByDescending { maxOf(it.third, it.second) }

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
        topTracks = topTrackPairs,
        topArtists = artistStats,
        completedAlbums = albumStats,
        streakSong = topTrackPairs.firstOrNull()
    )
}

private fun formatHoursMinutes(durationMs: Long): String {
    val totalMin = (durationMs / 60_000L).coerceAtLeast(0L)
    val hrs = totalMin / 60L
    val mins = totalMin % 60L
    return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
}
