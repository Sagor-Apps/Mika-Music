package dev.sagor.mika.youtube.data

import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.PlaylistPrivacy
import java.util.Locale
import java.util.UUID

/**
 * Shared local-only YouTube library helpers used for formatting and signed-out fallback state
 * across [dev.sagor.mika.youtube.data.newpipe.NewPipeYouTubeRepository] and [FakeYouTubeRepository].
 */
object LocalYouTubeLibraryStore {

    fun formatDuration(durationSec: Int): String {
        if (durationSec <= 0) return ""
        val hours = durationSec / 3600
        val mins = (durationSec % 3600) / 60
        val secs = durationSec % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }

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

    fun formatViewCount(count: Long): String {
        if (count < 0L) return ""
        return when {
            count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB views", count / 1_000_000_000.0)
            count >= 1_000_000L -> String.format(Locale.US, "%.1fM views", count / 1_000_000.0)
            count >= 1_000L -> String.format(Locale.US, "%.1fK views", count / 1_000.0)
            else -> "$count views"
        }
    }

    fun formatSubscriberCount(count: Long): String {
        if (count < 0L) return ""
        return when {
            count >= 1_000_000L -> String.format(Locale.US, "%.2fM subscribers", count / 1_000_000.0)
            count >= 1_000L -> String.format(Locale.US, "%.1fK subscribers", count / 1_000.0)
            else -> "$count subscribers"
        }
    }

    fun createLocalPlaylist(
        title: String,
        description: String = "",
        privacy: PlaylistPrivacy = PlaylistPrivacy.PRIVATE
    ): Playlist {
        val now = System.currentTimeMillis()
        return Playlist(
            id = "yt_pl_${UUID.randomUUID().toString().take(8)}",
            title = title.trim().ifBlank { "Untitled Playlist" },
            description = description.trim(),
            coverUrl = "",
            videoCount = 0,
            totalDurationText = "0m",
            privacy = privacy,
            isUserOwned = true,
            createdAt = now,
            updatedAt = now,
            items = emptyList(),
            cachedAt = now
        )
    }

    fun extractYouTubeId(url: String?, fallback: String = ""): String {
        if (url.isNullOrBlank()) return fallback
        val clean = url.trim()
        val vMatch = Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(clean)?.groupValues?.get(1)
        if (!vMatch.isNullOrBlank()) return vMatch
        val listMatch = Regex("[?&]list=([A-Za-z0-9_-]{6,})").find(clean)?.groupValues?.get(1)
        if (!listMatch.isNullOrBlank()) return listMatch
        val channelMatch = Regex("/channel/([A-Za-z0-9_-]{6,})").find(clean)?.groupValues?.get(1)
        if (!channelMatch.isNullOrBlank()) return channelMatch
        val shortsMatch = Regex("/shorts/([A-Za-z0-9_-]{6,})").find(clean)?.groupValues?.get(1)
        if (!shortsMatch.isNullOrBlank()) return shortsMatch
        val youtuBeMatch = Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(clean)?.groupValues?.get(1)
        if (!youtuBeMatch.isNullOrBlank()) return youtuBeMatch
        val handleMatch = Regex("/@([^/?#]+)").find(clean)?.groupValues?.get(1)
        if (!handleMatch.isNullOrBlank()) return "@$handleMatch"
        return fallback.ifBlank { clean.substringAfterLast('/').substringBefore('?') }
    }
}
