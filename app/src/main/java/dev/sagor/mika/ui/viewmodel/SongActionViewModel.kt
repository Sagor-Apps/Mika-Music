package dev.sagor.mika.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SongActionSubDialog {
    NONE,
    SONG_INFO,
    TAG_EDITOR,
    LYRICS_EDITOR,
    ADD_TO_PLAYLIST,
    RATE_MOOD,
    CLEAR_DATA,
    MOVE_TRANSFER,
    RENAME_FILE,
    SET_AS_SOUND,
    COLOR_PALETTE
}

data class SongActionUiState(
    val targetSongs: List<Song> = emptyList(),
    val isMainDialogOpen: Boolean = false,
    val isAdvancedDialogOpen: Boolean = false,
    val activeSubDialog: SongActionSubDialog = SongActionSubDialog.NONE,
    val inDialogFeedback: String? = null,
    val clearArtworkCache: Boolean = true,
    val clearPlayHistory: Boolean = false,
    val clearListenCount: Boolean = false,
    val clearTagsCache: Boolean = false,
    val paletteSwatches: List<ArtworkManager.SongPaletteSwatch> = emptyList(),
    val dominantColorArgb: Int? = null,
    val isPaletteLoading: Boolean = false,
    val isReindexingArtwork: Boolean = false,
    val isReindexingMetadata: Boolean = false,
    val lyricsDraftText: String = "",
    val isLyricsLoading: Boolean = false,
    val existingFileNamesInFolder: Set<String> = emptySet()
) {
    val primarySong: Song? get() = targetSongs.firstOrNull()
    val isMultiSelect: Boolean get() = targetSongs.size > 1
    val isAnyDialogVisible: Boolean
        get() = isMainDialogOpen || isAdvancedDialogOpen || activeSubDialog != SongActionSubDialog.NONE
}

class SongActionViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(SongActionUiState())
    val uiState: StateFlow<SongActionUiState> = _uiState.asStateFlow()

    fun openForSong(
        song: Song,
        dominantLoader: (suspend (Song) -> Int?)? = null
    ) {
        _uiState.value = SongActionUiState(
            targetSongs = listOf(song),
            isMainDialogOpen = true,
            isAdvancedDialogOpen = false,
            activeSubDialog = SongActionSubDialog.NONE,
            dominantColorArgb = if (song.customAccentArgb != 0L) song.customAccentArgb.toInt() else null
        )
        if (dominantLoader != null && song.customAccentArgb == 0L) {
            viewModelScope.launch {
                val dom = runCatching { dominantLoader(song) }.getOrNull()
                if (dom != null && _uiState.value.primarySong?.id == song.id) {
                    _uiState.update { it.copy(dominantColorArgb = dom) }
                }
            }
        }
    }

    fun openForSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        if (songs.size == 1) {
            openForSong(songs.first())
            return
        }
        _uiState.value = SongActionUiState(
            targetSongs = songs,
            isMainDialogOpen = true,
            isAdvancedDialogOpen = false,
            activeSubDialog = SongActionSubDialog.NONE
        )
    }

    fun syncUpdatedSong(updated: Song) {
        _uiState.update { state ->
            val replaced = state.targetSongs.map { if (it.id == updated.id) updated else it }
            val nextDom = if (state.primarySong?.id == updated.id && updated.customAccentArgb != 0L) {
                updated.customAccentArgb.toInt()
            } else {
                state.dominantColorArgb
            }
            state.copy(targetSongs = replaced, dominantColorArgb = nextDom)
        }
    }

    fun showInDialogFeedback(message: String) {
        _uiState.update { it.copy(inDialogFeedback = message) }
    }

    fun clearInDialogFeedback() {
        _uiState.update { it.copy(inDialogFeedback = null) }
    }

    fun dismissMainDialog() {
        _uiState.update { it.copy(isMainDialogOpen = false, inDialogFeedback = null) }
    }

    fun openAdvanced(dominantLoader: (suspend (Song) -> Int?)? = null) {
        val song = _uiState.value.primarySong ?: return
        _uiState.update {
            it.copy(
                isMainDialogOpen = false,
                isAdvancedDialogOpen = true,
                inDialogFeedback = null
            )
        }
        if (dominantLoader != null && song.customAccentArgb == 0L && _uiState.value.dominantColorArgb == null) {
            viewModelScope.launch {
                val dom = runCatching { dominantLoader(song) }.getOrNull()
                if (dom != null && _uiState.value.primarySong?.id == song.id) {
                    _uiState.update { it.copy(dominantColorArgb = dom) }
                }
            }
        }
    }

    fun dismissAdvanced() {
        _uiState.update { it.copy(isAdvancedDialogOpen = false) }
    }

    fun dismissSubDialog() {
        _uiState.update { it.copy(activeSubDialog = SongActionSubDialog.NONE) }
    }

    fun dismissAll() {
        _uiState.value = SongActionUiState()
    }

    fun openSubDialog(subDialog: SongActionSubDialog, keepParentOpen: Boolean = false) {
        _uiState.update {
            it.copy(
                isMainDialogOpen = if (keepParentOpen) it.isMainDialogOpen else false,
                isAdvancedDialogOpen = if (keepParentOpen) it.isAdvancedDialogOpen else false,
                activeSubDialog = subDialog,
                inDialogFeedback = null
            )
        }
    }

    fun openLyricsEditor(loader: suspend (Song) -> String) {
        val song = _uiState.value.primarySong ?: return
        _uiState.update {
            it.copy(
                isMainDialogOpen = false,
                isAdvancedDialogOpen = false,
                activeSubDialog = SongActionSubDialog.LYRICS_EDITOR,
                lyricsDraftText = "",
                isLyricsLoading = true
            )
        }
        viewModelScope.launch {
            val loaded = runCatching { loader(song) }.getOrDefault("")
            _uiState.update {
                if (it.primarySong?.id == song.id) {
                    it.copy(lyricsDraftText = loaded, isLyricsLoading = false)
                } else {
                    it
                }
            }
        }
    }

    fun openRenameDialog(existingNamesLoader: suspend (Song) -> Set<String>) {
        val song = _uiState.value.primarySong ?: return
        _uiState.update {
            it.copy(
                isMainDialogOpen = false,
                isAdvancedDialogOpen = false,
                activeSubDialog = SongActionSubDialog.RENAME_FILE,
                existingFileNamesInFolder = emptySet()
            )
        }
        viewModelScope.launch {
            val names = runCatching { existingNamesLoader(song) }.getOrDefault(emptySet())
            _uiState.update {
                if (it.primarySong?.id == song.id) {
                    it.copy(existingFileNamesInFolder = names)
                } else {
                    it
                }
            }
        }
    }

    fun openColorPalette(
        swatchesLoader: suspend (Song) -> List<ArtworkManager.SongPaletteSwatch>
    ) {
        val song = _uiState.value.primarySong ?: return
        _uiState.update {
            it.copy(
                isMainDialogOpen = false,
                isAdvancedDialogOpen = false,
                activeSubDialog = SongActionSubDialog.COLOR_PALETTE,
                isPaletteLoading = true
            )
        }
        viewModelScope.launch {
            val swatches = runCatching { swatchesLoader(song) }.getOrDefault(emptyList())
            _uiState.update {
                if (it.primarySong?.id == song.id) {
                    it.copy(
                        paletteSwatches = swatches,
                        dominantColorArgb = it.dominantColorArgb ?: swatches.firstOrNull()?.argb,
                        isPaletteLoading = false
                    )
                } else {
                    it
                }
            }
        }
    }

    fun openClearDataDialog() {
        _uiState.update {
            it.copy(
                isMainDialogOpen = false,
                isAdvancedDialogOpen = false,
                activeSubDialog = SongActionSubDialog.CLEAR_DATA,
                clearArtworkCache = true,
                clearPlayHistory = false,
                clearListenCount = false,
                clearTagsCache = false
            )
        }
    }

    fun setClearArtworkCache(checked: Boolean) {
        _uiState.update { it.copy(clearArtworkCache = checked) }
    }

    fun setClearPlayHistory(checked: Boolean) {
        _uiState.update { it.copy(clearPlayHistory = checked) }
    }

    fun setClearListenCount(checked: Boolean) {
        _uiState.update { it.copy(clearListenCount = checked) }
    }

    fun setClearTagsCache(checked: Boolean) {
        _uiState.update { it.copy(clearTagsCache = checked) }
    }

    fun setReindexingArtwork(busy: Boolean) {
        _uiState.update { it.copy(isReindexingArtwork = busy) }
    }

    fun setReindexingMetadata(busy: Boolean) {
        _uiState.update { it.copy(isReindexingMetadata = busy) }
    }
}
