package dev.sagor.mika.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sagor.mika.model.AnalyticsLeaderRow
import dev.sagor.mika.model.CodecEfficiencyStat
import dev.sagor.mika.model.DailyListeningStat
import dev.sagor.mika.model.ListeningAnalyticsData
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.components.MikaGlassSurface
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.MikaTooltipIconButton
import dev.sagor.mika.ui.components.MikaVerticalFastScroller
import dev.sagor.mika.ui.components.TrackArtwork
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaHeadingFontFamily
import dev.sagor.mika.ui.theme.mikaScaledIcon
import dev.sagor.mika.util.Formatters
import java.util.Locale

private enum class AnalyticsLeaderboardTab(val label: String) {
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    TRACKS("Tracks"),
    GENRES("Genres")
}

@Composable
fun AnalyticsStatisticsScreen(
    analytics: ListeningAnalyticsData,
    onBack: () -> Unit,
    onOpenClassicStatistics: () -> Unit,
    onPlaySong: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val accent = MaterialTheme.colorScheme.primary
    val secondaryAccent = MaterialTheme.colorScheme.secondary
    var selectedTab by remember { mutableStateOf(AnalyticsLeaderboardTab.ARTISTS) }

    val activeLeaderboardRows = remember(selectedTab, analytics) {
        when (selectedTab) {
            AnalyticsLeaderboardTab.ARTISTS -> analytics.topArtistsTable
            AnalyticsLeaderboardTab.ALBUMS -> analytics.topAlbumsTable
            AnalyticsLeaderboardTab.TRACKS -> analytics.topTracksTable
            AnalyticsLeaderboardTab.GENRES -> analytics.topGenresTable
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MikaScreenHeader(
                title = "Listening Analytics",
                onNavigationClick = onBack,
                actions = {
                    MikaTooltipIconButton(
                        description = "Open overview statistics",
                        onClick = onOpenClassicStatistics,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("analytics_open_classic_stats")
                    ) {
                        Icon(
                            imageVector = MikaIcons.Chart,
                            contentDescription = "Open overview statistics",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(mikaScaledIcon(21.dp))
                        )
                    }
                }
            )
        }
    ) { padding ->
        MikaVerticalFastScroller(
            listState = listState,
            totalItems = 5,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("listening_analytics_screen"),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 128.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. 7-Day Momentum & Streak KPIs
                item(key = "analytics_momentum") {
                    MikaGlassSurface(
                        shape = RoundedCornerShape(12.dp),
                        tintColor = accent,
                        tintStrength = 0.10f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            accent.copy(alpha = 0.12f),
                                            secondaryAccent.copy(alpha = 0.04f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AnalyticsSectionHeader(
                                icon = MikaIcons.TrendUp,
                                title = "7-Day Pulse & Streak",
                                badge = "${analytics.totalEventsLast7Days} plays"
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnalyticsKpiTile(
                                    label = "Active Days",
                                    value = "${analytics.activeDaysLast7}/7",
                                    accent = accent,
                                    modifier = Modifier.weight(1f)
                                )
                                AnalyticsKpiTile(
                                    label = "Streak",
                                    value = "${analytics.currentStreakDays}d",
                                    accent = secondaryAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                AnalyticsKpiTile(
                                    label = "Avg / Day",
                                    value = "${analytics.avgDailyMinutes}m",
                                    accent = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            DailyListeningBarsChart(
                                days = analytics.dailyActivity,
                                accent = accent,
                                secondaryAccent = secondaryAccent
                            )
                        }
                    }
                }

                // 2. Discovery & Completion Depth
                item(key = "analytics_discovery") {
                    MikaGlassSurface(
                        shape = RoundedCornerShape(12.dp),
                        tintColor = secondaryAccent,
                        tintStrength = 0.08f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AnalyticsSectionHeader(
                                icon = MikaIcons.Radar,
                                title = "Discovery & Curation",
                                badge = "${analytics.discoveryCoveragePct}% explored"
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Library Coverage",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${analytics.discoveryCoveragePct}%",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (analytics.discoveryCoveragePct.coerceIn(0, 100) / 100f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape),
                                    color = accent,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnalyticsKpiTile(
                                    label = "Unplayed",
                                    value = "${analytics.unplayedTrackCount}",
                                    accent = accent,
                                    modifier = Modifier.weight(1f)
                                )
                                AnalyticsKpiTile(
                                    label = "Repeat Loyalty",
                                    value = String.format(Locale.US, "%.1fx", analytics.repeatLoyaltyRatio),
                                    accent = secondaryAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                AnalyticsKpiTile(
                                    label = "Rated / Moods",
                                    value = "${analytics.ratedTracksCount}/${analytics.moodTaggedCount}",
                                    accent = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 3. Codec & Storage Efficiency
                item(key = "analytics_codecs") {
                    MikaGlassSurface(
                        shape = RoundedCornerShape(12.dp),
                        tintColor = accent,
                        tintStrength = 0.06f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AnalyticsSectionHeader(
                                icon = MikaIcons.StatusUp,
                                title = "Codec & Storage Efficiency",
                                badge = "${analytics.codecEfficiency.size} formats"
                            )

                            if (analytics.codecEfficiency.isEmpty()) {
                                AnalyticsEmptyHint("Scan your library to inspect codec density and storage efficiency.")
                            } else {
                                val maxTracks = analytics.codecEfficiency.maxOf { it.trackCount }.coerceAtLeast(1)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    analytics.codecEfficiency.forEach { stat ->
                                        CodecEfficiencyRow(
                                            stat = stat,
                                            fraction = (stat.trackCount.toFloat() / maxTracks.toFloat()).coerceIn(0.06f, 1f),
                                            accent = accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Top Artists / Albums / Tracks / Genres Leaderboard Table
                item(key = "analytics_leaderboard") {
                    MikaGlassSurface(
                        shape = RoundedCornerShape(12.dp),
                        tintColor = accent,
                        tintStrength = 0.07f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AnalyticsSectionHeader(
                                icon = MikaIcons.FavoriteChart,
                                title = "Listening Leaderboard",
                                badge = "Top ${activeLeaderboardRows.size}"
                            )

                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(AnalyticsLeaderboardTab.entries.size) { index ->
                                    val tab = AnalyticsLeaderboardTab.entries[index]
                                    val selected = selectedTab == tab
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedTab = tab },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accent.copy(alpha = 0.2f),
                                            selectedLabelColor = accent
                                        ),
                                        modifier = Modifier.testTag("analytics_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }

                            if (activeLeaderboardRows.isEmpty()) {
                                AnalyticsEmptyHint("Play more tracks to populate your ${selectedTab.label.lowercase()} leaderboard.")
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    activeLeaderboardRows.forEachIndexed { idx, row ->
                                        AnalyticsLeaderboardRowItem(
                                            rank = idx + 1,
                                            row = row,
                                            accent = accent,
                                            onClick = { row.representativeSong?.let(onPlaySong) }
                                        )
                                        if (idx < activeLeaderboardRows.lastIndex) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsSectionHeader(
    icon: ImageVector,
    title: String,
    badge: String
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = accent.copy(alpha = 0.14f),
            modifier = Modifier.size(30.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(mikaScaledIcon(16.dp))
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = LocalMikaHeadingFontFamily.current,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = accent.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun AnalyticsKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.18f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = LocalMikaHeadingFontFamily.current,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DailyListeningBarsChart(
    days: List<DailyListeningStat>,
    accent: Color,
    secondaryAccent: Color
) {
    if (days.isEmpty()) {
        AnalyticsEmptyHint("Listening activity from the last 7 days will appear here.")
        return
    }
    val maxScore = days.maxOf { (it.minutesPlayed.toInt()).coerceAtLeast(it.playCount) }.coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEach { day ->
            val metric = (day.minutesPlayed.toInt()).coerceAtLeast(day.playCount)
            val ratio = (metric.toFloat() / maxScore.toFloat()).coerceIn(0.08f, 1f)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = if (day.playCount > 0) "${day.playCount}" else "·",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (day.playCount > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .fillMaxHeight(ratio)
                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                            .background(
                                if (day.playCount > 0) {
                                    Brush.verticalGradient(listOf(accent, secondaryAccent.copy(alpha = 0.72f)))
                                } else {
                                    Brush.verticalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        )
                                    )
                                }
                            )
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = day.dayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CodecEfficiencyRow(
    stat: CodecEfficiencyStat,
    fraction: Float,
    accent: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = stat.codec,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = "${stat.trackCount} tracks · ${Formatters.formatFileSize(stat.totalSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = String.format(Locale.US, "%.1f MB/m", stat.mbPerMinute),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape),
            color = accent.copy(alpha = 0.85f),
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun AnalyticsLeaderboardRowItem(
    rank: Int,
    row: AnalyticsLeaderRow,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = row.representativeSong != null, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "$rank",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (rank <= 3) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(20.dp)
        )
        if (row.representativeSong != null) {
            TrackArtwork(
                song = row.representativeSong,
                cornerRadius = 9.dp,
                bitmapSizePx = 110,
                modifier = Modifier.size(40.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${row.subtitle} · ${Formatters.formatDuration(row.durationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = accent.copy(alpha = 0.12f)
        ) {
            Text(
                text = "${row.playCount}x",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun AnalyticsEmptyHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 6.dp)
    )
}
