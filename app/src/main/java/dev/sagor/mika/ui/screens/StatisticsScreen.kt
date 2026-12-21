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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.model.Album
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LibraryStats
import dev.sagor.mika.model.ListeningAnalyticsData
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
import dev.sagor.mika.ui.components.StatsSectionReorderList
import dev.sagor.mika.ui.components.StatsSongRankRow
import dev.sagor.mika.ui.components.StatsSummaryTile
import dev.sagor.mika.ui.components.TotalListensAreaChart
import dev.sagor.mika.ui.components.WeekdayBarChart
import dev.sagor.mika.ui.components.YearDistributionChart
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.Formatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var selectedPeriod by remember { mutableStateOf(StatsPeriodFilter.ALL) }
    var showAllObsessions by remember { mutableStateOf(false) }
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
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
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

                    StatsSectionId.PULSE_STREAK_7D -> item(key = sectionId.name) {
                        PulseStreakAnalyticsCard(
                            analytics = analytics,
                            accent = accent,
                            secondaryAccent = secondaryAccent
                        )
                    }

                    StatsSectionId.DISCOVERY_CURATION -> item(key = sectionId.name) {
                        DiscoveryCurationAnalyticsCard(
                            analytics = analytics,
                            accent = accent,
                            secondaryAccent = secondaryAccent
                        )
                    }

                    StatsSectionId.CODEC_EFFICIENCY -> item(key = sectionId.name) {
                        CodecEfficiencyAnalyticsCard(
                            analytics = analytics,
                            accent = accent
                        )
                    }

                    StatsSectionId.LISTENING_LEADERBOARD -> item(key = sectionId.name) {
                        ListeningLeaderboardAnalyticsCard(
                            analytics = analytics,
                            accent = accent,
                            onPlaySong = { song -> onPlaySong(song, rawSongs) }
                        )
                    }
                }
            }
        }
    }
}

