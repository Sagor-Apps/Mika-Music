package dev.sagor.mika.data.backup

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import com.example.BuildConfig
import dev.sagor.mika.data.db.MikaDao
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.data.db.RestoredPlaylistRecord
import dev.sagor.mika.data.db.RestoredSongStateRecord
import dev.sagor.mika.data.db.SearchHistoryEntity
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.media.LyricsParser
import dev.sagor.mika.model.AlbumSortField
import dev.sagor.mika.model.AppIconPreset
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.ArtistSortField
import dev.sagor.mika.model.ArtworkGestureAction
import dev.sagor.mika.model.BackgroundEffect
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.BottomNavMode
import dev.sagor.mika.model.BottomNavStyle
import dev.sagor.mika.model.CrossfadeStyle
import dev.sagor.mika.model.DEFAULT_AUTO_KILL_IDLE_MINUTES
import dev.sagor.mika.model.EqPreset
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.model.FolderSortField
import dev.sagor.mika.model.FullPlayerConfig
import dev.sagor.mika.model.GradientStyle
import dev.sagor.mika.model.HomeSectionId
import dev.sagor.mika.model.KillPlayerOnDismissMode
import dev.sagor.mika.model.LibraryFabAction
import dev.sagor.mika.model.LibraryTabStyle
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.MikaFontOption
import dev.sagor.mika.model.MiniPlayerConfig
import dev.sagor.mika.model.NotificationActionButton
import dev.sagor.mika.model.NotificationStyle
import dev.sagor.mika.model.NotificationTapAction
import dev.sagor.mika.model.PipContentMode
import dev.sagor.mika.model.PlaybackIconStyle
import dev.sagor.mika.model.clampAutoKillIdleMinutes
import dev.sagor.mika.model.defaultHiddenStatsSections
import dev.sagor.mika.model.defaultNotificationCustomButtons
import dev.sagor.mika.model.PlayerBackgroundMode
import dev.sagor.mika.model.PlayingTrackHighlightStyle
import dev.sagor.mika.model.PlaylistSortField
import dev.sagor.mika.model.SeekBarStyle
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.SortField
import dev.sagor.mika.model.SoundControlSettings
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.model.SubpageHeaderStyle
import dev.sagor.mika.model.TabLongPressAction
import dev.sagor.mika.model.TabTapAction
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.model.TrackSwipeAction
import dev.sagor.mika.model.VideoOrientationMode
import dev.sagor.mika.model.VideoSortField
import dev.sagor.mika.model.WidgetConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupSettingsDto(
    val themeMode: String = ThemeMode.SYSTEM.name,
    val accentColorId: String = "electric_blue",
    val customAccentArgb: Long = 0L,
    val autoColoring: Boolean = false,
    val applyColorOnApp: Boolean = true,
    val applyColorOnPlayer: Boolean = true,
    val gradientStyle: String = GradientStyle.AURORA_DUAL.name,
    val applyGradientToMiniPlayer: Boolean = true,
    val applyGradientToFullPlayer: Boolean = true,
    val applyGradientToSurfaces: Boolean = true,
    val sortField: String = SortField.TITLE.name,
    val sortDirection: String = SortDirection.ASCENDING.name,
    val gaplessPlayback: Boolean = true,
    val crossfadeDurationSec: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val skipIntervalSec: Int = 5,
    val rememberLastPosition: Boolean = true,
    val showLyricsBadges: Boolean = true,
    val fontScale: Float = 0.95f,
    val generalFont: String = MikaFontOption.LEXEND_DECA.name,
    val headingFont: String = MikaFontOption.LEXEND_DECA.name,
    val appIconScale: Float = 0.95f,
    val cornerRadiusDp: Int = 12,
    val seekBarStyle: String = SeekBarStyle.SLEEK_CAPSULE.name,
    val showActualWaveformSeekbar: Boolean = false,
    val showLiveWaveformSeekbar: Boolean = false,
    val playbackIconStyle: String = PlaybackIconStyle.BROKEN.name,
    val enabledTabs: List<String> = listOf(
        MainTab.SONGS.name,
        MainTab.ALBUMS.name,
        MainTab.ARTISTS.name,
        MainTab.GENRES.name
    ),
    val defaultTab: String = MainTab.SONGS.name,
    val tabTapAction: String = TabTapAction.SCROLL_TOP.name,
    val tabLongPressAction: String = TabLongPressAction.CUSTOMIZE_TABS.name,
    val excludedFolders: List<String> = emptyList(),
    val minDurationSec: Int = 0,
    val minFileSizeKb: Int = 0,
    val obeyNoMedia: Boolean = true,
    val autoScanOnStartup: Boolean = true,
    val extensionBlacklist: List<String> = emptyList(),
    val groupArtworkByAlbum: Boolean = false,
    val enableArtworkCache: Boolean = true,
    val uniqueArtworkHash: Boolean = false,
    val forceSquaredTrackThumbnail: Boolean = false,
    val trackThumbnailSizeDp: Int = 0,
    val trackTileHeightDp: Int = 0,
    val albumHeaderStyle: String = SubpageHeaderStyle.COMPACT.name,
    val artistHeaderStyle: String = SubpageHeaderStyle.COMPACT.name,
    val genreHeaderStyle: String = SubpageHeaderStyle.COMPACT.name,
    val playlistHeaderStyle: String = SubpageHeaderStyle.COMPACT.name,
    val showActualArtworkRatio: Boolean = false,
    val showActualArtworkInLists: Boolean = false,
    val showLikeButtonInList: Boolean = false,
    val trackSwipeEnabled: Boolean = false,
    val swipeLeftAction: String = TrackSwipeAction.ADD_TO_QUEUE.name,
    val swipeRightAction: String = TrackSwipeAction.FAVORITE.name,
    val libraryTabStyle: String = LibraryTabStyle.PILLS.name,
    val playingTrackHighlightStyle: String = PlayingTrackHighlightStyle.AURORA_GLOW.name,
    val songTileStyle: String = SongTileStyle.CLASSIC_ROW.name,
    val statsSectionOrder: List<String> = StatsSectionId.entries.map { it.name },
    val hiddenStatsSections: List<String> = defaultHiddenStatsSections.map { it.name },
    val swipeToOpenDrawer: Boolean = true,
    val playlistSortField: String = PlaylistSortField.CREATED_AT.name,
    val playlistSortDirection: String = SortDirection.DESCENDING.name,
    val folderListSortField: String = FolderSortField.NAME.name,
    val folderListSortDirection: String = SortDirection.ASCENDING.name,
    val albumSortField: String = AlbumSortField.NAME.name,
    val albumSortDirection: String = SortDirection.ASCENDING.name,
    val artistSortField: String = ArtistSortField.NAME.name,
    val artistSortDirection: String = SortDirection.ASCENDING.name,
    val showBottomNavBar: Boolean = false,
    val bottomNavMode: String = BottomNavMode.DESTINATIONS.name,
    val hideTopLibraryTabs: Boolean = true,
    val bottomNavStyle: String = BottomNavStyle.CAPSULE_DOCK.name,
    val bottomNavOrder: List<String> = BottomNavDest.entries.map { it.name },
    val hiddenBottomNavItems: List<String> = emptyList(),
    val libraryFabAction: String = LibraryFabAction.NONE.name,
    val enabledPipModes: List<String> = emptyList(),
    val allowSimultaneousPlayback: Boolean = false,
    val autoScanAudio: Boolean = true,
    val autoScanVideo: Boolean = true,
    val includeVideosInLibrary: Boolean = false,
    val videoGridView: Boolean = false,
    val videoSortField: String = VideoSortField.DATE_ADDED.name,
    val videoSortDirection: String = SortDirection.DESCENDING.name,
    val rememberVideoPosition: Boolean = true,
    val autoRotateVideo: Boolean = true,
    val defaultVideoSpeed: Float = 1.0f,
    val videoSeekStepSec: Int = 10,
    val videoDoubleTapToSeek: Boolean = true,
    val videoLongPress2xSpeed: Boolean = true,
    val videoDoubleTapToPause: Boolean = true,
    val videoHorizontalSwipeSeek: Boolean = true,
    val videoRightSwipeVolume: Boolean = true,
    val videoLeftSwipeBrightness: Boolean = true,
    val autoPlayNextVideo: Boolean = true,
    val enablePipOnMinimize: Boolean = true,
    val videoOrientationMode: String = VideoOrientationMode.VIDEO.name,
    val hiddenVideoUris: List<String> = emptyList(),
    val queueSwipeEnabled: Boolean = true,
    val autoBackupIntervalDays: Int = 0,
    val enableFoldersHierarchy: Boolean = false,
    val skipSingleSubfolder: Boolean = true,
    val skipSilence: Boolean = false,
    val crossfadeEnabled: Boolean = false,
    val crossfadeDurationMs: Int = 500,
    val crossfadeTriggerLastSec: Int = 5,
    val crossfadeStyle: String = "DEFAULT",
    val playPauseFadeEnabled: Boolean = false,
    val playFadeDurationMs: Int = 800,
    val pauseFadeDurationMs: Int = 200,
    val jumpToFirstAfterQueue: Boolean = true,
    val previousButtonReplays: Boolean = false,
    val autoPlayOnNextPrevious: Boolean = true,
    val restorePositionMinDurationMin: Int = 10,
    val killPlayerOnDismiss: String = KillPlayerOnDismissMode.IF_NOT_PLAYING.name,
    val onNotificationTap: String = NotificationTapAction.OPEN_MINIPLAYER.name,
    val dismissibleMiniplayer: Boolean = true,
    val autoKillIdleMinutes: Int = DEFAULT_AUTO_KILL_IDLE_MINUTES,
    val notificationStyle: String = NotificationStyle.MEDIA_DEFAULT.name,
    val showNotificationControlsOnLockScreen: Boolean = true,
    val showNotificationArtwork: Boolean = true,
    val notificationShowPrevious: Boolean = true,
    val notificationShowPlayPause: Boolean = true,
    val notificationShowNext: Boolean = true,
    val notificationShowFavorite: Boolean = true,
    val notificationShowClose: Boolean = true,
    val notificationCustomButtons: List<String> = defaultNotificationCustomButtons.map { it.name },
    val enableBlurEffect: Boolean = false,
    val enableGlowEffect: Boolean = true,
    val enableParallaxEffect: Boolean = false,
    val backgroundEffect: String = "NONE",
    val playerBackgroundMode: String = PlayerBackgroundMode.NONE.name,
    val playerBackgroundVignette: Boolean = true,
    val playerBackgroundAnimated: Boolean = true,
    val playerBackgroundColorWhenExpanded: Boolean = true,
    val playerBackgroundBlurDp: Int = 20,
    val playerBackgroundDimAlpha: Float = 0.40f,
    val playerBackgroundIntensity: Float = 1.0f,
    val showHomeGreeting: Boolean = true,
    val homeSectionOrder: List<String> = HomeSectionId.entries.map { it.name },
    val hiddenHomeSections: List<String> = emptyList(),
    val showStatisticsFeature: Boolean = false,
    val hideStatusBar: Boolean = false,
    val pinnedFolders: List<String> = emptyList(),
    val pickColorsFromWallpaper: Boolean = false,
    val forceMiniPlayerTrackColors: Boolean = false,
    val usePitchBlack: Boolean = false,
    val customDarkAccentArgb: Long = 0L,
    val doubleTapToToggleLyrics: Boolean = true,
    val artworkTapAction: String = "ARTWORK_OPEN",
    val artworkLongPressAction: String = "INFO",
    val queueSwipeLeftAction: String = TrackSwipeAction.TRASH.name,
    val queueSwipeRightAction: String = TrackSwipeAction.FAVORITE.name,
    val playerArtworkTapAction: String? = null,
    val playerArtworkDoubleTapAction: String? = null,
    val playerArtworkLongPressAction: String? = null,
    val playerArtworkSwipeAction: String? = null,
    val listArtworkTapAction: String = ArtworkGestureAction.NONE.name,
    val listArtworkDoubleTapAction: String = ArtworkGestureAction.NONE.name,
    val listArtworkLongPressAction: String = ArtworkGestureAction.ARTWORK_OPEN.name,
    val listArtworkSwipeAction: String = ArtworkGestureAction.NONE.name,
    val appIconPreset: String = AppIconPreset.BOY.name,
    val widgetConfig: WidgetConfig = WidgetConfig(),
    val miniPlayerConfig: MiniPlayerConfig = MiniPlayerConfig(),
    val fullPlayerConfig: FullPlayerConfig = FullPlayerConfig(),
    val soundControl: SoundControlSettings = SoundControlSettings(),
    val autoPurgeTrash30Days: Boolean = false
)

