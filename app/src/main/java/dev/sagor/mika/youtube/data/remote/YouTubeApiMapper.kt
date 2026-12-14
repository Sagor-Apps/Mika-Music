package dev.sagor.mika.youtube.data.remote

import dev.sagor.mika.youtube.model.Channel
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.PlaylistItem
import dev.sagor.mika.youtube.model.PlaylistPrivacy
import dev.sagor.mika.youtube.model.Video
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// --- Small, null-safe JSON helpers (missing or mistyped fields never crash) ---

internal fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

internal fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray

internal fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

internal fun JsonObject.long(key: String): Long? = str(key)?.toLongOrNull()

internal fun JsonObject.items(): List<JsonObject> = arr("items")?.mapNotNull { it as? JsonObject }.orEmpty()

/**
 * Converts YouTube Data API v3 JSON items into the app's own models
 * ([Video], [Channel], [Playlist]). Pure functions, no network, no Android dependencies
 * (java.time is avoided on purpose because minSdk is 24).
 */
internal object YouTubeApiMapper {

    // ---------- Videos ----------

    fun video(
        item: JsonObject,
        avatars: Map<String, String>,
        categoryLabel: String?,
        highRes: Boolean,
        now: Long
    ): Video? {
        val id = item.str("id") ?: return null
        val snippet = item.obj("snippet") ?: return null
        val title = snippet.str("title")?.takeIf { it.isNotBlank() } ?: return null

        val broadcast = snippet.str("liveBroadcastContent")
        val isLive = broadcast == "live"
        val durationSec = parseIsoDurationSec(item.obj("contentDetails")?.str("duration"))
        val views = item.obj("statistics")?.long("viewCount")
        val channelId = snippet.str("channelId").orEmpty()

        val durationText = when {
            isLive -> "LIVE"
            broadcast == "upcoming" -> "SOON"
            else -> formatDuration(durationSec)
        }
        val thumbnail = if (highRes) {
            thumb(snippet, "maxres", "medium", "high", "default")
        } else {
            thumb(snippet, "medium", "high", "default")
        }

        return Video(
            id = id,
            title = title,
            channelId = channelId,
            channelName = snippet.str("channelTitle").orEmpty(),
            channelAvatarUrl = avatars[channelId].orEmpty(),
            thumbnailUrl = thumbnail,
            durationText = durationText,
            durationSec = durationSec,
            viewCountText = views?.let { "${compactCount(it)} views" }.orEmpty(),
            timeAgoText = timeAgo(parseIsoMillis(snippet.str("publishedAt")), now),
            description = snippet.str("description").orEmpty(),
            category = categoryLabel ?: categoryName(snippet.str("categoryId")),
            isLive = isLive,
            cachedAt = now
        )
    }

    // ---------- Channels ----------

    fun channel(item: JsonObject, now: Long): Channel? {
        val id = item.str("id") ?: return null
        val snippet = item.obj("snippet") ?: return null
        val name = snippet.str("title")?.takeIf { it.isNotBlank() } ?: return null
        val stats = item.obj("statistics")

        val rawHandle = snippet.str("customUrl").orEmpty().trim()
        val handle = when {
            rawHandle.isEmpty() -> name
            rawHandle.startsWith("@") -> rawHandle
            else -> "@$rawHandle"
        }

        val subscribers = stats?.long("subscriberCount")
        val subscriberText = when {
            stats?.str("hiddenSubscriberCount") == "true" -> "Subscribers hidden"
            subscribers != null -> "${compactCount(subscribers)} subscribers"
            else -> ""
        }
        val banner = item.obj("brandingSettings")?.obj("image")?.str("bannerExternalUrl")
            ?.takeIf { it.isNotBlank() }
            ?.let { "$it=w1280" }
            .orEmpty()

        return Channel(
            id = id,
            name = name,
            handle = handle,
            avatarUrl = thumb(snippet, "medium", "default", "high"),
            bannerUrl = banner,
            subscriberCountText = subscriberText,
            videoCountText = stats?.long("videoCount")?.let { count(it, "video") }.orEmpty(),
            isSubscribed = false,
            hasNewVideo = false,
            description = snippet.str("description").orEmpty(),
            joinedText = formatJoined(parseIsoMillis(snippet.str("publishedAt"))),
            totalViewsText = stats?.long("viewCount")?.let { "${compactCount(it)} views" }.orEmpty(),
            cachedAt = now
        )
    }

    // ---------- Playlists ----------

