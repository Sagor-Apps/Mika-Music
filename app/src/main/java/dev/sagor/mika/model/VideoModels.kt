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
    val mood: String = ""
)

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
    val isLooping: Boolean = false,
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
