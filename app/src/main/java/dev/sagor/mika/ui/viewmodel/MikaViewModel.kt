package dev.sagor.mika.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import dev.sagor.mika.MikaApplication
import dev.sagor.mika.cache.MediaStoreContentObserver
import dev.sagor.mika.cache.PerTrackArtworkCache
import dev.sagor.mika.cache.TrackCacheExtractionManager
import dev.sagor.mika.data.backup.LocalBackupFileInfo
import dev.sagor.mika.data.backup.MikaBackupPayload
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.media.ArtworkDetails
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.media.LyricsParser
import dev.sagor.mika.media.MediaScanner
import dev.sagor.mika.media.VideoScanner
import dev.sagor.mika.media.WaveformExtractor
import dev.sagor.mika.model.Album
import dev.sagor.mika.model.AlbumSortField
import dev.sagor.mika.model.AnalyticsLeaderRow
import dev.sagor.mika.model.AppBackgroundWallpaper
import dev.sagor.mika.model.BackgroundApplyTarget
import dev.sagor.mika.model.AppIconPreset
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LyricsCustomizationConfig
import dev.sagor.mika.model.Artist
import dev.sagor.mika.model.ArtistSortField
import dev.sagor.mika.model.ArtistStat
import dev.sagor.mika.model.ArtworkGestureAction
import dev.sagor.mika.model.BackgroundEffect
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.BottomNavMode
import dev.sagor.mika.model.BottomNavStyle
import dev.sagor.mika.model.NavBarPosition
import dev.sagor.mika.model.CacheBreakdown
import dev.sagor.mika.model.CrossfadeStyle
import dev.sagor.mika.model.DailyListeningStat
import dev.sagor.mika.model.SoundControlSettings
import dev.sagor.mika.model.EqPreset
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.model.FolderItem
import dev.sagor.mika.model.FolderSortField
import dev.sagor.mika.model.FormatStat
import dev.sagor.mika.model.isVideoTrack
import dev.sagor.mika.model.GenreItem
import dev.sagor.mika.model.GenreSortField
import dev.sagor.mika.model.GradientStyle
import dev.sagor.mika.model.HomeSectionId
import dev.sagor.mika.model.KillPlayerOnDismissMode
import dev.sagor.mika.model.AudioBookmark
import dev.sagor.mika.model.LibraryFabAction
import dev.sagor.mika.model.LibraryStats
import dev.sagor.mika.model.LibraryTabStyle
import dev.sagor.mika.model.ListeningAnalyticsData
import dev.sagor.mika.model.LyricsData
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.MikaFontOption
import dev.sagor.mika.model.NotificationActionButton
import dev.sagor.mika.model.NotificationStyle
import dev.sagor.mika.model.NotificationTapAction
import dev.sagor.mika.model.PartyModeColorPreset
import dev.sagor.mika.model.PipContentMode
import dev.sagor.mika.model.PlaybackIconStyle
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.PlayerBackgroundMode
import dev.sagor.mika.model.PlayingTrackHighlightStyle
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.SubpageHeaderStyle
import dev.sagor.mika.model.PlaylistSortField
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartPlaylistPreview
import dev.sagor.mika.model.SmartPlaylistWithSongs
import dev.sagor.mika.model.newSmartId
import dev.sagor.mika.model.TrashedVideoRecord
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.SortField
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.model.TabLongPressAction
import dev.sagor.mika.model.TabTapAction
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.model.ResumedVideoBanner
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoOrientationMode
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.model.VideoPositionState
import dev.sagor.mika.model.VideoSortField
import dev.sagor.mika.model.VideoTrackOption
import androidx.media3.common.text.Cue
import dev.sagor.mika.model.WidgetConfig
import dev.sagor.mika.model.computeTrackKey
import dev.sagor.mika.model.toLibrarySong
import dev.sagor.mika.playback.AudioSpectrumAnalyzer
import dev.sagor.mika.util.AppIconManager
import dev.sagor.mika.widget.MikaMusicWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class SearchResultsState(
    val query: String = "",
    val songs: List<Song> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val albumArtists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val smartPlaylists: List<SmartPlaylistWithSongs> = emptyList(),
    val folders: List<FolderItem> = emptyList(),
    val videos: List<VideoItem> = emptyList(),
    val genres: List<GenreItem> = emptyList()
) {
    val isEmpty: Boolean
        get() = songs.isEmpty() && artists.isEmpty() && albumArtists.isEmpty() && albums.isEmpty() &&
            playlists.isEmpty() && smartPlaylists.isEmpty() && folders.isEmpty() && videos.isEmpty() && genres.isEmpty()
}

data class FolderBrowserState(
    val currentPath: String? = null,
    val breadcrumbs: List<Pair<String, String?>> = listOf("All Folders" to null),
    val subfolders: List<FolderItem> = emptyList(),
    val songs: List<Song> = emptyList(),
    val videos: List<VideoItem> = emptyList()
)

data class PendingBackupPreview(
    val payload: MikaBackupPayload,
    val sourceLabel: String
)

data class SnackbarUndoEvent(
    val message: String,
    val actionLabel: String = "UNDO",
    val onUndo: () -> Unit
)

data class SystemTrashRequest(
    val songs: List<Song>,
    val isTrash: Boolean
)

data class SystemVideoTrashRequest(
    val videos: List<VideoItem>,
    val isTrash: Boolean,
    val mediaStoreUris: List<Uri> = emptyList()
)

data class SystemVideoDeleteRequest(
    val videos: List<VideoItem>,
    val mediaStoreUris: List<Uri>
)

data class SystemTransferDeleteRequest(
    val mediaStoreUris: List<Uri>,
    val recoverableItems: List<MusicRepository.RecoverableDeleteItem> = emptyList(),
    val recoverableSenders: List<android.content.IntentSender> = recoverableItems.map { it.intentSender },
    val isVideo: Boolean,
    val totalMovedCount: Int = mediaStoreUris.size.coerceAtLeast(recoverableItems.size),
    val currentIndex: Int = 0,
    val grantedUris: List<Uri> = emptyList(),
    val deniedUris: List<Uri> = emptyList()
)

internal fun formatPartialMoveDeleteMessage(
    totalMoved: Int,
    deletedOriginals: Int,
    keptOriginals: Int
): String {
    val keptWord = if (keptOriginals == 1) "original" else "originals"
    return when {
        keptOriginals <= 0 -> "Original source file(s) removed after move"
        deletedOriginals <= 0 && totalMoved <= 1 -> "Copied to destination; original source kept"
        deletedOriginals <= 0 -> "Moved $totalMoved — $keptOriginals $keptWord kept (permission denied)"
        else -> "Moved $deletedOriginals of $totalMoved — $keptOriginals $keptWord kept (permission denied)"
    }
}

private data class FolderBrowserPrefs(
    val folderSortField: FolderSortField,
    val folderSortDir: SortDirection,
    val enableHierarchy: Boolean,
    val skipSingleSubfolder: Boolean,
    val pinnedFolders: Set<String>
)

sealed interface UnifiedPlaylistEntry {
    val name: String
    val songCount: Int
    val totalDurationMs: Long
    val createdAt: Long
    val updatedAt: Long
    val lastPlayedAt: Long

    data class Normal(val playlist: Playlist) : UnifiedPlaylistEntry {
        override val name: String get() = playlist.name
        override val songCount: Int get() = playlist.songCount
        override val totalDurationMs: Long get() = playlist.totalDurationMs
        override val createdAt: Long get() = playlist.createdAt
        override val updatedAt: Long get() = playlist.updatedAt
        override val lastPlayedAt: Long get() = playlist.lastPlayedAt
    }

    data class Smart(val item: SmartPlaylistWithSongs) : UnifiedPlaylistEntry {
        override val name: String get() = item.smartPlaylist.name
        override val songCount: Int get() = item.songs.size
        override val totalDurationMs: Long get() = item.totalDurationMs
        override val createdAt: Long get() = item.smartPlaylist.createdAt
        override val updatedAt: Long get() = item.smartPlaylist.updatedAt
        override val lastPlayedAt: Long get() = item.smartPlaylist.lastPlayedAt
    }
}

