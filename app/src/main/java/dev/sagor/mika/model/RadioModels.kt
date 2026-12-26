package dev.sagor.mika.model

import androidx.compose.runtime.Immutable

enum class RadioSearchMode(val label: String) {
    ALL("All"),
    NAME("Name"),
    COUNTRY("Country"),
    TAG("Genre")
}

@Immutable
data class RadioStation(
    val stationUuid: String,
    val name: String,
    val streamUrl: String,
    val country: String = "",
    val countryCode: String = "",
    val tags: String = "",
    val faviconUrl: String = "",
    val bitrate: Int = 0,
    val codec: String = "",
    val homepage: String = "",
    val votes: Int = 0
) {
    val primaryGenre: String
        get() = tags
            .split(',')
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() }
            ?.replaceFirstChar { it.uppercase() }
            .orEmpty()

    val formattedSubtitle: String
        get() = buildList {
            if (country.isNotBlank()) add(country.trim())
            if (primaryGenre.isNotBlank()) add(primaryGenre)
            if (bitrate > 0) add("${bitrate} kbps")
        }.joinToString(" · ").ifBlank { "Live Radio" }

    fun toLiveSong(): Song {
        var hash = -3750763034362895579L // FNV-1a 64-bit offset basis
        val key = if (stationUuid.isNotBlank()) "$stationUuid|$streamUrl" else streamUrl
        for (ch in key) {
            hash = hash xor ch.code.toLong()
            hash *= 1099511628211L
        }
        val stableId = -((hash and 0x3FFFFFFFFFFFFFFFL) + 100_000L)
        val resolvedMimeType = when (codec.trim().uppercase()) {
            "MP3", "MPEG" -> "audio/mpeg"
            "AAC", "AAC+", "HE-AAC", "AACP", "MP4", "M4A" -> "audio/aac"
            "OGG", "VORBIS" -> "audio/ogg"
            "OPUS" -> "audio/opus"
            "FLAC" -> "audio/flac"
            "WAV" -> "audio/wav"
            else -> "audio/mpeg"
        }
        return Song(
            id = stableId,
            title = name.ifBlank { "Live Radio" },
            artist = country.ifBlank { "Internet Radio" },
            album = primaryGenre.ifBlank { "LIVE" },
            albumId = -1L,
            artistId = -1L,
            durationMs = 0L,
            contentUri = streamUrl,
            filePath = "",
            folderPath = "",
            folderName = "Radio",
            mimeType = resolvedMimeType,
            sizeBytes = 0L,
            dateAddedSec = 0L,
            dateModifiedSec = 0L,
            genre = primaryGenre,
            bitrate = bitrate,
            isLiveStream = true,
            streamLogoUrl = faviconUrl,
            radioStationUuid = stationUuid
        )
    }
}
