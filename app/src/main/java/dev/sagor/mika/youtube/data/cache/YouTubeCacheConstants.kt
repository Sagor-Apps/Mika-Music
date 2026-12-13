package dev.sagor.mika.youtube.data.cache

object YouTubeCacheConstants {
    const val CURRENT_SCHEMA_VERSION = 1

    const val FEED_TTL_MS = 30L * 60L * 1000L
    const val SEARCH_TTL_MS = 30L * 60L * 1000L
    const val PLAYLIST_TTL_MS = 60L * 60L * 1000L
    const val CHANNEL_TTL_MS = 24L * 60L * 60L * 1000L
    const val VIDEO_TTL_MS = 6L * 60L * 60L * 1000L

    const val WATCH_WRITE_DEBOUNCE_MS = 1_500L
    const val MAX_WATCH_HISTORY_ENTRIES = 200
    const val MAX_SEARCH_HISTORY_ENTRIES = 30
    const val LRU_EVICTION_TARGET_RATIO = 0.85

    val DEFAULT_CATEGORIES = listOf(
        "All",
        "Music",
        "Live",
        "Mixes",
        "Acoustic",
        "Lo-Fi",
        "Podcasts",
        "Synthwave"
    )
}
