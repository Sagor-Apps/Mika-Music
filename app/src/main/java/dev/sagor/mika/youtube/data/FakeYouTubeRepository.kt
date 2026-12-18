package dev.sagor.mika.youtube.data

import dev.sagor.mika.youtube.data.storage.YouTubeSettingsStore
import dev.sagor.mika.youtube.model.Account
import dev.sagor.mika.youtube.model.AutoClearOption
import dev.sagor.mika.youtube.model.CacheLimitOption
import dev.sagor.mika.youtube.model.Channel
import dev.sagor.mika.youtube.model.ChannelDetailData
import dev.sagor.mika.youtube.model.HistoryEntry
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.PlaylistItem
import dev.sagor.mika.youtube.model.PlaylistPrivacy
import dev.sagor.mika.youtube.model.SearchResultsBundle
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.WatchDetailData
import dev.sagor.mika.youtube.model.YouTubeLibrarySnapshot
import dev.sagor.mika.youtube.model.YouTubeSearchFilter
import dev.sagor.mika.youtube.model.YouTubeSettingsState
import dev.sagor.mika.youtube.model.YouTubeStorageBreakdown
import dev.sagor.mika.youtube.model.YouTubeUiState
import dev.sagor.mika.youtube.model.YouTubeVideoQuality
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pure in-memory fake data source representing future remote YouTube Data API responses.
 * Contains zero disk cache logic and zero real network calls.
 * Wrapped by [CachedYouTubeRepository].
 */