data class SmartPlaylistScopeOptions(
    val folders: List<Pair<String, String>> = emptyList(),
    val albums: List<String> = emptyList(),
    val artists: List<String> = emptyList()
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class MikaViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MikaApplication
    private val repository = app.repository
    val playbackController = app.playbackController
    val videoPlaybackController = app.videoPlaybackController
    private var mediaStoreObserver: MediaStoreContentObserver? = null

    private val _selectedTab = MutableStateFlow(MainTab.SONGS)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _hasAudioPermission = MutableStateFlow(MediaScanner.hasAudioPermission(application))
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    private val _hasVideoPermission = MutableStateFlow(MediaScanner.hasVideoPermission(application))
    val hasVideoPermission: StateFlow<Boolean> = _hasVideoPermission.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _rawVideos: StateFlow<List<VideoItem>> = repository.allVideosFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val isLoadingVideos: StateFlow<Boolean> = repository.isVideoSyncing

    private val _videoSortField = MutableStateFlow(VideoSortField.DATE_ADDED)
    private val _videoSortDirection = MutableStateFlow(SortDirection.DESCENDING)
    val videoSortField: StateFlow<VideoSortField> = _videoSortField.asStateFlow()
    val videoSortDirection: StateFlow<SortDirection> = _videoSortDirection.asStateFlow()

    private val _selectedSongIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedSongIds: StateFlow<Set<Long>> = _selectedSongIds.asStateFlow()

    private val _currentFolderPath = MutableStateFlow<String?>(null)
    private val _folderSortField = MutableStateFlow(SortField.TITLE)
    private val _folderSortDirection = MutableStateFlow(SortDirection.ASCENDING)
    val folderSortField: StateFlow<SortField> = _folderSortField.asStateFlow()
    val folderSortDirection: StateFlow<SortDirection> = _folderSortDirection.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _currentArtworkColors = MutableStateFlow<Pair<Color, Color>?>(null)
    val currentArtworkColors: StateFlow<Pair<Color, Color>?> = _currentArtworkColors.asStateFlow()

    private val _currentBrightArtworkColors = MutableStateFlow<Pair<Color, Color>?>(null)
    val currentBrightArtworkColors: StateFlow<Pair<Color, Color>?> = _currentBrightArtworkColors.asStateFlow()

    private val _currentLyrics = MutableStateFlow<LyricsData?>(null)
    val currentLyrics: StateFlow<LyricsData?> = _currentLyrics.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _cacheBreakdown = MutableStateFlow(CacheBreakdown())
    val cacheBreakdown: StateFlow<CacheBreakdown> = _cacheBreakdown.asStateFlow()

    private val _isCacheLoading = MutableStateFlow(false)
    val isCacheLoading: StateFlow<Boolean> = _isCacheLoading.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _undoSnackbarEvents = MutableSharedFlow<SnackbarUndoEvent>(extraBufferCapacity = 4)
    val undoSnackbarEvents: SharedFlow<SnackbarUndoEvent> = _undoSnackbarEvents.asSharedFlow()

    private val _openFullPlayerRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openFullPlayerRequests: SharedFlow<Unit> = _openFullPlayerRequests.asSharedFlow()

    private val _availableDeviceFolders = MutableStateFlow<List<MediaScanner.DeviceFolderSummary>>(emptyList())
    val availableDeviceFolders: StateFlow<List<MediaScanner.DeviceFolderSummary>> = _availableDeviceFolders.asStateFlow()

    private val _availableVideoFolders = MutableStateFlow<List<MediaScanner.DeviceFolderSummary>>(emptyList())
    val availableVideoFolders: StateFlow<List<MediaScanner.DeviceFolderSummary>> = _availableVideoFolders.asStateFlow()

    private val _transferProgress = MutableStateFlow<MusicRepository.TransferProgress?>(null)
    val transferProgress: StateFlow<MusicRepository.TransferProgress?> = _transferProgress.asStateFlow()

    private val _genreSortField = MutableStateFlow(GenreSortField.TRACK_COUNT)
    private val _genreSortDirection = MutableStateFlow(SortDirection.DESCENDING)
    val genreSortField: StateFlow<GenreSortField> = _genreSortField.asStateFlow()
    val genreSortDirection: StateFlow<SortDirection> = _genreSortDirection.asStateFlow()

    private val _localBackups = MutableStateFlow<List<LocalBackupFileInfo>>(emptyList())
    val localBackups: StateFlow<List<LocalBackupFileInfo>> = _localBackups.asStateFlow()

    private val _pendingBackupPreview = MutableStateFlow<PendingBackupPreview?>(null)
    val pendingBackupPreview: StateFlow<PendingBackupPreview?> = _pendingBackupPreview.asStateFlow()

    private val _isBackupBusy = MutableStateFlow(false)
    val isBackupBusy: StateFlow<Boolean> = _isBackupBusy.asStateFlow()

    private val _duplicateGroups = MutableStateFlow<List<MusicRepository.DuplicateTrackGroup>>(emptyList())
    val duplicateGroups: StateFlow<List<MusicRepository.DuplicateTrackGroup>> = _duplicateGroups.asStateFlow()

    private val _isScanningDuplicates = MutableStateFlow(false)
    val isScanningDuplicates: StateFlow<Boolean> = _isScanningDuplicates.asStateFlow()

    private var debouncedScanJob: Job? = null
    private var hasAppliedInitialDefaultTab = false
    private val firstFrameRenderedSignal = CompletableDeferred<Unit>()
    private val _deferredStartupCompleted = MutableStateFlow(false)
    val deferredStartupCompleted: StateFlow<Boolean> = _deferredStartupCompleted.asStateFlow()

    data class PendingTagWriteRequest(
        val songIds: List<Long>,
        val title: String?,
        val artist: String?,
        val album: String?,
        val genre: String?,
        val year: Int?,
        val trackNumber: Int?,
        val artworkUri: Uri?,
        val clearArtwork: Boolean,
        val preserveDateModified: Boolean,
        val mood: String?,
        val rating: Int?,
        val uris: List<Uri>,
        val recoverable: android.app.RecoverableSecurityException?,
        val videoUris: List<String> = emptyList(),
        val extraTags: dev.sagor.mika.media.AudioTagWriter.ExtendedTagMetadata? = null
    )

    private val _pendingTagWriteRequest = MutableStateFlow<PendingTagWriteRequest?>(null)
    val pendingTagWriteRequest: StateFlow<PendingTagWriteRequest?> = _pendingTagWriteRequest.asStateFlow()

    private val _legacyCustomCoversCount = MutableStateFlow(0)
    val legacyCustomCoversCount: StateFlow<Int> = _legacyCustomCoversCount.asStateFlow()

    private val _legacyCustomCoversFailed = MutableStateFlow<List<java.io.File>>(emptyList())
    val legacyCustomCoversFailed: StateFlow<List<java.io.File>> = _legacyCustomCoversFailed.asStateFlow()

    private val _liveSoundControl = MutableStateFlow<SoundControlSettings?>(null)
    private var liveSoundControlSyncJob: Job? = null

    val settings: StateFlow<AppSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val lastPlayedAlbumId: StateFlow<Long> = repository.settingsDataStore.lastPlayedAlbumIdFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, -1L)

    val lastPlayedArtistId: StateFlow<Long> = repository.settingsDataStore.lastPlayedArtistIdFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, -1L)

    val lastPlayedGenreName: StateFlow<String> = repository.settingsDataStore.lastPlayedGenreNameFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val lastPlayedSongId: StateFlow<Long> = repository.settingsDataStore.lastPlayedSongIdFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, -1L)

    val lastPlayedPlaylistKey: StateFlow<String> = repository.settingsDataStore.lastPlayedPlaylistKeyFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val audioBookmarks: StateFlow<List<AudioBookmark>> = repository.settingsDataStore.audioBookmarksFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeSoundControl: StateFlow<SoundControlSettings> = combine(settings, _liveSoundControl) { s, live ->
        live ?: s.soundControl
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SoundControlSettings())

    val playbackState: StateFlow<PlaybackUiState> = playbackController.playbackState
    val playbackProgress: StateFlow<PlaybackProgressState> = playbackController.playbackProgress
    val equalizerState: StateFlow<EqualizerState> = playbackController.equalizerState
    val sleepTimerState: StateFlow<SleepTimerState> = playbackController.sleepTimerState
    val videoState: StateFlow<VideoPlaybackUiState> = videoPlaybackController.state
    val videoPositionState: StateFlow<VideoPositionState> = videoPlaybackController.positionState
    val videoAspectRatio: StateFlow<Float> = videoPlaybackController.videoAspectRatio
    val hasMeasuredVideoAspectRatio: StateFlow<Boolean> = videoPlaybackController.hasMeasuredVideoAspectRatio
    val videoPlaybackError: StateFlow<String?> = videoPlaybackController.playbackError
    val videoAudioTracks: StateFlow<List<VideoTrackOption>> = videoPlaybackController.audioTracks
    val videoSubtitleTracks: StateFlow<List<VideoTrackOption>> = videoPlaybackController.subtitleTracks
    val videoSubtitleCues: StateFlow<List<Cue>> = videoPlaybackController.subtitleCues
    val videoResumedBanner: StateFlow<ResumedVideoBanner?> = videoPlaybackController.resumedBanner
    val playbackVideoAspectRatio: StateFlow<Float> = playbackController.videoAspectRatio
    val liveWaveformHistory: StateFlow<FloatArray> = AudioSpectrumAnalyzer.waveformHistoryFlow

    private val _pendingSystemTrashRequest = MutableStateFlow<SystemTrashRequest?>(null)
    val pendingSystemTrashRequest: StateFlow<SystemTrashRequest?> = _pendingSystemTrashRequest.asStateFlow()

    private val _pendingSystemVideoTrashRequest = MutableStateFlow<SystemVideoTrashRequest?>(null)
    val pendingSystemVideoTrashRequest: StateFlow<SystemVideoTrashRequest?> = _pendingSystemVideoTrashRequest.asStateFlow()

    private val _pendingSystemVideoDeleteRequest = MutableStateFlow<SystemVideoDeleteRequest?>(null)
    val pendingSystemVideoDeleteRequest: StateFlow<SystemVideoDeleteRequest?> = _pendingSystemVideoDeleteRequest.asStateFlow()

    private val _pendingSystemTransferDeleteRequest = MutableStateFlow<SystemTransferDeleteRequest?>(null)
    val pendingSystemTransferDeleteRequest: StateFlow<SystemTransferDeleteRequest?> = _pendingSystemTransferDeleteRequest.asStateFlow()

    private val _trashedVideos = MutableStateFlow<List<TrashedVideoRecord>>(emptyList())
    val trashedVideos: StateFlow<List<TrashedVideoRecord>> = _trashedVideos.asStateFlow()

    private val _externalTrashedSongs = MutableStateFlow<List<Song>>(emptyList())

    private val _pendingSystemWriteRequest = MutableStateFlow<MusicRepository.RenameTrackResult.NeedsWritePermission?>(null)
    val pendingSystemWriteRequest: StateFlow<MusicRepository.RenameTrackResult.NeedsWritePermission?> = _pendingSystemWriteRequest.asStateFlow()

    val trackWaveform: StateFlow<FloatArray> = playbackState
        .map { it.currentSong }
        .distinctUntilChanged { a, b ->
            a?.id == b?.id &&
                a?.dateModifiedSec == b?.dateModifiedSec &&
                a?.tagRevision == b?.tagRevision
        }
        .flatMapLatest { song ->
            flow {
                if (song == null) {
                    emit(FloatArray(0))
                } else {
                    emit(FloatArray(0))
                    emit(WaveformExtractor.getOrExtractWaveform(app, song))
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, FloatArray(0))

    private val hiddenVideoUrisFlow = settings
        .map { it.hiddenVideoUris }
        .distinctUntilChanged()

    val videos: StateFlow<List<VideoItem>> = combine(
        _rawVideos,
        hiddenVideoUrisFlow,
        _videoSortField,
        _videoSortDirection
    ) { list, hiddenUris, field, dir ->
        val visible = if (hiddenUris.isEmpty()) list else list.filterNot { it.contentUri in hiddenUris }
        val cmp: Comparator<VideoItem> = when (field) {
            VideoSortField.TITLE -> compareBy(dev.sagor.mika.util.NaturalSort) { it.title }
            VideoSortField.DURATION -> compareBy<VideoItem> { it.durationMs }.thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            VideoSortField.DATE_ADDED -> compareBy<VideoItem> { it.dateAddedSec }.thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            VideoSortField.SIZE -> compareBy<VideoItem> { it.sizeBytes }.thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            VideoSortField.FOLDER -> compareBy<VideoItem, String>(dev.sagor.mika.util.NaturalSort) { it.folderName }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            VideoSortField.RESOLUTION -> compareBy<VideoItem> { it.width.toLong() * it.height.toLong() }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
        }
        val sorted = visible.sortedWith(cmp)
        if (dir == SortDirection.DESCENDING) sorted.reversed() else sorted
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val hiddenVideos: StateFlow<List<VideoItem>> = combine(
        _rawVideos,
        hiddenVideoUrisFlow
    ) { list, hiddenUris ->
        if (hiddenUris.isEmpty()) emptyList()
        else list.filter { it.contentUri in hiddenUris }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val rawSongs: StateFlow<List<Song>> = repository.allSongsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val hiddenSongs: StateFlow<List<Song>> = repository.hiddenSongsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val trashedSongs: StateFlow<List<Song>> = combine(
        repository.trashedSongsFlow,
        _externalTrashedSongs
    ) { roomTrashed, externalTrashed ->
        fun canonicalMediaKey(uri: String): String {
            if (!uri.startsWith("content://media/")) return ""
            val seg = uri.substringAfterLast('/').substringBefore('?')
            return if (seg.all { it.isDigit() } && seg.isNotEmpty()) "audio:$seg" else ""
        }

        fun canonicalPathKey(path: String): String {
            if (path.isBlank()) return ""
            val norm = path.replace('\\', '/')
                .replace(Regex("/+"), "/")
                .replace(Regex("^/sdcard(/|$)", RegexOption.IGNORE_CASE), "/storage/emulated/0$1")
                .trimEnd('/')
            val parent = norm.substringBeforeLast('/', "")
            val fileName = norm.substringAfterLast('/')
            val cleanName = MediaScanner.stripTrashedAudioPrefix(fileName)
            val cleanParent = parent.replace(Regex("/\\.trash(?:ed)?$", RegexOption.IGNORE_CASE), "")
            return "$cleanParent/$cleanName".lowercase()
        }

        fun sigKey(song: Song): String {
            val baseName = song.title.ifBlank { song.filePath.substringAfterLast('/') }
            val clean = MediaScanner.stripTrashedAudioPrefix(baseName).substringBeforeLast('.').lowercase().trim()
            return "$clean|${song.sizeBytes}"
        }

        val combined = LinkedHashMap<Long, Song>()
        val seenUris = HashSet<String>()
        val seenMediaKeys = HashSet<String>()
        val seenPaths = HashSet<String>()
        val seenSigs = HashSet<String>()

        (roomTrashed + externalTrashed).forEach { song ->
            if (song.id > 0L && song.id in combined) return@forEach
            val uri = song.contentUri
            if (uri.isNotBlank() && uri in seenUris) return@forEach
            val mKey = canonicalMediaKey(uri)
            if (mKey.isNotEmpty() && mKey in seenMediaKeys) return@forEach
            val cPath = canonicalPathKey(song.filePath)
            if (cPath.isNotBlank() && cPath in seenPaths) return@forEach
            val sig = if (song.sizeBytes > 0L) sigKey(song) else ""
            if (sig.isNotEmpty() && sig in seenSigs) return@forEach

            if (song.id > 0L) combined[song.id] = song else combined[song.id - seenUris.size.toLong() - 10_000_000L] = song
            if (uri.isNotBlank()) seenUris.add(uri)
            if (mKey.isNotEmpty()) seenMediaKeys.add(mKey)
            if (cPath.isNotBlank()) seenPaths.add(cPath)
            if (sig.isNotEmpty()) seenSigs.add(sig)
        }
        combined.values.sortedByDescending { it.trashedAt }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun sameStructuralSongList(old: List<Song>, new: List<Song>): Boolean {
        if (old === new) return true
        if (old.size != new.size) return false
        for (i in old.indices) {
            val a = old[i]
            val b = new[i]
            if (a !== b && a != b) {
                if (a.id != b.id || a.lastPlaybackPositionMs == b.lastPlaybackPositionMs) return false
                if (a.copy(lastPlaybackPositionMs = b.lastPlaybackPositionMs) != b) return false
            }
        }
        return true
    }

    private val libraryStructuralSongs = rawSongs
        .distinctUntilChanged(::sameStructuralSongList)

    private val songSortPrefs = settings
        .map { it.sortField to it.sortDirection }
        .distinctUntilChanged()

    val sortedSongs: StateFlow<List<Song>> = combine(libraryStructuralSongs, songSortPrefs) { songs, (sortField, sortDir) ->
        sortSongs(songs, sortField, sortDir)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val includeVideosInLibraryPref = settings
        .map { it.includeVideosInLibrary }
        .distinctUntilChanged()

    val librarySongs: StateFlow<List<Song>> = combine(
        sortedSongs,
        videos,
        includeVideosInLibraryPref,
        songSortPrefs
    ) { audioList, videoList, includeVideos, (sortField, sortDir) ->
        if (!includeVideos || videoList.isEmpty()) {
            audioList
        } else {
            val mappedVideos = videoList.map { it.toLibrarySong() }
            sortSongs((audioList + mappedVideos).distinctBy { it.id }, sortField, sortDir)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favorites: StateFlow<List<Song>> = repository.favoritesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val lyricsSongs: StateFlow<List<Song>> = sortedSongs
        .map { list -> list.filter { it.hasLyrics } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favoriteSongIds: StateFlow<Set<Long>> = combine(favorites, _rawVideos) { audioFavs, allVideos ->
        val ids = HashSet<Long>(audioFavs.size + allVideos.size / 4)
        audioFavs.forEach { ids.add(it.id) }
        allVideos.forEach { vid -> if (vid.isFavorite) ids.add(vid.toLibrarySong().id) }
        ids
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val recentlyPlayed: StateFlow<List<Song>> = repository.recentlyPlayedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentlyAdded: StateFlow<List<Song>> = repository.recentlyAddedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val mostPlayed: StateFlow<List<Song>> = repository.mostPlayedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val playlists: StateFlow<List<Playlist>> = repository.playlistsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val playlistSortPrefs = settings
        .map { it.playlistSortField to it.playlistSortDirection }
        .distinctUntilChanged()

    val sortedPlaylists: StateFlow<List<Playlist>> = combine(playlists, playlistSortPrefs) { list, (sortField, sortDir) ->
        sortPlaylists(list, sortField, sortDir)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val smartPlaylists: StateFlow<List<SmartPlaylistWithSongs>> = combine(
        repository.smartPlaylistsWithSongsFlow,
        playlistSortPrefs
    ) { list, (sortField, sortDir) ->
        sortSmartPlaylists(list, sortField, sortDir)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val unifiedPlaylists: StateFlow<List<UnifiedPlaylistEntry>> = combine(
        playlists,
        repository.smartPlaylistsWithSongsFlow,
        playlistSortPrefs
    ) { normalList, smartList, (sortField, sortDir) ->
        val combined = normalList.map { UnifiedPlaylistEntry.Normal(it) } +
            smartList.map { UnifiedPlaylistEntry.Smart(it) }
        sortUnifiedPlaylists(combined, sortField, sortDir)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allPlaylistNamesLowercase: StateFlow<Set<String>> = combine(
        playlists,
        repository.smartPlaylistsFlow
    ) { normalList, smartList ->
        val set = HashSet<String>(normalList.size + smartList.size)
        normalList.forEach { set.add(it.name.trim().lowercase()) }
        smartList.forEach { set.add(it.name.trim().lowercase()) }
        set
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val smartScopeOptions: StateFlow<SmartPlaylistScopeOptions> = libraryStructuralSongs
        .map { songList ->
            val folders = songList
                .filter { it.folderPath.isNotBlank() }
                .distinctBy { it.folderPath.lowercase() }
                .map { it.folderPath to it.folderName.ifBlank { File(it.folderPath).name.ifBlank { it.folderPath } } }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.second })
            val albums = songList.map { it.album.trim() }.filter { it.isNotBlank() }.distinct()
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
            val artists = songList.map { it.artist.trim() }.filter { it.isNotBlank() }.distinct()
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
            SmartPlaylistScopeOptions(folders = folders, albums = albums, artists = artists)
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, SmartPlaylistScopeOptions())

    val libraryStats: StateFlow<LibraryStats> = combine(
        combine(libraryStructuralSongs, _rawVideos) { s, v -> s to v },
        playlists,
        trashedSongs,
        hiddenSongs,
        repository.totalPlayEventsFlow
    ) { (songs, videos), playlistList, trashed, hidden, totalPlayEvents ->
        computeLibraryStats(songs, playlistList, trashed.size, hidden.size, totalPlayEvents, videos)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, LibraryStats())

    val playHistory: StateFlow<List<dev.sagor.mika.data.db.PlayHistoryEntity>> = repository.playHistoryFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val listeningAnalytics: StateFlow<ListeningAnalyticsData> = combine(
        libraryStructuralSongs,
        playHistory
    ) { songs, history ->
        computeListeningAnalytics(songs, history)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, ListeningAnalyticsData())

    val playHistorySongs: StateFlow<List<Song>> = combine(
        repository.playHistoryFlow,
        libraryStructuralSongs,
        recentlyPlayed
    ) { history, songs, recent ->
        if (songs.isEmpty()) return@combine recent
        val songById = songs.associateBy { it.id }
        history.mapNotNull { songById[it.songId] }
            .distinctBy { it.id }
            .ifEmpty { recent }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentlyPlayedPlaylists: StateFlow<List<Playlist>> = repository.recentlyPlayedPlaylistsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val searchHistory: StateFlow<List<String>> = repository.searchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val albumSortPrefs = settings
        .map { it.albumSortField to it.albumSortDirection }
        .distinctUntilChanged()

    val albums: StateFlow<List<Album>> = combine(libraryStructuralSongs, albumSortPrefs) { songs, (sortField, sortDir) ->
        val albumIdNameCounts = songs.groupBy { it.albumId }
            .mapValues { (_, list) -> list.map { it.album.trim().ifBlank { "Unknown Album" }.lowercase() }.distinct().size }
        val durationByAlbumKey = HashMap<String, Long>()
        val rawAlbums = songs.groupBy { it.album.trim().ifBlank { "Unknown Album" }.lowercase() }
            .map { (normName, list) ->
                val sorted = list.sortedBy { it.trackNumber }
                val rep = sorted.firstOrNull()
                val stableId = if (rep != null && rep.albumId != 0L && (albumIdNameCounts[rep.albumId] ?: 0) <= 1) {
                    rep.albumId
                } else {
                    0x7000_0000L + (normName.hashCode().toLong() and 0x0FFF_FFFFL)
                }
                val displayName = rep?.album?.trim()?.ifBlank { "Unknown Album" } ?: "Unknown Album"
                durationByAlbumKey[normName] = sorted.sumOf { it.durationMs }
                Album(
                    id = stableId,
                    name = displayName,
                    artist = sorted.firstOrNull()?.artist?.trim()?.ifBlank { "Unknown Artist" } ?: "Unknown Artist",
                    trackCount = sorted.size,
                    year = sorted.firstOrNull { it.year > 0 }?.year ?: 0,
                    representativeSong = rep
                )
            }
        sortAlbums(rawAlbums, sortField, sortDir, durationByAlbumKey)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val artistSortPrefs = settings
        .map { it.artistSortField to it.artistSortDirection }
        .distinctUntilChanged()

    val artists: StateFlow<List<Artist>> = combine(libraryStructuralSongs, artistSortPrefs) { songs, (sortField, sortDir) ->
        val artistIdNameCounts = songs.groupBy { it.artistId }
            .mapValues { (_, list) -> list.map { it.artist.trim().ifBlank { "Unknown Artist" }.lowercase() }.distinct().size }
        val playCountByArtistKey = HashMap<String, Int>()
        val durationByArtistKey = HashMap<String, Long>()
        val rawArtists = songs.groupBy { it.artist.trim().ifBlank { "Unknown Artist" }.lowercase() }
            .map { (normName, list) ->
                val rep = list.firstOrNull()
                val stableId = if (rep != null && rep.artistId != 0L && (artistIdNameCounts[rep.artistId] ?: 0) <= 1) {
                    rep.artistId
                } else {
                    0x6000_0000L + (normName.hashCode().toLong() and 0x0FFF_FFFFL)
                }
                val displayName = rep?.artist?.trim()?.ifBlank { "Unknown Artist" } ?: "Unknown Artist"
                playCountByArtistKey[normName] = list.sumOf { it.playCount }
                durationByArtistKey[normName] = list.sumOf { it.durationMs }
                Artist(
                    id = stableId,
                    name = displayName,
                    songCount = list.size,
                    albumCount = list.map { it.album.trim().ifBlank { "Unknown Album" }.lowercase() }.distinct().size,
                    representativeSong = rep
                )
            }
        sortArtists(rawArtists, sortField, sortDir, playCountByArtistKey, durationByArtistKey)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val genres: StateFlow<List<GenreItem>> = combine(
        libraryStructuralSongs,
        _genreSortField,
        _genreSortDirection
    ) { songs, sortField, sortDir ->
        val playCountByGenre = HashMap<String, Int>()
        val grouped = songs.groupBy { s ->
            s.genre.trim().ifBlank { "Other / Untagged" }
        }.map { (name, list) ->
            playCountByGenre[name] = list.sumOf { it.playCount }
            GenreItem(
                name = name,
                songCount = list.size,
                totalDurationMs = list.sumOf { it.durationMs },
                representativeSong = list.firstOrNull()
            )
        }
        val cmp: Comparator<GenreItem> = when (sortField) {
            GenreSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            GenreSortField.TRACK_COUNT -> compareBy<GenreItem> { it.songCount }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            GenreSortField.DURATION -> compareBy<GenreItem> { it.totalDurationMs }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            GenreSortField.MOST_PLAYED -> compareBy<GenreItem> { playCountByGenre[it.name] ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            GenreSortField.AVERAGE_DURATION -> compareBy<GenreItem> {
                if (it.songCount > 0) it.totalDurationMs / it.songCount else 0L
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val sorted = grouped.sortedWith(cmp)
        if (sortDir == SortDirection.DESCENDING) sorted.reversed() else sorted
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val folderBrowserPrefs = settings
        .map {
            FolderBrowserPrefs(
                folderSortField = it.folderListSortField,
                folderSortDir = it.folderListSortDirection,
                enableHierarchy = it.enableFoldersHierarchy,
                skipSingleSubfolder = it.skipSingleSubfolder,
                pinnedFolders = it.pinnedFolders
            )
        }
        .distinctUntilChanged()

    private val folderListSortPrefs = settings
        .map { Triple(it.folderListSortField, it.folderListSortDirection, it.pinnedFolders) }
        .distinctUntilChanged()

    val allFolders: StateFlow<List<FolderItem>> = combine(
        libraryStructuralSongs,
        _rawVideos,
        folderListSortPrefs
    ) { songs, videos, (sortField, sortDir, pinned) ->
        val rawFolders = buildUnifiedFlatFolders(songs, videos)
        sortFolders(rawFolders, sortField, sortDir, pinned)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val folderBrowserState: StateFlow<FolderBrowserState> = combine(
        combine(libraryStructuralSongs, _rawVideos) { s, v -> s to v },
        _currentFolderPath,
        _folderSortField,
        _folderSortDirection,
        folderBrowserPrefs
    ) { (songs, videos), currentPath, sortField, sortDir, prefs ->
        buildFolderBrowserState(
            songs = songs,
            videos = videos,
            currentPath = currentPath,
            sortField = sortField,
            sortDir = sortDir,
            folderSortField = prefs.folderSortField,
            folderSortDir = prefs.folderSortDir,
            enableHierarchy = prefs.enableHierarchy,
            skipSingleSubfolder = prefs.skipSingleSubfolder,
            pinnedFolders = prefs.pinnedFolders
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, FolderBrowserState())

    val searchResults: StateFlow<SearchResultsState> = combine(
        _searchQuery.debounce(120).distinctUntilChanged(),
        libraryStructuralSongs,
        artists,
        albums,
        combine(playlists, smartPlaylists, allFolders, genres, _rawVideos) { pl, spl, fo, ge, vi ->
            listOf(pl, spl, fo, ge, vi)
        }
    ) { query, songs, artistList, albumList, packed ->
        @Suppress("UNCHECKED_CAST")
        val playlistList = packed[0] as List<Playlist>
        @Suppress("UNCHECKED_CAST")
        val smartPlaylistList = packed[1] as List<SmartPlaylistWithSongs>
        @Suppress("UNCHECKED_CAST")
        val folderList = packed[2] as List<FolderItem>
        @Suppress("UNCHECKED_CAST")
        val genreList = packed[3] as List<GenreItem>
        @Suppress("UNCHECKED_CAST")
        val videoList = packed[4] as List<VideoItem>
        val q = query.trim()
        if (q.isEmpty()) {
            SearchResultsState()
        } else {
            val matchedSongs = songs.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true) ||
                    it.genre.contains(q, ignoreCase = true) ||
                    it.mood.contains(q, ignoreCase = true)
            }
            val matchedArtists = artistList.filter { it.name.contains(q, ignoreCase = true) }
            val matchedAlbums = albumList.filter {
                it.name.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
            }
            val artistIdByName = artistList.associate {
                it.name.trim().ifBlank { "Unknown Artist" }.lowercase() to it.id
            }
            val matchedAlbumArtists = albumList
                .filter { it.artist.contains(q, ignoreCase = true) }
                .groupBy { it.artist.trim().ifBlank { "Unknown Artist" }.lowercase() }
                .map { (normName, artistAlbums) ->
                    val repAlbum = artistAlbums.first()
                    val artistSongsCount = songs.count {
                        it.artist.trim().ifBlank { "Unknown Artist" }.equals(repAlbum.artist, ignoreCase = true)
                    }
                    val resolvedId = artistIdByName[normName]
                        ?: repAlbum.representativeSong?.artistId
                        ?: (0x5000_0000L + (normName.hashCode().toLong() and 0x0FFF_FFFFL))
                    Artist(
                        id = resolvedId,
                        name = repAlbum.artist,
                        songCount = artistSongsCount.coerceAtLeast(artistAlbums.sumOf { it.trackCount }),
                        albumCount = artistAlbums.size,
                        representativeSong = repAlbum.representativeSong
                    )
                }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            val matchedPlaylists = playlistList.filter { it.name.contains(q, ignoreCase = true) }
            val matchedSmartPlaylists = smartPlaylistList.filter {
                it.smartPlaylist.name.contains(q, ignoreCase = true)
            }
            val matchedFolders = folderList.filter {
                it.path.contains(q, ignoreCase = true) || it.name.contains(q, ignoreCase = true)
            }
            val matchedVideos = videoList.filter {
                it.title.contains(q, ignoreCase = true) || it.folderName.contains(q, ignoreCase = true)
            }
            val matchedGenres = genreList.filter { it.name.contains(q, ignoreCase = true) }
            SearchResultsState(
                query = query,
                songs = matchedSongs,
                artists = matchedArtists,
                albumArtists = matchedAlbumArtists,
                albums = matchedAlbums,
                playlists = matchedPlaylists,
                smartPlaylists = matchedSmartPlaylists,
                folders = matchedFolders,
                videos = matchedVideos,
                genres = matchedGenres
            )
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchResultsState())

    fun onFirstFrameRendered() {
        dev.sagor.mika.util.MikaStartupProfiler.markFirstFrameDrawn()
        firstFrameRenderedSignal.complete(Unit)
    }

    init {
        playbackController.connect()
        viewModelScope.launch {
            val initial = repository.settingsFlow.first()
            _videoSortField.value = initial.videoSortField
            _videoSortDirection.value = initial.videoSortDirection
            ArtworkManager.groupByAlbumEnabled = initial.groupArtworkByAlbum && !initial.showActualArtworkInLists
            ArtworkManager.artworkCacheEnabled = initial.enableArtworkCache
            ArtworkManager.uniqueArtworkHashEnabled = initial.uniqueArtworkHash
            if (!hasAppliedInitialDefaultTab) {
                hasAppliedInitialDefaultTab = true
                val startTab = if (initial.defaultTab in initial.enabledTabs) {
                    initial.defaultTab
                } else {
                    initial.enabledTabs.firstOrNull() ?: MainTab.SONGS
                }
                _selectedTab.value = startTab
            }

            // Kick off cached state refresh, MediaStore scan, folders, and videos immediately in parallel
            // without waiting on the first Compose frame so cold launch populates fast.
            launch(Dispatchers.IO) { refreshTrash() }
            val runAudioStartupScan = initial.autoScanOnStartup && initial.autoScanAudio
            val runVideoStartupScan = initial.autoScanOnStartup && initial.autoScanVideo
            dev.sagor.mika.util.MikaLogManager.log(
                "Scanner",
                "Startup check (parallel): autoScanOnStartup=${initial.autoScanOnStartup}, audio=$runAudioStartupScan, video=$runVideoStartupScan"
            )
            if (runAudioStartupScan &&
                (_hasAudioPermission.value || initial.includedFolderUris.isNotEmpty())
            ) {
                launch { rescanLibrary() }
            }
            if (_hasAudioPermission.value || initial.includedFolderUris.isNotEmpty()) {
                launch(Dispatchers.IO) { refreshDeviceFolders() }
            }
            if (runVideoStartupScan) {
                launch(Dispatchers.IO) {
                    refreshVideos(deepScan = false)
                }
            }
            launch(Dispatchers.IO) {
                runCatching { repository.ensureMissingSongStatsBackfilled() }
                runCatching { repository.normalizeDuplicatePlaylistNamesIfNeeded() }
            }
            dev.sagor.mika.util.MikaStartupProfiler.markDeferredWorkReleased()

            if (mediaStoreObserver == null) {
                mediaStoreObserver = MediaStoreContentObserver(
                    context = app,
                    onAudioMediaChanged = { scheduleDebouncedRescan() },
                    onVideoMediaChanged = {
                        if (settings.value.autoScanVideo) {
                            refreshVideos(deepScan = false)
                        }
                    }
                ).also { it.register() }
            }
        }
        viewModelScope.launch {
            settings.map { it.videoSortField to it.videoSortDirection }
                .distinctUntilChanged()
                .collect { (field, dir) ->
                    _videoSortField.value = field
                    _videoSortDirection.value = dir
                }
        }
        viewModelScope.launch {
            settings.map { it.enabledTabs }.distinctUntilChanged().collect { enabled ->
                if (enabled.isNotEmpty() && _selectedTab.value !in enabled) {
                    _selectedTab.value = enabled.first()
                }
            }
        }
        viewModelScope.launch {
            combine(
                settings.map { it.groupArtworkByAlbum }.distinctUntilChanged(),
                settings.map { it.showActualArtworkInLists }.distinctUntilChanged()
            ) { groupAlbum, showPerTrackInList ->
                groupAlbum && !showPerTrackInList
            }.distinctUntilChanged().collect { effectiveGroupByAlbum ->
                ArtworkManager.groupByAlbumEnabled = effectiveGroupByAlbum
            }
        }
        viewModelScope.launch {
            settings.map { it.enableArtworkCache }.distinctUntilChanged().collect { enabled ->
                ArtworkManager.artworkCacheEnabled = enabled
            }
        }
        viewModelScope.launch {
            settings.map { it.uniqueArtworkHash }.distinctUntilChanged().collect { enabled ->
                ArtworkManager.uniqueArtworkHashEnabled = enabled
            }
        }
        observeCurrentTrackArtAndLyrics()
        viewModelScope.launch {
            combine(
                playbackState.map { it.isPlaying }.distinctUntilChanged(),
                videoState.map { it.isPlaying }.distinctUntilChanged()
            ) { audioPlaying, videoPlaying -> audioPlaying || videoPlaying }
                .distinctUntilChanged()
                .collect { active ->
                    TrackCacheExtractionManager.setPlaybackActive(active)
                }
        }
        viewModelScope.launch(Dispatchers.IO) {
            withTimeoutOrNull(600L) { firstFrameRenderedSignal.await() }
            delay(50L)
            dev.sagor.mika.cache.CacheStorage.migrateLegacyInternalStorageIfNeeded(app)
            dev.sagor.mika.cache.CacheStorage.migrateLegacyInternalCachesIfNeeded(app)
            runCatching { dev.sagor.mika.data.backup.BackupManager.ensureMikaStorageFolders(app) }
            PerTrackArtworkCache.ensureCacheVersionReady(app, app.database.mikaDao())
            dev.sagor.mika.cache.MikaPersistentCache.runStartupMaintenance(app)
            runCatching { repository.purgeExpiredTrashIfEnabled() }
            refreshCacheMetrics()
            refreshLocalBackups()
            if (app.database.mikaDao().countTracksNeedingExtraction() > 0) {
                TrackCacheExtractionManager.enqueueBackgroundSync(app)
            }
            val legacyCount = runCatching {
                dev.sagor.mika.media.LegacyCustomArtworkMigrator.findLegacyCovers(app).size
            }.getOrDefault(0)
            if (legacyCount > 0) {
                _legacyCustomCoversCount.value = legacyCount
            }
            _deferredStartupCompleted.value = true
        }
        viewModelScope.launch {
            withTimeoutOrNull(600L) { firstFrameRenderedSignal.await() }
            delay(1200L)
            val autoCreated = repository.runScheduledAutoBackupIfDue()
            if (autoCreated != null) {
                refreshLocalBackups()
            }
        }
    }

    override fun onCleared() {
        mediaStoreObserver?.unregister()
        mediaStoreObserver = null
        super.onCleared()
    }

    private fun observeCurrentTrackArtAndLyrics() {
        viewModelScope.launch {
            var artJob: kotlinx.coroutines.Job? = null
            var lyricsJob: kotlinx.coroutines.Job? = null
            playbackState
                .map { it.currentSong }
                .distinctUntilChanged { old, new ->
                    old?.id == new?.id &&
                        old?.dateModifiedSec == new?.dateModifiedSec &&
                        old?.tagRevision == new?.tagRevision &&
                        old?.customAccentArgb == new?.customAccentArgb
                }
                .collect { song ->
                    artJob?.cancel()
                    lyricsJob?.cancel()
                    if (song == null) {
                        _currentArtworkColors.value = null
                        _currentBrightArtworkColors.value = null
                        _currentLyrics.value = null
                    } else {
                        _currentLyrics.value = null
                        artJob = launch(Dispatchers.Default) {
                            val bundle = ArtworkManager.extractArtworkColorBundle(app, song)
                            if (playbackState.value.currentSong?.id == song.id) {
                                _currentArtworkColors.value = bundle?.deepPair
                                _currentBrightArtworkColors.value = bundle?.brightPair
                            }
                        }
                        lyricsJob = launch(Dispatchers.IO) {
                            val loaded = repository.loadLyrics(song)
                            if (playbackState.value.currentSong?.id == song.id) {
                                _currentLyrics.value = loaded
                            }
                        }
                    }
                }
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    private var lastResumeVideoSyncMs: Long = 0L

    fun syncAudioPermissionOnResume(granted: Boolean) {
        syncMediaPermissionsOnResume(
            audioGranted = granted,
            videoGranted = MediaScanner.hasVideoPermission(app)
        )
    }

    fun syncMediaPermissionsOnResume(audioGranted: Boolean, videoGranted: Boolean) {
        if (_hasAudioPermission.value != audioGranted) {
            onPermissionChanged(audioGranted)
        }
        if (_hasVideoPermission.value != videoGranted) {
            onVideoPermissionChanged(videoGranted)
        }
        val now = System.currentTimeMillis()
        if (settings.value.autoScanVideo && videoGranted && now - lastResumeVideoSyncMs > 15_000L) {
            lastResumeVideoSyncMs = now
            refreshVideos(deepScan = false)
        }
    }

    fun onPermissionChanged(granted: Boolean) {
        _hasAudioPermission.value = granted
        if (granted) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { dev.sagor.mika.data.backup.BackupManager.ensureMikaStorageFolders(app) }
            }
            rescanLibrary()
            refreshDeviceFolders()
            if (_hasVideoPermission.value) refreshVideos()
        }
    }

    fun onVideoPermissionChanged(granted: Boolean) {
        val wasGranted = _hasVideoPermission.value
        _hasVideoPermission.value = granted
        if (granted && !wasGranted) {
            refreshVideos(deepScan = true)
            refreshVideoFolders()
        }
    }

    // Video library actions (incremental Room-backed sync; Play-policy compliant)
    fun refreshVideos(deepScan: Boolean = false) {
        viewModelScope.launch {
            try {
                repository.syncVideos(deepScan = deepScan)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
            }
        }
    }

    fun deepScanVideos() {
        refreshVideos(deepScan = true)
    }

    fun onVideosPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            VideoScanner.persistPickedVideoUris(app, uris)
            refreshVideos(deepScan = false)
            val label = if (uris.size == 1) "Added 1 video" else "Added ${uris.size} videos"
            _statusMessage.value = label
        }
    }

    fun onVideoFolderPicked(treeUri: Uri) {
        viewModelScope.launch {
            VideoScanner.persistVideoFolderTreeUri(app, treeUri)
            val updated = settings.value.videoFolderUris + treeUri.toString()
            repository.settingsDataStore.updateVideoFolderUris(updated)
            refreshVideos(deepScan = true)
        }
    }

    fun playExternalVideoUri(uri: Uri) {
        viewModelScope.launch {
            VideoScanner.persistPickedVideoUris(app, listOf(uri))
            val item = VideoScanner.inspectVideoUri(app, uri)
            if (item != null) {
                repository.upsertVideo(item)
                videoPlaybackController.stopAndDismiss()
                val song = item.toLibrarySong()
                playbackController.playSong(song, listOf(song))
                _openFullPlayerRequests.tryEmit(Unit)
            } else {
                _statusMessage.value = "Unable to open video file"
            }
        }
    }

    fun playVideo(video: VideoItem) {
        val currentList = videos.value.ifEmpty { listOf(video) }
        playVideoInContext(video, currentList)
    }

    fun playVideoInContext(video: VideoItem, contextList: List<VideoItem>) {
        videoPlaybackController.stopAndDismiss()
        val rawList = if (contextList.isEmpty()) listOf(video) else contextList
        val mapped = rawList.map { it.toLibrarySong() }
        val targetIdx = rawList.indexOfFirst { it.contentUri == video.contentUri || it.id == video.id }
        val targetSong = if (targetIdx >= 0) mapped[targetIdx] else video.toLibrarySong()
        val finalQueue = if (targetIdx >= 0) mapped else listOf(targetSong) + mapped
        playbackController.playSong(targetSong, finalQueue)
        _openFullPlayerRequests.tryEmit(Unit)
    }

    fun expandLibraryVideoToFullVideo(song: Song) {
        val currentPosMs = playbackProgress.value.positionMs.coerceAtLeast(0L)
        val wasPlaying = playbackState.value.isPlaying
        playbackController.pausePlayback()
        val targetVideo = resolveVideoItemForSong(song)
        val sharedVideoQueue = playbackState.value.queue
            .filter { it.isVideoTrack() }
            .map { resolveVideoItemForSong(it) }
            .ifEmpty { videos.value.ifEmpty { listOf(targetVideo) } }
        val queue = if (sharedVideoQueue.any { it.contentUri == targetVideo.contentUri }) {
            sharedVideoQueue
        } else {
            listOf(targetVideo) + sharedVideoQueue
        }
        videoPlaybackController.applyUnifiedSoundAndSpeed(
            soundControl = settings.value.soundControl,
            speedOverride = settings.value.defaultVideoSpeed.takeIf { it != 1.0f } ?: settings.value.playbackSpeed,
            skipSilenceOverride = settings.value.skipSilence
        )
        videoPlaybackController.playVideo(
            video = targetVideo,
            queue = queue,
            openFullScreen = true,
            startPositionMs = currentPosMs,
            autoPlay = wasPlaying
        )
    }

    fun skipSharedQueueFromFullVideo(delta: Int) {
        val q = playbackState.value.queue
        if (q.isEmpty()) {
            if (delta > 0) videoPlaybackController.skipNext() else videoPlaybackController.skipPrevious()
            return
        }
        if (delta < 0 && videoPositionState.value.positionMs > 3_000L) {
            videoPlaybackController.seekTo(0L)
            return
        }
        val currentVideoUri = videoState.value.currentVideo?.contentUri
        val stateIdx = playbackState.value.currentIndex.coerceIn(0, q.lastIndex)
        val curIdx = if (currentVideoUri != null && q[stateIdx].contentUri != currentVideoUri) {
            q.indexOfFirst { it.contentUri == currentVideoUri }.takeIf { it >= 0 } ?: stateIdx
        } else {
            stateIdx
        }
        val rawTarget = curIdx + delta
        val targetIndex = when {
            rawTarget in q.indices -> rawTarget
            q.size > 1 && playbackState.value.repeatMode == dev.sagor.mika.model.RepeatMode.ALL ->
                ((rawTarget % q.size) + q.size) % q.size
            else -> return
        }
        val shouldAutoPlay = videoState.value.isPlaying || settings.value.autoPlayOnNextPrevious
        selectSharedQueueIndexFromFullVideo(targetIndex, autoPlay = shouldAutoPlay)
    }

    fun selectSharedQueueIndexFromFullVideo(index: Int, autoPlay: Boolean = true) {
        val q = playbackState.value.queue
        if (q.isEmpty()) {
            videoPlaybackController.skipToIndex(index)
            return
        }
        if (index !in q.indices) return
        val targetSong = q[index]
        if (targetSong.isVideoTrack()) {
            playbackController.setCurrentQueueIndexPaused(index, 0L)
            val targetVideo = resolveVideoItemForSong(targetSong)
            val videoQueue = q.filter { it.isVideoTrack() }
                .map { resolveVideoItemForSong(it) }
                .ifEmpty { listOf(targetVideo) }
            videoPlaybackController.applyUnifiedSoundAndSpeed(
                soundControl = settings.value.soundControl,
                speedOverride = settings.value.playbackSpeed,
                skipSilenceOverride = settings.value.skipSilence
            )
            videoPlaybackController.playVideo(
                video = targetVideo,
                queue = videoQueue,
                openFullScreen = true,
                isolated = false,
                autoPlay = autoPlay
            )
        } else {
            videoPlaybackController.stopAndDismiss()
            playbackController.skipToQueueIndex(index, autoPlay = autoPlay)
            _openFullPlayerRequests.tryEmit(Unit)
        }
    }

    fun returnFromFullVideoToMusicPlayer(reopenFullPlayer: Boolean = true) {
        val posMs = videoPositionState.value.positionMs.coerceAtLeast(0L)
        val vs = videoState.value
        val activeUri = vs.currentVideo?.contentUri
        val wasPlaying = vs.isPlaying
        if (playbackState.value.queue.isNotEmpty()) {
            videoPlaybackController.stopAndDismiss()
            playbackController.syncActiveVideoFromFullScreen(activeUri, posMs, wasPlaying)
            if (reopenFullPlayer) {
                _openFullPlayerRequests.tryEmit(Unit)
            }
        } else {
            // Standalone/external video without a shared queue collapses cleanly into the Unified Mini Player.
            videoPlaybackController.setFullScreen(false)
        }
    }

    private val _isRefreshingTrash = MutableStateFlow(false)
    val isRefreshingTrash: StateFlow<Boolean> = _isRefreshingTrash.asStateFlow()

    fun refreshTrash() {
        if (_isRefreshingTrash.value) return
        viewModelScope.launch {
            _isRefreshingTrash.value = true
            try {
                withContext(Dispatchers.IO) {
                    runCatching { repository.purgeExpiredTrashIfEnabled() }
                }
                val (trashedVids, externalAudios) = withContext(Dispatchers.IO) {
                    val vids = runCatching { VideoScanner.loadAllDeviceTrashedVideos(app) }
                        .getOrDefault(_trashedVideos.value)
                    val auds = runCatching { MediaScanner.scanAllDeviceTrashedAudio(app) }
                        .getOrDefault(_externalTrashedSongs.value)
                    vids to auds
                }
                _trashedVideos.value = trashedVids
                _externalTrashedSongs.value = externalAudios
            } finally {
                _isRefreshingTrash.value = false
            }
        }
    }

    fun hideVideos(videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        val uris = videos.map { it.contentUri }.toSet()
        if (videoState.value.currentVideo?.contentUri in uris) {
            videoPlaybackController.stopAndDismiss()
        }
        viewModelScope.launch {
            val updated = settings.value.hiddenVideoUris + uris
            repository.settingsDataStore.updateHiddenVideoUris(updated)
            _statusMessage.value = if (videos.size == 1) {
                "Hidden \"${videos.first().title}\""
            } else {
                "Hidden ${videos.size} videos"
            }
        }
    }

    fun unhideVideos(uris: Set<String>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val updated = settings.value.hiddenVideoUris - uris
            repository.settingsDataStore.updateHiddenVideoUris(updated)
            _statusMessage.value = if (uris.size == 1) {
                "Unhid 1 video"
            } else {
                "Unhid ${uris.size} videos"
            }
        }
    }

    fun playFromTrashAudio(song: Song, contextList: List<Song>) {
        playbackController.playIsolatedQueue(contextList.ifEmpty { listOf(song) }, song)
    }

    fun playFromTrashVideo(video: VideoItem, contextList: List<VideoItem>) {
        videoPlaybackController.stopAndDismiss()
        val rawList = if (contextList.isEmpty()) listOf(video) else contextList
        val mapped = rawList.map { it.toLibrarySong() }
        val targetIdx = rawList.indexOfFirst { it.contentUri == video.contentUri || it.id == video.id }
        val targetSong = if (targetIdx >= 0) mapped[targetIdx] else video.toLibrarySong()
        playbackController.playIsolatedQueue(mapped, targetSong)
        _openFullPlayerRequests.tryEmit(Unit)
    }

    fun playFromHiddenAudio(song: Song, contextList: List<Song>) {
        playbackController.playIsolatedQueue(contextList.ifEmpty { listOf(song) }, song)
    }

    fun playFromHiddenVideo(video: VideoItem, contextList: List<VideoItem>) {
        videoPlaybackController.stopAndDismiss()
        val rawList = if (contextList.isEmpty()) listOf(video) else contextList
        val mapped = rawList.map { it.toLibrarySong() }
        val targetIdx = rawList.indexOfFirst { it.contentUri == video.contentUri || it.id == video.id }
        val targetSong = if (targetIdx >= 0) mapped[targetIdx] else video.toLibrarySong()
        playbackController.playIsolatedQueue(mapped, targetSong)
        _openFullPlayerRequests.tryEmit(Unit)
    }

    fun copyOrMoveVideosToFolder(
        videos: List<VideoItem>,
        target: MusicRepository.FolderTransferTarget,
        move: Boolean,
        subfolderName: String? = null,
        conflictPolicy: MusicRepository.TransferConflictPolicy = MusicRepository.TransferConflictPolicy.RENAME
    ) {
        if (videos.isEmpty()) return
        viewModelScope.launch {
            val (folderPath, treeUri, destLabel) = when (target) {
                is MusicRepository.FolderTransferTarget.MediaFolder -> Triple(target.folderPath, null, target.displayName)
                is MusicRepository.FolderTransferTarget.SafTree -> Triple(null, target.treeUri, target.displayName)
            }
            val result = try {
                VideoScanner.copyOrMoveVideosToFolder(
                    context = app,
                    videos = videos,
                    targetFolderPath = folderPath,
                    targetTreeUri = treeUri,
                    move = move,
                    subfolderName = subfolderName,
                    conflictPolicy = conflictPolicy,
                    onProgress = { progress -> _transferProgress.value = progress }
                )
            } finally {
                _transferProgress.value = null
            }
            if (result.moved && result.migratedUriPairs.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    app.database.mikaDao().migrateMovedVideos(result.migratedUriPairs)
                }
            }
            if (result.succeeded > 0) {
                refreshVideos()
                refreshVideoFolders()
            }
            if (result.moved && (result.pendingDeleteUris.isNotEmpty() || result.pendingRecoverableItems.isNotEmpty() || result.pendingRecoverableSenders.isNotEmpty())) {
                _pendingSystemTransferDeleteRequest.value = SystemTransferDeleteRequest(
                    mediaStoreUris = result.pendingDeleteUris,
                    recoverableItems = result.pendingRecoverableItems,
                    recoverableSenders = result.pendingRecoverableSenders,
                    isVideo = true,
                    totalMovedCount = maxOf(result.succeeded, result.pendingDeleteUris.size, result.pendingRecoverableItems.size)
                )
            }
            val verb = if (move) "Moved" else "Copied"
            val parts = buildList {
                if (result.skipped > 0) add("${result.skipped} skipped")
                if (result.failed > 0) add("${result.failed} failed")
            }
            val suffix = if (parts.isNotEmpty()) " (${parts.joinToString(", ")})" else ""
            _statusMessage.value = when {
                result.succeeded > 0 -> {
                    val base = if (result.succeeded == 1) "$verb 1 video to $destLabel" else "$verb ${result.succeeded} videos to $destLabel"
                    "$base$suffix"
                }
                result.skipped > 0 -> "Skipped ${result.skipped} video(s) already at $destLabel"
                else -> {
                    val action = if (move) "move" else "copy"
                    "Couldn't $action videos to $destLabel — pick a folder via 'Choose another device folder' if Android blocked direct access."
                }
            }
        }
    }

    fun completeSystemTransferDeleteRequest(accepted: Boolean, isBatched: Boolean = false) {
        val req = _pendingSystemTransferDeleteRequest.value ?: return
        if (!isBatched && req.recoverableItems.isNotEmpty()) {
            val item = req.recoverableItems.getOrNull(req.currentIndex)
            val nextGranted = if (accepted && item != null) req.grantedUris + item.uri else req.grantedUris
            val nextDenied = if (!accepted && item != null) req.deniedUris + item.uri else req.deniedUris
            val nextIndex = req.currentIndex + 1
            if (nextIndex < req.recoverableItems.size) {
                _pendingSystemTransferDeleteRequest.value = req.copy(
                    currentIndex = nextIndex,
                    grantedUris = nextGranted,
                    deniedUris = nextDenied
                )
                return
            }
            _pendingSystemTransferDeleteRequest.value = null
            if (nextGranted.isNotEmpty()) {
                if (req.isVideo) {
                    viewModelScope.launch(Dispatchers.IO) {
                        nextGranted.forEach { uri ->
                            VideoScanner.removePersistedVideoUri(app, uri.toString())
                        }
                        refreshVideos()
                        refreshVideoFolders()
                    }
                } else {
                    rescanLibrary()
                    refreshDeviceFolders()
                }
            }
            _statusMessage.value = formatPartialMoveDeleteMessage(
                totalMoved = maxOf(req.totalMovedCount, nextGranted.size + nextDenied.size),
                deletedOriginals = nextGranted.size,
                keptOriginals = nextDenied.size
            )
            return
        }

        _pendingSystemTransferDeleteRequest.value = null
        if (accepted) {
            if (req.isVideo) {
                viewModelScope.launch(Dispatchers.IO) {
                    req.mediaStoreUris.forEach { uri ->
                        VideoScanner.removePersistedVideoUri(app, uri.toString())
                    }
                    refreshVideos()
                    refreshVideoFolders()
                }
            } else {
                rescanLibrary()
                refreshDeviceFolders()
            }
            _statusMessage.value = "Original source file(s) removed after move"
        } else {
            _statusMessage.value = "Copied to destination; original source kept"
        }
    }

    fun removeVideoFromList(video: VideoItem) {
        requestMoveVideosToTrash(listOf(video))
    }

    fun requestMoveVideosToTrash(videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        viewModelScope.launch {
            val resolvedUris = withContext(Dispatchers.IO) {
                videos.mapNotNull { VideoScanner.resolveMediaStoreVideoUri(app, it, includeTrashed = false) }.distinct()
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R && resolvedUris.isNotEmpty()) {
                _pendingSystemVideoTrashRequest.value = SystemVideoTrashRequest(
                    videos = videos,
                    isTrash = true,
                    mediaStoreUris = resolvedUris
                )
            } else {
                finalizeMoveVideosToTrash(videos, resolvedUris)
            }
        }
    }

    fun requestRestoreVideosFromTrash(videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        viewModelScope.launch {
            val resolvedUris = withContext(Dispatchers.IO) {
                videos.mapNotNull { VideoScanner.resolveMediaStoreVideoUri(app, it, includeTrashed = true) }.distinct()
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R && resolvedUris.isNotEmpty()) {
                _pendingSystemVideoTrashRequest.value = SystemVideoTrashRequest(
                    videos = videos,
                    isTrash = false,
                    mediaStoreUris = resolvedUris
                )
            } else {
                finalizeRestoreVideosFromTrash(videos)
            }
        }
    }

    fun requestPermanentDeleteVideos(videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        viewModelScope.launch {
            val resolvedUris = withContext(Dispatchers.IO) {
                videos.mapNotNull { VideoScanner.resolveMediaStoreVideoUri(app, it, includeTrashed = true) }.distinct()
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R && resolvedUris.isNotEmpty()) {
                _pendingSystemVideoDeleteRequest.value = SystemVideoDeleteRequest(
                    videos = videos,
                    mediaStoreUris = resolvedUris
                )
            } else {
                finalizePermanentDeleteVideos(videos, deletedBySystemPrompt = false)
            }
        }
    }

    fun completeSystemVideoDeleteRequest(accepted: Boolean, forceLocalFallback: Boolean = false) {
        val req = _pendingSystemVideoDeleteRequest.value ?: return
        _pendingSystemVideoDeleteRequest.value = null
        if (accepted) {
            finalizePermanentDeleteVideos(req.videos, deletedBySystemPrompt = true)
        } else if (forceLocalFallback) {
            finalizePermanentDeleteVideos(req.videos, deletedBySystemPrompt = false)
        } else {
            _statusMessage.value = "Delete cancelled"
        }
    }

    fun completeSystemVideoTrashRequest(accepted: Boolean, fallbackLocalOnFailure: Boolean = false) {
        val req = _pendingSystemVideoTrashRequest.value ?: return
        _pendingSystemVideoTrashRequest.value = null
        if (!accepted && !fallbackLocalOnFailure) {
            _statusMessage.value = if (req.isTrash) "Delete cancelled" else "Restore cancelled"
            return
        }
        if (req.isTrash) {
            finalizeMoveVideosToTrash(req.videos, if (accepted) req.mediaStoreUris else emptyList())
        } else {
            finalizeRestoreVideosFromTrash(req.videos)
        }
    }

    fun finalizeMoveVideosToTrash(
        videos: List<VideoItem>,
        resolvedMediaStoreUris: List<Uri> = emptyList()
    ) {
        if (videos.isEmpty()) return
        val uris = videos.map { it.contentUri }.toSet()
        val libraryIds = videos.map { it.toLibrarySong().id }.toSet()
        playbackController.removeSongsFromQueue(libraryIds)
        if (videoState.value.currentVideo?.contentUri in uris) {
            videoPlaybackController.stopAndDismiss()
        }
        val resolvedSet = resolvedMediaStoreUris.map { it.toString() }.toSet()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.deleteVideosByUris(uris)
                val now = System.currentTimeMillis()
                val records = videos.map { vid ->
                    val canonicalUri = VideoScanner.resolveMediaStoreVideoUri(app, vid, includeTrashed = true)?.toString()
                    if (canonicalUri != null && (canonicalUri in resolvedSet || vid.contentUri in resolvedSet)) {
                        val rawPath = runCatching {
                            val u = Uri.parse(vid.contentUri)
                            if (u.scheme.equals("file", true)) u.path else null
                        }.getOrNull()
                        TrashedVideoRecord(
                            video = vid.copy(contentUri = canonicalUri),
                            trashedAtMs = now,
                            originalFilePath = rawPath
                        )
                    } else {
                        VideoScanner.moveLocalVideoToTrashFolder(app, vid)
                            ?: TrashedVideoRecord(video = vid, trashedAtMs = now)
                    }
                }
                VideoScanner.addTrashedVideoRecords(app, records)
                _trashedVideos.value = VideoScanner.loadAllDeviceTrashedVideos(app)
            }
            _statusMessage.value = if (videos.size == 1) {
                "Deleted \"${videos.first().title}\""
            } else {
                "Deleted ${videos.size} videos"
            }
        }
    }

    fun finalizeRestoreVideosFromTrash(videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        val uris = videos.map { it.contentUri }.toSet()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val currentRecordsByUri = _trashedVideos.value.associateBy { it.video.contentUri }
                videos.forEach { vid ->
                    val record = currentRecordsByUri[vid.contentUri] ?: TrashedVideoRecord(
                        video = vid,
                        trashedAtMs = System.currentTimeMillis()
                    )
                    VideoScanner.restoreLocalVideoFromTrash(app, record)
                }
                VideoScanner.removeTrashedVideos(app, uris)
                _trashedVideos.value = VideoScanner.loadAllDeviceTrashedVideos(app)
            }
            refreshVideos()
            _statusMessage.value = if (videos.size == 1) {
                "Restored \"${videos.first().title}\""
            } else {
                "Restored ${videos.size} videos"
            }
        }
    }

    fun finalizePermanentDeleteVideos(videos: List<VideoItem>, deletedBySystemPrompt: Boolean = false) {
        if (videos.isEmpty()) return
        val uris = videos.map { it.contentUri }.toSet()
        val libraryIds = videos.map { it.toLibrarySong().id }.toSet()
        playbackController.removeSongsFromQueue(libraryIds)
        if (videoState.value.currentVideo?.contentUri in uris) {
            videoPlaybackController.stopAndDismiss()
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.deleteVideosByUris(uris)
                val recordsByUri = _trashedVideos.value.associateBy { it.video.contentUri }
                videos.forEach { video ->
                    val rec = recordsByUri[video.contentUri]
                    VideoScanner.deleteVideoOnDevice(
                        context = app,
                        video = video,
                        deletedBySystemPrompt = deletedBySystemPrompt,
                        trashedFilePath = rec?.trashedFilePath
                    )
                }
                _trashedVideos.value = VideoScanner.loadAllDeviceTrashedVideos(app)
            }
            _statusMessage.value = if (videos.size == 1) {
                "Deleted \"${videos.first().title}\""
            } else {
                "Deleted ${videos.size} videos"
            }
        }
    }

    fun restoreAllVideosFromTrash() {
        val all = _trashedVideos.value.map { it.video }
        if (all.isNotEmpty()) {
            requestRestoreVideosFromTrash(all)
        }
    }

    fun setVideoSort(field: VideoSortField, direction: SortDirection) {
        _videoSortField.value = field
        _videoSortDirection.value = direction
        viewModelScope.launch {
            repository.settingsDataStore.updateVideoSort(field, direction)
        }
    }

    fun playlistSongIdsForVideos(videos: List<VideoItem>): List<Long> =
        videos.map { it.toLibrarySong().id }

    fun refreshDeviceFolders() {
        viewModelScope.launch {
            val scanned = runCatching { repository.getDeviceAudioFolders() }.getOrDefault(emptyList())
            _availableDeviceFolders.value = if (scanned.isNotEmpty()) {
                scanned
            } else {
                rawSongs.value
                    .filter { it.folderPath.isNotBlank() && !it.isVideoTrack() }
                    .groupBy { it.folderPath }
                    .map { (path, tracks) ->
                        MediaScanner.DeviceFolderSummary(
                            path = path,
                            name = tracks.firstOrNull()?.folderName?.ifBlank { null }
                                ?: path.trimEnd('/').substringAfterLast('/').ifBlank { "Music" },
                            trackCount = tracks.size
                        )
                    }
                    .sortedBy { it.name.lowercase() }
            }
        }
    }

    fun refreshVideoFolders() {
        viewModelScope.launch {
            _availableVideoFolders.value = VideoScanner.listDeviceVideoFolders(app, _rawVideos.value)
        }
    }

    private fun scheduleDebouncedRescan() {
        debouncedScanJob?.cancel()
        debouncedScanJob = viewModelScope.launch {
            delay(320L)
            rescanLibrary()
        }
    }

    fun rescanLibrary() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            try {
                repository.scanLibrary()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
            } finally {
                _isScanning.value = false
            }
            refreshCacheMetrics()
            refreshTrash()
        }
    }

    fun importAudioUri(uri: Uri) {
        viewModelScope.launch {
            val song = repository.importAudioUri(uri)
            if (song != null) {
                playbackController.playSong(song, listOf(song))
                _statusMessage.value = "Playing ${song.title}"
            } else {
                _statusMessage.value = "Could not open selected audio file"
            }
        }
    }

    fun importLyricsUri(uri: Uri) {
        viewModelScope.launch {
            val loaded = LyricsParser.loadFromUri(app, uri)
            if (loaded != null) {
                val (rawText, parsed) = loaded
                val activeSong = playbackState.value.currentSong
                if (activeSong != null) {
                    val saved = repository.saveCustomLyrics(activeSong.id, rawText)
                    _currentLyrics.value = saved ?: parsed
                } else {
                    _currentLyrics.value = parsed
                }
                _statusMessage.value = "Lyrics imported & saved"
            } else {
                _statusMessage.value = "Could not read LRC file"
            }
        }
    }

    fun saveCustomLyricsForCurrentSong(rawText: String) {
        val activeSong = playbackState.value.currentSong ?: return
        saveCustomLyricsForSong(activeSong, rawText)
    }

    fun saveCustomLyricsForSong(song: Song, rawText: String) {
        viewModelScope.launch {
            val saved = repository.saveCustomLyrics(song.id, rawText)
            if (playbackState.value.currentSong?.id == song.id) {
                _currentLyrics.value = saved
            }
            _statusMessage.value = if (saved != null) "Lyrics saved for track" else "Custom lyrics cleared"
        }
    }

    suspend fun loadEditableLyricsText(song: Song): String {
        return repository.loadRawLyricsText(song)
    }

    fun clearCustomLyricsForCurrentSong() {
        val activeSong = playbackState.value.currentSong ?: return
        viewModelScope.launch {
            val fallback = repository.clearCustomLyrics(activeSong)
            _currentLyrics.value = fallback
            _statusMessage.value = "Reverted to embedded/sidecar lyrics"
        }
    }

    // Playback actions
    fun playSong(song: Song, queueContext: List<Song> = sortedSongs.value, playlistId: Long? = null) {
        if (playbackState.value.currentSong?.id == song.id) {
            playbackController.togglePlayPause()
            return
        }
        recordLastPlayedContext(song, playlistId)
        playbackController.playSong(song, queueContext, playlistId)
    }

    fun playAll(songs: List<Song>, shuffle: Boolean = false, playlistId: Long? = null) {
        songs.firstOrNull()?.let { recordLastPlayedContext(it, playlistId) }
        playbackController.playQueue(songs, startIndex = 0, shuffle = shuffle, playlistId = playlistId)
    }

    private fun recordLastPlayedContext(song: Song, playlistId: Long?) {
        viewModelScope.launch {
            if (song.id > 0L && !song.isLiveStream) {
                repository.settingsDataStore.updateLastPlayedSongId(song.id)
            }
            if (song.albumId > 0L) {
                repository.settingsDataStore.updateLastPlayedAlbumId(song.albumId)
            }
            if (song.artistId > 0L) {
                repository.settingsDataStore.updateLastPlayedArtistId(song.artistId)
            }
            if (song.genre.isNotBlank()) {
                repository.settingsDataStore.updateLastPlayedGenreName(song.genre)
            }
            if (playlistId != null && playlistId > 0L) {
                repository.settingsDataStore.updateLastPlayedPlaylistKey("normal_$playlistId")
            }
        }
    }

    fun recordLastPlayedAlbum(albumId: Long) {
        if (albumId <= 0L) return
        viewModelScope.launch {
            repository.settingsDataStore.updateLastPlayedAlbumId(albumId)
        }
    }

    fun recordLastPlayedArtist(artistId: Long) {
        if (artistId <= 0L) return
        viewModelScope.launch {
            repository.settingsDataStore.updateLastPlayedArtistId(artistId)
        }
    }

    fun recordLastPlayedGenre(genreName: String) {
        if (genreName.isBlank()) return
        viewModelScope.launch {
            repository.settingsDataStore.updateLastPlayedGenreName(genreName)
        }
    }

    fun recordLastPlayedPlaylistKey(key: String) {
        if (key.isBlank()) return
        viewModelScope.launch {
            repository.settingsDataStore.updateLastPlayedPlaylistKey(key)
        }
    }

    fun resumeCollectionPlayback(songs: List<Song>, playlistId: Long? = null) {
        if (songs.isEmpty()) return
        val current = playbackController.playbackState.value.currentSong
        if (current != null && songs.any { it.id == current.id }) {
            playbackController.togglePlayPause()
            return
        }
        val preferredId = lastPlayedSongId.value
        val target = songs.firstOrNull { it.id == preferredId }
            ?: songs.filter { it.lastPlayedAt > 0L }.maxByOrNull { it.lastPlayedAt }
            ?: songs.first()
        playSong(target, songs, playlistId = playlistId)
    }

    fun playNext(song: Song) {
        playbackController.playNext(song)
    }

    fun playNextSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        playbackController.playNextSongs(songs)
        _statusMessage.value = if (songs.size == 1) {
            "Playing \"${songs.first().title}\" next"
        } else {
            "${songs.size} songs added to play next"
        }
    }

    fun addToQueue(songs: List<Song>) {
        playbackController.addToQueue(songs)
    }

    fun playLastSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        playbackController.addToQueue(songs)
        _statusMessage.value = if (songs.size == 1) {
            "Added \"${songs.first().title}\" to end of queue"
        } else {
            "Added ${songs.size} songs to end of queue"
        }
    }

    fun albumSongsFor(song: Song): List<Song> {
        val all = librarySongs.value.ifEmpty { rawSongs.value }
        val byId = if (song.albumId > 0L) all.filter { it.albumId == song.albumId } else emptyList()
        val matched = byId.ifEmpty {
            all.filter { it.album.equals(song.album, ignoreCase = true) }
        }
        return matched.ifEmpty { listOf(song) }.sortedWith(
            compareBy<Song> { it.trackNumber }.thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
        )
    }

    fun artistSongsFor(song: Song): List<Song> {
        val all = librarySongs.value.ifEmpty { rawSongs.value }
        val byId = if (song.artistId > 0L) all.filter { it.artistId == song.artistId } else emptyList()
        val matched = byId.ifEmpty {
            all.filter { it.artist.equals(song.artist, ignoreCase = true) }
        }
        return matched.ifEmpty { listOf(song) }.sortedWith(
            compareBy<Song, String>(dev.sagor.mika.util.NaturalSort) { it.album }
                .thenBy { it.trackNumber }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
        )
    }

    fun folderSongsFor(song: Song): List<Song> {
        val all = librarySongs.value.ifEmpty { rawSongs.value }
        val matched = all.filter { it.folderPath == song.folderPath }
        return matched.ifEmpty { listOf(song) }.sortedWith(
            compareBy(dev.sagor.mika.util.NaturalSort) { it.title }
        )
    }

    fun addAlbumToQueueAfterCurrent(song: Song): Int {
        val list = albumSongsFor(song)
        playbackController.playNextSongs(list)
        return list.size
    }

    fun addArtistToQueueAfterCurrent(song: Song): Int {
        val list = artistSongsFor(song)
        playbackController.playNextSongs(list)
        return list.size
    }

    fun addFolderToQueueAfterCurrent(song: Song): Int {
        val list = folderSongsFor(song)
        playbackController.playNextSongs(list)
        return list.size
    }

    fun toggleVideoFavorite(video: VideoItem) {
        val latest = _rawVideos.value.firstOrNull { it.contentUri == video.contentUri } ?: video
        val targetFav = !latest.isFavorite
        playbackController.updateVideoMetadataByUri(video.contentUri, isFavorite = targetFav)
        videoPlaybackController.updateVideoMetadata(video.contentUri, isFavorite = targetFav)
        viewModelScope.launch {
            repository.setVideoFavorite(video.contentUri, targetFav)
        }
    }

    fun bulkSetVideosFavorite(videos: List<VideoItem>, favorite: Boolean) {
        if (videos.isEmpty()) return
        videos.forEach { vid ->
            playbackController.updateVideoMetadataByUri(vid.contentUri, isFavorite = favorite)
            videoPlaybackController.updateVideoMetadata(vid.contentUri, isFavorite = favorite)
        }
        viewModelScope.launch {
            repository.setVideosFavoriteBulk(videos.map { it.contentUri }, favorite)
        }
    }

    fun setVideoMood(video: VideoItem, mood: String) {
        val trimmed = mood.trim()
        playbackController.updateVideoMetadataByUri(video.contentUri, mood = trimmed)
        videoPlaybackController.updateVideoMetadata(video.contentUri, mood = trimmed)
        viewModelScope.launch {
            repository.setVideoMood(video.contentUri, trimmed)
        }
    }

    fun setVideoRating(video: VideoItem, rating: Int) {
        val clamped = rating.coerceIn(0, 5)
        playbackController.updateVideoMetadataByUri(video.contentUri, rating = clamped)
        videoPlaybackController.updateVideoMetadata(video.contentUri, rating = clamped)
        viewModelScope.launch {
            repository.setVideoRating(video.contentUri, clamped)
        }
    }

    private fun resolveVideoItemForSong(song: Song): VideoItem {
        return _rawVideos.value.firstOrNull {
            it.contentUri == song.contentUri ||
                (it.title == song.title && it.durationMs == song.durationMs && it.sizeBytes == song.sizeBytes)
        } ?: VideoItem(
            id = song.contentUri,
            contentUri = song.contentUri,
            title = song.title,
            durationMs = song.durationMs,
            width = 0,
            height = 0,
            sizeBytes = song.sizeBytes,
            mimeType = song.mimeType.ifBlank { "video/mp4" },
            folderName = song.folderName,
            dateAddedSec = song.dateAddedSec,
            isFavorite = song.isFavorite,
            rating = song.rating,
            mood = song.mood
        )
    }

    private fun findTracksByIds(ids: Set<Long>): List<Song> {
        if (ids.isEmpty()) return emptyList()
        val byId = HashMap<Long, Song>()
        rawSongs.value.forEach { if (it.id in ids) byId[it.id] = it }
        librarySongs.value.forEach { if (it.id in ids) byId.putIfAbsent(it.id, it) }
        playbackState.value.queue.forEach { if (it.id in ids) byId.putIfAbsent(it.id, it) }
        return byId.values.toList()
    }

    fun toggleFavorite(songId: Long) {
        val videoSong = (librarySongs.value + playbackState.value.queue)
            .firstOrNull { it.id == songId && it.isVideoTrack() }
        if (videoSong != null) {
            toggleVideoFavorite(resolveVideoItemForSong(videoSong))
            return
        }
        val currentlyFav = songId in favoriteSongIds.value ||
            playbackState.value.currentSong?.takeIf { it.id == songId }?.isFavorite == true ||
            rawSongs.value.firstOrNull { it.id == songId }?.isFavorite == true
        val targetFav = !currentlyFav
        playbackController.updateSongFavoriteInQueue(songId, targetFav)
        viewModelScope.launch {
            repository.setFavorite(songId, targetFav)
            MikaMusicWidgetProvider.requestWidgetUpdate(app)
        }
    }

    fun setSongMood(songId: Long, mood: String) {
        val trimmed = mood.trim()
        val videoSong = (librarySongs.value + playbackState.value.queue)
            .firstOrNull { it.id == songId && it.isVideoTrack() }
        if (videoSong != null) {
            setVideoMood(resolveVideoItemForSong(videoSong), trimmed)
            return
        }
        playbackController.updateSongsMoodRatingInQueue(setOf(songId), mood = trimmed)
        viewModelScope.launch {
            repository.setSongMood(songId, trimmed)
        }
    }

    fun setSongRating(songId: Long, rating: Int) {
        val clamped = rating.coerceIn(0, 5)
        val videoSong = (librarySongs.value + playbackState.value.queue)
            .firstOrNull { it.id == songId && it.isVideoTrack() }
        if (videoSong != null) {
            setVideoRating(resolveVideoItemForSong(videoSong), clamped)
            return
        }
        playbackController.updateSongsMoodRatingInQueue(setOf(songId), rating = clamped)
        viewModelScope.launch {
            repository.setSongRating(songId, clamped)
        }
    }

    fun bulkSetMood(mood: String) {
        val ids = _selectedSongIds.value
        if (ids.isEmpty()) return
        val trimmed = mood.trim()
        val matched = findTracksByIds(ids)
        val (videoTracks, audioTracks) = matched.partition { it.isVideoTrack() }
        val audioIds = if (matched.isNotEmpty()) audioTracks.map { it.id } else ids.filter { it > 0L }
        playbackController.updateSongsMoodRatingInQueue(ids, mood = trimmed)
        videoTracks.forEach { vSong ->
            videoPlaybackController.updateVideoMetadata(vSong.contentUri, mood = trimmed)
        }
        viewModelScope.launch {
            if (audioIds.isNotEmpty()) {
                repository.setSongMoodBulk(audioIds, trimmed)
            }
            videoTracks.forEach { vSong ->
                repository.setVideoMood(vSong.contentUri, trimmed)
            }
            clearSelection()
        }
    }

    fun bulkSetRating(rating: Int) {
        val ids = _selectedSongIds.value
        if (ids.isEmpty()) return
        val clamped = rating.coerceIn(0, 5)
        val matched = findTracksByIds(ids)
        val (videoTracks, audioTracks) = matched.partition { it.isVideoTrack() }
        val audioIds = if (matched.isNotEmpty()) audioTracks.map { it.id } else ids.filter { it > 0L }
        playbackController.updateSongsMoodRatingInQueue(ids, rating = clamped)
        videoTracks.forEach { vSong ->
            videoPlaybackController.updateVideoMetadata(vSong.contentUri, rating = clamped)
        }
        viewModelScope.launch {
            if (audioIds.isNotEmpty()) {
                repository.setSongRatingBulk(audioIds, clamped)
            }
            videoTracks.forEach { vSong ->
                repository.setVideoRating(vSong.contentUri, clamped)
            }
            clearSelection()
        }
    }

    fun setPlaybackSpeedAndPitch(speed: Float, pitch: Float) {
        playbackController.setPlaybackSpeedAndPitch(speed, pitch)
        videoPlaybackController.applyUnifiedSoundAndSpeed(
            soundControl = settings.value.soundControl,
            speedOverride = speed
        )
    }

    // Multi-selection actions
    fun toggleSongSelection(songId: Long) {
        val current = _selectedSongIds.value.toMutableSet()
        if (!current.add(songId)) {
            current.remove(songId)
        }
        _selectedSongIds.value = current
    }

    fun selectAllVisible(songs: List<Song>) {
        _selectedSongIds.value = songs.map { it.id }.toSet()
    }

    fun invertSelection(songs: List<Song>) {
        if (songs.isEmpty()) return
        val visibleIds = songs.map { it.id }.toSet()
        val current = _selectedSongIds.value
        _selectedSongIds.value = visibleIds.filterTo(LinkedHashSet()) { it !in current }
    }

    fun setSelectedSongIds(ids: Set<Long>) {
        _selectedSongIds.value = ids
    }

    fun clearSelection() {
        _selectedSongIds.value = emptySet()
    }

    fun bulkAddToQueue() {
        val ids = _selectedSongIds.value
        val combined = (librarySongs.value + sortedSongs.value).distinctBy { it.id }
        val songs = combined.filter { it.id in ids }
        if (songs.isNotEmpty()) {
            addToQueue(songs)
        }
        clearSelection()
    }

    fun bulkFavorite(favorite: Boolean) {
        val ids = _selectedSongIds.value
        if (ids.isEmpty()) return
        val matched = findTracksByIds(ids)
        val (videoTracks, audioTracks) = matched.partition { it.isVideoTrack() }
        val audioIds = if (matched.isNotEmpty()) audioTracks.map { it.id } else ids.filter { it > 0L }
        playbackController.updateSongsFavoriteInQueue(ids, favorite)
        videoTracks.forEach { vSong ->
            videoPlaybackController.updateVideoMetadata(vSong.contentUri, isFavorite = favorite)
        }
        viewModelScope.launch {
            if (audioIds.isNotEmpty()) {
                repository.setFavoritesBulk(audioIds, favorite)
            }
            if (videoTracks.isNotEmpty()) {
                repository.setVideosFavoriteBulk(videoTracks.map { it.contentUri }, favorite)
            }
            clearSelection()
        }
    }

    private fun isMediaStoreBacked(song: Song): Boolean =
        song.id > 0L && song.contentUri.startsWith("content://media/")

    fun requestMoveToTrash(songs: List<Song>) {
        if (songs.isEmpty()) return
        val (videoTracks, audioTracks) = songs.partition { it.isVideoTrack() }
        if (videoTracks.isNotEmpty()) {
            requestMoveVideosToTrash(videoTracks.map(::resolveVideoItemForSong))
            clearSelection()
        }
        if (audioTracks.isEmpty()) return
        val hasMediaStoreItems = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R &&
            audioTracks.any(::isMediaStoreBacked)
        if (hasMediaStoreItems) {
            _pendingSystemTrashRequest.value = SystemTrashRequest(songs = audioTracks, isTrash = true)
        } else {
            finalizeMoveToTrash(audioTracks)
        }
    }

    fun requestRestoreFromTrash(songs: List<Song>) {
        if (songs.isEmpty()) return
        val hasMediaStoreItems = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R &&
            songs.any(::isMediaStoreBacked)
        if (hasMediaStoreItems) {
            _pendingSystemTrashRequest.value = SystemTrashRequest(songs = songs, isTrash = false)
        } else {
            finalizeRestoreFromTrash(songs)
        }
    }

    fun completeSystemTrashRequest(accepted: Boolean) {
        val req = _pendingSystemTrashRequest.value ?: return
        _pendingSystemTrashRequest.value = null
        if (!accepted) {
            _statusMessage.value = if (req.isTrash) "Delete cancelled" else "Restore cancelled"
            return
        }
        if (req.isTrash) {
            finalizeMoveToTrash(req.songs, trashedBySystemPrompt = true)
        } else {
            finalizeRestoreFromTrash(req.songs)
        }
    }

    fun finalizeMoveToTrash(songs: List<Song>, trashedBySystemPrompt: Boolean = false) {
        if (songs.isEmpty()) return
        val ids = songs.map { it.id }
        playbackController.removeSongsFromQueue(ids.toSet())
        val needsFileTrash = if (trashedBySystemPrompt && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            songs.filterNot(::isMediaStoreBacked)
        } else {
            songs
        }
        viewModelScope.launch {
            if (needsFileTrash.isNotEmpty()) {
                repository.moveAudioFilesToStorageTrash(needsFileTrash)
            }
            repository.moveSongsToTrash(ids)
            val label = if (songs.size == 1) {
                "Moved \"${songs.first().title}\" to Trash"
            } else {
                "Moved ${songs.size} tracks to Trash"
            }
            _statusMessage.value = label
            clearSelection()
            if (_duplicateGroups.value.isNotEmpty()) {
                scanDuplicates()
            }
        }
    }

    fun finalizeRestoreFromTrash(songs: List<Song>) {
        if (songs.isEmpty()) return
        val externalUris = _externalTrashedSongs.value.map { it.contentUri }.toSet()
        val (externalSongs, roomSongs) = songs.partition { it.contentUri in externalUris && it.id < 0L }
        viewModelScope.launch {
            val roomIds = roomSongs.map { it.id }
            if (roomIds.isNotEmpty()) {
                repository.restoreSongsFromTrash(roomIds)
            }
            if (externalSongs.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    externalSongs.forEach { MediaScanner.restoreExternalTrashedAudio(app, it) }
                }
            }
            runCatching { repository.scanLibrary() }
            refreshTrash()
            val label = if (songs.size == 1) {
                "Restored \"${songs.first().title}\" to Library"
            } else {
                "Restored ${songs.size} tracks to Library"
            }
            _statusMessage.value = label
        }
    }

    fun bulkMoveToTrash() {
        val ids = _selectedSongIds.value
        if (ids.isEmpty()) return
        val tracks = findTracksByIds(ids)
        if (tracks.isNotEmpty()) {
            requestMoveToTrash(tracks)
        } else {
            val audioIds = ids.filter { it > 0L }
            playbackController.removeSongsFromQueue(ids)
            viewModelScope.launch {
                if (audioIds.isNotEmpty()) {
                    repository.moveSongsToTrash(audioIds)
                }
                _statusMessage.value = if (ids.size == 1) "Deleted 1 track" else "Deleted ${ids.size} tracks"
                clearSelection()
            }
        }
    }

    fun moveSongToTrash(song: Song) {
        requestMoveToTrash(listOf(song))
    }

    /**
     * Moves tracks to device storage Trash (MediaStore.createTrashRequest on Android 11+,
     * real file move to private trash on API < 30 or non-MediaStore URIs) so deleted files
     * actually disappear from file managers and galleries.
     */
    fun softMoveSongsToTrash(songs: List<Song>) {
        if (songs.isEmpty()) return
        requestMoveToTrash(songs)
    }

    fun hideSongs(songIds: List<Long>) {
        if (songIds.isEmpty()) return
        playbackController.removeSongsFromQueue(songIds.toSet())
        viewModelScope.launch {
            repository.setHiddenBulk(songIds, true)
            clearSelection()
        }
    }

    fun unhideSongs(songIds: List<Long>) {
        if (songIds.isEmpty()) return
        viewModelScope.launch {
            repository.setHiddenBulk(songIds, false)
        }
    }

    fun restoreSongsFromTrash(songIds: List<Long>) {
        if (songIds.isEmpty()) return
        val songs = trashedSongs.value.filter { it.id in songIds }
        if (songs.isNotEmpty()) {
            requestRestoreFromTrash(songs)
        } else {
            viewModelScope.launch {
                repository.restoreSongsFromTrash(songIds)
                val label = if (songIds.size == 1) "Restored 1 track to Library" else "Restored ${songIds.size} tracks to Library"
                _statusMessage.value = label
            }
        }
    }

    fun restoreAllFromTrash() {
        val songs = trashedSongs.value
        if (songs.isEmpty()) return
        requestRestoreFromTrash(songs)
    }

    fun finalizePermanentDelete(songs: List<Song>, deletedBySystemPrompt: Boolean = false) {
        if (songs.isEmpty()) return
        val ids = songs.map { it.id }.toSet()
        playbackController.removeSongsFromQueue(ids)
        val externalUris = _externalTrashedSongs.value.map { it.contentUri }.toSet()
        val (externalSongs, roomSongs) = songs.partition { it.contentUri in externalUris && it.id < 0L }
        viewModelScope.launch {
            if (roomSongs.isNotEmpty()) {
                repository.permanentlyDeleteSongs(roomSongs, attemptDeviceFileDelete = !deletedBySystemPrompt)
            }
            if (externalSongs.isNotEmpty() && !deletedBySystemPrompt) {
                withContext(Dispatchers.IO) {
                    externalSongs.forEach { MediaScanner.deleteExternalTrashedAudio(app, it) }
                }
            }
            refreshTrash()
            _statusMessage.value = if (songs.size == 1) {
                "Deleted \"${songs.first().title}\""
            } else {
                "Deleted ${songs.size} tracks"
            }
            if (_duplicateGroups.value.isNotEmpty()) {
                scanDuplicates()
            }
        }
    }

    // Playlist actions
    fun createPlaylist(name: String, initialSongIds: List<Long> = emptyList()) {
        viewModelScope.launch {
            repository.createPlaylist(name, initialSongIds)
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
        }
    }

    fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>) {
        viewModelScope.launch {
            repository.addSongsToPlaylist(playlistId, songIds)
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, songId)
        }
    }

    fun reorderPlaylistSongs(playlistId: Long, orderedSongIds: List<Long>) {
        viewModelScope.launch {
            repository.reorderPlaylistSongs(playlistId, orderedSongIds)
        }
    }

    // Smart Playlist actions
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    fun observeSmartPlaylistLiveCount(draftFlow: kotlinx.coroutines.flow.Flow<SmartPlaylist>): kotlinx.coroutines.flow.Flow<Int> {
        return draftFlow
            .debounce(220L)
            .distinctUntilChanged()
            .flatMapLatest { repository.observeSmartPlaylistMatchCount(it) }
    }

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    fun observeSmartPlaylistPreview(draftFlow: kotlinx.coroutines.flow.Flow<SmartPlaylist>): kotlinx.coroutines.flow.Flow<SmartPlaylistPreview> {
        return draftFlow
            .debounce(200L)
            .distinctUntilChanged()
            .flatMapLatest { repository.observeSmartPlaylistPreview(it) }
    }

    fun saveSmartPlaylist(playlist: SmartPlaylist) {
        viewModelScope.launch {
            repository.saveSmartPlaylist(playlist)
        }
    }

    fun refreshSmartPlaylist(id: String) {
        viewModelScope.launch {
            val count = repository.refreshSmartPlaylist(id)
            _statusMessage.value = "Updated playlist ($count tracks)"
        }
    }

    fun deleteSmartPlaylist(id: String) {
        viewModelScope.launch {
            repository.deleteSmartPlaylist(id)
        }
    }

    fun duplicateSmartPlaylist(playlist: SmartPlaylist) {
        viewModelScope.launch {
            val taken = allPlaylistNamesLowercase.value
            val baseName = "${playlist.name.trim().ifBlank { "Smart Playlist" }} Copy"
            val uniqueName = if (baseName.lowercase() !in taken) {
                baseName
            } else {
                var idx = 2
                var candidate = "$baseName ($idx)"
                while (candidate.lowercase() in taken) {
                    idx++
                    candidate = "$baseName ($idx)"
                }
                candidate
            }
            val now = System.currentTimeMillis()
            val copy = playlist.copy(
                id = newSmartId(),
                name = uniqueName,
                createdAt = now,
                updatedAt = now,
                lastPlayedAt = 0L
            )
            repository.saveSmartPlaylist(copy)
        }
    }

    fun playSmartPlaylist(item: SmartPlaylistWithSongs, shuffle: Boolean = false, startIndex: Int = 0) {
        val songs = item.songs
        if (songs.isEmpty()) return
        viewModelScope.launch {
            repository.markSmartPlaylistPlayed(item.smartPlaylist.id)
            repository.settingsDataStore.updateLastPlayedPlaylistKey("smart_${item.smartPlaylist.id}")
        }
        if (shuffle) {
            playAll(songs, shuffle = true)
        } else {
            val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
            playSong(songs[safeIndex], queueContext = songs)
        }
    }

    // Folder browsing
    fun navigateToFolder(path: String?) {
        _currentFolderPath.value = path
    }

    fun navigateFolderUp(): Boolean {
        val cur = _currentFolderPath.value ?: return false
        if (!settings.value.enableFoldersHierarchy) {
            _currentFolderPath.value = null
            return true
        }
        val parent = File(cur).parent
        val hasParentAudio = parent != null && rawSongs.value.any {
            it.folderPath == parent || it.folderPath.startsWith("$parent/")
        }
        _currentFolderPath.value = if (hasParentAudio && parent != "/") parent else null
        return true
    }

    fun updateFolderSort(field: SortField, direction: SortDirection) {
        _folderSortField.value = field
        _folderSortDirection.value = direction
    }

    // Search
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun commitSearchQuery(query: String) {
        viewModelScope.launch {
            repository.saveSearchQuery(query)
        }
    }

    fun removeSearchHistoryItem(query: String) {
        viewModelScope.launch {
            repository.removeSearchQuery(query)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
        }
    }

    // Appearance & Settings
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.settingsDataStore.updateThemeMode(mode) }
    }

    fun setAccentColor(id: String) {
        viewModelScope.launch { repository.settingsDataStore.updateAccentColor(id) }
    }

    fun setCustomAccentColor(argb: Long) {
        viewModelScope.launch { repository.settingsDataStore.updateCustomAccentColor(argb) }
    }

    fun setCustomDarkAccentColor(argb: Long) {
        viewModelScope.launch { repository.settingsDataStore.updateCustomDarkAccentColor(argb) }
    }

    fun setAutoColoring(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateAutoColoring(enabled) }
    }

    fun setPickColorsFromWallpaper(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updatePickColorsFromWallpaper(enabled) }
    }

    fun setForceMiniPlayerTrackColors(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateForceMiniPlayerTrackColors(enabled) }
    }

    fun setUsePitchBlack(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateUsePitchBlack(enabled) }
    }

    fun setPartyModeEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updatePartyMode(enabled = enabled) }
    }

    fun setPartyModeEdgeColorsSwitching(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updatePartyMode(edgeColorsSwitching = enabled) }
    }

    fun setPartyModePulseEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updatePartyModePulseEnabled(enabled) }
    }

    fun setPartyModeColorPreset(preset: PartyModeColorPreset) {
        viewModelScope.launch { repository.settingsDataStore.updatePartyModeColorPreset(preset) }
    }

    fun setPartyModeThicknessDp(thicknessDp: Float) {
        viewModelScope.launch { repository.settingsDataStore.updatePartyModeThicknessDp(thicknessDp) }
    }

    fun setPartyModeRotationEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updatePartyModeRotationEnabled(enabled) }
    }

    fun setPartyModeRotationSpeed(speed: Float) {
        viewModelScope.launch { repository.settingsDataStore.updatePartyModeRotationSpeed(speed) }
    }

    fun setFloatingMiniPlayerEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateFloatingMiniPlayerEnabled(enabled) }
    }

    fun setResumeUiEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateResumeUiEnabled(enabled) }
    }

    fun setGradientStyle(style: GradientStyle) {
        viewModelScope.launch { repository.settingsDataStore.updateGradientStyle(style) }
    }

    fun setGradientTargets(miniPlayer: Boolean, fullPlayer: Boolean, surfaces: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateGradientTargets(miniPlayer, fullPlayer, surfaces)
        }
    }

    fun setLyricsCustomizationConfig(config: LyricsCustomizationConfig) {
        viewModelScope.launch {
            repository.settingsDataStore.updateLyricsConfig(config)
        }
    }

    fun setAppBackgroundWallpaper(wallpaper: AppBackgroundWallpaper) {
        viewModelScope.launch {
            repository.settingsDataStore.updateAppBackgroundWallpaper(wallpaper)
        }
    }

    fun setAppBackgroundApplyTarget(target: BackgroundApplyTarget) {
        viewModelScope.launch {
            repository.settingsDataStore.updateAppBackgroundApplyTarget(target)
        }
    }

    fun setAppBackgroundBlurEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateAppBackgroundBlurEnabled(enabled)
        }
    }

    fun setAppBackgroundBlurIntensity(intensity: Float) {
        viewModelScope.launch {
            repository.settingsDataStore.updateAppBackgroundBlurIntensity(intensity)
        }
    }

    fun setAppBackgroundAnimated(animated: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateAppBackgroundAnimated(animated)
        }
    }

    fun setAppBackgroundAnimationSpeed(speed: Float) {
        viewModelScope.launch {
            repository.settingsDataStore.updateAppBackgroundAnimationSpeed(speed)
        }
    }

    fun updateUserProfile(name: String, bio: String, avatarUri: String) {
        viewModelScope.launch {
            repository.settingsDataStore.updateUserProfile(name, bio, avatarUri)
        }
    }

    fun setSort(field: SortField, direction: SortDirection) {
        viewModelScope.launch { repository.settingsDataStore.updateSort(field, direction) }
    }

    fun setPlaylistSort(field: PlaylistSortField, direction: SortDirection) {
        viewModelScope.launch { repository.settingsDataStore.updatePlaylistSort(field, direction) }
    }

    fun setFolderListSort(field: FolderSortField, direction: SortDirection) {
        viewModelScope.launch { repository.settingsDataStore.updateFolderListSort(field, direction) }
    }

    fun setAlbumSort(field: AlbumSortField, direction: SortDirection) {
        viewModelScope.launch { repository.settingsDataStore.updateAlbumSort(field, direction) }
    }

    fun setArtistSort(field: ArtistSortField, direction: SortDirection) {
        viewModelScope.launch { repository.settingsDataStore.updateArtistSort(field, direction) }
    }

    fun setGenreSort(field: GenreSortField, direction: SortDirection) {
        _genreSortField.value = field
        _genreSortDirection.value = direction
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateGapless(enabled) }
    }

    fun setCrossfade(seconds: Int) {
        viewModelScope.launch { repository.settingsDataStore.updateCrossfade(seconds) }
    }

    fun setSkipInterval(seconds: Int) {
        viewModelScope.launch { repository.settingsDataStore.updateSkipInterval(seconds) }
    }

    fun setRememberLastPosition(remember: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateRememberLastPosition(remember) }
    }

    fun setShowBottomNavBar(show: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateShowBottomNavBar(show) }
    }

    fun setLibraryFabAction(action: LibraryFabAction) {
        viewModelScope.launch { repository.settingsDataStore.updateLibraryFabAction(action) }
    }

    fun togglePipContentMode(mode: PipContentMode) {
        val current = settings.value.enabledPipModes
        val next = if (mode in current) current - mode else current + mode
        viewModelScope.launch { repository.settingsDataStore.updateEnabledPipModes(next) }
    }

    fun setBottomNavMode(mode: BottomNavMode) {
        viewModelScope.launch { repository.settingsDataStore.updateBottomNavMode(mode) }
    }

    fun setHideTopLibraryTabs(hide: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateHideTopLibraryTabs(hide) }
    }

    fun setBottomNavStyle(style: BottomNavStyle) {
        viewModelScope.launch { repository.settingsDataStore.updateBottomNavStyle(style) }
    }

    fun setNavBarPosition(position: NavBarPosition) {
        viewModelScope.launch { repository.settingsDataStore.updateNavBarPosition(position) }
    }

    fun moveBottomNavDest(dest: BottomNavDest, delta: Int) {
        val current = settings.value.bottomNavOrder.toMutableList()
        val idx = current.indexOf(dest)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, current.lastIndex)
        if (target == idx) return
        val item = current.removeAt(idx)
        current.add(target, item)
        viewModelScope.launch { repository.settingsDataStore.updateBottomNavOrder(current) }
    }

    fun reorderBottomNavDest(ordered: List<BottomNavDest>) {
        viewModelScope.launch { repository.settingsDataStore.updateBottomNavOrder(ordered) }
    }

    fun toggleBottomNavDestHidden(dest: BottomNavDest) {
        val current = settings.value.hiddenBottomNavItems
        val next = if (dest in current) {
            val visibleNow = BottomNavDest.entries.count { it !in current }
            if (visibleNow >= dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS) {
                _statusMessage.value = "You can show up to ${dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS} tabs in the bottom bar"
                return
            }
            current - dest
        } else {
            val visibleAfter = BottomNavDest.entries.count { it !in current && it != dest }
            if (visibleAfter < 1) {
                _statusMessage.value = "Keep at least one navigation tab"
                return
            }
            current + dest
        }
        viewModelScope.launch { repository.settingsDataStore.updateHiddenBottomNavItems(next) }
    }

    fun setAutoScan(audio: Boolean? = null, video: Boolean? = null) {
        viewModelScope.launch {
            repository.settingsDataStore.updateAutoScan(audio, video)
            if (audio == true) {
                rescanLibrary()
                refreshDeviceFolders()
            }
            if (video == true) {
                refreshVideos()
            }
        }
    }

    fun setVideoGridView(grid: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateVideoGridView(grid) }
    }

    fun setVideoViewMode(mode: String) {
        viewModelScope.launch { repository.settingsDataStore.updateVideoViewMode(mode) }
    }

    fun setRememberVideoPosition(remember: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateRememberVideoPosition(remember) }
    }

    fun setAutoRotateVideo(autoRotate: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateAutoRotateVideo(autoRotate) }
    }

    fun setDefaultVideoSpeed(speed: Float) {
        viewModelScope.launch { repository.settingsDataStore.updateDefaultVideoSpeed(speed) }
    }

    fun setVideoSeekStepSec(seconds: Int) {
        viewModelScope.launch { repository.settingsDataStore.updateVideoSeekStepSec(seconds) }
    }

    fun setAutoPlayOnNextPrevious(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateAutoPlayOnNextPrevious(enabled) }
    }

    fun setVideoDoubleTapToSeek(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateVideoDoubleTapToSeek(enabled) }
    }

    fun setVideoLongPress2xSpeed(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateVideoLongPress2xSpeed(enabled) }
    }

    fun setVideoDoubleTapToPause(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateVideoDoubleTapToPause(enabled) }
    }

    fun setVideoHorizontalSwipeSeek(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateVideoHorizontalSwipeSeek(enabled) }
    }

    fun setVideoRightSwipeVolume(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateVideoRightSwipeVolume(enabled) }
    }

    fun setVideoLeftSwipeBrightness(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateVideoLeftSwipeBrightness(enabled) }
    }

    fun setAutoPlayNextVideo(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateAutoPlayNextVideo(enabled) }
    }

    fun setEnablePipOnMinimize(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateEnablePipOnMinimize(enabled) }
    }

    fun setVideoOrientationMode(mode: VideoOrientationMode) {
        viewModelScope.launch { repository.settingsDataStore.updateVideoOrientationMode(mode) }
    }

    fun setSoundControl(soundControl: SoundControlSettings, speedOverride: Float? = null) {
        _liveSoundControl.value = soundControl
        liveSoundControlSyncJob?.cancel()
        liveSoundControlSyncJob = viewModelScope.launch {
            delay(360L)
            _liveSoundControl.value = null
        }
        playbackController.setSoundControl(soundControl, speedOverride)
        videoPlaybackController.applyUnifiedSoundAndSpeed(
            soundControl = soundControl,
            speedOverride = speedOverride
        )
    }

    fun setSharedPlaybackSpeed(speed: Float) {
        val safe = speed.coerceIn(0.25f, 2.5f)
        val sc = activeSoundControl.value
        playbackController.setSoundControl(sc, safe)
        videoPlaybackController.applyUnifiedSoundAndSpeed(
            soundControl = sc,
            speedOverride = safe
        )
    }

    fun setAllowSimultaneousPlayback(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateAllowSimultaneousPlayback(enabled) }
    }

    fun setKillPlayerOnDismiss(mode: KillPlayerOnDismissMode) {
        viewModelScope.launch { repository.settingsDataStore.updateKillPlayerOnDismiss(mode) }
    }

    fun setOnNotificationTap(action: NotificationTapAction) {
        viewModelScope.launch { repository.settingsDataStore.updateOnNotificationTap(action) }
    }

    fun setDismissibleMiniplayer(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateDismissibleMiniplayer(enabled) }
    }

    fun setAutoKillIdleMinutes(minutes: Int) {
        viewModelScope.launch { repository.settingsDataStore.updateAutoKillIdleMinutes(minutes) }
    }

    fun dismissMiniPlayer() {
        playbackController.stopAndDismissFromMiniplayer()
    }

    fun dismissLocalVideoMiniPlayer() {
        videoPlaybackController.stopAndDismiss()
    }

    fun setShowLyricsBadges(show: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateShowLyricsBadges(show) }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch { repository.settingsDataStore.updateFontScale(scale) }
    }

    fun setGeneralFont(font: MikaFontOption) {
        viewModelScope.launch { repository.settingsDataStore.updateGeneralFont(font) }
    }

    fun setHeadingFont(font: MikaFontOption) {
        viewModelScope.launch { repository.settingsDataStore.updateHeadingFont(font) }
    }

    fun setSongTileStyle(style: SongTileStyle) {
        viewModelScope.launch { repository.settingsDataStore.updateSongTileStyle(style) }
    }

    fun setAppIconScale(scale: Float) {
        viewModelScope.launch { repository.settingsDataStore.updateAppIconScale(scale) }
    }

    fun setCornerRadiusDp(radiusDp: Int) {
        viewModelScope.launch { repository.settingsDataStore.updateCornerRadiusDp(radiusDp) }
    }

    fun setSeekBarStyle(style: dev.sagor.mika.model.SeekBarStyle) {
        viewModelScope.launch { repository.settingsDataStore.updateSeekBarStyle(style) }
    }

    fun setShowActualWaveformSeekbar(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateShowActualWaveformSeekbar(enabled) }
    }

    fun setShowLiveWaveformSeekbar(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateShowLiveWaveformSeekbar(enabled) }
    }

    fun setPlaybackIconStyle(style: PlaybackIconStyle) {
        viewModelScope.launch { repository.settingsDataStore.updatePlaybackIconStyle(style) }
    }

    fun setColorTargets(onApp: Boolean? = null, onPlayer: Boolean? = null) {
        viewModelScope.launch { repository.settingsDataStore.updateColorTargets(onApp, onPlayer) }
    }

    fun setAppIconPreset(preset: AppIconPreset) {
        viewModelScope.launch {
            AppIconManager.applyLauncherPreset(app, preset)
            repository.settingsDataStore.updateAppIconPreset(preset)
        }
    }

    fun toggleTabEnabled(tab: MainTab) {
        val current = settings.value.enabledTabs
        val next = if (tab in current) {
            if (current.size <= 1) return
            current - tab
        } else {
            current + tab
        }
        viewModelScope.launch { repository.settingsDataStore.updateEnabledTabs(next) }
    }

    fun moveEnabledTab(tab: MainTab, delta: Int) {
        val current = settings.value.enabledTabs.toMutableList()
        val idx = current.indexOf(tab)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, current.lastIndex)
        if (target == idx) return
        val item = current.removeAt(idx)
        current.add(target, item)
        viewModelScope.launch { repository.settingsDataStore.updateEnabledTabs(current) }
    }

    fun reorderEnabledTabs(ordered: List<MainTab>) {
        viewModelScope.launch { repository.settingsDataStore.updateEnabledTabs(ordered) }
    }

    fun setDefaultTab(tab: MainTab) {
        if (tab !in settings.value.enabledTabs) return
        viewModelScope.launch { repository.settingsDataStore.updateDefaultTab(tab) }
    }

    fun setTabActions(tapAction: TabTapAction? = null, longPressAction: TabLongPressAction? = null) {
        viewModelScope.launch { repository.settingsDataStore.updateTabActions(tapAction, longPressAction) }
    }

    fun updateSongTagsAndArtwork(
        songIds: List<Long>,
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        genre: String? = null,
        year: Int? = null,
        trackNumber: Int? = null,
        artworkUri: Uri? = null,
        clearArtwork: Boolean = false,
        preserveDateModified: Boolean = false,
        mood: String? = null,
        rating: Int? = null,
        extraTags: dev.sagor.mika.media.AudioTagWriter.ExtendedTagMetadata? = null
    ) {
        if (songIds.isEmpty()) return
        viewModelScope.launch {
            val outcome = repository.updateSongTagsWithOutcome(
                songIds = songIds,
                title = title,
                artist = artist,
                album = album,
                genre = genre,
                year = year,
                trackNumber = trackNumber,
                artworkUri = artworkUri,
                clearArtwork = clearArtwork,
                preserveDateModified = preserveDateModified,
                extraTags = extraTags
            )
            val updated = outcome.updatedSongs
            if (updated.isNotEmpty()) {
                playbackController.refreshUpdatedSongs(updated)
                val currentId = playbackState.value.currentSong?.id
                if (currentId != null) {
                    val activeUpdated = updated.firstOrNull { it.id == currentId }
                    if (activeUpdated != null) {
                        launch(Dispatchers.Default) {
                            val bundle = ArtworkManager.extractArtworkColorBundle(app, activeUpdated)
                            _currentArtworkColors.value = bundle?.deepPair
                            _currentBrightArtworkColors.value = bundle?.brightPair
                        }
                    }
                }
            }
            if (mood != null) {
                songIds.forEach { setSongMood(it, mood) }
            }
            if (rating != null) {
                songIds.forEach { setSongRating(it, rating) }
            }

            if (outcome.permissionNeededUris.isNotEmpty()) {
                _pendingTagWriteRequest.value = PendingTagWriteRequest(
                    songIds = songIds,
                    title = title,
                    artist = artist,
                    album = album,
                    genre = genre,
                    year = year,
                    trackNumber = trackNumber,
                    artworkUri = artworkUri,
                    clearArtwork = clearArtwork,
                    preserveDateModified = preserveDateModified,
                    mood = mood,
                    rating = rating,
                    uris = outcome.permissionNeededUris,
                    recoverable = outcome.firstRecoverable,
                    extraTags = extraTags
                )
                return@launch
            }

            _statusMessage.value = when {
                outcome.succeededCount > 0 && outcome.primaryErrorMessage == null -> {
                    if (songIds.size == 1) {
                        "Updated tags & cover for \"${updated.firstOrNull()?.title ?: "track"}\""
                    } else {
                        "Updated ${outcome.succeededCount} tracks"
                    }
                }
                outcome.primaryErrorMessage != null -> outcome.primaryErrorMessage
                else -> dev.sagor.mika.media.AudioTagWriter.MSG_WRITE_FAILED
            }
            if (outcome.succeededCount > 0) {
                clearSelection()
            }
        }
    }

    fun updateVideoTagsAndArtwork(
        videoUris: List<String>,
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        genre: String? = null,
        year: Int? = null,
        trackNumber: Int? = null,
        artworkUri: Uri? = null,
        clearArtwork: Boolean = false,
        preserveDateModified: Boolean = false,
        mood: String? = null,
        rating: Int? = null,
        extraTags: dev.sagor.mika.media.AudioTagWriter.ExtendedTagMetadata? = null
    ) {
        if (videoUris.isEmpty()) return
        viewModelScope.launch {
            val outcome = repository.updateVideoTagsWithOutcome(
                videoUris = videoUris,
                title = title,
                artist = artist,
                album = album,
                genre = genre,
                year = year,
                trackNumber = trackNumber,
                artworkUri = artworkUri,
                clearArtwork = clearArtwork,
                preserveDateModified = preserveDateModified,
                extraTags = extraTags
            )
            if (mood != null) {
                val trimmed = mood.trim()
                videoUris.forEach { uri ->
                    playbackController.updateVideoMetadataByUri(uri, mood = trimmed)
                    videoPlaybackController.updateVideoMetadata(uri, mood = trimmed)
                    repository.setVideoMood(uri, trimmed)
                }
            }
            if (rating != null) {
                val clamped = rating.coerceIn(0, 5)
                videoUris.forEach { uri ->
                    playbackController.updateVideoMetadataByUri(uri, rating = clamped)
                    videoPlaybackController.updateVideoMetadata(uri, rating = clamped)
                    repository.setVideoRating(uri, clamped)
                }
            }

            if (outcome.permissionNeededUris.isNotEmpty()) {
                _pendingTagWriteRequest.value = PendingTagWriteRequest(
                    songIds = emptyList(),
                    title = title,
                    artist = artist,
                    album = album,
                    genre = genre,
                    year = year,
                    trackNumber = trackNumber,
                    artworkUri = artworkUri,
                    clearArtwork = clearArtwork,
                    preserveDateModified = preserveDateModified,
                    mood = mood,
                    rating = rating,
                    uris = outcome.permissionNeededUris,
                    recoverable = outcome.firstRecoverable,
                    videoUris = videoUris,
                    extraTags = extraTags
                )
                return@launch
            }

            val updated = outcome.updatedVideos
            _statusMessage.value = when {
                outcome.succeededCount > 0 && outcome.primaryErrorMessage == null -> {
                    if (videoUris.size == 1) {
                        "Updated tags for \"${updated.firstOrNull()?.title ?: "video"}\""
                    } else {
                        "Updated ${outcome.succeededCount} videos"
                    }
                }
                outcome.primaryErrorMessage != null -> outcome.primaryErrorMessage
                else -> dev.sagor.mika.media.AudioTagWriter.MSG_WRITE_FAILED
            }
        }
    }

    fun completePendingTagWriteRequest(granted: Boolean) {
        val pending = _pendingTagWriteRequest.value ?: return
        _pendingTagWriteRequest.value = null
        if (!granted) {
            _statusMessage.value = dev.sagor.mika.media.AudioTagWriter.MSG_PERMISSION_DENIED
            return
        }
        if (pending.videoUris.isNotEmpty()) {
            updateVideoTagsAndArtwork(
                videoUris = pending.videoUris,
                title = pending.title,
                artist = pending.artist,
                album = pending.album,
                genre = pending.genre,
                year = pending.year,
                trackNumber = pending.trackNumber,
                artworkUri = pending.artworkUri,
                clearArtwork = pending.clearArtwork,
                preserveDateModified = pending.preserveDateModified,
                mood = pending.mood,
                rating = pending.rating,
                extraTags = pending.extraTags
            )
            return
        }
        updateSongTagsAndArtwork(
            songIds = pending.songIds,
            title = pending.title,
            artist = pending.artist,
            album = pending.album,
            genre = pending.genre,
            year = pending.year,
            trackNumber = pending.trackNumber,
            artworkUri = pending.artworkUri,
            clearArtwork = pending.clearArtwork,
            preserveDateModified = pending.preserveDateModified,
            mood = pending.mood,
            rating = pending.rating,
            extraTags = pending.extraTags
        )
    }

    fun dismissLegacyCustomCoversPrompt() {
        _legacyCustomCoversCount.value = 0
    }

    fun migrateLegacyCustomCovers() {
        _legacyCustomCoversCount.value = 0
        viewModelScope.launch {
            val result = dev.sagor.mika.media.LegacyCustomArtworkMigrator.migrateAll(
                context = app,
                dao = app.database.mikaDao()
            )
            if (result.succeededCount > 0) {
                _statusMessage.value = "Migrated ${result.succeededCount} cover(s) into song tags."
            }
            if (result.failedFiles.isNotEmpty()) {
                _legacyCustomCoversFailed.value = result.failedFiles
            } else if (result.succeededCount == 0) {
                _statusMessage.value = "No legacy covers could be migrated."
            }
        }
    }

    fun dismissLegacyCustomCoversFailed(deleteFiles: Boolean) {
        val files = _legacyCustomCoversFailed.value
        _legacyCustomCoversFailed.value = emptyList()
        if (deleteFiles && files.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                dev.sagor.mika.media.LegacyCustomArtworkMigrator.deleteFiles(files)
            }
        }
    }

    fun renameSongFile(song: Song, newBaseName: String) {
        viewModelScope.launch {
            when (val result = repository.renameSongFile(song, newBaseName)) {
                is MusicRepository.RenameTrackResult.Renamed -> {
                    playbackController.refreshUpdatedSongs(listOf(result.song))
                    _statusMessage.value = "Renamed file cleanly"
                }
                is MusicRepository.RenameTrackResult.NeedsWritePermission -> {
                    _pendingSystemWriteRequest.value = result
                }
                is MusicRepository.RenameTrackResult.Failure -> {
                    _statusMessage.value = result.message
                }
            }
        }
    }

    fun completePendingFileRename(granted: Boolean) {
        val req = _pendingSystemWriteRequest.value ?: return
        _pendingSystemWriteRequest.value = null
        if (!granted) {
            _statusMessage.value = "File rename cancelled"
            return
        }
        viewModelScope.launch {
            when (val retry = repository.renameSongFile(req.song, req.newBaseName)) {
                is MusicRepository.RenameTrackResult.Renamed -> {
                    playbackController.refreshUpdatedSongs(listOf(retry.song))
                    _statusMessage.value = "Renamed file cleanly"
                }
                is MusicRepository.RenameTrackResult.NeedsWritePermission -> {
                    _statusMessage.value = "Permission required to rename file"
                }
                is MusicRepository.RenameTrackResult.Failure -> {
                    _statusMessage.value = retry.message
                }
            }
        }
    }

    fun toggleExcludedFolder(folderPath: String) {
        val current = settings.value.excludedFolders.toMutableSet()
        if (!current.add(folderPath)) {
            current.remove(folderPath)
        }
        viewModelScope.launch {
            repository.settingsDataStore.updateExcludedFolders(current)
            scheduleDebouncedRescan()
            refreshVideos(deepScan = false)
        }
    }

    fun clearExcludedFolders() {
        viewModelScope.launch {
            repository.settingsDataStore.updateExcludedFolders(emptySet())
            scheduleDebouncedRescan()
            refreshVideos(deepScan = false)
        }
    }

    fun togglePinPlaylist(key: String) {
        val current = settings.value.pinnedPlaylistKeys.toMutableSet()
        if (!current.add(key)) {
            current.remove(key)
        }
        viewModelScope.launch {
            repository.settingsDataStore.updatePinnedPlaylistKeys(current)
        }
    }

    fun setMinDurationSec(seconds: Int) {
        viewModelScope.launch {
            repository.settingsDataStore.updateMinDurationSec(seconds)
            scheduleDebouncedRescan()
        }
    }

    fun setMinFileSizeKb(kb: Int) {
        viewModelScope.launch {
            repository.settingsDataStore.updateMinFileSizeKb(kb)
            scheduleDebouncedRescan()
        }
    }

    fun setObeyNoMedia(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateObeyNoMedia(enabled)
            scheduleDebouncedRescan()
            refreshVideos()
        }
    }

    fun setAutoScanOnStartup(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateAutoScanOnStartup(enabled) }
    }

    fun updateExtensionBlacklist(extensions: Set<String>) {
        viewModelScope.launch {
            repository.settingsDataStore.updateExtensionBlacklist(extensions)
            scheduleDebouncedRescan()
            refreshVideos()
        }
    }

    fun setExtensionBlacklistEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateExtensionBlacklistEnabled(enabled)
            scheduleDebouncedRescan()
            refreshVideos()
        }
    }

    fun setGroupArtworkByAlbum(enabled: Boolean) {
        ArtworkManager.groupByAlbumEnabled = enabled && !settings.value.showActualArtworkInLists
        runCatching { app.imageLoader.memoryCache?.clear() }
        viewModelScope.launch {
            repository.settingsDataStore.updateGroupArtworkByAlbum(enabled)
        }
    }

    fun setEnableArtworkCache(enabled: Boolean) {
        ArtworkManager.artworkCacheEnabled = enabled
        viewModelScope.launch {
            repository.settingsDataStore.updateEnableArtworkCache(enabled)
        }
    }

    fun setUniqueArtworkHash(enabled: Boolean) {
        ArtworkManager.uniqueArtworkHashEnabled = enabled
        viewModelScope.launch {
            repository.settingsDataStore.updateUniqueArtworkHash(enabled)
        }
    }

    fun setForceSquaredTrackThumbnail(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateForceSquaredTrackThumbnail(enabled) }
    }

    fun setTrackThumbnailSizeDp(sizeDp: Int) {
        viewModelScope.launch { repository.settingsDataStore.updateTrackThumbnailSizeDp(sizeDp) }
    }

    fun setTrackTileHeightDp(heightDp: Int) {
        viewModelScope.launch { repository.settingsDataStore.updateTrackTileHeightDp(heightDp) }
    }

    fun setSubpageHeaderStyles(
        album: SubpageHeaderStyle? = null,
        artist: SubpageHeaderStyle? = null,
        genre: SubpageHeaderStyle? = null,
        playlist: SubpageHeaderStyle? = null
    ) {
        viewModelScope.launch {
            repository.settingsDataStore.updateSubpageHeaderStyles(
                album = album,
                artist = artist,
                genre = genre,
                playlist = playlist
            )
        }
    }

    fun setShowActualArtworkRatio(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateShowActualArtworkRatio(enabled) }
    }

    fun setShowActualArtworkInLists(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateShowActualArtworkInLists(enabled) }
    }

    fun setShowLikeButtonInList(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateShowLikeButtonInList(enabled) }
    }

    fun setTrackSwipeEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateTrackSwipeEnabled(enabled) }
    }

    fun setTrackSwipeActions(left: TrackSwipeAction? = null, right: TrackSwipeAction? = null) {
        viewModelScope.launch { repository.settingsDataStore.updateTrackSwipeActions(left, right) }
    }

    fun setQueueSwipeActions(left: TrackSwipeAction? = null, right: TrackSwipeAction? = null) {
        viewModelScope.launch { repository.settingsDataStore.updateQueueSwipeActions(left, right) }
    }

    fun setLibraryTabStyle(style: LibraryTabStyle) {
        viewModelScope.launch { repository.settingsDataStore.updateLibraryTabStyle(style) }
    }

    fun setPlayingTrackHighlightStyle(style: PlayingTrackHighlightStyle) {
        viewModelScope.launch { repository.settingsDataStore.updatePlayingTrackHighlightStyle(style) }
    }

    fun toggleStatsSectionHidden(section: StatsSectionId) {
        val current = settings.value
        val nextHidden = if (section in current.hiddenStatsSections) {
            current.hiddenStatsSections - section
        } else {
            current.hiddenStatsSections + section
        }
        viewModelScope.launch {
            repository.settingsDataStore.updateStatsSectionLayout(current.statsSectionOrder, nextHidden)
        }
    }

    fun moveStatsSection(section: StatsSectionId, delta: Int) {
        val current = settings.value
        val order = (current.statsSectionOrder.distinct() + StatsSectionId.entries.filter { it !in current.statsSectionOrder }).toMutableList()
        val idx = order.indexOf(section)
        val target = (idx + delta).coerceIn(0, order.lastIndex)
        if (idx >= 0 && idx != target) {
            order.removeAt(idx)
            order.add(target, section)
            viewModelScope.launch {
                repository.settingsDataStore.updateStatsSectionLayout(order, current.hiddenStatsSections)
            }
        }
    }

    fun reorderStatsSections(newOrder: List<StatsSectionId>) {
        val current = settings.value
        val normalized = (newOrder.distinct() + StatsSectionId.entries.filter { it !in newOrder })
        viewModelScope.launch {
            repository.settingsDataStore.updateStatsSectionLayout(normalized, current.hiddenStatsSections)
        }
    }

    fun resetStatsSectionLayout() {
        viewModelScope.launch {
            repository.settingsDataStore.updateStatsSectionLayout(
                StatsSectionId.entries,
                dev.sagor.mika.model.defaultHiddenStatsSections
            )
        }
    }

    fun setSwipeToOpenDrawer(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateSwipeToOpenDrawer(enabled) }
    }

    fun scanDuplicates() {
        if (_isScanningDuplicates.value) return
        viewModelScope.launch {
            _isScanningDuplicates.value = true
            _duplicateGroups.value = withContext(Dispatchers.Default) {
                repository.findDuplicateGroups()
            }
            _isScanningDuplicates.value = false
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun deleteDuplicateSong(song: Song, permanent: Boolean = false) {
        requestMoveToTrash(listOf(song))
    }

    fun saveQueueAsPlaylist(name: String, songs: List<Song>) {
        val ids = songs.map { it.id }.distinct()
        if (ids.isEmpty()) {
            _statusMessage.value = "Queue is empty"
            return
        }
        val cleanName = name.trim().ifBlank { "Queue Playlist" }
        createPlaylist(cleanName, ids)
    }

    fun saveArtworkToMikaFolder(song: Song) {
        viewModelScope.launch {
            ArtworkManager.saveArtworkToMikaFolder(app, song)
                .onSuccess { savedPath ->
                    _statusMessage.value = "Artwork saved to $savedPath"
                }
                .onFailure {
                    _statusMessage.value = "Unable to save artwork"
                }
        }
    }

    suspend fun inspectArtworkDetails(song: Song): ArtworkDetails =
        ArtworkManager.inspectArtworkDetails(app, song)

    fun setFoldersHierarchy(enableHierarchy: Boolean, skipSingleSubfolder: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateFoldersHierarchy(enableHierarchy, skipSingleSubfolder)
            if (!enableHierarchy) {
                _currentFolderPath.value = null
            }
        }
    }

    fun togglePinnedFolder(folderKey: String) {
        val current = settings.value.pinnedFolders.toMutableSet()
        val pinnedNow = current.add(folderKey)
        if (!pinnedNow) {
            current.remove(folderKey)
        }
        viewModelScope.launch {
            repository.settingsDataStore.updatePinnedFolders(current)
            _statusMessage.value = if (pinnedNow) "Pinned folder to top" else "Unpinned folder"
        }
    }

    fun setShowStatisticsFeature(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateShowStatisticsFeature(enabled)
        }
    }

    fun setIncludeVideosInLibrary(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateIncludeVideosInLibrary(enabled)
            if (enabled && _rawVideos.value.isEmpty()) {
                refreshVideos()
            }
        }
    }

    fun setQueueSwipeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateQueueSwipeEnabled(enabled)
        }
    }

    fun copyOrMoveSongsToFolder(
        songs: List<Song>,
        target: MusicRepository.FolderTransferTarget,
        move: Boolean,
        subfolderName: String? = null,
        conflictPolicy: MusicRepository.TransferConflictPolicy = MusicRepository.TransferConflictPolicy.RENAME
    ) {
        if (songs.isEmpty()) return
        val (videoTracks, audioTracks) = songs.partition { it.isVideoTrack() }
        if (videoTracks.isNotEmpty()) {
            copyOrMoveVideosToFolder(
                videos = videoTracks.map(::resolveVideoItemForSong),
                target = target,
                move = move,
                subfolderName = subfolderName,
                conflictPolicy = conflictPolicy
            )
            clearSelection()
        }
        if (audioTracks.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            val result = try {
                repository.copyOrMoveSongsToFolder(
                    songs = audioTracks,
                    target = target,
                    move = move,
                    subfolderName = subfolderName,
                    conflictPolicy = conflictPolicy,
                    onProgress = { progress -> _transferProgress.value = progress }
                )
            } finally {
                _transferProgress.value = null
            }
            when (result) {
                is MusicRepository.TransferResult.Transferred -> {
                    if (result.moved && result.migratedSongPairs.isNotEmpty()) {
                        playbackController.replaceMovedSongs(result.migratedSongPairs)
                    } else if (result.moved && result.updatedSongs.isNotEmpty()) {
                        playbackController.refreshUpdatedSongs(result.updatedSongs)
                    }
                    runCatching { repository.scanLibrary() }
                    refreshDeviceFolders()
                    clearSelection()
                    if (result.moved && (result.pendingSystemDeleteUris.isNotEmpty() || result.pendingRecoverableItems.isNotEmpty() || result.pendingRecoverableSenders.isNotEmpty())) {
                        _pendingSystemTransferDeleteRequest.value = SystemTransferDeleteRequest(
                            mediaStoreUris = result.pendingSystemDeleteUris,
                            recoverableItems = result.pendingRecoverableItems,
                            recoverableSenders = result.pendingRecoverableSenders,
                            isVideo = false,
                            totalMovedCount = maxOf(result.succeeded, result.pendingSystemDeleteUris.size, result.pendingRecoverableItems.size)
                        )
                    }
                    val verb = if (result.moved) "Moved" else "Copied"
                    val details = buildList {
                        if (result.skipped > 0) add("${result.skipped} skipped")
                        if (result.failed > 0) add("${result.failed} failed")
                    }
                    val suffix = if (details.isNotEmpty()) " (${details.joinToString(", ")})" else ""
                    _statusMessage.value = when {
                        result.succeeded > 0 -> {
                            val baseMsg = if (result.succeeded == 1) {
                                "$verb 1 file to ${result.destinationLabel}"
                            } else {
                                "$verb ${result.succeeded} files to ${result.destinationLabel}"
                            }
                            "$baseMsg$suffix"
                        }
                        result.skipped > 0 -> "Skipped ${result.skipped} track(s) already in ${result.destinationLabel}"
                        else -> {
                            val action = if (result.moved) "move" else "copy"
                            "Couldn't $action files to ${result.destinationLabel} — pick a folder via 'Choose another device folder' if Android blocked direct access."
                        }
                    }
                }
                is MusicRepository.TransferResult.Failure -> {
                    _statusMessage.value = result.message
                }
            }
        }
    }

    fun setHideStatusBar(hide: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateHideStatusBar(hide)
        }
    }

    fun addIncludedFolderTreeUri(treeUri: Uri) {
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val current = settings.value.includedFolderUris + treeUri.toString()
        viewModelScope.launch {
            repository.settingsDataStore.updateIncludedFolderUris(current)
            runCatching { repository.scanLibrary() }
            if (settings.value.autoScanVideo) {
                refreshVideos(deepScan = true)
            }
        }
    }

    fun setDefaultBackupLocation(treeUri: Uri?) {
        viewModelScope.launch {
            if (treeUri == null) {
                repository.settingsDataStore.updateBackupLocation(
                    uri = "",
                    label = "Internal Storage/Mika Player/Backups"
                )
            } else {
                runCatching {
                    app.contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                }
                val docId = runCatching { android.provider.DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: ""
                val nicePath = if (docId.startsWith("primary:")) {
                    "/storage/emulated/0/" + docId.removePrefix("primary:").trim('/') + "/"
                } else {
                    treeUri.lastPathSegment?.replace(':', '/') ?: "Selected Backup Folder"
                }
                repository.settingsDataStore.updateBackupLocation(treeUri.toString(), nicePath)
            }
        }
    }

    fun setSkipSilence(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateSkipSilence(enabled) }
    }

    fun setCrossfadeEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateCrossfadeEnabled(enabled) }
    }

    fun setCrossfadeDurationMs(ms: Int) {
        viewModelScope.launch { repository.settingsDataStore.updateCrossfadeDurationMs(ms) }
    }

    fun setCrossfadeTriggerLastSec(sec: Int) {
        viewModelScope.launch { repository.settingsDataStore.updateCrossfadeTriggerLastSec(sec) }
    }

    fun setCrossfadeStyle(style: CrossfadeStyle) {
        viewModelScope.launch { repository.settingsDataStore.updateCrossfadeStyle(style) }
    }

    fun setPlayPauseFadeEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updatePlayPauseFadeEnabled(enabled) }
    }

    fun setPlayFadeDurationMs(ms: Int) {
        viewModelScope.launch { repository.settingsDataStore.updatePlayFadeDurationMs(ms) }
    }

    fun setPauseFadeDurationMs(ms: Int) {
        viewModelScope.launch { repository.settingsDataStore.updatePauseFadeDurationMs(ms) }
    }

    fun setJumpToFirstAfterQueue(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updateJumpToFirstAfterQueue(enabled) }
    }

    fun setPreviousButtonReplays(enabled: Boolean) {
        viewModelScope.launch { repository.settingsDataStore.updatePreviousButtonReplays(enabled) }
    }

    fun setRestorePositionMinDurationMin(minutes: Int) {
        viewModelScope.launch { repository.settingsDataStore.updateRestorePositionMinDurationMin(minutes) }
    }

    fun setVisualEffects(
        blur: Boolean? = null,
        glow: Boolean? = null,
        parallax: Boolean? = null,
        backgroundEffect: BackgroundEffect? = null
    ) {
        viewModelScope.launch {
            repository.settingsDataStore.updateVisualEffects(blur, glow, parallax, backgroundEffect)
        }
    }

    fun setShowHomeGreeting(enabled: Boolean) {
        viewModelScope.launch {
            val current = settings.value
            repository.settingsDataStore.updateHomeCustomization(
                showGreeting = enabled,
                order = current.homeSectionOrder,
                hidden = current.hiddenHomeSections
            )
        }
    }

    fun toggleHomeSectionHidden(section: HomeSectionId) {
        viewModelScope.launch {
            val current = settings.value
            val nextHidden = if (section in current.hiddenHomeSections) {
                current.hiddenHomeSections - section
            } else {
                current.hiddenHomeSections + section
            }
            repository.settingsDataStore.updateHomeCustomization(
                showGreeting = current.showHomeGreeting,
                order = current.homeSectionOrder,
                hidden = nextHidden
            )
        }
    }

    fun moveHomeSection(section: HomeSectionId, delta: Int) {
        viewModelScope.launch {
            val current = settings.value
            val order = (current.homeSectionOrder.distinct() + HomeSectionId.entries.filter { it !in current.homeSectionOrder }).toMutableList()
            val idx = order.indexOf(section)
            val target = (idx + delta).coerceIn(0, order.lastIndex)
            if (idx >= 0 && target != idx) {
                val moved = order.removeAt(idx)
                order.add(target, moved)
                repository.settingsDataStore.updateHomeCustomization(
                    showGreeting = current.showHomeGreeting,
                    order = order,
                    hidden = current.hiddenHomeSections
                )
            }
        }
    }

    fun reorderHomeSections(ordered: List<HomeSectionId>) {
        viewModelScope.launch {
            val current = settings.value
            val normalized = (ordered + HomeSectionId.entries).distinct()
            repository.settingsDataStore.updateHomeCustomization(
                showGreeting = current.showHomeGreeting,
                order = normalized,
                hidden = current.hiddenHomeSections
            )
        }
    }

    fun resetHomeSectionLayout() {
        viewModelScope.launch {
            repository.settingsDataStore.updateHomeCustomization(
                showGreeting = true,
                order = HomeSectionId.entries,
                hidden = emptySet()
            )
        }
    }

    fun setPlayerBackground(
        mode: PlayerBackgroundMode? = null,
        customUri: String? = null,
        vignette: Boolean? = null,
        animated: Boolean? = null,
        colorWhenExpanded: Boolean? = null,
        blurDp: Int? = null,
        dimAlpha: Float? = null,
        intensity: Float? = null
    ) {
        viewModelScope.launch {
            repository.settingsDataStore.updatePlayerBackground(
                mode = mode,
                customUri = customUri,
                vignette = vignette,
                animated = animated,
                colorWhenExpanded = colorWhenExpanded,
                blurDp = blurDp,
                dimAlpha = dimAlpha,
                intensity = intensity
            )
        }
    }

    fun setArtworkGestures(
        doubleTapToToggleLyrics: Boolean? = null,
        tapAction: ArtworkGestureAction? = null,
        longPressAction: ArtworkGestureAction? = null
    ) {
        viewModelScope.launch {
            repository.settingsDataStore.updateArtworkGestures(doubleTapToToggleLyrics, tapAction, longPressAction)
        }
    }

    fun resetArtworkGestures() {
        setArtworkGestures(
            doubleTapToToggleLyrics = true,
            tapAction = ArtworkGestureAction.ARTWORK_OPEN,
            longPressAction = ArtworkGestureAction.INFO
        )
    }

    fun setPlayerArtworkGestures(
        tapAction: ArtworkGestureAction? = null,
        doubleTapAction: ArtworkGestureAction? = null,
        longPressAction: ArtworkGestureAction? = null,
        swipeAction: ArtworkGestureAction? = null
    ) {
        viewModelScope.launch {
            repository.settingsDataStore.updatePlayerArtworkGestures(
                tapAction = tapAction,
                doubleTapAction = doubleTapAction,
                longPressAction = longPressAction,
                swipeAction = swipeAction
            )
        }
    }

    fun resetPlayerArtworkGestures() {
        setPlayerArtworkGestures(
            tapAction = ArtworkGestureAction.ARTWORK_OPEN,
            doubleTapAction = ArtworkGestureAction.OPEN_LYRICS,
            longPressAction = ArtworkGestureAction.INFO,
            swipeAction = ArtworkGestureAction.SWITCH_TRACK
        )
    }

    fun setListArtworkGestures(
        tapAction: ArtworkGestureAction? = null,
        doubleTapAction: ArtworkGestureAction? = null,
        longPressAction: ArtworkGestureAction? = null,
        swipeAction: ArtworkGestureAction? = null
    ) {
        viewModelScope.launch {
            repository.settingsDataStore.updateListArtworkGestures(
                tapAction = tapAction,
                doubleTapAction = doubleTapAction,
                longPressAction = longPressAction,
                swipeAction = swipeAction
            )
        }
    }

    fun resetListArtworkGestures() {
        setListArtworkGestures(
            tapAction = ArtworkGestureAction.NONE,
            doubleTapAction = ArtworkGestureAction.NONE,
            longPressAction = ArtworkGestureAction.ARTWORK_OPEN,
            swipeAction = ArtworkGestureAction.NONE
        )
    }

    fun setAsRingtone(
        song: Song,
        ringtoneType: Int = android.media.RingtoneManager.TYPE_RINGTONE,
        onNeedWritePermission: () -> Unit
    ) {
        if (song.isVideoTrack()) {
            _statusMessage.value = "Video files cannot be set as a system sound"
            return
        }
        val canWrite = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            runCatching { android.provider.Settings.System.canWrite(app) }.getOrDefault(false)
        } else true
        if (!canWrite) {
            onNeedWritePermission()
            return
        }
        val typeLabel = when (ringtoneType) {
            android.media.RingtoneManager.TYPE_NOTIFICATION -> "notification sound"
            android.media.RingtoneManager.TYPE_ALARM -> "alarm tone"
            else -> "ringtone"
        }
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val parsed = runCatching { Uri.parse(song.contentUri) }.getOrNull()
                val ringtoneUri = if (parsed != null && parsed.scheme == "content") {
                    parsed
                } else {
                    val resolved = app.contentResolver.query(
                        android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        arrayOf(android.provider.MediaStore.Audio.Media._ID),
                        "${android.provider.MediaStore.Audio.Media.DATA}=?",
                        arrayOf(song.filePath),
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val id = cursor.getLong(0)
                            android.content.ContentUris.withAppendedId(
                                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                                id
                            )
                        } else null
                    }
                    resolved ?: parsed ?: error("Audio URI unavailable")
                }
                android.media.RingtoneManager.setActualDefaultRingtoneUri(
                    app,
                    ringtoneType,
                    ringtoneUri
                )
            }
            withContext(Dispatchers.Main) {
                if (result.isSuccess) {
                    _statusMessage.value = "Set \"${song.title}\" as $typeLabel"
                } else {
                    _statusMessage.value = "Could not set $typeLabel on this device"
                }
            }
        }
    }

    suspend fun getExistingFileNamesInFolder(song: Song): Set<String> {
        return repository.getExistingFileNamesInFolder(song)
    }

    fun clearSongData(
        song: Song,
        clearArtworkCache: Boolean,
        clearPlayHistory: Boolean,
        clearListenCount: Boolean,
        clearTagsCache: Boolean,
        onUpdated: ((Song) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val updated = repository.clearSongData(
                songId = song.id,
                clearArtworkCache = clearArtworkCache,
                clearPlayHistory = clearPlayHistory,
                clearListenCount = clearListenCount,
                clearTagsCache = clearTagsCache
            )
            if (updated != null) {
                playbackController.refreshUpdatedSongs(listOf(updated))
                if (playbackState.value.currentSong?.id == updated.id && clearArtworkCache) {
                    val bundle = ArtworkManager.extractArtworkColorBundle(app, updated)
                    _currentArtworkColors.value = bundle?.deepPair
                    _currentBrightArtworkColors.value = bundle?.brightPair
                }
                onUpdated?.invoke(updated)
            }
            _statusMessage.value = "Cleared selected data for \"${song.title}\""
        }
    }

    fun reindexSong(
        song: Song,
        reindexArtwork: Boolean,
        reindexMetadata: Boolean,
        onUpdated: ((Song) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val updated = repository.reindexSong(
                songId = song.id,
                reindexArtwork = reindexArtwork,
                reindexMetadata = reindexMetadata
            )
            if (updated != null) {
                playbackController.refreshUpdatedSongs(listOf(updated))
                if (playbackState.value.currentSong?.id == updated.id) {
                    if (reindexArtwork) {
                        val bundle = ArtworkManager.extractArtworkColorBundle(app, updated)
                        _currentArtworkColors.value = bundle?.deepPair
                        _currentBrightArtworkColors.value = bundle?.brightPair
                    }
                    if (reindexMetadata) {
                        _currentLyrics.value = repository.loadLyrics(updated)
                    }
                }
                onUpdated?.invoke(updated)
            }
            _statusMessage.value = when {
                reindexArtwork && reindexMetadata -> "Re-indexed artwork & metadata"
                reindexArtwork -> "Re-indexed artwork"
                reindexMetadata -> "Re-indexed metadata"
                else -> "Re-index complete"
            }
        }
    }

    suspend fun extractSongPaletteSwatches(song: Song): List<ArtworkManager.SongPaletteSwatch> {
        return ArtworkManager.extractSongPaletteSwatches(app, song)
    }

    suspend fun getSongDominantColorArgb(song: Song): Int? {
        return ArtworkManager.getSongDominantColorArgb(app, song)
    }

    fun setSongCustomAccentArgb(song: Song, argb: Long, onUpdated: ((Song) -> Unit)? = null) {
        viewModelScope.launch {
            val updated = repository.setSongCustomAccentArgb(song.id, argb)
            if (updated != null) {
                playbackController.refreshUpdatedSongs(listOf(updated))
                onUpdated?.invoke(updated)
            }
            _statusMessage.value = if (argb == 0L) {
                "Reset player accent for \"${song.title}\""
            } else {
                "Applied custom player accent"
            }
        }
    }

    fun setAutoPurgeTrash30Days(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateAutoPurgeTrash30Days(enabled)
            if (enabled) {
                val purged = withContext(Dispatchers.IO) { repository.purgeExpiredTrashIfEnabled() }
                if (purged > 0) {
                    refreshTrash()
                    _statusMessage.value = "Auto-purged $purged expired tracks from Trash"
                }
            }
        }
    }

    fun saveWidgetConfig(config: WidgetConfig) {
        viewModelScope.launch {
            repository.settingsDataStore.updateWidgetConfig(config)
            MikaMusicWidgetProvider.requestWidgetUpdate(app)
        }
    }

    fun resetWidgetConfig() {
        saveWidgetConfig(WidgetConfig())
    }

    fun saveMiniPlayerConfig(config: dev.sagor.mika.model.MiniPlayerConfig) {
        viewModelScope.launch {
            repository.settingsDataStore.updateMiniPlayerConfig(config)
        }
    }

    fun resetMiniPlayerConfig() {
        saveMiniPlayerConfig(dev.sagor.mika.model.MiniPlayerConfig())
    }

    fun saveFullPlayerConfig(config: dev.sagor.mika.model.FullPlayerConfig) {
        viewModelScope.launch {
            repository.settingsDataStore.updateFullPlayerConfig(config)
        }
    }

    fun resetFullPlayerConfig() {
        saveFullPlayerConfig(dev.sagor.mika.model.FullPlayerConfig())
    }

    private suspend fun refreshCacheMetrics() {
        _isCacheLoading.value = true
        try {
            val breakdown = withContext(Dispatchers.IO) { repository.getCacheBreakdown() }
            _cacheBreakdown.value = breakdown
            _cacheSizeBytes.value = breakdown.totalBytes
        } finally {
            _isCacheLoading.value = false
        }
    }

    fun refreshCacheBreakdown() {
        viewModelScope.launch {
            refreshCacheMetrics()
        }
    }

    fun clearArtworkCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = repository.clearArtworkCache()
            refreshCacheMetrics()
            _statusMessage.value = "Cleared artwork cache (${dev.sagor.mika.util.Formatters.formatFileSize(freed)})"
        }
    }

    fun clearVideoThumbCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = repository.clearVideoThumbCache()
            refreshCacheMetrics()
            _statusMessage.value = "Cleared video thumbnails cache (${dev.sagor.mika.util.Formatters.formatFileSize(freed)})"
        }
    }

    fun clearWaveformCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = repository.clearWaveformCache()
            refreshCacheMetrics()
            _statusMessage.value = "Cleared waveform cache (${dev.sagor.mika.util.Formatters.formatFileSize(freed)})"
        }
    }

    fun clearLyricsCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = repository.clearLyricsCache()
            refreshCacheMetrics()
            _statusMessage.value = "Cleared lyrics cache (${dev.sagor.mika.util.Formatters.formatFileSize(freed)})"
        }
    }

    fun clearMetadataCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = repository.clearMetadataCache()
            refreshCacheMetrics()
            _statusMessage.value = "Cleared metadata cache (${dev.sagor.mika.util.Formatters.formatFileSize(freed)})"
        }
    }

    fun clearCoilDiskCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = repository.clearCoilDiskCache()
            refreshCacheMetrics()
            _statusMessage.value = "Cleared image disk cache (${dev.sagor.mika.util.Formatters.formatFileSize(freed)})"
        }
    }

    fun clearAllAppCaches() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = repository.clearAllAppCaches()
            refreshCacheMetrics()
            _statusMessage.value = "Cleared app cache (${dev.sagor.mika.util.Formatters.formatFileSize(freed)})"
        }
    }

    fun clearPlaybackHistory() {
        viewModelScope.launch {
            repository.clearPlaybackHistory()
            _statusMessage.value = "Playback history cleared"
        }
    }

    fun resetAllSettings() {
        viewModelScope.launch {
            repository.resetAllSettings()
            _statusMessage.value = "Settings reset to defaults"
        }
    }

    fun resetAppearanceSettings() {
        viewModelScope.launch {
            repository.resetAppearanceSettings()
            _statusMessage.value = "Layout & appearance settings reset"
        }
    }

    fun setNotificationStyle(style: NotificationStyle) {
        viewModelScope.launch {
            repository.settingsDataStore.updateNotificationStyle(style)
        }
    }

    fun setNotificationLockScreenControls(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateNotificationLockScreenControls(enabled)
        }
    }

    fun setNotificationShowArtwork(show: Boolean) {
        viewModelScope.launch {
            repository.settingsDataStore.updateNotificationShowArtwork(show)
        }
    }

    fun setNotificationButtons(
        showPrevious: Boolean? = null,
        showPlayPause: Boolean? = null,
        showNext: Boolean? = null,
        showFavorite: Boolean? = null,
        showClose: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.settingsDataStore.updateNotificationButtons(
                showPrevious = showPrevious,
                showPlayPause = showPlayPause,
                showNext = showNext,
                showFavorite = showFavorite,
                showClose = showClose
            )
        }
    }

    fun setNotificationCustomButtons(buttons: List<NotificationActionButton>) {
        viewModelScope.launch {
            repository.settingsDataStore.updateNotificationCustomButtons(buttons)
        }
    }

    fun addAudioBookmarkForCurrentSong() {
        val song = playbackState.value.currentSong ?: return
        val posMs = playbackProgress.value.positionMs.coerceAtLeast(0L)
        viewModelScope.launch {
            repository.settingsDataStore.addAudioBookmark(song.id, song.title, posMs)
            _statusMessage.value = "Bookmark added at ${dev.sagor.mika.util.Formatters.formatDuration(posMs)}"
        }
    }

    fun removeAudioBookmark(createdAtMs: Long) {
        viewModelScope.launch {
            repository.settingsDataStore.removeAudioBookmark(createdAtMs)
        }
    }

    fun clearAllAppData() {
        viewModelScope.launch {
            videoPlaybackController.stopAndDismiss()
            playbackController.clearQueue()
            repository.clearAllAppData()
            VideoScanner.clearAllPersistedVideoSources(app)
            refreshCacheMetrics()
            _statusMessage.value = "All Mika Player data cleared"
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    // Backup & Restore
    fun refreshLocalBackups() {
        viewModelScope.launch {
            _localBackups.value = repository.listLocalBackups()
        }
    }

    fun createLocalBackup() {
        if (_isBackupBusy.value) return
        viewModelScope.launch {
            _isBackupBusy.value = true
            runCatching {
                repository.createLocalBackup()
            }.onSuccess { info ->
                refreshLocalBackups()
                _statusMessage.value = "Backup saved: ${info.name}"
            }.onFailure {
                _statusMessage.value = "Failed to create backup"
            }
            _isBackupBusy.value = false
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            _isBackupBusy.value = true
            runCatching {
                repository.exportBackupToUri(uri)
            }.onSuccess { payload ->
                _statusMessage.value = "Exported ${payload.playlists.size} playlists & ${payload.songUserStates.size} track records"
            }.onFailure {
                _statusMessage.value = "Failed to export backup file"
            }
            _isBackupBusy.value = false
        }
    }

    fun inspectBackupUri(uri: Uri) {
        viewModelScope.launch {
            _isBackupBusy.value = true
            runCatching {
                repository.parseBackupUri(uri)
            }.onSuccess { payload ->
                _pendingBackupPreview.value = PendingBackupPreview(
                    payload = payload,
                    sourceLabel = "Selected Backup Archive"
                )
            }.onFailure {
                _statusMessage.value = "Invalid or unreadable Mika backup file"
            }
            _isBackupBusy.value = false
        }
    }

    fun inspectLocalBackup(info: LocalBackupFileInfo) {
        viewModelScope.launch {
            _isBackupBusy.value = true
            runCatching {
                repository.parseLocalBackupFile(info.file)
            }.onSuccess { payload ->
                _pendingBackupPreview.value = PendingBackupPreview(
                    payload = payload,
                    sourceLabel = info.name
                )
            }.onFailure {
                _statusMessage.value = "Unable to read backup snapshot"
            }
            _isBackupBusy.value = false
        }
    }

    fun confirmPendingRestore() {
        val pending = _pendingBackupPreview.value ?: return
        _pendingBackupPreview.value = null
        viewModelScope.launch {
            _isBackupBusy.value = true
            runCatching {
                val summary = repository.restoreBackupPayload(pending.payload)
                val restoredSettings = repository.settingsFlow.first()
                val restoredEq = repository.equalizerFlow.first()
                AppIconManager.applyLauncherPreset(app, restoredSettings.appIconPreset)
                playbackController.syncRestoredSettingsAndEqualizer(restoredSettings, restoredEq)
                summary
            }.onSuccess { summary ->
                _statusMessage.value = "Restored ${summary.restoredPlaylists} playlists & ${summary.restoredSongStates} track states"
            }.onFailure {
                _statusMessage.value = "Restore failed"
            }
            _isBackupBusy.value = false
        }
    }

    fun dismissPendingRestore() {
        _pendingBackupPreview.value = null
    }

    fun deleteLocalBackup(info: LocalBackupFileInfo) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { info.file.delete() }
            refreshLocalBackups()
            _statusMessage.value = "Deleted ${info.name}"
        }
    }

    fun setAutoBackupIntervalDays(days: Int) {
        viewModelScope.launch {
            repository.settingsDataStore.updateAutoBackupIntervalDays(days)
            if (days > 0) {
                val created = repository.runScheduledAutoBackupIfDue()
                if (created != null) {
                    refreshLocalBackups()
                }
            }
        }
    }

    // Equalizer & Sleep Timer delegates
    fun setEqEnabled(enabled: Boolean) = playbackController.setEqEnabled(enabled)
    fun applyEqPreset(preset: EqPreset) = playbackController.applyEqPreset(preset)
    fun updateEqBand(index: Int, levelMb: Int) = playbackController.updateEqBand(index, levelMb)
    fun updateBassBoost(strength: Int) = playbackController.updateBassBoost(strength)
    fun updateVirtualizer(strength: Int) = playbackController.updateVirtualizer(strength)
    fun resetEqualizer() = playbackController.resetEqualizer()

    fun resetSoundControl() {
        setSoundControl(SoundControlSettings(), speedOverride = 1.0f)
        setSkipSilence(false)
        resetEqualizer()
        _statusMessage.value = "Sound control reset to default"
    }

    fun shareSong(context: Context, song: Song) {
        runCatching {
            val shareUri: Uri = if (song.filePath.isNotBlank() && File(song.filePath).exists()) {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    File(song.filePath)
                )
            } else {
                Uri.parse(song.contentUri)
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = song.mimeType.ifBlank { "audio/*" }
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_SUBJECT, song.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${song.title}"))
        }.onFailure {
            _statusMessage.value = "Unable to share audio file"
        }
    }

    fun shareVideo(context: Context, video: VideoItem) {
        runCatching {
            val rawUri = Uri.parse(video.contentUri)
            val filePath = rawUri.path
            val shareUri = if (rawUri.scheme.equals("file", ignoreCase = true) && !filePath.isNullOrBlank()) {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    File(filePath)
                )
            } else {
                rawUri
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = video.mimeType.ifBlank { "video/*" }
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_SUBJECT, video.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${video.title}"))
        }.onFailure {
            _statusMessage.value = "Unable to share video file"
        }
    }

    fun shareSongs(context: Context, songs: List<Song>) {
        if (songs.isEmpty()) return
        if (songs.size == 1) {
            shareSong(context, songs.first())
            return
        }
        runCatching {
            val uris = ArrayList(
                songs.mapNotNull { s ->
                    runCatching {
                        val rawUri = Uri.parse(s.contentUri)
                        val filePath = rawUri.path
                        if (rawUri.scheme.equals("file", ignoreCase = true) && !filePath.isNullOrBlank()) {
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(filePath))
                        } else {
                            rawUri
                        }
                    }.getOrNull()
                }
            )
            if (uris.isEmpty()) return@runCatching
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "audio/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${uris.size} tracks"))
        }.onFailure {
            _statusMessage.value = "Unable to share selected tracks"
        }
    }

    fun shareVideos(context: Context, videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        if (videos.size == 1) {
            shareVideo(context, videos.first())
            return
        }
        runCatching {
            val uris = ArrayList(
                videos.mapNotNull { v ->
                    runCatching {
                        val rawUri = Uri.parse(v.contentUri)
                        val filePath = rawUri.path
                        if (rawUri.scheme.equals("file", ignoreCase = true) && !filePath.isNullOrBlank()) {
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(filePath))
                        } else {
                            rawUri
                        }
                    }.getOrNull()
                }
            )
            if (uris.isEmpty()) return@runCatching
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "video/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${uris.size} videos"))
        }.onFailure {
            _statusMessage.value = "Unable to share selected videos"
        }
    }

    private fun sortSongs(
        songs: List<Song>,
        field: SortField,
        direction: SortDirection
    ): List<Song> {
        val comparator: Comparator<Song> = when (field) {
            SortField.TITLE -> compareBy(dev.sagor.mika.util.NaturalSort) { it.title }
            SortField.ARTIST -> compareBy<Song, String>(dev.sagor.mika.util.NaturalSort) { it.artist }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            SortField.ALBUM -> compareBy<Song, String>(dev.sagor.mika.util.NaturalSort) { it.album }
                .thenBy { it.trackNumber }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            SortField.GENRE -> compareBy<Song, String>(dev.sagor.mika.util.NaturalSort) { it.genre.ifBlank { "\uFFFF" } }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            SortField.DURATION -> compareBy<Song> { it.durationMs }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            SortField.YEAR -> compareBy<Song> { it.year }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            SortField.TRACK_NUMBER -> compareBy<Song> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            SortField.FILE_SIZE -> compareBy<Song> { it.sizeBytes }
                .thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            SortField.DATE_ADDED -> compareBy { it.dateAddedSec }
            SortField.DATE_MODIFIED -> compareBy<Song> { it.dateModifiedSec }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.RATING -> compareBy<Song> { it.rating }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.RECENTLY_PLAYED -> compareBy { it.lastPlayedAt }
            SortField.MOST_PLAYED -> compareBy { it.playCount }
        }
        val sorted = songs.sortedWith(comparator)
        return if (direction == SortDirection.DESCENDING) sorted.reversed() else sorted
    }

    private fun sortPlaylists(
        list: List<Playlist>,
        field: PlaylistSortField,
        direction: SortDirection
    ): List<Playlist> {
        val cmp: Comparator<Playlist> = when (field) {
            PlaylistSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            PlaylistSortField.TRACK_COUNT -> compareBy<Playlist> { it.songCount }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            PlaylistSortField.CREATED_AT -> compareBy<Playlist> { it.createdAt }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            PlaylistSortField.UPDATED_AT -> compareBy<Playlist> { it.updatedAt }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            PlaylistSortField.LAST_PLAYED -> compareBy<Playlist> { it.lastPlayedAt }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            PlaylistSortField.DURATION -> compareBy<Playlist> { it.totalDurationMs }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            PlaylistSortField.AVG_DURATION -> compareBy<Playlist> {
                if (it.songCount > 0) it.totalDurationMs / it.songCount else 0L
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val sorted = list.sortedWith(cmp)
        return if (direction == SortDirection.DESCENDING) sorted.reversed() else sorted
    }

    private fun sortSmartPlaylists(
        list: List<SmartPlaylistWithSongs>,
        field: PlaylistSortField,
        direction: SortDirection
    ): List<SmartPlaylistWithSongs> {
        val cmp: Comparator<SmartPlaylistWithSongs> = when (field) {
            PlaylistSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.smartPlaylist.name }
            PlaylistSortField.TRACK_COUNT -> compareBy<SmartPlaylistWithSongs> { it.songs.size }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.smartPlaylist.name }
            PlaylistSortField.CREATED_AT -> compareBy<SmartPlaylistWithSongs> { it.smartPlaylist.createdAt }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.smartPlaylist.name }
            PlaylistSortField.UPDATED_AT -> compareBy<SmartPlaylistWithSongs> { it.smartPlaylist.updatedAt }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.smartPlaylist.name }
            PlaylistSortField.LAST_PLAYED -> compareBy<SmartPlaylistWithSongs> { it.smartPlaylist.lastPlayedAt }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.smartPlaylist.name }
            PlaylistSortField.DURATION -> compareBy<SmartPlaylistWithSongs> { it.totalDurationMs }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.smartPlaylist.name }
            PlaylistSortField.AVG_DURATION -> compareBy<SmartPlaylistWithSongs> {
                if (it.songs.isNotEmpty()) it.totalDurationMs / it.songs.size else 0L
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.smartPlaylist.name }
        }
        val sorted = list.sortedWith(cmp)
        return if (direction == SortDirection.DESCENDING) sorted.reversed() else sorted
    }

    private fun sortUnifiedPlaylists(
        list: List<UnifiedPlaylistEntry>,
        field: PlaylistSortField,
        direction: SortDirection
    ): List<UnifiedPlaylistEntry> {
        val cmp: Comparator<UnifiedPlaylistEntry> = when (field) {
            PlaylistSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            PlaylistSortField.TRACK_COUNT -> compareBy<UnifiedPlaylistEntry> { it.songCount }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            PlaylistSortField.CREATED_AT -> compareBy<UnifiedPlaylistEntry> { it.createdAt }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            PlaylistSortField.UPDATED_AT -> compareBy<UnifiedPlaylistEntry> { it.updatedAt }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            PlaylistSortField.LAST_PLAYED -> compareBy<UnifiedPlaylistEntry> { it.lastPlayedAt }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            PlaylistSortField.DURATION -> compareBy<UnifiedPlaylistEntry> { it.totalDurationMs }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            PlaylistSortField.AVG_DURATION -> compareBy<UnifiedPlaylistEntry> {
                if (it.songCount > 0) it.totalDurationMs / it.songCount else 0L
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val sorted = list.sortedWith(cmp)
        return if (direction == SortDirection.DESCENDING) sorted.reversed() else sorted
    }

    private fun sortFolders(
        list: List<FolderItem>,
        field: FolderSortField,
        direction: SortDirection,
        pinnedFolders: Set<String> = emptySet()
    ): List<FolderItem> {
        val cmp: Comparator<FolderItem> = when (field) {
            FolderSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FolderSortField.TRACK_COUNT -> compareBy<FolderItem> { it.totalCount }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FolderSortField.SUBFOLDER_COUNT -> compareBy<FolderItem> { it.subfolderCount }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FolderSortField.SIZE -> compareBy<FolderItem> { it.totalSizeBytes }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FolderSortField.DURATION -> compareBy<FolderItem> { it.totalDurationMs }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val sorted = list.sortedWith(cmp).let { if (direction == SortDirection.DESCENDING) it.reversed() else it }
        if (pinnedFolders.isEmpty()) return sorted
        val (pinned, others) = sorted.partition { it.path in pinnedFolders }
        return pinned + others
    }

    private fun sortAlbums(
        list: List<Album>,
        field: AlbumSortField,
        direction: SortDirection,
        durationByAlbumKey: Map<String, Long> = emptyMap()
    ): List<Album> {
        val cmp: Comparator<Album> = when (field) {
            AlbumSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            AlbumSortField.ARTIST -> compareBy<Album, String>(String.CASE_INSENSITIVE_ORDER) { it.artist }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            AlbumSortField.TRACK_COUNT -> compareBy<Album> { it.trackCount }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            AlbumSortField.YEAR -> compareBy<Album> { it.year }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            AlbumSortField.DURATION -> compareBy<Album> {
                durationByAlbumKey[it.name.trim().ifBlank { "Unknown Album" }.lowercase()] ?: 0L
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val sorted = list.sortedWith(cmp)
        return if (direction == SortDirection.DESCENDING) sorted.reversed() else sorted
    }

    private fun sortArtists(
        list: List<Artist>,
        field: ArtistSortField,
        direction: SortDirection,
        playCountByArtistKey: Map<String, Int> = emptyMap(),
        durationByArtistKey: Map<String, Long> = emptyMap()
    ): List<Artist> {
        val cmp: Comparator<Artist> = when (field) {
            ArtistSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            ArtistSortField.TRACK_COUNT -> compareBy<Artist> { it.songCount }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            ArtistSortField.ALBUM_COUNT -> compareBy<Artist> { it.albumCount }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            ArtistSortField.MOST_PLAYED -> compareBy<Artist> {
                playCountByArtistKey[it.name.trim().ifBlank { "Unknown Artist" }.lowercase()] ?: 0
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            ArtistSortField.DURATION -> compareBy<Artist> {
                durationByArtistKey[it.name.trim().ifBlank { "Unknown Artist" }.lowercase()] ?: 0L
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val sorted = list.sortedWith(cmp)
        return if (direction == SortDirection.DESCENDING) sorted.reversed() else sorted
    }

    private data class MediaFolderBucket(
        val displayPath: String,
        val displayName: String,
        val songs: MutableList<Song> = mutableListOf(),
        val videos: MutableList<VideoItem> = mutableListOf()
    )

    private fun groupUnifiedMediaByFolder(
        songs: List<Song>,
        videos: List<VideoItem>
    ): Map<String, MediaFolderBucket> {
        val buckets = linkedMapOf<String, MediaFolderBucket>()
        val audioPathsByName = mutableMapOf<String, MutableSet<String>>()
        val audioKeyByRelative = mutableMapOf<String, String>()

        fun relativeStorageKey(normPath: String): String {
            val lower = normPath.lowercase(java.util.Locale.ROOT)
            return when {
                lower.startsWith("/storage/emulated/0/") -> lower.removePrefix("/storage/emulated/0/")
                else -> lower.trimStart('/')
            }.trimEnd('/')
        }

        songs.forEach { song ->
            val normPath = dev.sagor.mika.model.normalizeFolderPath(song.folderPath)
                .ifBlank { dev.sagor.mika.model.normalizeFolderPath("/${song.folderName.ifBlank { "Music" }}") }
            val key = normPath.lowercase(java.util.Locale.ROOT)
            val displayName = song.folderName.trim().ifBlank { normPath.substringAfterLast('/').ifBlank { "Music" } }
            val bucket = buckets.getOrPut(key) { MediaFolderBucket(normPath, displayName) }
            bucket.songs.add(song)
            audioPathsByName.getOrPut(displayName.lowercase(java.util.Locale.ROOT)) { mutableSetOf() }.add(normPath)
            val relKey = relativeStorageKey(normPath)
            if (relKey.isNotEmpty()) {
                audioKeyByRelative.putIfAbsent(relKey, key)
            }
        }

        val uniqueAudioByName = audioPathsByName.mapNotNull { (lowerName, paths) ->
            if (paths.size == 1) lowerName to paths.first() else null
        }.toMap()

        videos.forEach { video ->
            val normPath = dev.sagor.mika.model.resolveUnifiedVideoFolderPath(video, uniqueAudioByName)
            val directKey = normPath.lowercase(java.util.Locale.ROOT)
            val relMatchKey = if (buckets.containsKey(directKey)) {
                directKey
            } else {
                audioKeyByRelative[relativeStorageKey(normPath)] ?: directKey
            }
            val displayName = video.folderName.trim().ifBlank { normPath.substringAfterLast('/').ifBlank { "Videos" } }
            val bucket = buckets.getOrPut(relMatchKey) { MediaFolderBucket(normPath, displayName) }
            bucket.videos.add(video)
        }

        return buckets
    }

    private fun buildUnifiedFlatFolders(
        songs: List<Song>,
        videos: List<VideoItem>
    ): List<FolderItem> {
        return groupUnifiedMediaByFolder(songs, videos).values.map { bucket ->
            FolderItem(
                name = bucket.displayName,
                path = bucket.displayPath,
                songCount = bucket.songs.size,
                subfolderCount = 0,
                representativeSong = bucket.songs.firstOrNull(),
                totalDurationMs = bucket.songs.sumOf { it.durationMs } + bucket.videos.sumOf { it.durationMs },
                totalSizeBytes = bucket.songs.sumOf { it.sizeBytes } + bucket.videos.sumOf { it.sizeBytes },
                videoCount = bucket.videos.size,
                representativeVideo = bucket.videos.firstOrNull()
            )
        }
    }

    private fun sortVideosForFolder(
        videos: List<VideoItem>,
        sortField: SortField,
        sortDir: SortDirection
    ): List<VideoItem> {
        val cmp: Comparator<VideoItem> = when (sortField) {
            SortField.TITLE -> compareBy(dev.sagor.mika.util.NaturalSort) { it.title }
            SortField.DURATION -> compareBy<VideoItem> { it.durationMs }.thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            SortField.DATE_ADDED, SortField.DATE_MODIFIED -> compareBy<VideoItem> { it.dateAddedSec }.thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            SortField.FILE_SIZE -> compareBy<VideoItem> { it.sizeBytes }.thenBy(dev.sagor.mika.util.NaturalSort) { it.title }
            else -> compareBy(dev.sagor.mika.util.NaturalSort) { it.title }
        }
        val sorted = videos.sortedWith(cmp)
        return if (sortDir == SortDirection.DESCENDING) sorted.reversed() else sorted
    }

    private fun buildFolderBrowserState(
        songs: List<Song>,
        videos: List<VideoItem> = emptyList(),
        currentPath: String?,
        sortField: SortField,
        sortDir: SortDirection,
        folderSortField: FolderSortField,
        folderSortDir: SortDirection,
        enableHierarchy: Boolean = true,
        skipSingleSubfolder: Boolean = true,
        pinnedFolders: Set<String> = emptySet()
    ): FolderBrowserState {
        if (songs.isEmpty() && videos.isEmpty()) return FolderBrowserState()

        val canonicalBuckets = groupUnifiedMediaByFolder(songs, videos)
        val groupedByDisplayPath = canonicalBuckets.values.associateBy { it.displayPath }
        val canonicalToDisplay = canonicalBuckets.entries.associate { it.key to it.value.displayPath }
        val normalizedCurrentPath = currentPath?.let { raw ->
            val key = dev.sagor.mika.model.folderPathCanonicalKey(raw)
            canonicalToDisplay[key] ?: dev.sagor.mika.model.normalizeFolderPath(raw)
        }

        if (!enableHierarchy) {
            if (normalizedCurrentPath == null || !groupedByDisplayPath.containsKey(normalizedCurrentPath)) {
                val flatFolders = buildUnifiedFlatFolders(songs, videos)
                return FolderBrowserState(
                    currentPath = null,
                    breadcrumbs = listOf("All Folders" to null),
                    subfolders = sortFolders(flatFolders, folderSortField, folderSortDir, pinnedFolders),
                    songs = emptyList(),
                    videos = emptyList()
                )
            }
            val bucket = groupedByDisplayPath[normalizedCurrentPath]!!
            return FolderBrowserState(
                currentPath = bucket.displayPath,
                breadcrumbs = listOf("All Folders" to null, bucket.displayName to bucket.displayPath),
                subfolders = emptyList(),
                songs = sortSongs(bucket.songs, sortField, sortDir),
                videos = sortVideosForFolder(bucket.videos, sortField, sortDir)
            )
        }

        fun immediateChildPathsFor(basePath: String?): List<String> {
            val prefix = if (basePath == null) "/" else "$basePath/"
            val prefixLower = prefix.lowercase(java.util.Locale.ROOT)
            val baseLower = basePath?.lowercase(java.util.Locale.ROOT)
            return groupedByDisplayPath.keys
                .filter { path ->
                    val pathLower = path.lowercase(java.util.Locale.ROOT)
                    if (basePath == null) true else pathLower.startsWith(prefixLower) && pathLower != baseLower
                }
                .map { fullPath ->
                    val relative = if (basePath == null) fullPath.trimStart('/') else fullPath.drop(prefix.length)
                    val childSegment = relative.substringBefore('/')
                    if (basePath == null) "/$childSegment" else "$basePath/$childSegment"
                }
                .distinctBy { it.lowercase(java.util.Locale.ROOT) }
        }

        fun bucketForPath(path: String): MediaFolderBucket? {
            return canonicalBuckets[dev.sagor.mika.model.folderPathCanonicalKey(path)]
        }

        fun collapseSingleSubfolder(candidatePath: String): String {
            if (!skipSingleSubfolder) return candidatePath
            var cursor = candidatePath
            while (true) {
                val bucket = bucketForPath(cursor)
                val directCount = (bucket?.songs?.size ?: 0) + (bucket?.videos?.size ?: 0)
                if (directCount > 0) break
                val children = immediateChildPathsFor(cursor)
                if (children.size != 1) break
                cursor = children.first()
            }
            return cursor
        }

        val effectiveCurrentPath = if (normalizedCurrentPath == null && skipSingleSubfolder) {
            val roots = immediateChildPathsFor(null)
            if (roots.size == 1 && bucketForPath(roots.first()) == null) {
                collapseSingleSubfolder(roots.first())
            } else {
                null
            }
        } else {
            normalizedCurrentPath
        }

        val currentBucket = effectiveCurrentPath?.let(::bucketForPath)
        val directSongs = currentBucket?.let { sortSongs(it.songs, sortField, sortDir) }.orEmpty()
        val directVideos = currentBucket?.let { sortVideosForFolder(it.videos, sortField, sortDir) }.orEmpty()

        val immediateSubfolders = immediateChildPathsFor(effectiveCurrentPath)
            .map { rawChild ->
                val resolvedChild = collapseSingleSubfolder(rawChild)
                val resolvedLower = resolvedChild.lowercase(java.util.Locale.ROOT)
                val matchingBuckets = canonicalBuckets.entries
                    .filter { (key, _) -> key == resolvedLower || key.startsWith("$resolvedLower/") }
                    .map { it.value }
                val allSongsInSub = matchingBuckets.flatMap { it.songs }
                val allVideosInSub = matchingBuckets.flatMap { it.videos }
                val label = if (effectiveCurrentPath != null) {
                    resolvedChild.drop(effectiveCurrentPath.length + 1).ifBlank { resolvedChild.substringAfterLast('/') }
                } else {
                    resolvedChild.trimStart('/').ifBlank { resolvedChild }
                }
                FolderItem(
                    name = label,
                    path = resolvedChild,
                    songCount = allSongsInSub.size,
                    subfolderCount = canonicalBuckets.keys.count { it != resolvedLower && it.startsWith("$resolvedLower/") },
                    representativeSong = allSongsInSub.firstOrNull(),
                    totalDurationMs = allSongsInSub.sumOf { it.durationMs } + allVideosInSub.sumOf { it.durationMs },
                    totalSizeBytes = allSongsInSub.sumOf { it.sizeBytes } + allVideosInSub.sumOf { it.sizeBytes },
                    videoCount = allVideosInSub.size,
                    representativeVideo = allVideosInSub.firstOrNull()
                )
            }

        val breadcrumbs = buildList {
            add("All Folders" to null)
            if (effectiveCurrentPath != null) {
                val segments = effectiveCurrentPath.trim('/').split('/').filter { it.isNotBlank() }
                var acc = ""
                for (seg in segments) {
                    acc += "/$seg"
                    val hasDirectOrBranch = bucketForPath(acc) != null || !skipSingleSubfolder || immediateChildPathsFor(acc).size > 1
                    if (hasDirectOrBranch || acc.equals(effectiveCurrentPath, ignoreCase = true)) {
                        add(seg to acc)
                    }
                }
            }
        }

        return FolderBrowserState(
            currentPath = effectiveCurrentPath,
            breadcrumbs = breadcrumbs,
            subfolders = sortFolders(immediateSubfolders, folderSortField, folderSortDir, pinnedFolders),
            songs = directSongs,
            videos = directVideos
        )
    }

    private fun computeLibraryStats(
        songs: List<Song>,
        playlists: List<Playlist>,
        trashedCount: Int,
        hiddenCount: Int,
        totalPlayEvents: Int,
        videos: List<VideoItem> = emptyList()
    ): LibraryStats {
        if (songs.isEmpty()) {
            val videoFoldersCount = videos.map { dev.sagor.mika.model.resolveUnifiedVideoFolderPath(it) }
                .distinctBy { it.lowercase(java.util.Locale.ROOT) }
                .size
            return LibraryStats(
                foldersCount = videoFoldersCount,
                playlistsCount = playlists.size,
                trashedCount = trashedCount,
                hiddenCount = hiddenCount,
                totalPlayEvents = totalPlayEvents
            )
        }
        val totalDuration = songs.sumOf { it.durationMs }
        val totalBytes = songs.sumOf { it.sizeBytes }
        val favoritesCount = songs.count { it.isFavorite }
        val albumsCount = songs.distinctBy { it.albumId to it.album }.size
        val artistsCount = songs.distinctBy { it.artistId to it.artist }.size
        val foldersCount = buildUnifiedFlatFolders(songs, videos).size
        val lyricsCount = songs.count { it.hasLyrics }
        val songsPlayedCount = songs.count { it.playCount > 0 }
        val totalPlayCountSum = songs.sumOf { it.playCount }
        val estimatedListeningMs = songs.sumOf { it.playCount.toLong() * it.durationMs }
        val avgDuration = totalDuration / songs.size.coerceAtLeast(1)

        val genreGroups = songs.groupBy { it.genre.trim().ifBlank { "Untagged" } }
        val topGenres = genreGroups
            .filterKeys { it != "Untagged" }
            .ifEmpty { genreGroups }
            .map { (name, list) ->
                GenreItem(
                    name = name,
                    songCount = list.size,
                    totalDurationMs = list.sumOf { it.durationMs },
                    representativeSong = list.firstOrNull()
                )
            }
            .sortedByDescending { it.songCount }
            .take(6)

        val topPlayedSongs = songs
            .filter { it.playCount > 0 }
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.lastPlayedAt })
            .take(8)

        val topArtists = songs
            .groupBy { it.artist }
            .map { (artist, list) ->
                ArtistStat(
                    artist = artist,
                    trackCount = list.size,
                    playCount = list.sumOf { it.playCount }
                )
            }
            .sortedWith(compareByDescending<ArtistStat> { it.trackCount }.thenByDescending { it.playCount })
            .take(6)

        val formatBreakdown = songs
            .groupBy { s ->
                val ext = s.filePath.substringAfterLast('.', "").uppercase()
                if (ext.isNotBlank() && ext.length <= 5) ext
                else s.mimeType.substringAfterLast('/', "AUDIO").uppercase().replace("MPEG", "MP3")
            }
            .map { (fmt, list) ->
                FormatStat(
                    format = fmt,
                    trackCount = list.size,
                    sizeBytes = list.sumOf { it.sizeBytes }
                )
            }
            .sortedByDescending { it.trackCount }

        return LibraryStats(
            totalSongs = songs.size,
            totalDurationMs = totalDuration,
            totalSizeBytes = totalBytes,
            favoritesCount = favoritesCount,
            playlistsCount = playlists.size,
            albumsCount = albumsCount,
            artistsCount = artistsCount,
            foldersCount = foldersCount,
            lyricsCount = lyricsCount,
            trashedCount = trashedCount,
            hiddenCount = hiddenCount,
            totalPlayEvents = maxOf(totalPlayEvents, totalPlayCountSum),
            songsPlayedCount = songsPlayedCount,
            averageDurationMs = avgDuration,
            genresCount = genreGroups.keys.count { it != "Untagged" }.coerceAtLeast(if (genreGroups.isNotEmpty()) 1 else 0),
            totalPlayCountSum = totalPlayCountSum,
            estimatedListeningMs = estimatedListeningMs,
            topPlayedSongs = topPlayedSongs,
            topArtists = topArtists,
            formatBreakdown = formatBreakdown,
            topGenres = topGenres
        )
    }

    private fun computeListeningAnalytics(
        songs: List<Song>,
        history: List<dev.sagor.mika.data.db.PlayHistoryEntity>
    ): ListeningAnalyticsData {
        if (songs.isEmpty() && history.isEmpty()) return ListeningAnalyticsData()

        val songById = songs.associateBy { it.id }
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val todayStartMs = cal.timeInMillis
        val dayFormat = java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault())

        val last7Days = (6 downTo 0).map { offset ->
            val start = todayStartMs - offset * 86_400_000L
            val end = start + 86_400_000L
            val events = history.filter { it.playedAt in start until end }
            val mins = events.sumOf { (songById[it.songId]?.durationMs ?: 0L) } / 60_000L
            DailyListeningStat(
                dayLabel = dayFormat.format(java.util.Date(start)),
                playCount = events.size,
                minutesPlayed = mins
            )
        }

        val totalEvents7d = last7Days.sumOf { it.playCount }
        val activeDays7 = last7Days.count { it.playCount > 0 }
        val avgDailyMinutes = if (activeDays7 > 0) {
            last7Days.sumOf { it.minutesPlayed } / activeDays7
        } else {
            val totalEstMins = songs.sumOf { it.playCount.toLong() * it.durationMs } / 60_000L
            if (totalEstMins > 0L) (totalEstMins / 7L).coerceAtLeast(1L) else 0L
        }

        val activeDayBuckets = history.mapTo(HashSet()) { it.playedAt / 86_400_000L }
        var streak = 0
        var cursorDay = System.currentTimeMillis() / 86_400_000L
        if (cursorDay !in activeDayBuckets && (cursorDay - 1L) in activeDayBuckets) {
            cursorDay -= 1L
        }
        while (cursorDay in activeDayBuckets && streak < 365) {
            streak++
            cursorDay--
        }

        val playedCount = songs.count { it.playCount > 0 }
        val unplayedCount = (songs.size - playedCount).coerceAtLeast(0)
        val coveragePct = if (songs.isNotEmpty()) ((playedCount * 100f) / songs.size).toInt().coerceIn(0, 100) else 0
        val totalPlays = songs.sumOf { it.playCount }
        val repeatLoyalty = if (playedCount > 0) totalPlays.toFloat() / playedCount.toFloat() else 0f
        val ratedCount = songs.count { it.rating > 0 }
        val moodCount = songs.count { it.mood.isNotBlank() }

        val topArtistsTable = songs.groupBy { it.artist.ifBlank { "Unknown Artist" } }
            .map { (artist, list) ->
                val plays = list.sumOf { it.playCount }
                val dur = list.sumOf { it.playCount.toLong().coerceAtLeast(0L) * it.durationMs }
                AnalyticsLeaderRow(
                    title = artist,
                    subtitle = "${list.size} tracks",
                    playCount = plays,
                    durationMs = dur,
                    representativeSong = list.maxByOrNull { it.playCount } ?: list.firstOrNull()
                )
            }
            .sortedWith(compareByDescending<AnalyticsLeaderRow> { it.playCount }.thenByDescending { it.durationMs })
            .take(8)

        val topAlbumsTable = songs.groupBy { it.album.ifBlank { "Unknown Album" } }
            .map { (album, list) ->
                val plays = list.sumOf { it.playCount }
                val dur = list.sumOf { it.playCount.toLong().coerceAtLeast(0L) * it.durationMs }
                val primaryArtist = list.firstOrNull()?.artist ?: "Unknown Artist"
                AnalyticsLeaderRow(
                    title = album,
                    subtitle = "$primaryArtist · ${list.size} tracks",
                    playCount = plays,
                    durationMs = dur,
                    representativeSong = list.maxByOrNull { it.playCount } ?: list.firstOrNull()
                )
            }
            .sortedWith(compareByDescending<AnalyticsLeaderRow> { it.playCount }.thenByDescending { it.durationMs })
            .take(8)

        val topTracksTable = songs
            .sortedWith(compareByDescending<Song> { it.playCount }.thenByDescending { it.lastPlayedAt })
            .take(8)
            .map { song ->
                AnalyticsLeaderRow(
                    title = song.title,
                    subtitle = "${song.artist} · ${song.album}",
                    playCount = song.playCount,
                    durationMs = song.playCount.toLong().coerceAtLeast(1L) * song.durationMs,
                    representativeSong = song
                )
            }

        val topGenresTable = songs.groupBy { it.genre.trim().ifBlank { "Other / Untagged" } }
            .map { (genre, list) ->
                val plays = list.sumOf { it.playCount }
                val dur = list.sumOf { it.playCount.toLong().coerceAtLeast(0L) * it.durationMs }
                AnalyticsLeaderRow(
                    title = genre,
                    subtitle = "${list.size} tracks",
                    playCount = plays,
                    durationMs = dur,
                    representativeSong = list.maxByOrNull { it.playCount } ?: list.firstOrNull()
                )
            }
            .sortedWith(compareByDescending<AnalyticsLeaderRow> { it.playCount }.thenByDescending { it.durationMs })
            .take(8)

        return ListeningAnalyticsData(
            totalEventsLast7Days = totalEvents7d,
            activeDaysLast7 = activeDays7,
            currentStreakDays = streak,
            avgDailyMinutes = avgDailyMinutes,
            discoveryCoveragePct = coveragePct,
            unplayedTrackCount = unplayedCount,
            repeatLoyaltyRatio = repeatLoyalty,
            ratedTracksCount = ratedCount,
            moodTaggedCount = moodCount,
            dailyActivity = last7Days,
            topArtistsTable = topArtistsTable,
            topAlbumsTable = topAlbumsTable,
            topTracksTable = topTracksTable,
            topGenresTable = topGenresTable
        )
    }

    suspend fun loadSongComposersMap(): Map<Long, String> = repository.loadSongComposersMap()
}
