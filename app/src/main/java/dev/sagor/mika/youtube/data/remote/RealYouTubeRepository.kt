package dev.sagor.mika.youtube.data.remote

import dev.sagor.mika.youtube.data.YouTubeRepository
import dev.sagor.mika.youtube.model.Channel
import dev.sagor.mika.youtube.model.ChannelDetailData
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.PlaylistItem
import dev.sagor.mika.youtube.model.SearchResultsBundle
import dev.sagor.mika.youtube.model.Video
import dev.sagor.mika.youtube.model.WatchDetailData
import dev.sagor.mika.youtube.model.YouTubeSearchFilter
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.util.Locale

/**
 * Real data source for the YouTube feature (official YouTube Data API v3, API key only).
 *
 * Phase 1 scope — public data, no login:
 *  - home feed, search, video details, channel pages, public playlists  -> real data
 *  - subscriptions, "my" playlists, library, account, settings           -> still delegated to [fallback]
 *
 * [CachedYouTubeRepository] wraps this class exactly like it wrapped the fake one, so no UI,
 * ViewModel or cache code had to change.
 *
 * Items that still carry fake IDs (old cached data, the fake subscriptions/playlists) are routed
 * to [fallback] so they keep working until login is added.
 */
class RealYouTubeRepository(
    private val api: YouTubeApiClient,
    private val fallback: YouTubeRepository,
    private val regionProvider: () -> String = { Locale.getDefault().country.ifBlank { DEFAULT_REGION } }
) : YouTubeRepository by fallback {

    // ---------- Home feed ----------

    override suspend fun fetchFeedRemote(category: String): List<Video> {
        val now = System.currentTimeMillis()
        return when (val key = category.trim().lowercase(Locale.US)) {
            "all" -> popularVideos(categoryId = null, label = null, now = now)
            "music" -> popularVideos(categoryId = MUSIC_CATEGORY_ID, label = "Music", now = now)
            "live" -> searchFeed(query = "live music", live = true, label = "Live", now = now)
            else -> searchFeed(
                query = FEED_QUERIES[key] ?: category.trim(),
                live = false,
                label = category.trim(),
                now = now
            )
        }
    }

    private suspend fun popularVideos(categoryId: String?, label: String?, now: Long): List<Video> {
        fun params(region: String) = buildMap<String, String> {
            put("part", VIDEO_PARTS)
            put("chart", "mostPopular")
            put("maxResults", "30")
            put("regionCode", region)
            if (categoryId != null) put("videoCategoryId", categoryId)
        }

        val region = regionProvider().uppercase(Locale.US)
        var items = try {
            api.get("videos", params(region)).items()
        } catch (e: IOException) {
            // Some regions do not support every chart. Retry once with a region that always does.
            if (region == DEFAULT_REGION) throw e
            api.get("videos", params(DEFAULT_REGION)).items()
        }
        if (items.isEmpty() && region != DEFAULT_REGION) {
            items = api.get("videos", params(DEFAULT_REGION)).items()
        }
        return videosFromItems(items, label, highRes = false, now = now)
    }

    private suspend fun searchFeed(query: String, live: Boolean, label: String, now: Long): List<Video> {
        val params = mutableMapOf(
            "part" to "snippet",
            "type" to "video",
            "q" to query,
            "maxResults" to "25",
            "videoEmbeddable" to "true",
            "regionCode" to regionProvider().uppercase(Locale.US)
        )
        if (live) params["eventType"] = "live"
        val ids = api.get("search", params).items()
            .mapNotNull { it.obj("id")?.str("videoId") }
        return videosByIds(ids, label, highRes = false, now = now)
    }

    // ---------- Watch ----------

    override suspend fun fetchWatchRemote(videoId: String): WatchDetailData? {
        if (!REAL_VIDEO_ID.matches(videoId)) return fallback.fetchWatchRemote(videoId)

        val now = System.currentTimeMillis()
        val videoItem = api.get("videos", mapOf("part" to VIDEO_PARTS, "id" to videoId))
            .items().firstOrNull() ?: return null

        val channelId = videoItem.obj("snippet")?.str("channelId").orEmpty()
        val channelItem = if (channelId.isNotBlank()) {
            api.get("channels", mapOf("part" to CHANNEL_PARTS, "id" to channelId)).items().firstOrNull()
        } else {
            null
        }
        val channel = channelItem?.let { YouTubeApiMapper.channel(it, now) }

        val avatars = if (channel != null) mapOf(channelId to channel.avatarUrl) else emptyMap()
        val video = YouTubeApiMapper.video(videoItem, avatars, categoryLabel = null, highRes = true, now = now)
            ?: return null

        val related = relatedVideos(channelItem, excludeVideoId = videoId, now = now)

        return WatchDetailData(
            video = video,
            channel = channel,
            relatedVideos = related,
            isLiked = false,
            isInWatchLater = false,
            resumePositionMs = 0L
        )
    }

    /**
     * The official "related videos" search option was removed by YouTube, so "related" means
     * more uploads from the same channel, falling back to what is popular right now.
     */
    private suspend fun relatedVideos(channelItem: JsonObject?, excludeVideoId: String, now: Long): List<Video> {
        val uploadsId = channelItem?.obj("contentDetails")?.obj("relatedPlaylists")?.str("uploads")
        val fromChannel = if (uploadsId != null) {
            optional(emptyList<Video>()) {
                val ids = playlistItems(uploadsId, maxItems = 12).map { it.videoId }.filter { it != excludeVideoId }
                videosByIds(ids.take(8), label = null, highRes = false, now = now)
            }
        } else {
            emptyList()
        }
        if (fromChannel.isNotEmpty()) return fromChannel
        return optional(emptyList<Video>()) {
            popularVideos(categoryId = null, label = null, now = now)
                .filter { it.id != excludeVideoId }
                .take(8)
        }
    }

    // ---------- Channel ----------

    override suspend fun fetchChannelDetailRemote(channelId: String): ChannelDetailData? {
        if (!REAL_CHANNEL_ID.matches(channelId)) return fallback.fetchChannelDetailRemote(channelId)

        val now = System.currentTimeMillis()
        val item = api.get("channels", mapOf("part" to CHANNEL_PARTS, "id" to channelId))
            .items().firstOrNull() ?: return null
        val channel = YouTubeApiMapper.channel(item, now) ?: return null

        val uploadsId = item.obj("contentDetails")?.obj("relatedPlaylists")?.str("uploads")
        val videos = if (uploadsId != null) {
            val ids = playlistItems(uploadsId, maxItems = 25).map { it.videoId }
            videosByIds(ids, label = null, highRes = false, now = now, knownAvatars = mapOf(channelId to channel.avatarUrl))
        } else {
            emptyList()
        }

        val playlists = api.get(
            "playlists",
            mapOf("part" to "snippet,contentDetails", "channelId" to channelId, "maxResults" to "25")
        ).items().mapNotNull { YouTubeApiMapper.playlist(it, now) }

        return ChannelDetailData(channel = channel, videos = videos, playlists = playlists)
    }

    // ---------- Public playlist ----------

    override suspend fun fetchPlaylistDetailRemote(playlistId: String): Playlist? {
        if (playlistId.startsWith("yt_pl_") || playlistId.startsWith("ch_pl_") || playlistId.length < 13) {
            return fallback.fetchPlaylistDetailRemote(playlistId)
        }

        val now = System.currentTimeMillis()
        val playlistItem = api.get(
            "playlists",
            mapOf("part" to "snippet,contentDetails", "id" to playlistId)
        ).items().firstOrNull() ?: return null

        val raw = playlistItems(playlistId, maxItems = MAX_PLAYLIST_ITEMS)
        val videos = videosByIds(raw.map { it.videoId }, label = null, highRes = false, now = now)
            .associateBy { it.id }

        // Private / deleted videos are not returned by videos.list, so they are skipped here.
        val items = raw.filter { videos.containsKey(it.videoId) }
            .mapIndexed { index, entry ->
                PlaylistItem(
                    id = entry.itemId,
                    video = videos.getValue(entry.videoId),
                    position = index,
                    addedAt = entry.addedAt
                )
            }

        return YouTubeApiMapper.playlist(
            item = playlistItem,
            now = now,
            items = items,
            totalDurationSec = items.sumOf { it.video.durationSec }
        )
    }

    // ---------- Search ----------

    override suspend fun fetchSearchRemote(query: String, filter: YouTubeSearchFilter): SearchResultsBundle {
        val trimmed = query.trim()
        val now = System.currentTimeMillis()

        val params = mutableMapOf(
            "part" to "snippet",
            "q" to trimmed,
            "type" to when (filter) {
                YouTubeSearchFilter.ALL -> "video,channel,playlist"
                YouTubeSearchFilter.VIDEOS -> "video"
                YouTubeSearchFilter.CHANNELS -> "channel"
                YouTubeSearchFilter.PLAYLISTS -> "playlist"
            },
            "maxResults" to if (filter == YouTubeSearchFilter.ALL) "20" else "25"
        )
        // videoEmbeddable is only valid when the search is restricted to videos.
        if (filter == YouTubeSearchFilter.VIDEOS) params["videoEmbeddable"] = "true"

        val results = api.get("search", params).items()

        val videoIds = ArrayList<String>()
        val channelIds = ArrayList<String>()
        val playlistIds = ArrayList<String>()
        results.forEach { result ->
            val id = result.obj("id") ?: return@forEach
            when (id.str("kind")) {
                "youtube#video" -> id.str("videoId")?.let(videoIds::add)
                "youtube#channel" -> id.str("channelId")?.let(channelIds::add)
                "youtube#playlist" -> id.str("playlistId")?.let(playlistIds::add)
                else -> Unit
            }
        }

        return SearchResultsBundle(
            query = trimmed,
            filter = filter,
            videos = videosByIds(videoIds, label = null, highRes = false, now = now),
            channels = channelsByIds(channelIds, now),
            playlists = playlistsByIds(playlistIds, now)
        )
    }

    /**
     * The official API has no search-suggestion endpoint. Returning nothing keeps suggestions
     * coming from the user's own search history and the saved-content index.
     */
    override suspend fun getSearchSuggestions(query: String): List<String> = emptyList()

    // ---------- Shared building blocks ----------

    private class RawPlaylistItem(val itemId: String, val videoId: String, val addedAt: Long)

    /** videos.list for up to 50 ids per call, returned in the same order as [ids]. */
    private suspend fun videosByIds(
        ids: List<String>,
        label: String?,
        highRes: Boolean,
        now: Long,
        knownAvatars: Map<String, String> = emptyMap()
    ): List<Video> {
        val unique = ids.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return emptyList()

        val items = ArrayList<JsonObject>()
        for (chunk in unique.chunked(MAX_IDS_PER_CALL)) {
            items += api.get("videos", mapOf("part" to VIDEO_PARTS, "id" to chunk.joinToString(","))).items()
        }
        val byId = items.associateBy { it.str("id") }
        val ordered = unique.mapNotNull { byId[it] }
        return videosFromItems(ordered, label, highRes, now, knownAvatars)
    }

    private suspend fun videosFromItems(
        items: List<JsonObject>,
        label: String?,
        highRes: Boolean,
        now: Long,
        knownAvatars: Map<String, String> = emptyMap()
    ): List<Video> {
        val channelIds = items.mapNotNull { it.obj("snippet")?.str("channelId") }
            .filter { it !in knownAvatars }
        val avatars = knownAvatars + channelAvatars(channelIds)
        return items.mapNotNull { YouTubeApiMapper.video(it, avatars, label, highRes, now) }
    }

    /** Channel avatars are decoration only, so a failure here never fails the whole screen. */
    private suspend fun channelAvatars(channelIds: Collection<String>): Map<String, String> {
        val unique = channelIds.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return emptyMap()

        val result = HashMap<String, String>()
        for (chunk in unique.chunked(MAX_IDS_PER_CALL)) {
            optional(Unit) {
                api.get(
                    "channels",
                    mapOf("part" to "snippet", "id" to chunk.joinToString(","), "maxResults" to "50")
                ).items().forEach { item ->
                    val id = item.str("id") ?: return@forEach
                    result[id] = YouTubeApiMapper.thumb(item.obj("snippet"), "medium", "default", "high")
                }
            }
        }
        return result
    }

    private suspend fun channelsByIds(ids: List<String>, now: Long): List<Channel> {
        val unique = ids.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return emptyList()

        val items = ArrayList<JsonObject>()
        for (chunk in unique.chunked(MAX_IDS_PER_CALL)) {
            items += api.get(
                "channels",
                mapOf("part" to "snippet,statistics", "id" to chunk.joinToString(","), "maxResults" to "50")
            ).items()
        }
        val byId = items.associateBy { it.str("id") }
        return unique.mapNotNull { byId[it] }.mapNotNull { YouTubeApiMapper.channel(it, now) }
    }

    private suspend fun playlistsByIds(ids: List<String>, now: Long): List<Playlist> {
        val unique = ids.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) return emptyList()

        val items = ArrayList<JsonObject>()
        for (chunk in unique.chunked(MAX_IDS_PER_CALL)) {
            items += api.get(
                "playlists",
                mapOf("part" to "snippet,contentDetails", "id" to chunk.joinToString(","), "maxResults" to "50")
            ).items()
        }
        val byId = items.associateBy { it.str("id") }
        return unique.mapNotNull { byId[it] }.mapNotNull { YouTubeApiMapper.playlist(it, now) }
    }

    /** playlistItems.list, following page tokens until [maxItems] entries have been collected. */
    private suspend fun playlistItems(playlistId: String, maxItems: Int): List<RawPlaylistItem> {
        val result = ArrayList<RawPlaylistItem>()
        var pageToken: String? = null
        do {
            val params = mutableMapOf(
                "part" to "snippet,contentDetails",
                "playlistId" to playlistId,
                "maxResults" to minOf(50, maxItems - result.size).coerceAtLeast(1).toString()
            )
            if (pageToken != null) params["pageToken"] = pageToken
            val response = api.get("playlistItems", params)

            response.items().forEach { item ->
                val videoId = item.obj("contentDetails")?.str("videoId")
                    ?: item.obj("snippet")?.obj("resourceId")?.str("videoId")
                    ?: return@forEach
                result += RawPlaylistItem(
                    itemId = item.str("id") ?: videoId,
                    videoId = videoId,
                    addedAt = YouTubeApiMapper.parseIsoMillis(item.obj("snippet")?.str("publishedAt"))
                )
            }
            pageToken = response.str("nextPageToken")
        } while (pageToken != null && result.size < maxItems)

        return result.take(maxItems)
    }

    /** Runs optional, non-essential work: network problems return [default] instead of failing. */
    private suspend inline fun <T> optional(default: T, block: () -> T): T =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            default
        }

    private companion object {
        const val DEFAULT_REGION = "US"
        const val MUSIC_CATEGORY_ID = "10"
        const val VIDEO_PARTS = "snippet,contentDetails,statistics"
        const val CHANNEL_PARTS = "snippet,statistics,brandingSettings,contentDetails"
        const val MAX_IDS_PER_CALL = 50
        const val MAX_PLAYLIST_ITEMS = 100

        // Real YouTube IDs. Anything else is old fake data and is delegated to the fallback.
        val REAL_VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")
        val REAL_CHANNEL_ID = Regex("^UC[A-Za-z0-9_-]{22}$")

        // Home-feed chips that are not an official YouTube chart become a search.
        val FEED_QUERIES = mapOf(
            "mixes" to "music mix",
            "acoustic" to "acoustic music",
            "lo-fi" to "lofi hip hop music",
            "podcasts" to "music podcast",
            "synthwave" to "synthwave music"
        )
    }
}