class FakeYouTubeRepository(
    private val settingsStore: YouTubeSettingsStore
) : YouTubeRepository {

    override val isOnline: StateFlow<Boolean> = MutableStateFlow(true).asStateFlow()
    override val isWifiConnected: StateFlow<Boolean> = MutableStateFlow(true).asStateFlow()
    override val settings: StateFlow<YouTubeSettingsState> = settingsStore.state

    private val simulatedAttemptCounter = AtomicInteger(0)

    private val sampleChannels = mutableListOf(
        Channel(
            id = "ch_lofi_garden",
            name = "Mika Lo-Fi Garden",
            handle = "@mika.lofi",
            avatarUrl = "https://fake.mika.yt/avatar/ch_lofi_garden.png",
            bannerUrl = "https://fake.mika.yt/banner/ch_lofi_garden.png",
            subscriberCountText = "1.42M subscribers",
            videoCountText = "184 videos",
            isSubscribed = true,
            hasNewVideo = true,
            description = "Curated warm analog beats, rain-washed rhodes loops, and late night focus mixes mastered for headphones.",
            joinedText = "Joined Mar 2019",
            totalViewsText = "98.4M views"
        ),
        Channel(
            id = "ch_neon_pulse",
            name = "Neon Pulse Live",
            handle = "@neonpulselive",
            avatarUrl = "https://fake.mika.yt/avatar/ch_neon_pulse.png",
            bannerUrl = "https://fake.mika.yt/banner/ch_neon_pulse.png",
            subscriberCountText = "845K subscribers",
            videoCountText = "92 videos",
            isSubscribed = true,
            hasNewVideo = true,
            description = "Hardware synth jams, rooftop modular sets, and outrun/synthwave performances recorded in 24-bit stereo.",
            joinedText = "Joined Aug 2020",
            totalViewsText = "41.2M views"
        ),
        Channel(
            id = "ch_acoustic_loft",
            name = "The Acoustic Loft",
            handle = "@acousticloft",
            avatarUrl = "https://fake.mika.yt/avatar/ch_acoustic_loft.png",
            bannerUrl = "https://fake.mika.yt/banner/ch_acoustic_loft.png",
            subscriberCountText = "620K subscribers",
            videoCountText = "116 videos",
            isSubscribed = true,
            hasNewVideo = false,
            description = "Intimate one-take unplugged sessions in timber-lined studios. Pure ribbon microphones and warm room acoustics.",
            joinedText = "Joined Nov 2018",
            totalViewsText = "53.7M views"
        ),
        Channel(
            id = "ch_hifi_journal",
            name = "Soundstage Journal",
            handle = "@soundstagejournal",
            avatarUrl = "https://fake.mika.yt/avatar/ch_hifi_journal.png",
            bannerUrl = "https://fake.mika.yt/banner/ch_hifi_journal.png",
            subscriberCountText = "390K subscribers",
            videoCountText = "210 videos",
            isSubscribed = true,
            hasNewVideo = false,
            description = "Deep dives into mastering engineers, classic albums, spatial audio mixes, and listening room acoustics.",
            joinedText = "Joined Jan 2021",
            totalViewsText = "22.9M views"
        ),
        Channel(
            id = "ch_midnight_vinyl",
            name = "Midnight Vinyl Club",
            handle = "@midnightvinyl",
            avatarUrl = "https://fake.mika.yt/avatar/ch_midnight_vinyl.png",
            bannerUrl = "https://fake.mika.yt/banner/ch_midnight_vinyl.png",
            subscriberCountText = "510K subscribers",
            videoCountText = "78 videos",
            isSubscribed = false,
            hasNewVideo = true,
            description = "Full-side turntable rips, jazz-funk crates, and ambient downtempo mixes every Friday night.",
            joinedText = "Joined May 2022",
            totalViewsText = "19.1M views"
        )
    )

    private val sampleVideos = listOf(
        Video(
            id = "yt_v1",
            title = "Tokyo Rainy Midnight · Analog Lo-Fi & Rhodes Mix",
            channelId = "ch_lofi_garden",
            channelName = "Mika Lo-Fi Garden",
            channelAvatarUrl = "https://fake.mika.yt/avatar/ch_lofi_garden.png",
            thumbnailUrl = "https://fake.mika.yt/thumb/yt_v1.png",
            durationText = "42:18",
            durationSec = 2538,
            viewCountText = "1.8M views",
            timeAgoText = "2 days ago",
            description = "Recorded straight to cassette tape and re-sampled through an SP-404. Perfect for deep reading, late coding, or winding down after midnight.\n\nTracklist:\n00:00 Shibuya Drizzle\n04:12 Cassette Streetcar\n09:40 Neon Crosswalk",
            category = "Lo-Fi"
        ),
        Video(
            id = "yt_v2",
            title = "Rooftop Analog Synth Jam at Dusk (LIVE Session)",
            channelId = "ch_neon_pulse",
            channelName = "Neon Pulse Live",
            channelAvatarUrl = "https://fake.mika.yt/avatar/ch_neon_pulse.png",
            thumbnailUrl = "https://fake.mika.yt/thumb/yt_v2.png",
            durationText = "LIVE",
            durationSec = 3600,
            viewCountText = "14K watching",
            timeAgoText = "Streaming now",
            description = "Live hardware-only sunset performance featuring Prophet-6, Juno-106, and analog delay units.",
            category = "Live",
            isLive = true
        ),
        Video(
            id = "yt_v3",
            title = "Cedar Room Session: Northern Lights (Unplugged Acoustic)",
            channelId = "ch_acoustic_loft",
            channelName = "The Acoustic Loft",
            channelAvatarUrl = "https://fake.mika.yt/avatar/ch_acoustic_loft.png",
            thumbnailUrl = "https://fake.mika.yt/thumb/yt_v3.png",
            durationText = "05:44",
            durationSec = 344,
            viewCountText = "412K views",
            timeAgoText = "5 days ago",
            description = "One ribbon stereo pair, cedar wood walls, nylon string guitar, and cello harmony recorded live with zero overdubs.",
            category = "Acoustic"
        ),
        Video(
            id = "yt_v4",
            title = "Deep Focus Synthwave · Horizon Drive Continuous Mix",
            channelId = "ch_neon_pulse",
            channelName = "Neon Pulse Live",
            channelAvatarUrl = "https://fake.mika.yt/avatar/ch_neon_pulse.png",
            thumbnailUrl = "https://fake.mika.yt/thumb/yt_v4.png",
            durationText = "58:10",
            durationSec = 3490,
            viewCountText = "920K views",
            timeAgoText = "1 week ago",
            description = "Lush arpeggios, warm tape saturation, and steady 105 BPM synthwave grooves curated for highway night drives and flow states.",
            category = "Synthwave"
        ),
        Video(
            id = "yt_v5",
            title = "Why Dynamic Range Still Matters in Modern Mastering",
            channelId = "ch_hifi_journal",
            channelName = "Soundstage Journal",
            channelAvatarUrl = "https://fake.mika.yt/avatar/ch_hifi_journal.png",
            thumbnailUrl = "https://fake.mika.yt/thumb/yt_v5.png",
            durationText = "18:27",
            durationSec = 1107,
            viewCountText = "265K views",
            timeAgoText = "2 weeks ago",
            description = "Exploring crest factor, LUFS normalization across streaming platforms, and why breathing room makes headphones come alive.",
            category = "Podcasts"
        ),
        Video(
            id = "yt_v6",
            title = "Sunday Morning Vinyl Crate · Jazz-Funk & Soul Mix",
            channelId = "ch_midnight_vinyl",
            channelName = "Midnight Vinyl Club",
            channelAvatarUrl = "https://fake.mika.yt/avatar/ch_midnight_vinyl.png",
            thumbnailUrl = "https://fake.mika.yt/thumb/yt_v6.png",
            durationText = "36:05",
            durationSec = 2165,
            viewCountText = "530K views",
            timeAgoText = "3 days ago",
            description = "Original 1970s pressings spun on twin Technics turntables through a rotary mixer.",
            category = "Mixes"
        ),
        Video(
            id = "yt_v7",
            title = "Velvet Echoes · Dream Pop & Shoegaze Essentials Mix",
            channelId = "ch_midnight_vinyl",
            channelName = "Midnight Vinyl Club",
            channelAvatarUrl = "https://fake.mika.yt/avatar/ch_midnight_vinyl.png",
            thumbnailUrl = "https://fake.mika.yt/thumb/yt_v7.png",
            durationText = "47:50",
            durationSec = 2870,
            viewCountText = "748K views",
            timeAgoText = "3 weeks ago",
            description = "Reverb-drenched guitars, ethereal vocal textures, and warm analog basslines.",
            category = "Music"
        ),
        Video(
            id = "yt_v8",
            title = "Study With Me · Rainy Conservatory Lo-Fi Stream (Live)",
            channelId = "ch_lofi_garden",
            channelName = "Mika Lo-Fi Garden",
            channelAvatarUrl = "https://fake.mika.yt/avatar/ch_lofi_garden.png",
            thumbnailUrl = "https://fake.mika.yt/thumb/yt_v8.png",
            durationText = "LIVE",
            durationSec = 7200,
            viewCountText = "22K watching",
            timeAgoText = "Streaming now",
            description = "24/7 mellow beats to study, design, or relax to. Track title overlays synchronized gently in real time.",
            category = "Live",
            isLive = true
        ),
        Video(
            id = "yt_v9",
            title = "Paper Lanterns (Candlelight Piano & Strings Live)",
            channelId = "ch_acoustic_loft",
            channelName = "The Acoustic Loft",
            channelAvatarUrl = "https://fake.mika.yt/avatar/ch_acoustic_loft.png",
            thumbnailUrl = "https://fake.mika.yt/thumb/yt_v9.png",
            durationText = "07:12",
            durationSec = 432,
            viewCountText = "315K views",
            timeAgoText = "4 days ago",
            description = "Felt piano meets solo viola in an intimate candlelit loft session.",
            category = "Music"
        ),
        Video(
            id = "yt_v10",
            title = "Producer Roundtable: Building Spatial Soundscapes",
            channelId = "ch_hifi_journal",
            channelName = "Soundstage Journal",
            channelAvatarUrl = "https://fake.mika.yt/avatar/ch_hifi_journal.png",
            thumbnailUrl = "https://fake.mika.yt/thumb/yt_v10.png",
            durationText = "51:04",
            durationSec = 3064,
            viewCountText = "128K views",
            timeAgoText = "1 month ago",
            description = "Three sound designers break down field recordings, binaural panning, and organic synth layering.",
            category = "Podcasts"
        ),
        Video(
            id = "yt_v11",
            title = "Retro Cybernetic Highway · Outrun Synth Mix",
            channelId = "ch_neon_pulse",
            channelName = "Neon Pulse Live",
            channelAvatarUrl = "https://fake.mika.yt/avatar/ch_neon_pulse.png",
            thumbnailUrl = "https://fake.mika.yt/thumb/yt_v11.png",
            durationText = "33:22",
            durationSec = 2002,
            viewCountText = "609K views",
            timeAgoText = "2 weeks ago",
            description = "Crisp LinnDrum snares and brassy polysynth chords straight from the 1984 skyline.",
            category = "Synthwave"
        ),
        Video(
            id = "yt_v12",
            title = "Warm Tape Tea House · Cozy Instrumental Lo-Fi Mix",
            channelId = "ch_lofi_garden",
            channelName = "Mika Lo-Fi Garden",
            channelAvatarUrl = "https://fake.mika.yt/avatar/ch_lofi_garden.png",
            thumbnailUrl = "https://fake.mika.yt/thumb/yt_v12.png",
            durationText = "29:15",
            durationSec = 1755,
            viewCountText = "890K views",
            timeAgoText = "6 days ago",
            description = "Dusty jazz guitar chords, mellow upright bass, and subtle porcelain rain ambience.",
            category = "Mixes"
        )
    )

    private val initialPlaylists = listOf(
        Playlist(
            id = "yt_pl_late_night",
            title = "Late Night Synth & Rain",
            description = "Favorite midnight electronic and rainy lo-fi mixes.",
            coverUrl = sampleVideos[0].thumbnailUrl,
            videoCount = 3,
            totalDurationText = "2h 13m",
            privacy = PlaylistPrivacy.PRIVATE,
            isUserOwned = true,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_200_000_000L,
            items = listOf(
                PlaylistItem("item_1", sampleVideos[0], 0, 1_700_000_001_000L),
                PlaylistItem("item_2", sampleVideos[3], 1, 1_700_000_002_000L),
                PlaylistItem("item_3", sampleVideos[10], 2, 1_700_000_003_000L)
            )
        ),
        Playlist(
            id = "yt_pl_acoustic",
            title = "Unplugged Loft Mornings",
            description = "Warm strings, felt piano, and stripped-back acoustics.",
            coverUrl = sampleVideos[2].thumbnailUrl,
            videoCount = 2,
            totalDurationText = "12m 56s",
            privacy = PlaylistPrivacy.UNLISTED,
            isUserOwned = true,
            createdAt = 1_700_100_000_000L,
            updatedAt = 1_700_150_000_000L,
            items = listOf(
                PlaylistItem("item_4", sampleVideos[2], 0, 1_700_100_001_000L),
                PlaylistItem("item_5", sampleVideos[8], 1, 1_700_100_002_000L)
            )
        ),
        Playlist(
            id = "yt_pl_deep_crate",
            title = "Soundstage Deep Dives",
            description = "Audio engineering essays, vinyl rips, and producer talks.",
            coverUrl = sampleVideos[4].thumbnailUrl,
            videoCount = 3,
            totalDurationText = "1h 45m",
            privacy = PlaylistPrivacy.PUBLIC,
            isUserOwned = true,
            createdAt = 1_700_250_000_000L,
            updatedAt = 1_700_300_000_000L,
            items = listOf(
                PlaylistItem("item_6", sampleVideos[4], 0, 1_700_250_001_000L),
                PlaylistItem("item_7", sampleVideos[5], 1, 1_700_250_002_000L),
                PlaylistItem("item_8", sampleVideos[9], 2, 1_700_250_003_000L)
            )
        )
    )

    private val suggestionPool = listOf(
        "lo-fi beats",
        "tokyo midnight",
        "synthwave mix",
        "acoustic unplugged",
        "live rooftop synth",
        "vinyl jazz funk",
        "mastering dynamic range",
        "rainy study stream",
        "piano and strings",
        "neon pulse"
    )

    private suspend fun maybeSimulateNetworkDelayAndError() {
        val cfg = settingsStore.state.value
        if (cfg.simulateOffline) {
            throw IOException("Simulated offline state")
        }
        if (cfg.simulateSlowOrError) {
            delay(650L)
            if (simulatedAttemptCounter.incrementAndGet() % 2 == 1) {
                throw IOException("Simulated temporary server timeout. Tap Retry.")
            }
        }
    }

    override suspend fun fetchFeedRemote(category: String): List<Video> {
        maybeSimulateNetworkDelayAndError()
        val now = System.currentTimeMillis()
        val list = if (category.equals("All", ignoreCase = true)) {
            sampleVideos
        } else {
            sampleVideos.filter { it.category.equals(category, ignoreCase = true) }
        }
        return list.map { it.copy(cachedAt = now) }
    }

    override suspend fun fetchWatchRemote(videoId: String): WatchDetailData? {
        maybeSimulateNetworkDelayAndError()
        val now = System.currentTimeMillis()
        val target = sampleVideos.firstOrNull { it.id == videoId }?.copy(cachedAt = now) ?: return null
        val channel = sampleChannels.firstOrNull { it.id == target.channelId }?.copy(cachedAt = now)
        val related = sampleVideos
            .filter { it.id != videoId }
            .sortedByDescending { it.category == target.category || it.channelId == target.channelId }
            .take(6)
            .map { it.copy(cachedAt = now) }
        return WatchDetailData(
            video = target,
            channel = channel,
            relatedVideos = related,
            isLiked = false,
            isInWatchLater = false,
            resumePositionMs = 0L,
            isFromCache = false,
            isStale = false
        )
    }

    override suspend fun fetchSubscribedChannelsRemote(): List<Channel> {
        maybeSimulateNetworkDelayAndError()
        val now = System.currentTimeMillis()
        return sampleChannels.filter { it.isSubscribed }.map { it.copy(cachedAt = now) }
    }

    override suspend fun fetchChannelDetailRemote(channelId: String): ChannelDetailData? {
        maybeSimulateNetworkDelayAndError()
        val now = System.currentTimeMillis()
        val channel = sampleChannels.firstOrNull { it.id == channelId }?.copy(cachedAt = now) ?: return null
        val videos = sampleVideos.filter { it.channelId == channelId }.map { it.copy(cachedAt = now) }
        val channelPlaylists = listOf(
            Playlist(
                id = "ch_pl_${channel.id}",
                title = "${channel.name} Essentials",
                description = "Top curated releases from ${channel.name}.",
                coverUrl = videos.firstOrNull()?.thumbnailUrl ?: channel.avatarUrl,
                videoCount = videos.size,
                totalDurationText = formatTotalDuration(videos.sumOf { it.durationSec }),
                privacy = PlaylistPrivacy.PUBLIC,
                isUserOwned = false,
                channelId = channel.id,
                channelName = channel.name,
                createdAt = now,
                updatedAt = now,
                items = videos.mapIndexed { idx, v ->
                    PlaylistItem(
                        id = "${channel.id}_item_$idx",
                        video = v,
                        position = idx,
                        addedAt = now - idx * 1000L
                    )
                },
                cachedAt = now
            )
        )
        return ChannelDetailData(
            channel = channel,
            videos = videos,
            playlists = channelPlaylists,
            isFromCache = false,
            isStale = false
        )
    }

    override suspend fun fetchUserPlaylistsRemote(): List<Playlist> {
        maybeSimulateNetworkDelayAndError()
        val now = System.currentTimeMillis()
        return initialPlaylists.map { it.copy(cachedAt = now) }
    }

    override suspend fun fetchPlaylistDetailRemote(playlistId: String): Playlist? {
        maybeSimulateNetworkDelayAndError()
        val now = System.currentTimeMillis()
        val userMatch = initialPlaylists.firstOrNull { it.id == playlistId }
        if (userMatch != null) return userMatch.copy(cachedAt = now)

        val channelPrefix = "ch_pl_"
        if (playlistId.startsWith(channelPrefix)) {
            val chId = playlistId.removePrefix(channelPrefix)
            return fetchChannelDetailRemote(chId)?.playlists?.firstOrNull()
        }
        return null
    }

    override suspend fun fetchSearchRemote(query: String, filter: YouTubeSearchFilter): SearchResultsBundle {
        maybeSimulateNetworkDelayAndError()
        val q = query.trim().lowercase()
        val now = System.currentTimeMillis()
        val matchedVideos = if (filter == YouTubeSearchFilter.ALL || filter == YouTubeSearchFilter.VIDEOS) {
            sampleVideos.filter {
                it.title.lowercase().contains(q) ||
                    it.channelName.lowercase().contains(q) ||
                    it.category.lowercase().contains(q) ||
                    it.description.lowercase().contains(q)
            }.map { it.copy(cachedAt = now) }
        } else {
            emptyList()
        }
        val matchedChannels = if (filter == YouTubeSearchFilter.ALL || filter == YouTubeSearchFilter.CHANNELS) {
            sampleChannels.filter {
                it.name.lowercase().contains(q) ||
                    it.handle.lowercase().contains(q) ||
                    it.description.lowercase().contains(q)
            }.map { it.copy(cachedAt = now) }
        } else {
            emptyList()
        }
        val matchedPlaylists = if (filter == YouTubeSearchFilter.ALL || filter == YouTubeSearchFilter.PLAYLISTS) {
            initialPlaylists.filter {
                it.title.lowercase().contains(q) ||
                    it.description.lowercase().contains(q)
            }.map { it.copy(cachedAt = now) }
        } else {
            emptyList()
        }
        return SearchResultsBundle(
            query = query.trim(),
            filter = filter,
            videos = matchedVideos,
            channels = matchedChannels,
            playlists = matchedPlaylists,
            isFromCache = false,
            isStale = false
        )
    }

    override suspend fun getSearchSuggestions(query: String): List<String> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return suggestionPool.take(6)
        val fromTitles = sampleVideos
            .map { it.title }
            .filter { it.lowercase().contains(q) }
        val fromPool = suggestionPool.filter { it.contains(q) }
        val fromChannels = sampleChannels
            .map { it.name }
            .filter { it.lowercase().contains(q) }
        return (fromPool + fromChannels + fromTitles).distinct().take(8)
    }

    // Minimal unused interface delegations when FakeYouTubeRepository is wrapped by CachedYouTubeRepository
    override fun observeHomeFeed(category: String, forceRefresh: Boolean): Flow<YouTubeUiState<List<Video>>> =
        flow { emit(YouTubeUiState.Success(fetchFeedRemote(category))) }

    override fun observeWatchDetail(videoId: String): Flow<YouTubeUiState<WatchDetailData>> =
        flow {
            val detail = fetchWatchRemote(videoId)
            emit(if (detail != null) YouTubeUiState.Success(detail) else YouTubeUiState.Empty("Video not found"))
        }

    override suspend fun recordWatch(video: Video, resumePositionMs: Long) = Unit
    override fun updateResumePosition(videoId: String, resumePositionMs: Long) = Unit
    override suspend fun flushPendingWrites() = Unit
    override fun observeSubscribedChannels(forceRefresh: Boolean): Flow<List<Channel>> =
        flow { emit(fetchSubscribedChannelsRemote()) }

    override fun observeChannelDetail(channelId: String, forceRefresh: Boolean): Flow<YouTubeUiState<ChannelDetailData>> =
        flow {
            val detail = fetchChannelDetailRemote(channelId)
            emit(if (detail != null) YouTubeUiState.Success(detail) else YouTubeUiState.Empty("Channel not found"))
        }

    override suspend fun toggleSubscribe(channelId: String): Boolean = true
    override fun observeUserPlaylists(forceRefresh: Boolean): Flow<List<Playlist>> =
        flow { emit(fetchUserPlaylistsRemote()) }

    override fun observePlaylistDetail(playlistId: String, forceRefresh: Boolean): Flow<YouTubeUiState<Playlist>> =
        flow {
            val pl = fetchPlaylistDetailRemote(playlistId)
            emit(if (pl != null) YouTubeUiState.Success(pl) else YouTubeUiState.Empty("Playlist not found"))
        }

    override suspend fun createPlaylist(title: String, description: String, privacy: PlaylistPrivacy): Playlist =
        Playlist(
            id = "yt_pl_${UUID.randomUUID().toString().take(8)}",
            title = title,
            description = description,
            coverUrl = "",
            videoCount = 0,
            totalDurationText = "0m",
            privacy = privacy
        )

    override suspend fun renamePlaylist(playlistId: String, newTitle: String) = Unit
    override suspend fun updatePlaylistDescription(playlistId: String, description: String) = Unit
    override suspend fun updatePlaylistPrivacy(playlistId: String, privacy: PlaylistPrivacy) = Unit
    override suspend fun deletePlaylist(playlistId: String): Playlist? = null
    override suspend fun restoreDeletedPlaylist(playlist: Playlist) = Unit
    override suspend fun duplicatePlaylist(playlistId: String): Playlist? = null
    override suspend fun mergePlaylists(sourcePlaylistId: String, targetPlaylistId: String) = Unit
    override suspend fun addVideoToPlaylist(playlistId: String, video: Video) = Unit
    override suspend fun removeItemsFromPlaylist(playlistId: String, itemIds: Set<String>) = Unit
    override suspend fun restorePlaylistSnapshot(playlist: Playlist) = Unit
    override suspend fun moveItemsToPlaylist(itemIds: Set<String>, fromPlaylistId: String, toPlaylistId: String) = Unit
    override suspend fun copyItemsToPlaylist(itemIds: Set<String>, fromPlaylistId: String, toPlaylistId: String) = Unit
    override suspend fun reorderPlaylistItems(playlistId: String, orderedItemIds: List<String>) = Unit
    override fun observeLibrary(): Flow<YouTubeLibrarySnapshot> = flow { emit(YouTubeLibrarySnapshot()) }
    override fun observeHistory(): Flow<List<HistoryEntry>> = flow { emit(emptyList()) }
    override suspend fun toggleLike(video: Video): Boolean = true
    override suspend fun toggleWatchLater(video: Video): Boolean = true
    override suspend fun removeHistoryEntry(videoId: String) = Unit
    override suspend fun restoreHistoryEntry(entry: HistoryEntry) = Unit
    override suspend fun clearWatchHistory() = Unit
    override fun observeSearchHistory(): Flow<List<String>> = flow { emit(emptyList()) }
    override fun search(query: String, filter: YouTubeSearchFilter): Flow<YouTubeUiState<SearchResultsBundle>> =
        flow { emit(YouTubeUiState.Success(fetchSearchRemote(query, filter))) }

    override suspend fun commitSearchQuery(query: String) = Unit
    override suspend fun removeSearchHistoryItem(query: String) = Unit
    override suspend fun clearSearchHistory() = Unit
    override suspend fun signInWithGoogleAccount(account: Account?): Account =
        account?.copy(isSignedIn = true) ?: Account.SignedOut
    override suspend fun signOut(): Account = Account.SignedOut
    override suspend fun updateDefaultQuality(quality: YouTubeVideoQuality) = Unit
    override suspend fun updateAutoplayNext(enabled: Boolean) = Unit
    override suspend fun updatePipEnabled(enabled: Boolean) = Unit
    override suspend fun updateAdFreeEnabled(enabled: Boolean) = Unit
    override suspend fun updateSponsorBlockEnabled(enabled: Boolean) = Unit
    override suspend fun updateBackgroundAudioEnabled(enabled: Boolean) = Unit
    override suspend fun updatePauseWatchHistory(paused: Boolean) = Unit
    override suspend fun updatePauseSearchHistory(paused: Boolean) = Unit
    override suspend fun updateMaxCacheSize(option: CacheLimitOption) = Unit
    override suspend fun updateAutoClearOption(option: AutoClearOption) = Unit
    override suspend fun updateCacheImagesOnlyOnWifi(onlyWifi: Boolean) = Unit
    override suspend fun updateSimulateOffline(simulate: Boolean) = Unit
    override suspend fun updateSimulateSlowOrError(simulate: Boolean) = Unit
    override suspend fun getStorageBreakdown(): YouTubeStorageBreakdown = YouTubeStorageBreakdown()
    override suspend fun clearImagesCache() = Unit
    override suspend fun clearMetadataCache() = Unit
    override suspend fun clearAllHistory() = Unit
    override suspend fun clearEverything() = Unit

    companion object {
        fun formatTotalDuration(totalSec: Int): String {
            if (totalSec <= 0) return "0m"
            val hours = totalSec / 3600
            val mins = (totalSec % 3600) / 60
            val secs = totalSec % 60
            return when {
                hours > 0 -> "${hours}h ${mins}m"
                mins > 0 -> if (secs > 0) "${mins}m ${secs}s" else "${mins}m"
                else -> "${secs}s"
            }
        }
    }
}