    fun playlist(
        item: JsonObject,
        now: Long,
        items: List<PlaylistItem> = emptyList(),
        totalDurationSec: Int = 0
    ): Playlist? {
        val id = item.str("id") ?: return null
        val snippet = item.obj("snippet") ?: return null
        val title = snippet.str("title")?.takeIf { it.isNotBlank() } ?: return null

        val apiCount = item.obj("contentDetails")?.long("itemCount")?.toInt() ?: 0
        val published = parseIsoMillis(snippet.str("publishedAt"))

        return Playlist(
            id = id,
            title = title,
            description = snippet.str("description").orEmpty(),
            coverUrl = thumb(snippet, "medium", "high", "default"),
            videoCount = maxOf(apiCount, items.size),
            // The UI renders "<count> videos · <this text>", so never leave it blank.
            totalDurationText = if (items.isNotEmpty()) formatTotalDuration(totalDurationSec) else "Playlist",
            privacy = PlaylistPrivacy.PUBLIC,
            isUserOwned = false,
            channelId = snippet.str("channelId").orEmpty(),
            channelName = snippet.str("channelTitle").orEmpty(),
            createdAt = published,
            updatedAt = published,
            items = items,
            cachedAt = now
        )
    }

    // ---------- Helpers ----------

    fun thumb(snippet: JsonObject?, vararg order: String): String {
        val thumbnails = snippet?.obj("thumbnails") ?: return ""
        for (key in order) {
            val url = thumbnails.obj(key)?.str("url")
            if (!url.isNullOrBlank()) return url
        }
        return ""
    }

    private val ISO_DURATION =
        Regex("^P(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?$")

    fun parseIsoDurationSec(iso: String?): Int {
        if (iso.isNullOrBlank()) return 0
        val match = ISO_DURATION.matchEntire(iso) ?: return 0
        val days = match.groupValues[1].toIntOrNull() ?: 0
        val hours = match.groupValues[2].toIntOrNull() ?: 0
        val minutes = match.groupValues[3].toIntOrNull() ?: 0
        val seconds = match.groupValues[4].toIntOrNull() ?: 0
        return days * 86_400 + hours * 3_600 + minutes * 60 + seconds
    }

    fun formatDuration(totalSec: Int): String {
        if (totalSec <= 0) return "0:00"
        val hours = totalSec / 3_600
        val minutes = (totalSec % 3_600) / 60
        val seconds = totalSec % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatTotalDuration(totalSec: Int): String {
        if (totalSec <= 0) return "0m"
        val hours = totalSec / 3_600
        val mins = (totalSec % 3_600) / 60
        val secs = totalSec % 60
        return when {
            hours > 0 -> "${hours}h ${mins}m"
            mins > 0 -> if (secs > 0) "${mins}m ${secs}s" else "${mins}m"
            else -> "${secs}s"
        }
    }

    fun compactCount(value: Long): String {
        if (value < 1_000) return value.toString()
        val units = arrayOf("K", "M", "B")
        var scaled = value.toDouble()
        var unit = -1
        while (scaled >= 1_000 && unit < units.lastIndex) {
            scaled /= 1_000
            unit++
        }
        var text = String.format(Locale.US, "%.1f", scaled)
        if (text.startsWith("1000") && unit < units.lastIndex) {
            // e.g. 999,999 rounds to "1000.0K" -> show "1M" instead
            scaled /= 1_000
            unit++
            text = String.format(Locale.US, "%.1f", scaled)
        }
        return text.removeSuffix(".0") + units[unit]
    }

    private fun count(value: Long, noun: String): String =
        "${compactCount(value)} $noun${if (value == 1L) "" else "s"}"

    /** Parses "2026-12-10T12:34:56Z" (fractional seconds are ignored). Returns 0 on failure. */
    fun parseIsoMillis(iso: String?): Long {
        if (iso == null || iso.length < 19) return 0L
        return runCatching {
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            format.parse(iso.substring(0, 19))?.time ?: 0L
        }.getOrDefault(0L)
    }

    private fun formatJoined(millis: Long): String {
        if (millis <= 0L) return ""
        val format = SimpleDateFormat("MMM yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return "Joined ${format.format(Date(millis))}"
    }

    fun timeAgo(publishedMillis: Long, now: Long): String {
        if (publishedMillis <= 0L) return ""
        val seconds = ((now - publishedMillis) / 1_000L).coerceAtLeast(0L)
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24
        return when {
            seconds < 60 -> "Just now"
            minutes < 60 -> ago(minutes, "minute")
            hours < 24 -> ago(hours, "hour")
            days < 7 -> ago(days, "day")
            days < 30 -> ago(days / 7, "week")
            days < 365 -> ago(days / 30, "month")
            else -> ago(days / 365, "year")
        }
    }

    private fun ago(value: Long, unit: String): String =
        "$value $unit${if (value == 1L) "" else "s"} ago"

    private fun categoryName(categoryId: String?): String = when (categoryId) {
        "1" -> "Film & Animation"
        "2" -> "Autos & Vehicles"
        "10" -> "Music"
        "15" -> "Pets & Animals"
        "17" -> "Sports"
        "19" -> "Travel & Events"
        "20" -> "Gaming"
        "22" -> "People & Blogs"
        "23" -> "Comedy"
        "24" -> "Entertainment"
        "25" -> "News & Politics"
        "26" -> "Howto & Style"
        "27" -> "Education"
        "28" -> "Science & Technology"
        else -> "Music"
    }
}