@Serializable
data class BackupEqualizerDto(
    val enabled: Boolean = false,
    val preset: String = EqPreset.NORMAL.name,
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0
)

@Serializable
data class BackupSongUserStateDto(
    val songId: Long,
    val filePath: String = "",
    val title: String = "",
    val artist: String = "",
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val isFavorite: Boolean = false,
    val hasLyrics: Boolean = false,
    val isHidden: Boolean = false,
    val mood: String = "",
    val rating: Int = 0
)

@Serializable
data class BackupPlaylistTrackRefDto(
    val songId: Long,
    val filePath: String = "",
    val title: String = ""
)

@Serializable
data class BackupPlaylistDto(
    val name: String,
    val createdAt: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val tracks: List<BackupPlaylistTrackRefDto> = emptyList()
)

@Serializable
data class BackupPlayHistoryEntryDto(
    val songId: Long,
    val filePath: String = "",
    val title: String = "",
    val playedAt: Long
)

@Serializable
data class BackupSearchEntryDto(
    val query: String,
    val searchedAt: Long
)

@Serializable
data class BackupMetadataDto(
    val schemaVersion: Int = 2,
    val appName: String = "Mika Player",
    val appVersion: String = BuildConfig.VERSION_NAME,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class MikaBackupPayload(
    val schemaVersion: Int = 2,
    val appName: String = "Mika Player",
    val appVersion: String = BuildConfig.VERSION_NAME,
    val createdAtMs: Long = System.currentTimeMillis(),
    val settings: BackupSettingsDto = BackupSettingsDto(),
    val equalizer: BackupEqualizerDto = BackupEqualizerDto(),
    val songUserStates: List<BackupSongUserStateDto> = emptyList(),
    val playlists: List<BackupPlaylistDto> = emptyList(),
    val playHistory: List<BackupPlayHistoryEntryDto> = emptyList(),
    val searchHistory: List<BackupSearchEntryDto> = emptyList(),
    val customLyrics: Map<Long, String> = emptyMap()
)

data class LocalBackupFileInfo(
    val file: File,
    val name: String,
    val createdAtMs: Long,
    val sizeBytes: Long,
    val trackStatsCount: Int,
    val playlistsCount: Int,
    val favoritesCount: Int
)

data class BackupRestoreSummary(
    val createdAtMs: Long,
    val restoredPlaylists: Int,
    val restoredSongStates: Int,
    val restoredHistoryEntries: Int,
    val restoredSearchEntries: Int
)

object BackupManager {

    private const val MIKA_ROOT_FOLDER = "Mika"
    private const val BACKUP_SUBFOLDER = "Backups"
    private const val ARTWORK_SUBFOLDER = "Artworks"
    private const val LEGACY_BACKUP_SUBFOLDER = "Backup"
    private const val LEGACY_MIKA_FOLDER = "mika"
    private const val LEGACY_SUBFOLDER = "backup"
    private const val LEGACY_BACKUP_DIR = "backups"
    private const val MAX_LOCAL_BACKUPS = 8

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Automatically ensures Internal Storage/Mika/Backups and Internal Storage/Mika/Artworks
     * (plus Documents/Pictures/internal fallbacks) exist cleanly.
     */
    fun ensureMikaStorageFolders(context: Context) {
        runCatching {
            @Suppress("DEPRECATION")
            val extRoot = Environment.getExternalStorageDirectory()
            if (extRoot != null) {
                File(File(extRoot, MIKA_ROOT_FOLDER), BACKUP_SUBFOLDER).apply { if (!exists()) mkdirs() }
                File(File(extRoot, MIKA_ROOT_FOLDER), ARTWORK_SUBFOLDER).apply { if (!exists()) mkdirs() }
            }
        }
        runCatching {
            val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            File(File(docsDir, MIKA_ROOT_FOLDER), BACKUP_SUBFOLDER).apply { if (!exists()) mkdirs() }
        }
        runCatching {
            val picsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            File(File(picsDir, MIKA_ROOT_FOLDER), ARTWORK_SUBFOLDER).apply { if (!exists()) mkdirs() }
        }
        runCatching {
            File(File(context.filesDir, MIKA_ROOT_FOLDER), BACKUP_SUBFOLDER).apply { if (!exists()) mkdirs() }
            File(File(context.filesDir, MIKA_ROOT_FOLDER), ARTWORK_SUBFOLDER).apply { if (!exists()) mkdirs() }
        }
    }

    /**
     * Primary backup directory at Internal Storage/Mika/Backups (or Documents/Mika/Backups / internal fallback).
     */
    fun getBackupDirectory(context: Context): File {
        val internalMikaBackup = File(File(context.filesDir, MIKA_ROOT_FOLDER), BACKUP_SUBFOLDER).apply {
            if (!exists()) mkdirs()
        }
        val externalRootMikaBackup = runCatching {
            @Suppress("DEPRECATION")
            val extRoot = Environment.getExternalStorageDirectory()
            File(File(extRoot, MIKA_ROOT_FOLDER), BACKUP_SUBFOLDER).also { dir ->
                if (!dir.exists()) dir.mkdirs()
            }
        }.getOrNull()
        if (externalRootMikaBackup != null && externalRootMikaBackup.exists() && externalRootMikaBackup.canWrite()) {
            return externalRootMikaBackup
        }
        val docsMikaBackup = runCatching {
            val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            File(File(docsDir, MIKA_ROOT_FOLDER), BACKUP_SUBFOLDER).also { dir ->
                if (!dir.exists()) dir.mkdirs()
            }
        }.getOrNull()

        return if (docsMikaBackup != null && docsMikaBackup.exists() && docsMikaBackup.canWrite()) {
            docsMikaBackup
        } else {
            internalMikaBackup
        }
    }

    fun getAllBackupDirectories(context: Context): List<File> {
        val dirs = mutableListOf<File>()
        runCatching {
            @Suppress("DEPRECATION")
            val extRoot = Environment.getExternalStorageDirectory()
            File(File(extRoot, MIKA_ROOT_FOLDER), BACKUP_SUBFOLDER)
                .takeIf { it.exists() && it.isDirectory }?.let { dirs.add(it) }
            File(File(extRoot, MIKA_ROOT_FOLDER), LEGACY_BACKUP_SUBFOLDER)
                .takeIf { it.exists() && it.isDirectory }?.let { dirs.add(it) }
            File(File(extRoot, LEGACY_MIKA_FOLDER), LEGACY_SUBFOLDER)
                .takeIf { it.exists() && it.isDirectory }?.let { dirs.add(it) }
        }
        runCatching {
            val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            File(File(docsDir, MIKA_ROOT_FOLDER), BACKUP_SUBFOLDER)
                .takeIf { it.exists() && it.isDirectory }?.let { dirs.add(it) }
            File(File(docsDir, MIKA_ROOT_FOLDER), LEGACY_BACKUP_SUBFOLDER)
                .takeIf { it.exists() && it.isDirectory }?.let { dirs.add(it) }
            File(File(docsDir, LEGACY_MIKA_FOLDER), LEGACY_SUBFOLDER)
                .takeIf { it.exists() && it.isDirectory }?.let { dirs.add(it) }
            File(docsDir, MIKA_ROOT_FOLDER)
                .takeIf { it.exists() && it.isDirectory }?.let { dirs.add(it) }
        }
        File(File(context.filesDir, MIKA_ROOT_FOLDER), BACKUP_SUBFOLDER)
            .takeIf { it.exists() && it.isDirectory }?.let { dirs.add(it) }
        File(File(context.filesDir, MIKA_ROOT_FOLDER), LEGACY_BACKUP_SUBFOLDER)
            .takeIf { it.exists() && it.isDirectory }?.let { dirs.add(it) }
        File(File(context.filesDir, LEGACY_MIKA_FOLDER), LEGACY_SUBFOLDER)
            .takeIf { it.exists() && it.isDirectory }?.let { dirs.add(it) }
        File(context.filesDir, LEGACY_MIKA_FOLDER).takeIf { it.exists() && it.isDirectory }?.let { dirs.add(it) }
        File(context.filesDir, LEGACY_BACKUP_DIR).takeIf { it.exists() && it.isDirectory }?.let { dirs.add(it) }
        return dirs.distinctBy { it.absolutePath }
    }

    suspend fun buildPayload(
        context: Context? = null,
        dao: MikaDao,
        settingsDataStore: SettingsDataStore
    ): MikaBackupPayload = withContext(Dispatchers.IO) {
        val settings = settingsDataStore.settingsFlow.first()
        val equalizer = settingsDataStore.equalizerFlow.first()
        val songs = dao.getAllSongsOnce()
        val songsById = songs.associateBy { it.id }

        val userStates = songs
            .filter {
                it.isFavorite || it.playCount > 0 || it.lastPlayedAt > 0L ||
                    it.hasLyrics || it.isHidden || it.mood.isNotBlank() || it.rating > 0
            }
            .map { s ->
                BackupSongUserStateDto(
                    songId = s.id,
                    filePath = s.filePath,
                    title = s.title,
                    artist = s.artist,
                    playCount = s.playCount,
                    lastPlayedAt = s.lastPlayedAt,
                    isFavorite = s.isFavorite,
                    hasLyrics = s.hasLyrics,
                    isHidden = s.isHidden,
                    mood = s.mood,
                    rating = s.rating
                )
            }

        val playlists = dao.getPlaylistsOnce()
        val refsByPlaylist = dao.getAllPlaylistSongRefsOnce().groupBy { it.playlistId }
        val playlistDtos = playlists.map { pl ->
            val trackDtos = refsByPlaylist[pl.id]
                .orEmpty()
                .sortedBy { it.sortOrder }
                .mapNotNull { ref ->
                    val s = songsById[ref.songId]
                    BackupPlaylistTrackRefDto(
                        songId = ref.songId,
                        filePath = s?.filePath ?: "",
                        title = s?.title ?: ""
                    )
                }
            BackupPlaylistDto(
                name = pl.name,
                createdAt = pl.createdAt,
                lastPlayedAt = pl.lastPlayedAt,
                tracks = trackDtos
            )
        }

        val historyDtos = dao.getAllPlayHistoryOnce().take(500).map { h ->
            val s = songsById[h.songId]
            BackupPlayHistoryEntryDto(
                songId = h.songId,
                filePath = s?.filePath ?: "",
                title = s?.title ?: "",
                playedAt = h.playedAt
            )
        }

        val searchDtos = dao.getSearchHistoryOnce().map { sh ->
            BackupSearchEntryDto(query = sh.query, searchedAt = sh.searchedAt)
        }

        val customLyricsMap = if (context != null) {
            val dir = File(context.filesDir, "custom_lyrics")
            dir.listFiles { f -> f.isFile && f.extension.equals("lrc", ignoreCase = true) }
                ?.mapNotNull { file ->
                    val id = file.nameWithoutExtension.toLongOrNull() ?: return@mapNotNull null
                    id to file.readText(Charsets.UTF_8)
                }?.toMap().orEmpty()
        } else emptyMap()

        MikaBackupPayload(
            createdAtMs = System.currentTimeMillis(),
            settings = settings.toDto(),
            equalizer = BackupEqualizerDto(
                enabled = equalizer.enabled,
                preset = equalizer.preset.name,
                bandLevelsMb = equalizer.bandLevelsMb,
                bassBoostStrength = equalizer.bassBoostStrength,
                virtualizerStrength = equalizer.virtualizerStrength
            ),
            songUserStates = userStates,
            playlists = playlistDtos,
            playHistory = historyDtos,
            searchHistory = searchDtos,
            customLyrics = customLyricsMap
        )
    }

    private fun encodePayloadToZipBytes(payload: MikaBackupPayload): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun putEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            val meta = BackupMetadataDto(
                schemaVersion = payload.schemaVersion,
                appName = payload.appName,
                appVersion = payload.appVersion,
                createdAtMs = payload.createdAtMs
            )
            putEntry("metadata.json", json.encodeToString(meta))
            putEntry("settings.json", json.encodeToString(payload.settings))
            putEntry("equalizer.json", json.encodeToString(payload.equalizer))
            putEntry("playlists.json", json.encodeToString(payload.playlists))
            putEntry("song_states.json", json.encodeToString(payload.songUserStates))
            putEntry("play_history.json", json.encodeToString(payload.playHistory))
            putEntry("search_history.json", json.encodeToString(payload.searchHistory))
            putEntry("custom_lyrics.json", json.encodeToString(payload.customLyrics))
        }
        return baos.toByteArray()
    }

    private fun decodeSettingsResilient(raw: String): BackupSettingsDto {
        runCatching { return json.decodeFromString<BackupSettingsDto>(raw) }
        val rootObj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
            ?: return BackupSettingsDto()
        val parsedWidget = rootObj["widgetConfig"]?.let { el ->
            runCatching { json.decodeFromJsonElement<WidgetConfig>(el) }.getOrNull()
        }?.sanitized() ?: WidgetConfig()
        val parsedMini = rootObj["miniPlayerConfig"]?.let { el ->
            val migrated = el.toString().replace("\"FLOATING_PILL\"", "\"CLASSIC\"")
            runCatching { json.decodeFromString<MiniPlayerConfig>(migrated) }.getOrNull()
        }?.sanitized() ?: MiniPlayerConfig()
        val parsedFull = rootObj["fullPlayerConfig"]?.let { el ->
            val rawFull = el.toString()
            val decoded = runCatching { json.decodeFromString<FullPlayerConfig>(rawFull) }.getOrNull()
            val legacyStyle = runCatching { el.jsonObject["style"]?.jsonPrimitive?.content }.getOrNull()
            when (legacyStyle) {
                "VINYL" -> decoded?.copy(vinylTurntableArtwork = true)
                "IMMERSIVE" -> decoded?.copy(immersiveArtworkBackdrop = true)
                "EDITORIAL" -> decoded?.copy(centerMetadata = false)
                else -> decoded
            }
        }?.sanitized() ?: FullPlayerConfig()
        val parsedSound = rootObj["soundControl"]?.let { el ->
            runCatching { json.decodeFromJsonElement<SoundControlSettings>(el) }.getOrNull()
        }?.sanitized() ?: SoundControlSettings()

        val cleanedMap = rootObj.toMutableMap().apply {
            put("widgetConfig", json.encodeToJsonElement(parsedWidget))
            put("miniPlayerConfig", json.encodeToJsonElement(parsedMini))
            put("fullPlayerConfig", json.encodeToJsonElement(parsedFull))
            put("soundControl", json.encodeToJsonElement(parsedSound))
        }
        return runCatching {
            json.decodeFromJsonElement<BackupSettingsDto>(JsonObject(cleanedMap))
        }.getOrElse {
            BackupSettingsDto(
                widgetConfig = parsedWidget,
                miniPlayerConfig = parsedMini,
                fullPlayerConfig = parsedFull,
                soundControl = parsedSound
            )
        }
    }

    private fun decodePayloadFromBytes(bytes: ByteArray): MikaBackupPayload {
        // Detect ZIP archive header ('P','K')
        if (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            val entries = HashMap<String, String>()
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            val meta = entries["metadata.json"]?.let {
                runCatching { json.decodeFromString<BackupMetadataDto>(it) }.getOrNull()
            } ?: BackupMetadataDto()
            val settings = entries["settings.json"]?.let {
                decodeSettingsResilient(it)
            } ?: BackupSettingsDto()
            val eq = entries["equalizer.json"]?.let {
                runCatching { json.decodeFromString<BackupEqualizerDto>(it) }.getOrNull()
            } ?: BackupEqualizerDto()
            val states = entries["song_states.json"]?.let {
                runCatching { json.decodeFromString<List<BackupSongUserStateDto>>(it) }.getOrNull()
            } ?: emptyList()
            val playlists = entries["playlists.json"]?.let {
                runCatching { json.decodeFromString<List<BackupPlaylistDto>>(it) }.getOrNull()
            } ?: emptyList()
            val history = entries["play_history.json"]?.let {
                runCatching { json.decodeFromString<List<BackupPlayHistoryEntryDto>>(it) }.getOrNull()
            } ?: emptyList()
            val search = entries["search_history.json"]?.let {
                runCatching { json.decodeFromString<List<BackupSearchEntryDto>>(it) }.getOrNull()
            } ?: emptyList()
            val lyrics = entries["custom_lyrics.json"]?.let {
                runCatching { json.decodeFromString<Map<Long, String>>(it) }.getOrNull()
            } ?: emptyMap()

            return MikaBackupPayload(
                schemaVersion = meta.schemaVersion,
                appName = meta.appName,
                appVersion = meta.appVersion,
                createdAtMs = meta.createdAtMs,
                settings = settings,
                equalizer = eq,
                songUserStates = states,
                playlists = playlists,
                playHistory = history,
                searchHistory = search,
                customLyrics = lyrics
            )
        }
        // Fallback: legacy single JSON backup file
        val rawText = bytes.toString(Charsets.UTF_8)
        runCatching { return json.decodeFromString<MikaBackupPayload>(rawText) }
        val rootObj = json.parseToJsonElement(rawText).jsonObject
        val repairedSettings = rootObj["settings"]?.let {
            decodeSettingsResilient(it.toString())
        } ?: BackupSettingsDto()
        val repairedObj = JsonObject(
            rootObj.toMutableMap().apply {
                put("settings", json.encodeToJsonElement(repairedSettings))
            }
        )
        return json.decodeFromJsonElement<MikaBackupPayload>(repairedObj)
    }

    suspend fun createInternalBackup(
        context: Context,
        dao: MikaDao,
        settingsDataStore: SettingsDataStore,
        prefix: String = "mika_backup"
    ): LocalBackupFileInfo = withContext(Dispatchers.IO) {
        val payload = buildPayload(context, dao, settingsDataStore)
        val zipBytes = encodePayloadToZipBytes(payload)
        val dir = getBackupDirectory(context)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(payload.createdAtMs))
        val fileName = "${prefix}_$stamp.zip"
        val target = File(dir, fileName)
        FileOutputStream(target).use { out ->
            out.write(zipBytes)
            out.flush()
        }

        // Mirror copy into internal /mika/backup
        val internalMika = File(File(context.filesDir, MIKA_ROOT_FOLDER), BACKUP_SUBFOLDER).apply { if (!exists()) mkdirs() }
        if (internalMika.absolutePath != dir.absolutePath) {
            runCatching {
                File(internalMika, fileName).writeBytes(zipBytes)
                pruneOldBackups(internalMika)
            }
        }

        val settings = settingsDataStore.settingsFlow.first()
        if (settings.backupLocationUri.isNotBlank()) {
            mirrorBytesToTreeUri(context, settings.backupLocationUri, fileName, "application/zip", zipBytes)
        }

        settingsDataStore.updateLastAutoBackupAtMs(payload.createdAtMs)
        pruneOldBackups(dir)

        LocalBackupFileInfo(
            file = target,
            name = target.name,
            createdAtMs = payload.createdAtMs,
            sizeBytes = target.length(),
            trackStatsCount = payload.songUserStates.size,
            playlistsCount = payload.playlists.size,
            favoritesCount = payload.songUserStates.count { it.isFavorite }
        )
    }

    private fun mirrorBytesToTreeUri(
        context: Context,
        treeUriString: String,
        fileName: String,
        mimeType: String,
        content: ByteArray
    ): Boolean {
        return runCatching {
            val treeUri = Uri.parse(treeUriString)
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                mimeType,
                fileName
            ) ?: return false
            context.contentResolver.openOutputStream(createdUri)?.use { out ->
                out.write(content)
                out.flush()
            }
            true
        }.getOrDefault(false)
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        dao: MikaDao,
        settingsDataStore: SettingsDataStore
    ): MikaBackupPayload = withContext(Dispatchers.IO) {
        val payload = buildPayload(context, dao, settingsDataStore)
        val zipBytes = encodePayloadToZipBytes(payload)
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(zipBytes)
            stream.flush()
        } ?: error("Cannot write to destination file")
        settingsDataStore.updateLastAutoBackupAtMs(payload.createdAtMs)
        payload
    }

    suspend fun parseFromUri(context: Context, uri: Uri): MikaBackupPayload = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.readBytes()
        } ?: error("Cannot read selected backup file")
        decodePayloadFromBytes(bytes)
    }

    suspend fun parseFromFile(file: File): MikaBackupPayload = withContext(Dispatchers.IO) {
        val bytes = FileInputStream(file).use { it.readBytes() }
        decodePayloadFromBytes(bytes)
    }

    suspend fun listLocalBackups(context: Context): List<LocalBackupFileInfo> = withContext(Dispatchers.IO) {
        val seenNames = HashSet<String>()
        val files = getAllBackupDirectories(context)
            .flatMap { dir ->
                dir.listFiles { f ->
                    f.isFile && (f.extension.equals("zip", ignoreCase = true) || f.extension.equals("json", ignoreCase = true))
                }?.toList().orEmpty()
            }
            .sortedByDescending { it.lastModified() }
            .filter { seenNames.add(it.name) }

        files.mapNotNull { file ->
            runCatching {
                val payload = parseFromFile(file)
                LocalBackupFileInfo(
                    file = file,
                    name = file.name,
                    createdAtMs = payload.createdAtMs,
                    sizeBytes = file.length(),
                    trackStatsCount = payload.songUserStates.size,
                    playlistsCount = payload.playlists.size,
                    favoritesCount = payload.songUserStates.count { it.isFavorite }
                )
            }.getOrNull()
        }
    }

    suspend fun restorePayload(
        context: Context? = null,
        payload: MikaBackupPayload,
        dao: MikaDao,
        settingsDataStore: SettingsDataStore
    ): BackupRestoreSummary = withContext(Dispatchers.IO) {
        val existingSongs = dao.getAllSongsOnce()
        val byId = existingSongs.associateBy { it.id }
        val byPath = existingSongs.filter { it.filePath.isNotBlank() }.associateBy { it.filePath }
        val byTitleArtist = existingSongs
            .filter { it.title.isNotBlank() && it.artist.isNotBlank() }
            .groupBy { "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}" }
        val byTitle = existingSongs
            .filter { it.title.isNotBlank() }
            .groupBy { it.title.trim().lowercase() }

        fun resolveSongId(songId: Long, filePath: String, title: String, artist: String = ""): Long? {
            if (filePath.isNotBlank()) {
                byPath[filePath]?.let { return it.id }
            }
            if (title.isNotBlank() && artist.isNotBlank()) {
                val key = "${title.trim().lowercase()}|${artist.trim().lowercase()}"
                byTitleArtist[key]?.let { matches ->
                    return (matches.firstOrNull { it.id == songId } ?: matches.first()).id
                }
            }
            if (title.isNotBlank()) {
                val key = title.trim().lowercase()
                byTitle[key]?.let { matches ->
                    return (matches.firstOrNull { it.id == songId } ?: matches.first()).id
                }
            }
            val idCandidate = byId[songId] ?: return null
            val hasNoIdentifyingMeta = filePath.isBlank() && title.isBlank()
            val matchesPath = filePath.isNotBlank() && idCandidate.filePath == filePath
            val matchesTitle = title.isNotBlank() && idCandidate.title.trim().equals(title.trim(), ignoreCase = true)
            return if (hasNoIdentifyingMeta || matchesPath || matchesTitle) idCandidate.id else null
        }

        val songStateRecords = payload.songUserStates.mapNotNull { state ->
            val resolvedId = resolveSongId(state.songId, state.filePath, state.title, state.artist)
                ?: return@mapNotNull null
            RestoredSongStateRecord(
                songId = resolvedId,
                playCount = state.playCount.coerceAtLeast(0),
                lastPlayedAt = state.lastPlayedAt.coerceAtLeast(0L),
                isFavorite = state.isFavorite,
                hasLyrics = state.hasLyrics,
                isHidden = state.isHidden,
                mood = state.mood,
                rating = state.rating.coerceIn(0, 5)
            )
        }

        val resolvedLyricsEntries = if (context != null && payload.customLyrics.isNotEmpty()) {
            val metaByOldId = HashMap<Long, Triple<String, String, String>>()
            payload.songUserStates.forEach { st ->
                metaByOldId[st.songId] = Triple(st.filePath, st.title, st.artist)
            }
            payload.playlists.forEach { pl ->
                pl.tracks.forEach { tr ->
                    metaByOldId.putIfAbsent(tr.songId, Triple(tr.filePath, tr.title, ""))
                }
            }
            payload.playHistory.forEach { h ->
                metaByOldId.putIfAbsent(h.songId, Triple(h.filePath, h.title, ""))
            }
            payload.customLyrics.mapNotNull { (oldId, rawLyrics) ->
                val meta = metaByOldId[oldId]
                val resolvedId = resolveSongId(
                    songId = oldId,
                    filePath = meta?.first.orEmpty(),
                    title = meta?.second.orEmpty(),
                    artist = meta?.third.orEmpty()
                ) ?: return@mapNotNull null
                resolvedId to rawLyrics
            }
        } else {
            emptyList()
        }

        val playlistRecords = payload.playlists.map { plDto ->
            val resolvedIds = plDto.tracks.mapNotNull { t ->
                resolveSongId(t.songId, t.filePath, t.title)
            }.distinct()
            RestoredPlaylistRecord(
                name = plDto.name,
                createdAt = plDto.createdAt,
                lastPlayedAt = plDto.lastPlayedAt,
                songIds = resolvedIds
            )
        }

        val resolvedHistory = payload.playHistory.mapNotNull { entry ->
            val resolvedId = resolveSongId(entry.songId, entry.filePath, entry.title) ?: return@mapNotNull null
            PlayHistoryEntity(songId = resolvedId, playedAt = entry.playedAt)
        }

        val searchEntries = payload.searchHistory
            .filter { it.query.isNotBlank() }
            .map { SearchHistoryEntity(it.query, it.searchedAt) }

        val restoredPlaylists = dao.restoreUserDataTransaction(
            songStates = songStateRecords,
            lyricsSongIds = resolvedLyricsEntries.map { it.first },
            playlists = playlistRecords,
            playHistory = resolvedHistory,
            searchHistory = searchEntries
        )

        if (context != null && resolvedLyricsEntries.isNotEmpty()) {
            resolvedLyricsEntries.forEach { (resolvedId, rawLyrics) ->
                runCatching { LyricsParser.saveCustomLyrics(context, resolvedId, rawLyrics) }
            }
        }

        settingsDataStore.restoreSettings(payload.settings.toDomain())
        settingsDataStore.saveEqualizerState(
            EqualizerState(
                enabled = payload.equalizer.enabled,
                preset = runCatching { EqPreset.valueOf(payload.equalizer.preset) }.getOrDefault(EqPreset.NORMAL),
                bandLevelsMb = payload.equalizer.bandLevelsMb
                    .map { it.coerceIn(-1500, 1500) }
                    .ifEmpty { listOf(0, 0, 0, 0, 0) },
                bassBoostStrength = payload.equalizer.bassBoostStrength.coerceIn(0, 1000),
                virtualizerStrength = payload.equalizer.virtualizerStrength.coerceIn(0, 1000)
            )
        )

        BackupRestoreSummary(
            createdAtMs = payload.createdAtMs,
            restoredPlaylists = restoredPlaylists,
            restoredSongStates = songStateRecords.size,
            restoredHistoryEntries = resolvedHistory.size,
            restoredSearchEntries = searchEntries.size
        )
    }

    // Overload kept for tests calling restorePayload(payload, dao, settingsDataStore) directly
    suspend fun restorePayload(
        payload: MikaBackupPayload,
        dao: MikaDao,
        settingsDataStore: SettingsDataStore
    ): BackupRestoreSummary = restorePayload(null, payload, dao, settingsDataStore)

    suspend fun runScheduledAutoBackupIfDue(
        context: Context,
        dao: MikaDao,
        settingsDataStore: SettingsDataStore
    ): LocalBackupFileInfo? {
        val settings = settingsDataStore.settingsFlow.first()
        val intervalDays = settings.autoBackupIntervalDays
        if (intervalDays <= 0) return null
        val intervalMs = intervalDays * 86_400_000L
        val now = System.currentTimeMillis()
        if (settings.lastAutoBackupAtMs > 0L && (now - settings.lastAutoBackupAtMs) < intervalMs) {
            return null
        }
        return runCatching {
            createInternalBackup(context, dao, settingsDataStore, prefix = "mika_auto")
        }.getOrNull()
    }

    private fun pruneOldBackups(dir: File) {
        val backups = dir.listFiles { f ->
            f.isFile && (f.extension.equals("zip", ignoreCase = true) || f.extension.equals("json", ignoreCase = true))
        }?.sortedByDescending { it.lastModified() } ?: return
        if (backups.size > MAX_LOCAL_BACKUPS) {
            backups.drop(MAX_LOCAL_BACKUPS).forEach { runCatching { it.delete() } }
        }
    }

    private fun AppSettings.toDto(): BackupSettingsDto = BackupSettingsDto(
        themeMode = themeMode.name,
        accentColorId = accentColorId,
        customAccentArgb = customAccentArgb,
        autoColoring = autoColoring,
        applyColorOnApp = applyColorOnApp,
        applyColorOnPlayer = applyColorOnPlayer,
        gradientStyle = gradientStyle.name,
        applyGradientToMiniPlayer = applyGradientToMiniPlayer,
        applyGradientToFullPlayer = applyGradientToFullPlayer,
        applyGradientToSurfaces = applyGradientToSurfaces,
        sortField = sortField.name,
        sortDirection = sortDirection.name,
        gaplessPlayback = gaplessPlayback,
        crossfadeDurationSec = crossfadeDurationSec,
        playbackSpeed = playbackSpeed,
        playbackPitch = playbackPitch,
        skipIntervalSec = skipIntervalSec,
        rememberLastPosition = rememberLastPosition,
        showLyricsBadges = showLyricsBadges,
        fontScale = fontScale,
        generalFont = generalFont.name,
        headingFont = headingFont.name,
        appIconScale = appIconScale,
        cornerRadiusDp = cornerRadiusDp,
        seekBarStyle = seekBarStyle.name,
        showActualWaveformSeekbar = showActualWaveformSeekbar,
        showLiveWaveformSeekbar = showLiveWaveformSeekbar,
        playbackIconStyle = playbackIconStyle.name,
        enabledTabs = enabledTabs.map { it.name },
        defaultTab = defaultTab.name,
        tabTapAction = tabTapAction.name,
        tabLongPressAction = tabLongPressAction.name,
        excludedFolders = excludedFolders.toList(),
        minDurationSec = minDurationSec,
        minFileSizeKb = minFileSizeKb,
        obeyNoMedia = obeyNoMedia,
        autoScanOnStartup = autoScanOnStartup,
        extensionBlacklist = extensionBlacklist.toList(),
        groupArtworkByAlbum = groupArtworkByAlbum,
        enableArtworkCache = enableArtworkCache,
        uniqueArtworkHash = uniqueArtworkHash,
        forceSquaredTrackThumbnail = forceSquaredTrackThumbnail,
        trackThumbnailSizeDp = trackThumbnailSizeDp,
        trackTileHeightDp = trackTileHeightDp,
        albumHeaderStyle = albumHeaderStyle.name,
        artistHeaderStyle = artistHeaderStyle.name,
        genreHeaderStyle = genreHeaderStyle.name,
        playlistHeaderStyle = playlistHeaderStyle.name,
        showActualArtworkRatio = showActualArtworkRatio,
        showActualArtworkInLists = showActualArtworkInLists,
        showLikeButtonInList = showLikeButtonInList,
        trackSwipeEnabled = trackSwipeEnabled,
        swipeLeftAction = swipeLeftAction.name,
        swipeRightAction = swipeRightAction.name,
        libraryTabStyle = libraryTabStyle.name,
        playingTrackHighlightStyle = playingTrackHighlightStyle.name,
        songTileStyle = songTileStyle.name,
        statsSectionOrder = statsSectionOrder.map { it.name },
        hiddenStatsSections = hiddenStatsSections.map { it.name },
        swipeToOpenDrawer = swipeToOpenDrawer,
        playlistSortField = playlistSortField.name,
        playlistSortDirection = playlistSortDirection.name,
        folderListSortField = folderListSortField.name,
        folderListSortDirection = folderListSortDirection.name,
        albumSortField = albumSortField.name,
        albumSortDirection = albumSortDirection.name,
        artistSortField = artistSortField.name,
        artistSortDirection = artistSortDirection.name,
        showBottomNavBar = showBottomNavBar,
        bottomNavMode = bottomNavMode.name,
        hideTopLibraryTabs = hideTopLibraryTabs,
        bottomNavStyle = bottomNavStyle.name,
        bottomNavOrder = bottomNavOrder.map { it.name },
        hiddenBottomNavItems = hiddenBottomNavItems.map { it.name },
        libraryFabAction = libraryFabAction.name,
        enabledPipModes = enabledPipModes.map { it.name },
        allowSimultaneousPlayback = allowSimultaneousPlayback,
        autoScanAudio = autoScanAudio,
        autoScanVideo = autoScanVideo,
        includeVideosInLibrary = includeVideosInLibrary,
        videoGridView = videoGridView,
        videoSortField = videoSortField.name,
        videoSortDirection = videoSortDirection.name,
        rememberVideoPosition = rememberVideoPosition,
        autoRotateVideo = autoRotateVideo,
        defaultVideoSpeed = defaultVideoSpeed,
        videoSeekStepSec = videoSeekStepSec,
        videoDoubleTapToSeek = videoDoubleTapToSeek,
        videoLongPress2xSpeed = videoLongPress2xSpeed,
        videoDoubleTapToPause = videoDoubleTapToPause,
        videoHorizontalSwipeSeek = videoHorizontalSwipeSeek,
        videoRightSwipeVolume = videoRightSwipeVolume,
        videoLeftSwipeBrightness = videoLeftSwipeBrightness,
        autoPlayNextVideo = autoPlayNextVideo,
        enablePipOnMinimize = enablePipOnMinimize,
        videoOrientationMode = videoOrientationMode.name,
        hiddenVideoUris = hiddenVideoUris.toList(),
        queueSwipeEnabled = queueSwipeEnabled,
        autoBackupIntervalDays = autoBackupIntervalDays,
        enableFoldersHierarchy = enableFoldersHierarchy,
        skipSingleSubfolder = skipSingleSubfolder,
        skipSilence = skipSilence,
        crossfadeEnabled = crossfadeEnabled,
        crossfadeDurationMs = crossfadeDurationMs,
        crossfadeTriggerLastSec = crossfadeTriggerLastSec,
        crossfadeStyle = crossfadeStyle.name,
        playPauseFadeEnabled = playPauseFadeEnabled,
        playFadeDurationMs = playFadeDurationMs,
        pauseFadeDurationMs = pauseFadeDurationMs,
        jumpToFirstAfterQueue = jumpToFirstAfterQueue,
        previousButtonReplays = previousButtonReplays,
        autoPlayOnNextPrevious = autoPlayOnNextPrevious,
        restorePositionMinDurationMin = restorePositionMinDurationMin,
        killPlayerOnDismiss = killPlayerOnDismiss.name,
        onNotificationTap = onNotificationTap.name,
        dismissibleMiniplayer = dismissibleMiniplayer,
        autoKillIdleMinutes = autoKillIdleMinutes,
        notificationStyle = notificationStyle.name,
        showNotificationControlsOnLockScreen = showNotificationControlsOnLockScreen,
        showNotificationArtwork = showNotificationArtwork,
        notificationShowPrevious = notificationShowPrevious,
        notificationShowPlayPause = notificationShowPlayPause,
        notificationShowNext = notificationShowNext,
        notificationShowFavorite = notificationShowFavorite,
        notificationShowClose = notificationShowClose,
        notificationCustomButtons = notificationCustomButtons.map { it.name },
        enableBlurEffect = enableBlurEffect,
        enableGlowEffect = enableGlowEffect,
        enableParallaxEffect = enableParallaxEffect,
        backgroundEffect = backgroundEffect.name,
        playerBackgroundMode = playerBackgroundMode.name,
        playerBackgroundVignette = playerBackgroundVignette,
        playerBackgroundAnimated = playerBackgroundAnimated,
        playerBackgroundColorWhenExpanded = playerBackgroundColorWhenExpanded,
        playerBackgroundBlurDp = playerBackgroundBlurDp,
        playerBackgroundDimAlpha = playerBackgroundDimAlpha,
        playerBackgroundIntensity = playerBackgroundIntensity,
        showHomeGreeting = showHomeGreeting,
        homeSectionOrder = homeSectionOrder.map { it.name },
        hiddenHomeSections = hiddenHomeSections.map { it.name },
        showStatisticsFeature = showStatisticsFeature,
        hideStatusBar = hideStatusBar,
        pinnedFolders = pinnedFolders.toList(),
        pickColorsFromWallpaper = pickColorsFromWallpaper,
        forceMiniPlayerTrackColors = forceMiniPlayerTrackColors,
        usePitchBlack = usePitchBlack,
        customDarkAccentArgb = customDarkAccentArgb,
        doubleTapToToggleLyrics = doubleTapToToggleLyrics,
        artworkTapAction = artworkTapAction.name,
        artworkLongPressAction = artworkLongPressAction.name,
        queueSwipeLeftAction = queueSwipeLeftAction.name,
        queueSwipeRightAction = queueSwipeRightAction.name,
        playerArtworkTapAction = playerArtworkTapAction.name,
        playerArtworkDoubleTapAction = playerArtworkDoubleTapAction.name,
        playerArtworkLongPressAction = playerArtworkLongPressAction.name,
        playerArtworkSwipeAction = playerArtworkSwipeAction.name,
        listArtworkTapAction = listArtworkTapAction.name,
        listArtworkDoubleTapAction = listArtworkDoubleTapAction.name,
        listArtworkLongPressAction = listArtworkLongPressAction.name,
        listArtworkSwipeAction = listArtworkSwipeAction.name,
        appIconPreset = appIconPreset.name,
        widgetConfig = widgetConfig,
        miniPlayerConfig = miniPlayerConfig,
        fullPlayerConfig = fullPlayerConfig,
        soundControl = soundControl,
        autoPurgeTrash30Days = autoPurgeTrash30Days
    )

    private fun Float.finiteOr(default: Float): Float = if (isFinite()) this else default

    private fun BackupSettingsDto.toDomain(): AppSettings {
        val defaultLibraryTabs = listOf(
            MainTab.SONGS,
            MainTab.ALBUMS,
            MainTab.ARTISTS,
            MainTab.GENRES
        )
        val tabs = enabledTabs
            .filter { it != "PLAYLISTS" }
            .mapNotNull { runCatching { MainTab.valueOf(it) }.getOrNull() }
            .distinct()
            .ifEmpty { defaultLibraryTabs }
        val defTab = defaultTab
            .takeIf { it != "PLAYLISTS" }
            ?.let { runCatching { MainTab.valueOf(it) }.getOrNull() }
            ?.takeIf { it in tabs }
            ?: (MainTab.SONGS.takeIf { it in tabs } ?: tabs.first())
        val parsedNavOrder = bottomNavOrder.mapNotNull { runCatching { BottomNavDest.valueOf(it) }.getOrNull() }
            .distinct()
            .let { list -> (list + BottomNavDest.entries.filter { it !in list }) }
        val parsedHiddenNav = hiddenBottomNavItems
            .mapNotNull { runCatching { BottomNavDest.valueOf(it) }.getOrNull() }
            .toSet()
            .let { hidden ->
                if (hidden.size >= BottomNavDest.entries.size) hidden - BottomNavDest.HOME else hidden
            }
        val parsedHiddenStats = hiddenStatsSections
            .mapNotNull { runCatching { StatsSectionId.valueOf(it) }.getOrNull() }
            .toSet()
            .let { hidden ->
                if (hidden.size >= StatsSectionId.entries.size) hidden - StatsSectionId.OVERVIEW else hidden
            }
        val parsedHiddenHome = hiddenHomeSections
            .mapNotNull { runCatching { HomeSectionId.valueOf(it) }.getOrNull() }
            .toSet()
            .let { hidden ->
                if (hidden.size >= HomeSectionId.entries.size) hidden - HomeSectionId.QUICK_ACCESS else hidden
            }

        return AppSettings(
            themeMode = runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.SYSTEM),
            accentColorId = accentColorId,
            customAccentArgb = customAccentArgb,
            autoColoring = autoColoring,
            applyColorOnApp = applyColorOnApp,
            applyColorOnPlayer = applyColorOnPlayer,
            gradientStyle = runCatching { GradientStyle.valueOf(gradientStyle) }.getOrDefault(GradientStyle.AURORA_DUAL),
            applyGradientToMiniPlayer = applyGradientToMiniPlayer,
            applyGradientToFullPlayer = applyGradientToFullPlayer,
            applyGradientToSurfaces = applyGradientToSurfaces,
            sortField = runCatching { SortField.valueOf(sortField) }.getOrDefault(SortField.TITLE),
            sortDirection = runCatching { SortDirection.valueOf(sortDirection) }.getOrDefault(SortDirection.ASCENDING),
            gaplessPlayback = gaplessPlayback,
            crossfadeDurationSec = crossfadeDurationSec.coerceIn(0, 12),
            playbackSpeed = playbackSpeed.finiteOr(1.0f).coerceIn(0.25f, 2.5f),
            playbackPitch = playbackPitch.finiteOr(1.0f).coerceIn(0.5f, 2.0f),
            skipIntervalSec = skipIntervalSec.coerceIn(3, 60),
            rememberLastPosition = rememberLastPosition,
            showLyricsBadges = showLyricsBadges,
            fontScale = fontScale.finiteOr(0.95f).coerceIn(0.85f, 1.30f),
            generalFont = runCatching { MikaFontOption.valueOf(generalFont) }.getOrDefault(MikaFontOption.LEXEND_DECA),
            headingFont = runCatching { MikaFontOption.valueOf(headingFont) }.getOrDefault(MikaFontOption.LEXEND_DECA),
            appIconScale = appIconScale.finiteOr(0.95f).coerceIn(0.80f, 1.30f),
            cornerRadiusDp = cornerRadiusDp.coerceIn(4, 28),
            seekBarStyle = if (seekBarStyle == "TICK_RULER") SeekBarStyle.SLEEK_CAPSULE
                else runCatching { SeekBarStyle.valueOf(seekBarStyle) }.getOrDefault(SeekBarStyle.SLEEK_CAPSULE),
            showActualWaveformSeekbar = showActualWaveformSeekbar,
            showLiveWaveformSeekbar = showLiveWaveformSeekbar,
            playbackIconStyle = runCatching { PlaybackIconStyle.valueOf(playbackIconStyle) }.getOrDefault(PlaybackIconStyle.BROKEN),
            enabledTabs = tabs,
            defaultTab = defTab,
            tabTapAction = runCatching { TabTapAction.valueOf(tabTapAction) }.getOrDefault(TabTapAction.SCROLL_TOP),
            tabLongPressAction = runCatching { TabLongPressAction.valueOf(tabLongPressAction) }.getOrDefault(TabLongPressAction.CUSTOMIZE_TABS),
            excludedFolders = excludedFolders.toSet(),
            minDurationSec = minDurationSec.coerceIn(0, 300),
            minFileSizeKb = minFileSizeKb.coerceIn(0, 10240),
            obeyNoMedia = obeyNoMedia,
            autoScanOnStartup = autoScanOnStartup,
            extensionBlacklist = extensionBlacklist.toSet(),
            groupArtworkByAlbum = groupArtworkByAlbum,
            enableArtworkCache = enableArtworkCache,
            uniqueArtworkHash = uniqueArtworkHash,
            forceSquaredTrackThumbnail = forceSquaredTrackThumbnail,
            trackThumbnailSizeDp = if (trackThumbnailSizeDp <= 0) 0 else trackThumbnailSizeDp.coerceIn(36, 80),
            trackTileHeightDp = if (trackTileHeightDp <= 0) 0 else trackTileHeightDp.coerceIn(48, 96),
            albumHeaderStyle = runCatching { SubpageHeaderStyle.valueOf(albumHeaderStyle) }.getOrDefault(SubpageHeaderStyle.COMPACT),
            artistHeaderStyle = runCatching { SubpageHeaderStyle.valueOf(artistHeaderStyle) }.getOrDefault(SubpageHeaderStyle.COMPACT),
            genreHeaderStyle = runCatching { SubpageHeaderStyle.valueOf(genreHeaderStyle) }.getOrDefault(SubpageHeaderStyle.COMPACT),
            playlistHeaderStyle = runCatching { SubpageHeaderStyle.valueOf(playlistHeaderStyle) }.getOrDefault(SubpageHeaderStyle.COMPACT),
            showActualArtworkRatio = showActualArtworkRatio,
            showActualArtworkInLists = showActualArtworkInLists,
            showLikeButtonInList = showLikeButtonInList,
            trackSwipeEnabled = trackSwipeEnabled,
            queueSwipeEnabled = queueSwipeEnabled,
            swipeLeftAction = runCatching { TrackSwipeAction.valueOf(swipeLeftAction) }.getOrDefault(TrackSwipeAction.ADD_TO_QUEUE),
            swipeRightAction = runCatching { TrackSwipeAction.valueOf(swipeRightAction) }.getOrDefault(TrackSwipeAction.FAVORITE),
            queueSwipeLeftAction = runCatching { TrackSwipeAction.valueOf(queueSwipeLeftAction) }.getOrDefault(TrackSwipeAction.TRASH),
            queueSwipeRightAction = runCatching { TrackSwipeAction.valueOf(queueSwipeRightAction) }.getOrDefault(TrackSwipeAction.FAVORITE),
            libraryTabStyle = runCatching { LibraryTabStyle.valueOf(libraryTabStyle) }.getOrDefault(LibraryTabStyle.PILLS),
            playingTrackHighlightStyle = runCatching { PlayingTrackHighlightStyle.valueOf(playingTrackHighlightStyle) }.getOrDefault(PlayingTrackHighlightStyle.AURORA_GLOW),
            songTileStyle = runCatching { SongTileStyle.valueOf(songTileStyle) }.getOrDefault(SongTileStyle.CLASSIC_ROW),
            statsSectionOrder = statsSectionOrder.mapNotNull { runCatching { StatsSectionId.valueOf(it) }.getOrNull() }
                .distinct()
                .let { list -> (list + StatsSectionId.entries.filter { it !in list }) },
            hiddenStatsSections = parsedHiddenStats,
            swipeToOpenDrawer = swipeToOpenDrawer,
            playlistSortField = runCatching { PlaylistSortField.valueOf(playlistSortField) }.getOrDefault(PlaylistSortField.CREATED_AT),
            playlistSortDirection = runCatching { SortDirection.valueOf(playlistSortDirection) }.getOrDefault(SortDirection.DESCENDING),
            folderListSortField = runCatching { FolderSortField.valueOf(folderListSortField) }.getOrDefault(FolderSortField.NAME),
            folderListSortDirection = runCatching { SortDirection.valueOf(folderListSortDirection) }.getOrDefault(SortDirection.ASCENDING),
            albumSortField = runCatching { AlbumSortField.valueOf(albumSortField) }.getOrDefault(AlbumSortField.NAME),
            albumSortDirection = runCatching { SortDirection.valueOf(albumSortDirection) }.getOrDefault(SortDirection.ASCENDING),
            artistSortField = runCatching { ArtistSortField.valueOf(artistSortField) }.getOrDefault(ArtistSortField.NAME),
            artistSortDirection = runCatching { SortDirection.valueOf(artistSortDirection) }.getOrDefault(SortDirection.ASCENDING),
            showBottomNavBar = showBottomNavBar,
            bottomNavMode = runCatching { BottomNavMode.valueOf(bottomNavMode) }.getOrDefault(BottomNavMode.DESTINATIONS),
            hideTopLibraryTabs = hideTopLibraryTabs,
            bottomNavStyle = runCatching { BottomNavStyle.valueOf(bottomNavStyle) }.getOrDefault(BottomNavStyle.CAPSULE_DOCK),
            bottomNavOrder = parsedNavOrder,
            hiddenBottomNavItems = parsedHiddenNav,
            libraryFabAction = runCatching { LibraryFabAction.valueOf(libraryFabAction) }
                .getOrDefault(LibraryFabAction.NONE),
            enabledPipModes = enabledPipModes
                .mapNotNull { runCatching { PipContentMode.valueOf(it) }.getOrNull() }
                .toSet(),
            allowSimultaneousPlayback = allowSimultaneousPlayback,
            autoScanAudio = autoScanAudio,
            autoScanVideo = autoScanVideo,
            includeVideosInLibrary = includeVideosInLibrary,
            videoGridView = videoGridView,
            videoSortField = runCatching { VideoSortField.valueOf(videoSortField) }
                .getOrDefault(VideoSortField.DATE_ADDED),
            videoSortDirection = runCatching { SortDirection.valueOf(videoSortDirection) }
                .getOrDefault(SortDirection.DESCENDING),
            rememberVideoPosition = rememberVideoPosition,
            autoRotateVideo = autoRotateVideo,
            defaultVideoSpeed = defaultVideoSpeed.finiteOr(1.0f).coerceIn(0.25f, 2.5f),
            videoSeekStepSec = videoSeekStepSec.coerceIn(3, 60),
            videoDoubleTapToSeek = videoDoubleTapToSeek,
            videoLongPress2xSpeed = videoLongPress2xSpeed,
            videoDoubleTapToPause = videoDoubleTapToPause,
            videoHorizontalSwipeSeek = videoHorizontalSwipeSeek,
            videoRightSwipeVolume = videoRightSwipeVolume,
            videoLeftSwipeBrightness = videoLeftSwipeBrightness,
            autoPlayNextVideo = autoPlayNextVideo,
            enablePipOnMinimize = enablePipOnMinimize,
            videoOrientationMode = runCatching { VideoOrientationMode.valueOf(videoOrientationMode) }
                .getOrDefault(VideoOrientationMode.VIDEO),
            hiddenVideoUris = hiddenVideoUris.toSet(),
            autoBackupIntervalDays = autoBackupIntervalDays.coerceIn(0, 90),
            enableFoldersHierarchy = enableFoldersHierarchy,
            skipSingleSubfolder = skipSingleSubfolder,
            skipSilence = skipSilence,
            crossfadeEnabled = crossfadeEnabled,
            crossfadeDurationMs = crossfadeDurationMs.coerceIn(200, 12000),
            crossfadeTriggerLastSec = crossfadeTriggerLastSec.coerceIn(1, 15),
            crossfadeStyle = runCatching { CrossfadeStyle.valueOf(crossfadeStyle) }.getOrDefault(CrossfadeStyle.DEFAULT),
            playPauseFadeEnabled = playPauseFadeEnabled,
            playFadeDurationMs = playFadeDurationMs.coerceIn(0, 3000),
            pauseFadeDurationMs = pauseFadeDurationMs.coerceIn(0, 3000),
            jumpToFirstAfterQueue = jumpToFirstAfterQueue,
            previousButtonReplays = previousButtonReplays,
            autoPlayOnNextPrevious = autoPlayOnNextPrevious,
            restorePositionMinDurationMin = restorePositionMinDurationMin.coerceIn(0, 60),
            killPlayerOnDismiss = runCatching { KillPlayerOnDismissMode.valueOf(killPlayerOnDismiss) }
                .getOrDefault(KillPlayerOnDismissMode.IF_NOT_PLAYING),
            onNotificationTap = runCatching { NotificationTapAction.valueOf(onNotificationTap) }
                .getOrDefault(NotificationTapAction.OPEN_MINIPLAYER),
            dismissibleMiniplayer = dismissibleMiniplayer,
            autoKillIdleMinutes = clampAutoKillIdleMinutes(autoKillIdleMinutes),
            notificationStyle = runCatching { NotificationStyle.valueOf(notificationStyle) }
                .getOrDefault(NotificationStyle.MEDIA_DEFAULT),
            showNotificationControlsOnLockScreen = showNotificationControlsOnLockScreen,
            showNotificationArtwork = showNotificationArtwork,
            notificationShowPrevious = notificationShowPrevious,
            notificationShowPlayPause = notificationShowPlayPause,
            notificationShowNext = notificationShowNext,
            notificationShowFavorite = notificationShowFavorite,
            notificationShowClose = notificationShowClose,
            notificationCustomButtons = notificationCustomButtons
                .mapNotNull { runCatching { NotificationActionButton.valueOf(it) }.getOrNull() }
                .distinct()
                .ifEmpty {
                    buildList {
                        if (notificationShowFavorite) add(NotificationActionButton.FAVORITE)
                        if (notificationShowClose) add(NotificationActionButton.STOP)
                    }
                },
            enableBlurEffect = enableBlurEffect,
            enableGlowEffect = enableGlowEffect,
            enableParallaxEffect = enableParallaxEffect,
            backgroundEffect = runCatching { BackgroundEffect.valueOf(backgroundEffect) }.getOrDefault(BackgroundEffect.NONE),
            playerBackgroundMode = runCatching { PlayerBackgroundMode.valueOf(playerBackgroundMode) }.getOrDefault(PlayerBackgroundMode.NONE),
            playerBackgroundVignette = playerBackgroundVignette,
            playerBackgroundAnimated = playerBackgroundAnimated,
            playerBackgroundColorWhenExpanded = playerBackgroundColorWhenExpanded,
            playerBackgroundBlurDp = playerBackgroundBlurDp.coerceIn(0, 40),
            playerBackgroundDimAlpha = playerBackgroundDimAlpha.finiteOr(0.40f).coerceIn(0.15f, 0.75f),
            playerBackgroundIntensity = playerBackgroundIntensity.finiteOr(1.0f).coerceIn(0.4f, 1.6f),
            showHomeGreeting = showHomeGreeting,
            homeSectionOrder = homeSectionOrder.mapNotNull { runCatching { HomeSectionId.valueOf(it) }.getOrNull() }
                .distinct()
                .let { list -> list + HomeSectionId.entries.filter { it !in list } },
            hiddenHomeSections = parsedHiddenHome,
            showStatisticsFeature = showStatisticsFeature,
            hideStatusBar = hideStatusBar,
            pinnedFolders = pinnedFolders.toSet(),
            pickColorsFromWallpaper = pickColorsFromWallpaper,
            forceMiniPlayerTrackColors = forceMiniPlayerTrackColors,
            usePitchBlack = usePitchBlack,
            customDarkAccentArgb = customDarkAccentArgb,
            doubleTapToToggleLyrics = doubleTapToToggleLyrics,
            artworkTapAction = runCatching { ArtworkGestureAction.valueOf(artworkTapAction) }.getOrDefault(ArtworkGestureAction.ARTWORK_OPEN),
            artworkLongPressAction = runCatching { ArtworkGestureAction.valueOf(artworkLongPressAction) }.getOrDefault(ArtworkGestureAction.INFO),
            playerArtworkTapAction = playerArtworkTapAction?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: runCatching { ArtworkGestureAction.valueOf(artworkTapAction) }.getOrDefault(ArtworkGestureAction.ARTWORK_OPEN),
            playerArtworkDoubleTapAction = playerArtworkDoubleTapAction?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: if (doubleTapToToggleLyrics) ArtworkGestureAction.OPEN_LYRICS else ArtworkGestureAction.NONE,
            playerArtworkLongPressAction = playerArtworkLongPressAction?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: runCatching { ArtworkGestureAction.valueOf(artworkLongPressAction) }.getOrDefault(ArtworkGestureAction.INFO),
            playerArtworkSwipeAction = playerArtworkSwipeAction?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: ArtworkGestureAction.SWITCH_TRACK,
            listArtworkTapAction = runCatching { ArtworkGestureAction.valueOf(listArtworkTapAction) }.getOrDefault(ArtworkGestureAction.NONE),
            listArtworkDoubleTapAction = runCatching { ArtworkGestureAction.valueOf(listArtworkDoubleTapAction) }.getOrDefault(ArtworkGestureAction.NONE),
            listArtworkLongPressAction = runCatching { ArtworkGestureAction.valueOf(listArtworkLongPressAction) }.getOrDefault(ArtworkGestureAction.ARTWORK_OPEN),
            listArtworkSwipeAction = runCatching { ArtworkGestureAction.valueOf(listArtworkSwipeAction) }.getOrDefault(ArtworkGestureAction.NONE),
            appIconPreset = when (appIconPreset) {
                "MIKA_GIRL" -> AppIconPreset.GIRL
                "VIOLET_LINE" -> AppIconPreset.HEADPHONE_M
                "BLUE", "CLASSIC", "PRISM_PULSE", "AURORA_GLASS", "MONO_OUTLINE", "CUSTOM" -> AppIconPreset.BOY
                else -> runCatching { AppIconPreset.valueOf(appIconPreset) }.getOrDefault(AppIconPreset.BOY)
            },
            widgetConfig = widgetConfig.sanitized(),
            miniPlayerConfig = miniPlayerConfig.sanitized(),
            fullPlayerConfig = fullPlayerConfig.sanitized(),
            soundControl = soundControl.sanitized(),
            autoPurgeTrash30Days = autoPurgeTrash30Days
        )
    }
}
