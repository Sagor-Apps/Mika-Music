package dev.sagor.mika.model

import androidx.compose.runtime.Immutable

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class PlayMode(val label: String) {
    STOP_ON_LAST_TRACK("Stop on Last Track"),
    REPEAT_ALL_QUEUE("Repeat All Queue"),
    REPEAT_ALL_SHUFFLE("Repeat All Queue (Shuffle)"),
    REPEAT_CURRENT_TRACK("Repeat Current Track");

    fun next(): PlayMode = when (this) {
        STOP_ON_LAST_TRACK -> REPEAT_ALL_QUEUE
        REPEAT_ALL_QUEUE -> REPEAT_ALL_SHUFFLE
        REPEAT_ALL_SHUFFLE -> REPEAT_CURRENT_TRACK
        REPEAT_CURRENT_TRACK -> STOP_ON_LAST_TRACK
    }
}

enum class EqPreset(val label: String) {
    NORMAL("Normal"),
    CLASSICAL("Classical"),
    DANCE("Dance"),
    FLAT("Flat"),
    HIP_HOP("Hip-Hop"),
    JAZZ("Jazz"),
    POP("Pop"),
    ROCK("Rock"),
    CUSTOM("Custom")
}

@Immutable
data class EqualizerState(
    val enabled: Boolean = false,
    val preset: EqPreset = EqPreset.NORMAL,
    val bandFrequenciesHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val minBandLevelMb: Int = -1500,
    val maxBandLevelMb: Int = 1500,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val isSupported: Boolean = true
)

@Immutable
data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long = 0L,
    val stopAtEndOfTrack: Boolean = false,
    val totalConfiguredMs: Long = 0L,
    val fadeOutEnabled: Boolean = true,
    val remainingTracks: Int = 0,
    val totalConfiguredTracks: Int = 0
)

@Immutable
data class PlaybackUiState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val remainingTrackRepeats: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val errorMessage: String? = null,
    val isIsolatedQueue: Boolean = false
)

@Immutable
data class PlaybackProgressState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

fun PlaybackUiState.resolvedPlayMode(): PlayMode = when {
    remainingTrackRepeats > 0 || repeatMode == RepeatMode.ONE -> PlayMode.REPEAT_CURRENT_TRACK
    shuffleEnabled -> PlayMode.REPEAT_ALL_SHUFFLE
    repeatMode == RepeatMode.ALL -> PlayMode.REPEAT_ALL_QUEUE
    else -> PlayMode.STOP_ON_LAST_TRACK
}
