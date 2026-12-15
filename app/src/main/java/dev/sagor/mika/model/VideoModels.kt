package dev.sagor.mika.model

import androidx.compose.runtime.Immutable

enum class BottomNavDestination(val label: String) {
    HOME("Home"),
    MUSIC("Music"),
    VIDEO("Video"),
    FOLDERS("Folders")
}

enum class VideoSortField(val label: String) {
    TITLE("Name"),
    DURATION("Duration"),
    DATE_ADDED("Recent"),
    SIZE("Size"),
    FOLDER("Folder"),
    RESOLUTION("Resolution")
}

enum class VideoResizeMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom"),
    STRETCH("Stretch")
}

@Immutable
data class VideoItem(
    val id: String,
    val contentUri: String,
    val title: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val mimeType: String,
    val folderName: String,
    val dateAddedSec: Long,
    val thumbnailPath: String? = null,
    val isFavorite: Boolean = false,
    val rating: Int = 0,
    val mood: String = "",
    val lastPositionMs: Long = 0L,
    val folderPath: String = ""
)

fun VideoItem.toLibrarySong(): Song {
    val rawHash = ((id.hashCode().toLong() shl 16) xor contentUri.hashCode().toLong())
    val hashKey = rawHash and 0x0FFF_FFFF_FFFFL
    val libraryId = -(0x4000_0000_0000L + hashKey)
    val resolvedFolder = folderName.ifBlank { "Videos" }
    val resolvedFolderPath = folderPath.ifBlank { "/Videos/$resolvedFolder" }
    val resolvedFilePath = runCatching {
        val u = android.net.Uri.parse(contentUri)
        if (u.scheme.equals("file", ignoreCase = true)) u.path.orEmpty() else ""
    }.getOrDefault("")
    return Song(
        id = libraryId,
        title = title,
        artist = resolvedFolder,
        album = "Videos",
        albumId = -900L,
        artistId = -900L,
        durationMs = durationMs,
        contentUri = contentUri,
        filePath = resolvedFilePath,
        folderPath = resolvedFolderPath,
        folderName = resolvedFolder,
        mimeType = mimeType.ifBlank { "video/mp4" },
        sizeBytes = sizeBytes,
        dateAddedSec = dateAddedSec,
        dateModifiedSec = dateAddedSec,
        isFavorite = isFavorite,
        mood = mood,
        rating = rating,
        trackKey = computeTrackKey(resolvedFilePath, contentUri, libraryId)
    )
}

@Immutable
data class TrashedVideoRecord(
    val video: VideoItem,
    val trashedAtMs: Long,
    val trashedFilePath: String? = null,
    val originalFilePath: String? = null
)

@Immutable
data class VideoPlaybackUiState(
    val currentVideo: VideoItem? = null,
    val queue: List<VideoItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val resizeMode: VideoResizeMode = VideoResizeMode.FIT,
    val isFullScreenOpen: Boolean = false,
    val isControlsLocked: Boolean = false,
    val isMuted: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isIsolatedQueue: Boolean = false
)

@Immutable
data class VideoPositionState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

@Immutable
data class VideoTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String? = null,
    val channelCount: Int = 0,
    val isSelected: Boolean = false
)

@Immutable
data class ResumedVideoBanner(
    val videoUri: String,
    val positionMs: Long,
    val eventId: Long
)
