package dev.sagor.mika.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.sagor.mika.cache.CacheStorage
import dev.sagor.mika.model.AlbumSortField
import dev.sagor.mika.model.AppBackgroundWallpaper
import dev.sagor.mika.model.AppIconPreset
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LyricsCustomizationConfig
import dev.sagor.mika.model.ArtistSortField
import dev.sagor.mika.model.ArtworkGestureAction
import dev.sagor.mika.model.BackgroundApplyTarget
import dev.sagor.mika.model.BackgroundEffect
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.BottomNavMode
import dev.sagor.mika.model.BottomNavStyle
import dev.sagor.mika.model.NavBarPosition
import dev.sagor.mika.model.CrossfadeStyle
import dev.sagor.mika.model.DEFAULT_AUTO_KILL_IDLE_MINUTES
import dev.sagor.mika.model.EqPreset
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.model.FolderSortField
import dev.sagor.mika.model.FullPlayerConfig
import dev.sagor.mika.model.GradientStyle
import dev.sagor.mika.model.HomeSectionId
import dev.sagor.mika.model.KillPlayerOnDismissMode
import dev.sagor.mika.model.AudioBookmark
import dev.sagor.mika.model.LibraryFabAction
import dev.sagor.mika.model.LibraryTabStyle
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.MikaFontOption
import dev.sagor.mika.model.MiniPlayerConfig
import dev.sagor.mika.model.NotificationActionButton
import dev.sagor.mika.model.NotificationStyle
import dev.sagor.mika.model.NotificationTapAction
import dev.sagor.mika.model.PartyModeColorPreset
import dev.sagor.mika.model.PipContentMode
import dev.sagor.mika.model.PlaybackIconStyle
import dev.sagor.mika.model.clampAutoKillIdleMinutes
import dev.sagor.mika.model.defaultNotificationCustomButtons
import dev.sagor.mika.model.PlayerBackgroundMode
import dev.sagor.mika.model.PlayingTrackHighlightStyle
import dev.sagor.mika.model.PlaylistSortField
import dev.sagor.mika.model.RepeatMode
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

private object MikaPreferencesStore {
    private const val FILE_NAME = "mika_preferences.preferences_pb"
    private val stores = ConcurrentHashMap<String, DataStore<Preferences>>()
    private val cleanupDone = ConcurrentHashMap<String, AtomicBoolean>()

    fun legacyFile(context: Context): File =
        File(File(context.applicationContext.filesDir, "datastore"), FILE_NAME)

    fun targetFile(context: Context): File {
        val appContext = context.applicationContext
        val externalBase = runCatching { appContext.getExternalFilesDir(null) }.getOrNull()
        // If external storage is unavailable, keep using the legacy internal file
        // so existing user settings are never silently reset.
        if (externalBase == null) return legacyFile(appContext)
        val settingsDir = File(CacheStorage.baseDir(appContext), "settings")
        if (!settingsDir.exists()) settingsDir.mkdirs()
        return File(settingsDir, FILE_NAME)
    }

    fun get(context: Context): DataStore<Preferences> {
        val appContext = context.applicationContext
        val target = targetFile(appContext)
        val key = runCatching { target.canonicalPath }.getOrDefault(target.absolutePath)
        return stores.computeIfAbsent(key) {
            val legacy = legacyFile(appContext)
            if (legacy.absolutePath != target.absolutePath && legacy.exists() && !target.exists()) {
                runCatching {
                    target.parentFile?.let { if (!it.exists()) it.mkdirs() }
                    val tmp = File(target.parentFile, "$FILE_NAME.migrating.tmp")
                    legacy.copyTo(tmp, overwrite = true)
                    if (tmp.length() == legacy.length()) {
                        if (!tmp.renameTo(target)) {
                            tmp.copyTo(target, overwrite = true)
                            tmp.delete()
                        }
                    } else {
                        tmp.delete()
                    }
                }
            }
            val rawStore = PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
                produceFile = { target }
            )
            if (legacy.absolutePath == target.absolutePath) {
                rawStore
            } else {
                val cleaned = cleanupDone.computeIfAbsent(key) { AtomicBoolean(false) }
                object : DataStore<Preferences> {
                    override val data: Flow<Preferences> = rawStore.data.onEach {
                        if (cleaned.compareAndSet(false, true)) {
                            runCatching {
                                if (legacy.exists() && target.exists() && target.length() > 0L) {
                                    legacy.delete()
                                    legacy.parentFile?.let { dir ->
                                        if (dir.isDirectory && dir.listFiles().isNullOrEmpty()) {
                                            dir.delete()
                                        }
                                    }
                                }
                            }
                        }
                    }

                    override suspend fun updateData(
                        transform: suspend (t: Preferences) -> Preferences
                    ): Preferences = rawStore.updateData(transform)
                }
            }
        }
    }
}

private val Context.mikaDataStore: DataStore<Preferences>
    get() = MikaPreferencesStore.get(this)

private fun Float.finiteOr(default: Float): Float = if (isFinite()) this else default

data class PersistedPlaybackSnapshot(
    val lastSongId: Long = -1L,
    val lastPositionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF
)

class SettingsDataStore(private val context: Context) {

    private val widgetJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR_ID = stringPreferencesKey("accent_color_id")
        val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")
        val CUSTOM_DARK_ACCENT_ARGB = longPreferencesKey("custom_dark_accent_argb")
        val AUTO_COLORING = booleanPreferencesKey("auto_coloring")
        val PICK_COLORS_WALLPAPER = booleanPreferencesKey("pick_colors_wallpaper")
        val FORCE_MINI_TRACK_COLORS = booleanPreferencesKey("force_mini_track_colors")
        val USE_PITCH_BLACK = booleanPreferencesKey("use_pitch_black")
        val GRADIENT_STYLE = stringPreferencesKey("gradient_style")
        val GRADIENT_MINI_PLAYER = booleanPreferencesKey("gradient_mini_player")
        val GRADIENT_FULL_PLAYER = booleanPreferencesKey("gradient_full_player")
        val GRADIENT_SURFACES = booleanPreferencesKey("gradient_surfaces")

        val SORT_FIELD = stringPreferencesKey("sort_field")
        val SORT_DIRECTION = stringPreferencesKey("sort_direction")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        val CROSSFADE_ENABLED = booleanPreferencesKey("crossfade_enabled")
        val CROSSFADE_SEC = intPreferencesKey("crossfade_sec")
        val CROSSFADE_DURATION_MS = intPreferencesKey("crossfade_duration_ms")
        val CROSSFADE_TRIGGER_SEC = intPreferencesKey("crossfade_trigger_sec")
        val CROSSFADE_STYLE = stringPreferencesKey("crossfade_style")
        val PLAY_PAUSE_FADE_ENABLED = booleanPreferencesKey("play_pause_fade_enabled")
        val PLAY_FADE_MS = intPreferencesKey("play_fade_ms")
        val PAUSE_FADE_MS = intPreferencesKey("pause_fade_ms")
        val JUMP_TO_FIRST_AFTER_QUEUE = booleanPreferencesKey("jump_to_first_after_queue")
        val PREVIOUS_BUTTON_REPLAYS = booleanPreferencesKey("previous_button_replays")
        val AUTO_PLAY_ON_NEXT_PREVIOUS = booleanPreferencesKey("auto_play_on_next_previous")
        val RESTORE_MIN_DURATION_MIN = intPreferencesKey("restore_min_duration_min")
        val KILL_PLAYER_ON_DISMISS = stringPreferencesKey("kill_player_on_dismiss")
        val ON_NOTIFICATION_TAP = stringPreferencesKey("on_notification_tap")
        val DISMISSIBLE_MINIPLAYER = booleanPreferencesKey("dismissible_miniplayer")
        val AUTO_KILL_IDLE_MINUTES = intPreferencesKey("auto_kill_idle_minutes")
        val NOTIFICATION_STYLE = stringPreferencesKey("notification_style")
        val NOTIFICATION_LOCK_SCREEN_CONTROLS = booleanPreferencesKey("notification_lock_screen_controls")
        val NOTIFICATION_SHOW_ARTWORK = booleanPreferencesKey("notification_show_artwork")
        val NOTIFICATION_SHOW_PREVIOUS = booleanPreferencesKey("notification_show_previous")
        val NOTIFICATION_SHOW_PLAY_PAUSE = booleanPreferencesKey("notification_show_play_pause")
        val NOTIFICATION_SHOW_NEXT = booleanPreferencesKey("notification_show_next")
        val NOTIFICATION_SHOW_FAVORITE = booleanPreferencesKey("notification_show_favorite")
        val NOTIFICATION_SHOW_CLOSE = booleanPreferencesKey("notification_show_close")
        val NOTIFICATION_CUSTOM_BUTTONS = stringPreferencesKey("notification_custom_buttons")
        val AUDIO_BOOKMARKS_JSON = stringPreferencesKey("audio_bookmarks_json")

        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val PLAYBACK_PITCH = floatPreferencesKey("playback_pitch")
        val SKIP_INTERVAL_SEC = intPreferencesKey("skip_interval_sec")
        val REMEMBER_LAST_POSITION = booleanPreferencesKey("remember_last_position")
        val SHOW_LYRICS_BADGES = booleanPreferencesKey("show_lyrics_badges")

        val LAST_SONG_ID = longPreferencesKey("last_song_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")

        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val EQ_BASS = intPreferencesKey("eq_bass")
        val EQ_VIRTUALIZER = intPreferencesKey("eq_virtualizer")

        val FONT_SCALE = floatPreferencesKey("font_scale")
        val GENERAL_FONT = stringPreferencesKey("general_font")
        val HEADING_FONT = stringPreferencesKey("heading_font")
        val APP_ICON_SCALE = floatPreferencesKey("app_icon_scale")
        val CORNER_RADIUS_DP = intPreferencesKey("corner_radius_dp")
        val SEEK_BAR_STYLE = stringPreferencesKey("seek_bar_style")
        val SHOW_ACTUAL_WAVEFORM = booleanPreferencesKey("show_actual_waveform")
        val SHOW_LIVE_WAVEFORM = booleanPreferencesKey("show_live_waveform")
        val PLAYBACK_ICON_STYLE = stringPreferencesKey("playback_icon_style")
        val ENABLED_TABS = stringPreferencesKey("enabled_tabs")
        val DEFAULT_TAB = stringPreferencesKey("default_tab")
        val TAB_TAP_ACTION = stringPreferencesKey("tab_tap_action")
        val TAB_LONG_PRESS_ACTION = stringPreferencesKey("tab_long_press_action")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val PINNED_PLAYLIST_KEYS = stringSetPreferencesKey("pinned_playlist_keys")
        val INCLUDED_FOLDER_URIS = stringSetPreferencesKey("included_folder_uris")
        val VIDEO_FOLDER_URIS = stringSetPreferencesKey("video_folder_uris")
        val HIDDEN_VIDEO_URIS = stringSetPreferencesKey("hidden_video_uris")
        val ENABLE_FOLDERS_HIERARCHY = booleanPreferencesKey("enable_folders_hierarchy")
        val SKIP_SINGLE_SUBFOLDER = booleanPreferencesKey("skip_single_subfolder")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val MIN_FILE_SIZE_KB = intPreferencesKey("min_file_size_kb")
        val OBEY_NO_MEDIA = booleanPreferencesKey("obey_nomedia")
        val AUTO_SCAN_STARTUP = booleanPreferencesKey("auto_scan_startup")
        val EXTENSION_BLACKLIST = stringSetPreferencesKey("extension_blacklist")
        val EXTENSION_BLACKLIST_ENABLED = booleanPreferencesKey("extension_blacklist_enabled")
        val GROUP_ARTWORK_BY_ALBUM = booleanPreferencesKey("group_artwork_by_album")
        val ENABLE_ARTWORK_CACHE = booleanPreferencesKey("enable_artwork_cache")
        val UNIQUE_ARTWORK_HASH = booleanPreferencesKey("unique_artwork_hash")
        val FORCE_SQUARED_TRACK_THUMBNAIL = booleanPreferencesKey("force_squared_track_thumbnail")
        val TRACK_THUMBNAIL_SIZE_DP = intPreferencesKey("track_thumbnail_size_dp")
        val TRACK_TILE_HEIGHT_DP = intPreferencesKey("track_tile_height_dp")
        val ALBUM_HEADER_STYLE = stringPreferencesKey("album_header_style")
        val ARTIST_HEADER_STYLE = stringPreferencesKey("artist_header_style")
        val GENRE_HEADER_STYLE = stringPreferencesKey("genre_header_style")
        val PLAYLIST_HEADER_STYLE = stringPreferencesKey("playlist_header_style")
        val SHOW_ACTUAL_ARTWORK_RATIO = booleanPreferencesKey("show_actual_artwork_ratio")
        val SHOW_ACTUAL_ARTWORK_LISTS = booleanPreferencesKey("show_actual_artwork_lists")
        val SHOW_LIKE_BUTTON_IN_LIST = booleanPreferencesKey("show_like_button_in_list")
        val TRACK_SWIPE_ENABLED = booleanPreferencesKey("track_swipe_enabled")
        val QUEUE_SWIPE_ENABLED = booleanPreferencesKey("queue_swipe_enabled")
        val SWIPE_LEFT_ACTION = stringPreferencesKey("swipe_left_action")
        val SWIPE_RIGHT_ACTION = stringPreferencesKey("swipe_right_action")
        val QUEUE_SWIPE_LEFT_ACTION = stringPreferencesKey("queue_swipe_left_action")
        val QUEUE_SWIPE_RIGHT_ACTION = stringPreferencesKey("queue_swipe_right_action")
        val LIBRARY_TAB_STYLE = stringPreferencesKey("library_tab_style")
        val PLAYING_TRACK_HIGHLIGHT_STYLE = stringPreferencesKey("playing_track_highlight_style")
        val SONG_TILE_STYLE = stringPreferencesKey("song_tile_style")
        val STATS_SECTION_ORDER = stringPreferencesKey("stats_section_order")
        val HIDDEN_STATS_SECTIONS = stringPreferencesKey("hidden_stats_sections")
        val SWIPE_TO_OPEN_DRAWER = booleanPreferencesKey("swipe_to_open_drawer")
        val APPLY_COLOR_ON_APP = booleanPreferencesKey("apply_color_on_app")
        val APPLY_COLOR_ON_PLAYER = booleanPreferencesKey("apply_color_on_player")
        val APP_ICON_PRESET = stringPreferencesKey("app_icon_preset")
        val AUTO_PURGE_TRASH_30_DAYS = booleanPreferencesKey("auto_purge_trash_30_days")

        val AUTO_SCAN_AUDIO = booleanPreferencesKey("auto_scan_audio")
        val AUTO_SCAN_VIDEO = booleanPreferencesKey("auto_scan_video")
        val INCLUDE_VIDEOS_IN_LIBRARY = booleanPreferencesKey("include_videos_in_library")
        val VIDEO_GRID_VIEW = booleanPreferencesKey("video_grid_view")
        val VIDEO_VIEW_MODE = stringPreferencesKey("video_view_mode")
        val VIDEO_SORT_FIELD = stringPreferencesKey("video_sort_field")
        val VIDEO_SORT_DIRECTION = stringPreferencesKey("video_sort_direction")
        val REMEMBER_VIDEO_POSITION = booleanPreferencesKey("remember_video_position")
        val AUTO_ROTATE_VIDEO = booleanPreferencesKey("auto_rotate_video")
        val DEFAULT_VIDEO_SPEED = floatPreferencesKey("default_video_speed")
        val VIDEO_SEEK_STEP_SEC = intPreferencesKey("video_seek_step_sec")
        val VIDEO_DOUBLE_TAP_SEEK = booleanPreferencesKey("video_double_tap_seek")
        val VIDEO_LONG_PRESS_2X = booleanPreferencesKey("video_long_press_2x")
        val VIDEO_DOUBLE_TAP_PAUSE = booleanPreferencesKey("video_double_tap_pause")
        val VIDEO_HORIZONTAL_SWIPE_SEEK = booleanPreferencesKey("video_horizontal_swipe_seek")
        val VIDEO_RIGHT_SWIPE_VOLUME = booleanPreferencesKey("video_right_swipe_volume")
        val VIDEO_LEFT_SWIPE_BRIGHTNESS = booleanPreferencesKey("video_left_swipe_brightness")
        val AUTO_PLAY_NEXT_VIDEO = booleanPreferencesKey("auto_play_next_video")
        val ENABLE_PIP_ON_MINIMIZE = booleanPreferencesKey("enable_pip_on_minimize")
        val VIDEO_ORIENTATION_MODE = stringPreferencesKey("video_orientation_mode")

        val ENABLE_BLUR_EFFECT = booleanPreferencesKey("enable_blur_effect")
        val ENABLE_GLOW_EFFECT = booleanPreferencesKey("enable_glow_effect")
        val ENABLE_PARALLAX_EFFECT = booleanPreferencesKey("enable_parallax_effect")
        val BACKGROUND_EFFECT = stringPreferencesKey("background_effect")
        val PLAYER_BG_MODE = stringPreferencesKey("player_bg_mode")
        val PLAYER_BG_CUSTOM_URI = stringPreferencesKey("player_bg_custom_uri")
        val PLAYER_BG_VIGNETTE = booleanPreferencesKey("player_bg_vignette")
        val PLAYER_BG_ANIMATED = booleanPreferencesKey("player_bg_animated")
        val PLAYER_BG_COLOR_EXPANDED = booleanPreferencesKey("player_bg_color_expanded")
        val PLAYER_BG_BLUR_DP = intPreferencesKey("player_bg_blur_dp")
        val PLAYER_BG_DIM_ALPHA = floatPreferencesKey("player_bg_dim_alpha")
        val PLAYER_BG_INTENSITY = floatPreferencesKey("player_bg_intensity")

        val SHOW_HOME_GREETING = booleanPreferencesKey("show_home_greeting")
        val HOME_SECTION_ORDER = stringPreferencesKey("home_section_order")
        val HIDDEN_HOME_SECTIONS = stringPreferencesKey("hidden_home_sections")
        val SHOW_STATISTICS_FEATURE = booleanPreferencesKey("show_statistics_feature")
        val HIDE_STATUS_BAR = booleanPreferencesKey("hide_status_bar")
        val PINNED_FOLDERS = stringSetPreferencesKey("pinned_folders")

        val DOUBLE_TAP_LYRICS = booleanPreferencesKey("double_tap_lyrics")
        val ARTWORK_TAP_ACTION = stringPreferencesKey("artwork_tap_action")
        val ARTWORK_LONG_PRESS_ACTION = stringPreferencesKey("artwork_long_press_action")
        val PLAYER_ARTWORK_TAP_ACTION = stringPreferencesKey("player_artwork_tap_action")
        val PLAYER_ARTWORK_DOUBLE_TAP_ACTION = stringPreferencesKey("player_artwork_double_tap_action")
        val PLAYER_ARTWORK_LONG_PRESS_ACTION = stringPreferencesKey("player_artwork_long_press_action")
        val PLAYER_ARTWORK_SWIPE_ACTION = stringPreferencesKey("player_artwork_swipe_action")
        val LIST_ARTWORK_TAP_ACTION = stringPreferencesKey("list_artwork_tap_action")
        val LIST_ARTWORK_DOUBLE_TAP_ACTION = stringPreferencesKey("list_artwork_double_tap_action")
        val LIST_ARTWORK_LONG_PRESS_ACTION = stringPreferencesKey("list_artwork_long_press_action")
        val LIST_ARTWORK_SWIPE_ACTION = stringPreferencesKey("list_artwork_swipe_action")

        val PLAYLIST_SORT_FIELD = stringPreferencesKey("playlist_sort_field")
        val PLAYLIST_SORT_DIRECTION = stringPreferencesKey("playlist_sort_direction")
        val FOLDER_LIST_SORT_FIELD = stringPreferencesKey("folder_list_sort_field")
        val FOLDER_LIST_SORT_DIRECTION = stringPreferencesKey("folder_list_sort_direction")
        val ALBUM_SORT_FIELD = stringPreferencesKey("album_sort_field")
        val ALBUM_SORT_DIRECTION = stringPreferencesKey("album_sort_direction")
        val ARTIST_SORT_FIELD = stringPreferencesKey("artist_sort_field")
        val ARTIST_SORT_DIRECTION = stringPreferencesKey("artist_sort_direction")

        val AUTO_BACKUP_INTERVAL_DAYS = intPreferencesKey("auto_backup_interval_days")
        val LAST_AUTO_BACKUP_AT_MS = longPreferencesKey("last_auto_backup_at_ms")
        val BACKUP_LOCATION_URI = stringPreferencesKey("backup_location_uri")
        val BACKUP_LOCATION_LABEL = stringPreferencesKey("backup_location_label")
        val ALLOW_SIMULTANEOUS_PLAYBACK = booleanPreferencesKey("allow_simultaneous_playback")
        val SHOW_BOTTOM_NAV_BAR = booleanPreferencesKey("show_bottom_nav_bar")
        val BOTTOM_NAV_MODE = stringPreferencesKey("bottom_nav_mode")
        val HIDE_TOP_LIBRARY_TABS = booleanPreferencesKey("hide_top_library_tabs")
        val BOTTOM_NAV_STYLE = stringPreferencesKey("bottom_nav_style")
        val NAV_BAR_POSITION = stringPreferencesKey("nav_bar_position")
        val BOTTOM_NAV_ORDER = stringPreferencesKey("bottom_nav_order")
        val HIDDEN_BOTTOM_NAV_ITEMS = stringPreferencesKey("hidden_bottom_nav_items")
        val LIBRARY_FAB_ACTION = stringPreferencesKey("library_fab_action")
        val ENABLED_PIP_MODES = stringSetPreferencesKey("enabled_pip_modes")
        val WIDGET_CONFIG_JSON = stringPreferencesKey("widget_config_json")
        val MINI_PLAYER_CONFIG_JSON = stringPreferencesKey("mini_player_config_json")
        val FULL_PLAYER_CONFIG_JSON = stringPreferencesKey("full_player_config_json")
        val LYRICS_CONFIG_JSON = stringPreferencesKey("lyrics_config_json")
        val APP_BG_WALLPAPER = stringPreferencesKey("app_bg_wallpaper")
        val APP_BG_APPLY_TARGET = stringPreferencesKey("app_bg_apply_target")
        val APP_BG_BLUR_ENABLED = booleanPreferencesKey("app_bg_blur_enabled")
        val APP_BG_BLUR_INTENSITY = floatPreferencesKey("app_bg_blur_intensity")
        val APP_BG_ANIMATED = booleanPreferencesKey("app_bg_animated")
        val APP_BG_ANIMATION_SPEED = floatPreferencesKey("app_bg_animation_speed")
        val USER_PROFILE_NAME = stringPreferencesKey("user_profile_name")
        val USER_PROFILE_BIO = stringPreferencesKey("user_profile_bio")
        val USER_PROFILE_AVATAR_URI = stringPreferencesKey("user_profile_avatar_uri")
        val SOUND_CONTROL_JSON = stringPreferencesKey("sound_control_json")
        val HAS_NORMALIZED_DUPLICATE_PLAYLISTS = booleanPreferencesKey("has_normalized_duplicate_PLAYLISTS")
        val PARTY_MODE_ENABLED = booleanPreferencesKey("party_mode_enabled")
        val PARTY_MODE_EDGE_COLORS_SWITCHING = booleanPreferencesKey("party_mode_edge_colors_switching")
        val PARTY_MODE_PULSE_ENABLED = booleanPreferencesKey("party_mode_pulse_enabled")
        val PARTY_MODE_COLOR_PRESET = stringPreferencesKey("party_mode_color_preset")
        val PARTY_MODE_THICKNESS_DP = floatPreferencesKey("party_mode_thickness_dp")
        val PARTY_MODE_ROTATION_ENABLED = booleanPreferencesKey("party_mode_rotation_enabled")
        val PARTY_MODE_ROTATION_SPEED = floatPreferencesKey("party_mode_rotation_speed")
        val FLOATING_MINI_PLAYER_ENABLED = booleanPreferencesKey("floating_mini_player_enabled")
        val RESUME_UI_ENABLED = booleanPreferencesKey("resume_ui_enabled")
        val LAST_PLAYED_ALBUM_ID = longPreferencesKey("last_played_album_id")
        val LAST_PLAYED_ARTIST_ID = longPreferencesKey("last_played_artist_id")
        val LAST_PLAYED_GENRE_NAME = stringPreferencesKey("last_played_genre_name")
        val LAST_PLAYED_SONG_ID = longPreferencesKey("last_played_song_id")
        val LAST_PLAYED_PLAYLIST_KEY = stringPreferencesKey("last_played_playlist_key")
    }

    private val defaultLibraryTabs = listOf(
        MainTab.SONGS,
        MainTab.ALBUMS,
        MainTab.ARTISTS,
        MainTab.GENRES
    )

    val lastPlayedAlbumIdFlow: Flow<Long> = context.mikaDataStore.data.map { prefs ->
        prefs[Keys.LAST_PLAYED_ALBUM_ID] ?: -1L
    }

    val lastPlayedArtistIdFlow: Flow<Long> = context.mikaDataStore.data.map { prefs ->
        prefs[Keys.LAST_PLAYED_ARTIST_ID] ?: -1L
    }

    val lastPlayedGenreNameFlow: Flow<String> = context.mikaDataStore.data.map { prefs ->
        prefs[Keys.LAST_PLAYED_GENRE_NAME] ?: ""
    }

    val lastPlayedSongIdFlow: Flow<Long> = context.mikaDataStore.data.map { prefs ->
        prefs[Keys.LAST_PLAYED_SONG_ID] ?: -1L
    }

    val lastPlayedPlaylistKeyFlow: Flow<String> = context.mikaDataStore.data.map { prefs ->
        prefs[Keys.LAST_PLAYED_PLAYLIST_KEY] ?: ""
    }

    val settingsFlow: Flow<AppSettings> = context.mikaDataStore.data.map { prefs ->
        val rawTabs = prefs[Keys.ENABLED_TABS]
            ?.split(",")
            ?.filter { it.isNotBlank() && it != "PLAYLISTS" }
            ?.mapNotNull { name -> runCatching { MainTab.valueOf(name) }.getOrNull() }
            ?.distinct()
        val enabledTabs = if (rawTabs.isNullOrEmpty()) {
            defaultLibraryTabs
        } else {
            rawTabs.ifEmpty { defaultLibraryTabs }
        }
        val parsedDefaultTab = prefs[Keys.DEFAULT_TAB]
            ?.takeIf { it != "PLAYLISTS" }
            ?.let { runCatching { MainTab.valueOf(it) }.getOrNull() }
            ?.takeIf { it in enabledTabs }
            ?: (MainTab.SONGS.takeIf { it in enabledTabs } ?: enabledTabs.first())

        val rawNavOrder = prefs[Keys.BOTTOM_NAV_ORDER]
            ?.split(",")
            ?.mapNotNull { name -> runCatching { BottomNavDest.valueOf(name) }.getOrNull() }
            ?.distinct()
        val bottomNavOrder = if (rawNavOrder.isNullOrEmpty()) {
            BottomNavDest.entries
        } else {
            (rawNavOrder + BottomNavDest.entries.filter { it !in rawNavOrder })
        }
        val hiddenBottomNavItems = dev.sagor.mika.model.normalizeHiddenBottomNavItems(
            order = bottomNavOrder,
            hidden = prefs[Keys.HIDDEN_BOTTOM_NAV_ITEMS]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?.mapNotNull { name -> runCatching { BottomNavDest.valueOf(name) }.getOrNull() }
                ?.toSet()
                ?: dev.sagor.mika.model.defaultHiddenBottomNavItems
        )

        val rawStatsOrder = prefs[Keys.STATS_SECTION_ORDER]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.mapNotNull { name -> runCatching { StatsSectionId.valueOf(name) }.getOrNull() }
            ?.distinct()
        val statsSectionOrder = if (rawStatsOrder.isNullOrEmpty()) {
            StatsSectionId.entries
        } else {
            (rawStatsOrder + StatsSectionId.entries.filter { it !in rawStatsOrder })
        }
        val rawHiddenStats = prefs[Keys.HIDDEN_STATS_SECTIONS]
        val hiddenStatsSections = (if (rawHiddenStats == null) {
            dev.sagor.mika.model.defaultHiddenStatsSections
        } else {
            rawHiddenStats
                .split(",")
                .filter { it.isNotBlank() }
                .mapNotNull { name -> runCatching { StatsSectionId.valueOf(name) }.getOrNull() }
                .toSet()
        }).let { hidden ->
            if (hidden.size >= StatsSectionId.entries.size) hidden - StatsSectionId.OVERVIEW else hidden
        }

        val rawHomeOrder = prefs[Keys.HOME_SECTION_ORDER]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.mapNotNull { name -> runCatching { HomeSectionId.valueOf(name) }.getOrNull() }
            ?.distinct()
        val homeSectionOrder = if (rawHomeOrder.isNullOrEmpty()) {
            HomeSectionId.entries
        } else {
            (rawHomeOrder + HomeSectionId.entries.filter { it !in rawHomeOrder })
        }
        val hiddenHomeSections = (prefs[Keys.HIDDEN_HOME_SECTIONS]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.mapNotNull { name -> runCatching { HomeSectionId.valueOf(name) }.getOrNull() }
            ?.toSet()
            ?: emptySet())
            .let { hidden ->
                if (hidden.size >= HomeSectionId.entries.size) hidden - HomeSectionId.QUICK_ACCESS else hidden
            }

        val legacyCrossfadeSec = prefs[Keys.CROSSFADE_SEC] ?: 0
        val crossfadeMs = (prefs[Keys.CROSSFADE_DURATION_MS]
            ?: if (legacyCrossfadeSec > 0) legacyCrossfadeSec * 1000 else 500).coerceIn(200, 12000)
        val crossfadeEnabled = prefs[Keys.CROSSFADE_ENABLED] ?: (legacyCrossfadeSec > 0)

        val parsedWidgetConfig = (prefs[Keys.WIDGET_CONFIG_JSON]?.let { raw ->
            runCatching { widgetJson.decodeFromString<WidgetConfig>(raw) }.getOrNull()
        } ?: WidgetConfig()).sanitized()
        val parsedMiniPlayerConfig = (prefs[Keys.MINI_PLAYER_CONFIG_JSON]?.let { raw ->
            val migrated = raw.replace("\"FLOATING_PILL\"", "\"CLASSIC\"")
            runCatching { widgetJson.decodeFromString<MiniPlayerConfig>(migrated) }.getOrNull()
        } ?: MiniPlayerConfig()).sanitized()
        val parsedFullPlayerConfig = (prefs[Keys.FULL_PLAYER_CONFIG_JSON]?.let { raw ->
            decodeFullPlayerConfigResilient(raw)
        } ?: FullPlayerConfig()).sanitized()
        val parsedLyricsConfig = (prefs[Keys.LYRICS_CONFIG_JSON]?.let { raw ->
            runCatching { widgetJson.decodeFromString<LyricsCustomizationConfig>(raw) }.getOrNull()
        } ?: LyricsCustomizationConfig()).sanitized()
        val parsedAppWallpaper = prefs[Keys.APP_BG_WALLPAPER]?.let { raw ->
            runCatching { AppBackgroundWallpaper.valueOf(raw) }.getOrNull()
        } ?: AppBackgroundWallpaper.NONE
        val parsedAppBgApplyTarget = prefs[Keys.APP_BG_APPLY_TARGET]?.let { raw ->
            runCatching { BackgroundApplyTarget.valueOf(raw) }.getOrNull()
        } ?: BackgroundApplyTarget.BOTH
        val parsedAppBgBlurEnabled = prefs[Keys.APP_BG_BLUR_ENABLED] ?: true
        val parsedAppBgBlurIntensity = (prefs[Keys.APP_BG_BLUR_INTENSITY] ?: 0.5f).coerceIn(0f, 1f)
        val parsedAppBgAnimated = prefs[Keys.APP_BG_ANIMATED] ?: false
        val parsedAppBgAnimSpeed = (prefs[Keys.APP_BG_ANIMATION_SPEED] ?: 1.0f).coerceIn(0.3f, 2.5f)
        val parsedUserProfileName = prefs[Keys.USER_PROFILE_NAME]?.takeIf { it.isNotBlank() } ?: "Music Lover"
        val parsedUserProfileBio = prefs[Keys.USER_PROFILE_BIO] ?: "Personal listening dashboard"
        val parsedUserProfileAvatarUri = prefs[Keys.USER_PROFILE_AVATAR_URI] ?: ""
        val parsedSoundControl = (prefs[Keys.SOUND_CONTROL_JSON]?.let { raw ->
            runCatching { widgetJson.decodeFromString<SoundControlSettings>(raw) }.getOrNull()
        } ?: SoundControlSettings()).sanitized()

        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            accentColorId = prefs[Keys.ACCENT_COLOR_ID] ?: "electric_blue",
            customAccentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB] ?: 0L,
            customDarkAccentArgb = prefs[Keys.CUSTOM_DARK_ACCENT_ARGB] ?: 0L,
            autoColoring = prefs[Keys.AUTO_COLORING] ?: false,
            applyColorOnApp = prefs[Keys.APPLY_COLOR_ON_APP] ?: true,
            applyColorOnPlayer = prefs[Keys.APPLY_COLOR_ON_PLAYER] ?: true,
            pickColorsFromWallpaper = prefs[Keys.PICK_COLORS_WALLPAPER] ?: false,
            forceMiniPlayerTrackColors = prefs[Keys.FORCE_MINI_TRACK_COLORS] ?: false,
            usePitchBlack = prefs[Keys.USE_PITCH_BLACK] ?: false,
            partyModeEnabled = prefs[Keys.PARTY_MODE_ENABLED] ?: false,
            partyModeEdgeColorsSwitching = prefs[Keys.PARTY_MODE_EDGE_COLORS_SWITCHING] ?: false,
            partyModePulseEnabled = prefs[Keys.PARTY_MODE_PULSE_ENABLED] ?: true,
            partyModeColorPreset = prefs[Keys.PARTY_MODE_COLOR_PRESET]
                ?.let { raw -> runCatching { PartyModeColorPreset.valueOf(raw) }.getOrNull() }
                ?: PartyModeColorPreset.THEME,
            partyModeThicknessDp = (prefs[Keys.PARTY_MODE_THICKNESS_DP] ?: 3.5f).coerceIn(1.5f, 10f),
            partyModeRotationEnabled = prefs[Keys.PARTY_MODE_ROTATION_ENABLED] ?: true,
            partyModeRotationSpeed = (prefs[Keys.PARTY_MODE_ROTATION_SPEED] ?: 1.0f).coerceIn(0.25f, 3.0f),
            floatingMiniPlayerEnabled = prefs[Keys.FLOATING_MINI_PLAYER_ENABLED] ?: false,
            resumeUiEnabled = prefs[Keys.RESUME_UI_ENABLED] ?: false,
            gradientStyle = prefs[Keys.GRADIENT_STYLE]?.let { runCatching { GradientStyle.valueOf(it) }.getOrNull() }
                ?: GradientStyle.AURORA_DUAL,
            applyGradientToMiniPlayer = prefs[Keys.GRADIENT_MINI_PLAYER] ?: true,
            applyGradientToFullPlayer = prefs[Keys.GRADIENT_FULL_PLAYER] ?: true,
            applyGradientToSurfaces = prefs[Keys.GRADIENT_SURFACES] ?: true,
            sortField = prefs[Keys.SORT_FIELD]?.let { runCatching { SortField.valueOf(it) }.getOrNull() }
                ?: SortField.TITLE,
            sortDirection = prefs[Keys.SORT_DIRECTION]?.let { runCatching { SortDirection.valueOf(it) }.getOrNull() }
                ?: SortDirection.ASCENDING,
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            skipSilence = prefs[Keys.SKIP_SILENCE] ?: false,
            crossfadeEnabled = crossfadeEnabled,
            crossfadeDurationSec = if (crossfadeEnabled) (crossfadeMs / 1000).coerceAtLeast(1) else 0,
            crossfadeDurationMs = crossfadeMs,
            crossfadeTriggerLastSec = (prefs[Keys.CROSSFADE_TRIGGER_SEC] ?: 5).coerceIn(1, 15),
            crossfadeStyle = prefs[Keys.CROSSFADE_STYLE]?.let { runCatching { CrossfadeStyle.valueOf(it) }.getOrNull() }
                ?: CrossfadeStyle.DEFAULT,
            playPauseFadeEnabled = prefs[Keys.PLAY_PAUSE_FADE_ENABLED] ?: false,
            playFadeDurationMs = (prefs[Keys.PLAY_FADE_MS] ?: 800).coerceIn(0, 3000),
            pauseFadeDurationMs = (prefs[Keys.PAUSE_FADE_MS] ?: 200).coerceIn(0, 3000),
            jumpToFirstAfterQueue = prefs[Keys.JUMP_TO_FIRST_AFTER_QUEUE] ?: true,
            previousButtonReplays = prefs[Keys.PREVIOUS_BUTTON_REPLAYS] ?: false,
            autoPlayOnNextPrevious = prefs[Keys.AUTO_PLAY_ON_NEXT_PREVIOUS] ?: true,
            restorePositionMinDurationMin = (prefs[Keys.RESTORE_MIN_DURATION_MIN] ?: 10).coerceIn(0, 60),
            killPlayerOnDismiss = prefs[Keys.KILL_PLAYER_ON_DISMISS]?.let {
                runCatching { KillPlayerOnDismissMode.valueOf(it) }.getOrNull()
            } ?: KillPlayerOnDismissMode.IF_NOT_PLAYING,
            onNotificationTap = prefs[Keys.ON_NOTIFICATION_TAP]?.let {
                runCatching { NotificationTapAction.valueOf(it) }.getOrNull()
            } ?: NotificationTapAction.OPEN_MINIPLAYER,
            dismissibleMiniplayer = prefs[Keys.DISMISSIBLE_MINIPLAYER] ?: true,
            autoKillIdleMinutes = clampAutoKillIdleMinutes(
                prefs[Keys.AUTO_KILL_IDLE_MINUTES] ?: DEFAULT_AUTO_KILL_IDLE_MINUTES
            ),
            notificationStyle = prefs[Keys.NOTIFICATION_STYLE]?.let {
                runCatching { NotificationStyle.valueOf(it) }.getOrNull()
            } ?: NotificationStyle.MEDIA_DEFAULT,
            showNotificationControlsOnLockScreen = prefs[Keys.NOTIFICATION_LOCK_SCREEN_CONTROLS] ?: true,
            showNotificationArtwork = prefs[Keys.NOTIFICATION_SHOW_ARTWORK] ?: true,
            notificationShowPrevious = prefs[Keys.NOTIFICATION_SHOW_PREVIOUS] ?: true,
            notificationShowPlayPause = prefs[Keys.NOTIFICATION_SHOW_PLAY_PAUSE] ?: true,
            notificationShowNext = prefs[Keys.NOTIFICATION_SHOW_NEXT] ?: true,
            notificationShowFavorite = prefs[Keys.NOTIFICATION_SHOW_FAVORITE] ?: true,
            notificationShowClose = prefs[Keys.NOTIFICATION_SHOW_CLOSE] ?: true,
            notificationCustomButtons = prefs[Keys.NOTIFICATION_CUSTOM_BUTTONS]?.let { raw ->
                if (raw.isBlank()) {
                    emptyList()
                } else {
                    raw.split(",")
                        .filter { it.isNotBlank() }
                        .mapNotNull { runCatching { NotificationActionButton.valueOf(it) }.getOrNull() }
                        .distinct()
                }
            } ?: buildList {
                if (prefs[Keys.NOTIFICATION_SHOW_FAVORITE] != false) add(NotificationActionButton.FAVORITE)
                if (prefs[Keys.NOTIFICATION_SHOW_CLOSE] != false) add(NotificationActionButton.STOP)
            },
            playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).finiteOr(1.0f).coerceIn(0.25f, 2.5f),
            playbackPitch = (prefs[Keys.PLAYBACK_PITCH] ?: 1.0f).finiteOr(1.0f).coerceIn(0.5f, 2.0f),
            skipIntervalSec = (prefs[Keys.SKIP_INTERVAL_SEC] ?: 10).coerceIn(3, 60),
            rememberLastPosition = prefs[Keys.REMEMBER_LAST_POSITION] ?: true,
            showLyricsBadges = prefs[Keys.SHOW_LYRICS_BADGES] ?: true,
            fontScale = (prefs[Keys.FONT_SCALE] ?: 0.90f).finiteOr(0.90f).coerceIn(0.85f, 1.30f),
            generalFont = prefs[Keys.GENERAL_FONT]?.let { runCatching { MikaFontOption.valueOf(it) }.getOrNull() }
                ?: MikaFontOption.LEXEND_DECA,
            headingFont = prefs[Keys.HEADING_FONT]?.let { runCatching { MikaFontOption.valueOf(it) }.getOrNull() }
                ?: MikaFontOption.LEXEND_DECA,
            appIconScale = (prefs[Keys.APP_ICON_SCALE] ?: 0.90f).finiteOr(0.90f).coerceIn(0.80f, 1.30f),
            cornerRadiusDp = (prefs[Keys.CORNER_RADIUS_DP] ?: 12).coerceIn(4, 28),
            seekBarStyle = prefs[Keys.SEEK_BAR_STYLE]
                ?.let { raw ->
                    if (raw == "TICK_RULER" || raw == "LIVE_FLOW_WAVEFORM") SeekBarStyle.REAL_WAVEFORM
                    else runCatching { SeekBarStyle.valueOf(raw) }.getOrNull()
                }
                ?: parsedFullPlayerConfig.seekBarStyle,
            showActualWaveformSeekbar = prefs[Keys.SHOW_ACTUAL_WAVEFORM] ?: false,
            showLiveWaveformSeekbar = false,
            playbackIconStyle = prefs[Keys.PLAYBACK_ICON_STYLE]
                ?.let { runCatching { PlaybackIconStyle.valueOf(it) }.getOrNull() }
                ?: PlaybackIconStyle.BROKEN,
            enabledTabs = enabledTabs,
            defaultTab = parsedDefaultTab,
            tabTapAction = prefs[Keys.TAB_TAP_ACTION]?.let { runCatching { TabTapAction.valueOf(it) }.getOrNull() }
                ?: TabTapAction.SCROLL_TOP,
            tabLongPressAction = prefs[Keys.TAB_LONG_PRESS_ACTION]?.let { runCatching { TabLongPressAction.valueOf(it) }.getOrNull() }
                ?: TabLongPressAction.CUSTOMIZE_TABS,
            excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
            pinnedPlaylistKeys = prefs[Keys.PINNED_PLAYLIST_KEYS] ?: emptySet(),
            includedFolderUris = prefs[Keys.INCLUDED_FOLDER_URIS] ?: emptySet(),
            videoFolderUris = prefs[Keys.VIDEO_FOLDER_URIS] ?: emptySet(),
            hiddenVideoUris = prefs[Keys.HIDDEN_VIDEO_URIS] ?: emptySet(),
            enableFoldersHierarchy = prefs[Keys.ENABLE_FOLDERS_HIERARCHY] ?: false,
            skipSingleSubfolder = prefs[Keys.SKIP_SINGLE_SUBFOLDER] ?: true,
            minDurationSec = (prefs[Keys.MIN_DURATION_SEC] ?: 0).coerceIn(0, 300),
            minFileSizeKb = (prefs[Keys.MIN_FILE_SIZE_KB] ?: 0).coerceIn(0, 10240),
            obeyNoMedia = prefs[Keys.OBEY_NO_MEDIA] ?: true,
            autoScanOnStartup = prefs[Keys.AUTO_SCAN_STARTUP] ?: true,
            extensionBlacklist = prefs[Keys.EXTENSION_BLACKLIST] ?: emptySet(),
            extensionBlacklistEnabled = prefs[Keys.EXTENSION_BLACKLIST_ENABLED]
                ?: ((prefs[Keys.EXTENSION_BLACKLIST] ?: emptySet()).isNotEmpty()),
            groupArtworkByAlbum = prefs[Keys.GROUP_ARTWORK_BY_ALBUM] ?: false,
            enableArtworkCache = prefs[Keys.ENABLE_ARTWORK_CACHE] ?: true,
            uniqueArtworkHash = prefs[Keys.UNIQUE_ARTWORK_HASH] ?: true,
            forceSquaredTrackThumbnail = prefs[Keys.FORCE_SQUARED_TRACK_THUMBNAIL] ?: false,
            trackThumbnailSizeDp = (prefs[Keys.TRACK_THUMBNAIL_SIZE_DP] ?: 0).let { if (it <= 0) 0 else it.coerceIn(36, 80) },
            trackTileHeightDp = (prefs[Keys.TRACK_TILE_HEIGHT_DP] ?: 0).let { if (it <= 0) 0 else it.coerceIn(48, 96) },
            albumHeaderStyle = prefs[Keys.ALBUM_HEADER_STYLE]?.let { runCatching { SubpageHeaderStyle.valueOf(it) }.getOrNull() }
                ?: SubpageHeaderStyle.COMPACT,
            artistHeaderStyle = prefs[Keys.ARTIST_HEADER_STYLE]?.let { runCatching { SubpageHeaderStyle.valueOf(it) }.getOrNull() }
                ?: SubpageHeaderStyle.COMPACT,
            genreHeaderStyle = prefs[Keys.GENRE_HEADER_STYLE]?.let { runCatching { SubpageHeaderStyle.valueOf(it) }.getOrNull() }
                ?: SubpageHeaderStyle.COMPACT,
            playlistHeaderStyle = prefs[Keys.PLAYLIST_HEADER_STYLE]?.let { runCatching { SubpageHeaderStyle.valueOf(it) }.getOrNull() }
                ?: SubpageHeaderStyle.COMPACT,
            showActualArtworkRatio = prefs[Keys.SHOW_ACTUAL_ARTWORK_RATIO] ?: false,
            showActualArtworkInLists = prefs[Keys.SHOW_ACTUAL_ARTWORK_LISTS] ?: false,
            showLikeButtonInList = prefs[Keys.SHOW_LIKE_BUTTON_IN_LIST] ?: false,
            trackSwipeEnabled = prefs[Keys.TRACK_SWIPE_ENABLED] ?: false,
            queueSwipeEnabled = prefs[Keys.QUEUE_SWIPE_ENABLED] ?: true,
            swipeLeftAction = prefs[Keys.SWIPE_LEFT_ACTION]?.let { runCatching { TrackSwipeAction.valueOf(it) }.getOrNull() }
                ?: TrackSwipeAction.ADD_TO_QUEUE,
            swipeRightAction = prefs[Keys.SWIPE_RIGHT_ACTION]?.let { runCatching { TrackSwipeAction.valueOf(it) }.getOrNull() }
                ?: TrackSwipeAction.FAVORITE,
            queueSwipeLeftAction = prefs[Keys.QUEUE_SWIPE_LEFT_ACTION]?.let { runCatching { TrackSwipeAction.valueOf(it) }.getOrNull() }
                ?: TrackSwipeAction.TRASH,
            queueSwipeRightAction = prefs[Keys.QUEUE_SWIPE_RIGHT_ACTION]?.let { runCatching { TrackSwipeAction.valueOf(it) }.getOrNull() }
                ?: TrackSwipeAction.FAVORITE,
            libraryTabStyle = prefs[Keys.LIBRARY_TAB_STYLE]?.let { runCatching { LibraryTabStyle.valueOf(it) }.getOrNull() }
                ?: LibraryTabStyle.PILLS,
            playingTrackHighlightStyle = prefs[Keys.PLAYING_TRACK_HIGHLIGHT_STYLE]?.let { runCatching { PlayingTrackHighlightStyle.valueOf(it) }.getOrNull() }
                ?: PlayingTrackHighlightStyle.AURORA_GLOW,
            songTileStyle = prefs[Keys.SONG_TILE_STYLE]?.let { runCatching { SongTileStyle.valueOf(it) }.getOrNull() }
                ?: SongTileStyle.CLASSIC_ROW,
            statsSectionOrder = statsSectionOrder,
            hiddenStatsSections = hiddenStatsSections,
            swipeToOpenDrawer = prefs[Keys.SWIPE_TO_OPEN_DRAWER] ?: true,
            autoScanAudio = prefs[Keys.AUTO_SCAN_AUDIO] ?: true,
            autoScanVideo = prefs[Keys.AUTO_SCAN_VIDEO] ?: true,
            includeVideosInLibrary = prefs[Keys.INCLUDE_VIDEOS_IN_LIBRARY] ?: false,
            videoGridView = prefs[Keys.VIDEO_GRID_VIEW] ?: false,
            videoViewMode = prefs[Keys.VIDEO_VIEW_MODE]
                ?: if (prefs[Keys.VIDEO_GRID_VIEW] == true) "GRID" else "LIST",
            videoSortField = prefs[Keys.VIDEO_SORT_FIELD]?.let {
                runCatching { VideoSortField.valueOf(it) }.getOrNull()
            } ?: VideoSortField.DATE_ADDED,
            videoSortDirection = prefs[Keys.VIDEO_SORT_DIRECTION]?.let {
                runCatching { SortDirection.valueOf(it) }.getOrNull()
            } ?: SortDirection.DESCENDING,
            rememberVideoPosition = prefs[Keys.REMEMBER_VIDEO_POSITION] ?: true,
            autoRotateVideo = prefs[Keys.AUTO_ROTATE_VIDEO] ?: true,
            defaultVideoSpeed = (prefs[Keys.DEFAULT_VIDEO_SPEED] ?: 1.0f).finiteOr(1.0f).coerceIn(0.25f, 2.5f),
            videoSeekStepSec = (prefs[Keys.VIDEO_SEEK_STEP_SEC] ?: 10).coerceIn(3, 60),
            videoDoubleTapToSeek = prefs[Keys.VIDEO_DOUBLE_TAP_SEEK] ?: true,
            videoLongPress2xSpeed = prefs[Keys.VIDEO_LONG_PRESS_2X] ?: true,
            videoDoubleTapToPause = prefs[Keys.VIDEO_DOUBLE_TAP_PAUSE] ?: true,
            videoHorizontalSwipeSeek = prefs[Keys.VIDEO_HORIZONTAL_SWIPE_SEEK] ?: true,
            videoRightSwipeVolume = prefs[Keys.VIDEO_RIGHT_SWIPE_VOLUME] ?: true,
            videoLeftSwipeBrightness = prefs[Keys.VIDEO_LEFT_SWIPE_BRIGHTNESS] ?: true,
            autoPlayNextVideo = prefs[Keys.AUTO_PLAY_NEXT_VIDEO] ?: true,
            enablePipOnMinimize = prefs[Keys.ENABLE_PIP_ON_MINIMIZE] ?: true,
            videoOrientationMode = prefs[Keys.VIDEO_ORIENTATION_MODE]?.let {
                runCatching { VideoOrientationMode.valueOf(it) }.getOrNull()
            } ?: VideoOrientationMode.VIDEO,
            enableBlurEffect = prefs[Keys.ENABLE_BLUR_EFFECT] ?: false,
            enableGlowEffect = prefs[Keys.ENABLE_GLOW_EFFECT] ?: false,
            enableParallaxEffect = prefs[Keys.ENABLE_PARALLAX_EFFECT] ?: false,
            backgroundEffect = prefs[Keys.BACKGROUND_EFFECT]?.let { runCatching { BackgroundEffect.valueOf(it) }.getOrNull() }
                ?: BackgroundEffect.NONE,
            playerBackgroundMode = prefs[Keys.PLAYER_BG_MODE]?.let { runCatching { PlayerBackgroundMode.valueOf(it) }.getOrNull() }
                ?: PlayerBackgroundMode.NONE,
            playerBackgroundCustomUri = prefs[Keys.PLAYER_BG_CUSTOM_URI] ?: "",
            playerBackgroundVignette = prefs[Keys.PLAYER_BG_VIGNETTE] ?: true,
            playerBackgroundAnimated = prefs[Keys.PLAYER_BG_ANIMATED] ?: true,
            playerBackgroundColorWhenExpanded = prefs[Keys.PLAYER_BG_COLOR_EXPANDED] ?: true,
            playerBackgroundBlurDp = (prefs[Keys.PLAYER_BG_BLUR_DP] ?: 20).coerceIn(0, 40),
            playerBackgroundDimAlpha = (prefs[Keys.PLAYER_BG_DIM_ALPHA] ?: 0.40f).finiteOr(0.40f).coerceIn(0.15f, 0.75f),
            playerBackgroundIntensity = (prefs[Keys.PLAYER_BG_INTENSITY] ?: 1.0f).finiteOr(1.0f).coerceIn(0.4f, 1.6f),
            showHomeGreeting = prefs[Keys.SHOW_HOME_GREETING] ?: true,
            homeSectionOrder = homeSectionOrder,
            hiddenHomeSections = hiddenHomeSections,
            showStatisticsFeature = prefs[Keys.SHOW_STATISTICS_FEATURE] ?: false,
            hideStatusBar = prefs[Keys.HIDE_STATUS_BAR] ?: false,
            pinnedFolders = prefs[Keys.PINNED_FOLDERS] ?: emptySet(),
            doubleTapToToggleLyrics = prefs[Keys.DOUBLE_TAP_LYRICS] ?: true,
            artworkTapAction = prefs[Keys.ARTWORK_TAP_ACTION]?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: ArtworkGestureAction.ARTWORK_OPEN,
            artworkLongPressAction = prefs[Keys.ARTWORK_LONG_PRESS_ACTION]?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: ArtworkGestureAction.INFO,
            playerArtworkTapAction = prefs[Keys.PLAYER_ARTWORK_TAP_ACTION]?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: (prefs[Keys.ARTWORK_TAP_ACTION]?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() } ?: ArtworkGestureAction.ARTWORK_OPEN),
            playerArtworkDoubleTapAction = prefs[Keys.PLAYER_ARTWORK_DOUBLE_TAP_ACTION]?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: if (prefs[Keys.DOUBLE_TAP_LYRICS] != false) ArtworkGestureAction.OPEN_LYRICS else ArtworkGestureAction.NONE,
            playerArtworkLongPressAction = prefs[Keys.PLAYER_ARTWORK_LONG_PRESS_ACTION]?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: (prefs[Keys.ARTWORK_LONG_PRESS_ACTION]?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() } ?: ArtworkGestureAction.INFO),
            playerArtworkSwipeAction = prefs[Keys.PLAYER_ARTWORK_SWIPE_ACTION]?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: ArtworkGestureAction.SWITCH_TRACK,
            listArtworkTapAction = prefs[Keys.LIST_ARTWORK_TAP_ACTION]?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: ArtworkGestureAction.NONE,
            listArtworkDoubleTapAction = prefs[Keys.LIST_ARTWORK_DOUBLE_TAP_ACTION]?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: ArtworkGestureAction.NONE,
            listArtworkLongPressAction = prefs[Keys.LIST_ARTWORK_LONG_PRESS_ACTION]?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: ArtworkGestureAction.ARTWORK_OPEN,
            listArtworkSwipeAction = prefs[Keys.LIST_ARTWORK_SWIPE_ACTION]?.let { runCatching { ArtworkGestureAction.valueOf(it) }.getOrNull() }
                ?: ArtworkGestureAction.NONE,
            playlistSortField = prefs[Keys.PLAYLIST_SORT_FIELD]?.let { runCatching { PlaylistSortField.valueOf(it) }.getOrNull() }
                ?: PlaylistSortField.CREATED_AT,
            playlistSortDirection = prefs[Keys.PLAYLIST_SORT_DIRECTION]?.let { runCatching { SortDirection.valueOf(it) }.getOrNull() }
                ?: SortDirection.DESCENDING,
            folderListSortField = prefs[Keys.FOLDER_LIST_SORT_FIELD]?.let { runCatching { FolderSortField.valueOf(it) }.getOrNull() }
                ?: FolderSortField.NAME,
            folderListSortDirection = prefs[Keys.FOLDER_LIST_SORT_DIRECTION]?.let { runCatching { SortDirection.valueOf(it) }.getOrNull() }
                ?: SortDirection.ASCENDING,
            albumSortField = prefs[Keys.ALBUM_SORT_FIELD]?.let { runCatching { AlbumSortField.valueOf(it) }.getOrNull() }
                ?: AlbumSortField.NAME,
            albumSortDirection = prefs[Keys.ALBUM_SORT_DIRECTION]?.let { runCatching { SortDirection.valueOf(it) }.getOrNull() }
                ?: SortDirection.ASCENDING,
            artistSortField = prefs[Keys.ARTIST_SORT_FIELD]?.let { runCatching { ArtistSortField.valueOf(it) }.getOrNull() }
                ?: ArtistSortField.NAME,
            artistSortDirection = prefs[Keys.ARTIST_SORT_DIRECTION]?.let { runCatching { SortDirection.valueOf(it) }.getOrNull() }
                ?: SortDirection.ASCENDING,
            showBottomNavBar = prefs[Keys.SHOW_BOTTOM_NAV_BAR] ?: true,
            bottomNavMode = prefs[Keys.BOTTOM_NAV_MODE]?.let { runCatching { BottomNavMode.valueOf(it) }.getOrNull() }
                ?: BottomNavMode.DESTINATIONS,
            hideTopLibraryTabs = prefs[Keys.HIDE_TOP_LIBRARY_TABS] ?: true,
            bottomNavStyle = prefs[Keys.BOTTOM_NAV_STYLE]?.let { runCatching { BottomNavStyle.valueOf(it) }.getOrNull() }
                ?: BottomNavStyle.CLASSIC_BAR,
            navBarPosition = prefs[Keys.NAV_BAR_POSITION]?.let { runCatching { NavBarPosition.valueOf(it) }.getOrNull() }
                ?: NavBarPosition.BOTTOM,
            bottomNavOrder = bottomNavOrder,
            hiddenBottomNavItems = hiddenBottomNavItems,
            libraryFabAction = prefs[Keys.LIBRARY_FAB_ACTION]?.let {
                runCatching { LibraryFabAction.valueOf(it) }.getOrNull()
            } ?: LibraryFabAction.NONE,
            enabledPipModes = (prefs[Keys.ENABLED_PIP_MODES] ?: emptySet())
                .mapNotNull { runCatching { PipContentMode.valueOf(it) }.getOrNull() }
                .toSet(),
            allowSimultaneousPlayback = prefs[Keys.ALLOW_SIMULTANEOUS_PLAYBACK] ?: false,
            autoBackupIntervalDays = (prefs[Keys.AUTO_BACKUP_INTERVAL_DAYS] ?: 0).coerceIn(0, 90),
            lastAutoBackupAtMs = prefs[Keys.LAST_AUTO_BACKUP_AT_MS] ?: 0L,
            backupLocationUri = prefs[Keys.BACKUP_LOCATION_URI] ?: "",
            backupLocationLabel = (prefs[Keys.BACKUP_LOCATION_LABEL] ?: "Internal Storage/Mika Player/Backups").let {
                if (it == "/mika/backup" || it == "0/Mika/Backup" || it == "Internal Storage/Mika/Backups") {
                    "Internal Storage/Mika Player/Backups"
                } else {
                    it
                }
            },
            appIconPreset = prefs[Keys.APP_ICON_PRESET]?.let { raw ->
                when (raw) {
                    "MIKA_GIRL" -> AppIconPreset.GIRL
                    "VIOLET_LINE" -> AppIconPreset.HEADPHONE_M
                    "BLUE", "CLASSIC", "PRISM_PULSE", "AURORA_GLASS", "MONO_OUTLINE", "CUSTOM", "EMERALD", "SUNSET", "OCEAN" -> AppIconPreset.DEFAULT
                    else -> runCatching { AppIconPreset.valueOf(raw) }.getOrNull()
                }
            } ?: AppIconPreset.DEFAULT,
            widgetConfig = parsedWidgetConfig,
            miniPlayerConfig = parsedMiniPlayerConfig,
            fullPlayerConfig = parsedFullPlayerConfig,
            lyricsConfig = parsedLyricsConfig,
            appBackgroundWallpaper = parsedAppWallpaper,
            appBackgroundApplyTarget = parsedAppBgApplyTarget,
            appBackgroundBlurEnabled = parsedAppBgBlurEnabled,
            appBackgroundBlurIntensity = parsedAppBgBlurIntensity,
            appBackgroundAnimated = parsedAppBgAnimated,
            appBackgroundAnimationSpeed = parsedAppBgAnimSpeed,
            userProfileName = parsedUserProfileName,
            userProfileBio = parsedUserProfileBio,
            userProfileAvatarUri = parsedUserProfileAvatarUri,
            soundControl = parsedSoundControl,
            autoPurgeTrash30Days = prefs[Keys.AUTO_PURGE_TRASH_30_DAYS] ?: false
        )
    }

    val equalizerFlow: Flow<EqualizerState> = context.mikaDataStore.data.map { prefs ->
        val bandStr = prefs[Keys.EQ_BANDS]
        val bands = bandStr?.split(",")?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.isNotEmpty() } ?: listOf(0, 0, 0, 0, 0)
        EqualizerState(
            enabled = prefs[Keys.EQ_ENABLED] ?: false,
            preset = prefs[Keys.EQ_PRESET]?.let { runCatching { EqPreset.valueOf(it) }.getOrNull() }
                ?: EqPreset.NORMAL,
            bandLevelsMb = bands,
            bassBoostStrength = prefs[Keys.EQ_BASS] ?: 0,
            virtualizerStrength = prefs[Keys.EQ_VIRTUALIZER] ?: 0
        )
    }

    val audioBookmarksFlow: Flow<List<AudioBookmark>> = context.mikaDataStore.data
        .map { prefs ->
            prefs[Keys.AUDIO_BOOKMARKS_JSON]?.let { raw ->
                runCatching { widgetJson.decodeFromString<List<AudioBookmark>>(raw) }.getOrNull()
            } ?: emptyList()
        }
        .distinctUntilChanged()

    suspend fun addAudioBookmark(songId: Long, songTitle: String, positionMs: Long) {
        context.mikaDataStore.edit { prefs ->
            val current = prefs[Keys.AUDIO_BOOKMARKS_JSON]?.let { raw ->
                runCatching { widgetJson.decodeFromString<List<AudioBookmark>>(raw) }.getOrNull()
            } ?: emptyList()
            val entry = AudioBookmark(
                songId = songId,
                songTitle = songTitle,
                positionMs = positionMs.coerceAtLeast(0L),
                createdAtMs = System.currentTimeMillis()
            )
            val updated = (listOf(entry) + current.filterNot {
                it.songId == songId && kotlin.math.abs(it.positionMs - positionMs) < 1500L
            }).take(100)
            prefs[Keys.AUDIO_BOOKMARKS_JSON] = widgetJson.encodeToString(updated)
        }
    }

    suspend fun removeAudioBookmark(createdAtMs: Long) {
        context.mikaDataStore.edit { prefs ->
            val current = prefs[Keys.AUDIO_BOOKMARKS_JSON]?.let { raw ->
                runCatching { widgetJson.decodeFromString<List<AudioBookmark>>(raw) }.getOrNull()
            } ?: emptyList()
            val updated = current.filterNot { it.createdAtMs == createdAtMs }
            prefs[Keys.AUDIO_BOOKMARKS_JSON] = widgetJson.encodeToString(updated)
        }
    }

    val repeatModeFlow: Flow<RepeatMode> = context.mikaDataStore.data
        .map { prefs ->
            prefs[Keys.REPEAT_MODE]?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() }
                ?: RepeatMode.OFF
        }
        .distinctUntilChanged()

    suspend fun getPlaybackSnapshot(): PersistedPlaybackSnapshot {
        val prefs = context.mikaDataStore.data.first()
        return PersistedPlaybackSnapshot(
            lastSongId = prefs[Keys.LAST_SONG_ID] ?: -1L,
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            repeatMode = prefs[Keys.REPEAT_MODE]?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() }
                ?: RepeatMode.OFF
        )
    }

    suspend fun updateRepeatMode(mode: RepeatMode) {
        context.mikaDataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.mikaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateAccentColor(id: String) {
        context.mikaDataStore.edit { it[Keys.ACCENT_COLOR_ID] = id }
    }

    suspend fun updateCustomAccentColor(argb: Long) {
        context.mikaDataStore.edit {
            it[Keys.CUSTOM_ACCENT_ARGB] = argb
            it[Keys.ACCENT_COLOR_ID] = "custom"
        }
    }

    suspend fun updateCustomDarkAccentColor(argb: Long) {
        context.mikaDataStore.edit {
            it[Keys.CUSTOM_DARK_ACCENT_ARGB] = argb
            it[Keys.ACCENT_COLOR_ID] = "custom"
        }
    }

    suspend fun updateAutoColoring(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.AUTO_COLORING] = enabled }
    }

    suspend fun updatePickColorsFromWallpaper(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.PICK_COLORS_WALLPAPER] = enabled }
    }

    suspend fun updateForceMiniPlayerTrackColors(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.FORCE_MINI_TRACK_COLORS] = enabled }
    }

    suspend fun updateUsePitchBlack(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.USE_PITCH_BLACK] = enabled }
    }

    suspend fun updatePartyMode(
        enabled: Boolean? = null,
        edgeColorsSwitching: Boolean? = null
    ) {
        context.mikaDataStore.edit { prefs ->
            enabled?.let { prefs[Keys.PARTY_MODE_ENABLED] = it }
            edgeColorsSwitching?.let { prefs[Keys.PARTY_MODE_EDGE_COLORS_SWITCHING] = it }
        }
    }

    suspend fun updatePartyModePulseEnabled(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.PARTY_MODE_PULSE_ENABLED] = enabled }
    }

    suspend fun updatePartyModeColorPreset(preset: PartyModeColorPreset) {
        context.mikaDataStore.edit { it[Keys.PARTY_MODE_COLOR_PRESET] = preset.name }
    }

    suspend fun updatePartyModeThicknessDp(thicknessDp: Float) {
        context.mikaDataStore.edit { it[Keys.PARTY_MODE_THICKNESS_DP] = thicknessDp.coerceIn(1.5f, 10f) }
    }

    suspend fun updatePartyModeRotationEnabled(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.PARTY_MODE_ROTATION_ENABLED] = enabled }
    }

    suspend fun updatePartyModeRotationSpeed(speed: Float) {
        context.mikaDataStore.edit { it[Keys.PARTY_MODE_ROTATION_SPEED] = speed.coerceIn(0.25f, 3.0f) }
    }

    suspend fun updateFloatingMiniPlayerEnabled(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.FLOATING_MINI_PLAYER_ENABLED] = enabled }
    }

    suspend fun updateResumeUiEnabled(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.RESUME_UI_ENABLED] = enabled }
    }

    suspend fun updateLastPlayedAlbumId(albumId: Long) {
        context.mikaDataStore.edit { it[Keys.LAST_PLAYED_ALBUM_ID] = albumId }
    }

    suspend fun updateLastPlayedArtistId(artistId: Long) {
        context.mikaDataStore.edit { it[Keys.LAST_PLAYED_ARTIST_ID] = artistId }
    }

    suspend fun updateLastPlayedGenreName(genreName: String) {
        context.mikaDataStore.edit { it[Keys.LAST_PLAYED_GENRE_NAME] = genreName }
    }

    suspend fun updateLastPlayedSongId(songId: Long) {
        context.mikaDataStore.edit { it[Keys.LAST_PLAYED_SONG_ID] = songId }
    }

    suspend fun updateLastPlayedPlaylistKey(key: String) {
        context.mikaDataStore.edit { it[Keys.LAST_PLAYED_PLAYLIST_KEY] = key }
    }

    suspend fun updateGradientStyle(style: GradientStyle) {
        context.mikaDataStore.edit { it[Keys.GRADIENT_STYLE] = style.name }
    }

    suspend fun updateGradientTargets(miniPlayer: Boolean, fullPlayer: Boolean, surfaces: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.GRADIENT_MINI_PLAYER] = miniPlayer
            it[Keys.GRADIENT_FULL_PLAYER] = fullPlayer
            it[Keys.GRADIENT_SURFACES] = surfaces
        }
    }

    suspend fun updateSort(field: SortField, direction: SortDirection) {
        context.mikaDataStore.edit {
            it[Keys.SORT_FIELD] = field.name
            it[Keys.SORT_DIRECTION] = direction.name
        }
    }

    suspend fun updateGapless(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.GAPLESS_PLAYBACK] = enabled }
    }

    suspend fun updateSkipSilence(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.SKIP_SILENCE] = enabled }
    }

    suspend fun updateCrossfadeEnabled(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.CROSSFADE_ENABLED] = enabled
            it[Keys.CROSSFADE_SEC] = if (enabled) ((it[Keys.CROSSFADE_DURATION_MS] ?: 500) / 1000).coerceAtLeast(1) else 0
        }
    }

    suspend fun updateCrossfadeDurationMs(ms: Int) {
        val clamped = ms.coerceIn(200, 12000)
        context.mikaDataStore.edit {
            it[Keys.CROSSFADE_DURATION_MS] = clamped
            it[Keys.CROSSFADE_SEC] = (clamped / 1000).coerceAtLeast(1)
        }
    }

    suspend fun updateCrossfadeTriggerLastSec(seconds: Int) {
        context.mikaDataStore.edit { it[Keys.CROSSFADE_TRIGGER_SEC] = seconds.coerceIn(1, 15) }
    }

    suspend fun updateCrossfadeStyle(style: CrossfadeStyle) {
        context.mikaDataStore.edit { it[Keys.CROSSFADE_STYLE] = style.name }
    }

    suspend fun updatePlayPauseFadeEnabled(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.PLAY_PAUSE_FADE_ENABLED] = enabled }
    }

    suspend fun updatePlayFadeDurationMs(ms: Int) {
        context.mikaDataStore.edit { it[Keys.PLAY_FADE_MS] = ms.coerceIn(0, 3000) }
    }

    suspend fun updatePauseFadeDurationMs(ms: Int) {
        context.mikaDataStore.edit { it[Keys.PAUSE_FADE_MS] = ms.coerceIn(0, 3000) }
    }

    suspend fun updateJumpToFirstAfterQueue(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.JUMP_TO_FIRST_AFTER_QUEUE] = enabled }
    }

    suspend fun updatePreviousButtonReplays(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.PREVIOUS_BUTTON_REPLAYS] = enabled }
    }

    suspend fun updateRestorePositionMinDurationMin(minutes: Int) {
        context.mikaDataStore.edit { it[Keys.RESTORE_MIN_DURATION_MIN] = minutes.coerceIn(0, 60) }
    }

    suspend fun updateCrossfade(seconds: Int) {
        val sec = seconds.coerceIn(0, 12)
        context.mikaDataStore.edit {
            it[Keys.CROSSFADE_SEC] = sec
            it[Keys.CROSSFADE_ENABLED] = sec > 0
            if (sec > 0) it[Keys.CROSSFADE_DURATION_MS] = sec * 1000
        }
    }

    suspend fun updatePlaybackSpeed(speed: Float) {
        context.mikaDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.25f, 2.5f) }
    }

    suspend fun updatePlaybackSpeedAndPitch(speed: Float, pitch: Float) {
        context.mikaDataStore.edit {
            it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.25f, 2.5f)
            it[Keys.PLAYBACK_PITCH] = pitch.coerceIn(0.5f, 2.0f)
        }
    }

    suspend fun updateSkipInterval(seconds: Int) {
        context.mikaDataStore.edit { it[Keys.SKIP_INTERVAL_SEC] = seconds.coerceIn(3, 60) }
    }

    suspend fun updateRememberLastPosition(remember: Boolean) {
        context.mikaDataStore.edit { it[Keys.REMEMBER_LAST_POSITION] = remember }
    }

    suspend fun updateShowLyricsBadges(show: Boolean) {
        context.mikaDataStore.edit { it[Keys.SHOW_LYRICS_BADGES] = show }
    }

    suspend fun updateVisualEffects(
        blur: Boolean? = null,
        glow: Boolean? = null,
        parallax: Boolean? = null,
        backgroundEffect: BackgroundEffect? = null
    ) {
        context.mikaDataStore.edit { prefs ->
            blur?.let { prefs[Keys.ENABLE_BLUR_EFFECT] = it }
            glow?.let { prefs[Keys.ENABLE_GLOW_EFFECT] = it }
            parallax?.let { prefs[Keys.ENABLE_PARALLAX_EFFECT] = it }
            backgroundEffect?.let { prefs[Keys.BACKGROUND_EFFECT] = it.name }
        }
    }

    suspend fun updatePlayerBackground(
        mode: PlayerBackgroundMode? = null,
        customUri: String? = null,
        vignette: Boolean? = null,
        animated: Boolean? = null,
        colorWhenExpanded: Boolean? = null,
        blurDp: Int? = null,
        dimAlpha: Float? = null,
        intensity: Float? = null
    ) {
        context.mikaDataStore.edit { prefs ->
            mode?.let { prefs[Keys.PLAYER_BG_MODE] = it.name }
            customUri?.let { prefs[Keys.PLAYER_BG_CUSTOM_URI] = it }
            vignette?.let { prefs[Keys.PLAYER_BG_VIGNETTE] = it }
            animated?.let { prefs[Keys.PLAYER_BG_ANIMATED] = it }
            colorWhenExpanded?.let { prefs[Keys.PLAYER_BG_COLOR_EXPANDED] = it }
            blurDp?.let { prefs[Keys.PLAYER_BG_BLUR_DP] = it.coerceIn(0, 40) }
            dimAlpha?.let { prefs[Keys.PLAYER_BG_DIM_ALPHA] = it.coerceIn(0.15f, 0.75f) }
            intensity?.let { prefs[Keys.PLAYER_BG_INTENSITY] = it.coerceIn(0.4f, 1.6f) }
        }
    }

    suspend fun updateHomeCustomization(
        showGreeting: Boolean? = null,
        order: List<HomeSectionId>? = null,
        hidden: Set<HomeSectionId>? = null
    ) {
        context.mikaDataStore.edit { prefs ->
            showGreeting?.let { prefs[Keys.SHOW_HOME_GREETING] = it }
            order?.let { raw ->
                val clean = (raw.distinct() + HomeSectionId.entries.filter { id -> id !in raw })
                prefs[Keys.HOME_SECTION_ORDER] = clean.joinToString(",") { id -> id.name }
            }
            hidden?.let { h ->
                prefs[Keys.HIDDEN_HOME_SECTIONS] = h.joinToString(",") { id -> id.name }
            }
        }
    }

    suspend fun updateShowStatisticsFeature(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.SHOW_STATISTICS_FEATURE] = enabled }
    }

    suspend fun updateHideStatusBar(hide: Boolean) {
        context.mikaDataStore.edit { it[Keys.HIDE_STATUS_BAR] = hide }
    }

    suspend fun updatePinnedFolders(folders: Set<String>) {
        context.mikaDataStore.edit { it[Keys.PINNED_FOLDERS] = folders }
    }

    suspend fun updateArtworkGestures(
        doubleTapToToggleLyrics: Boolean? = null,
        tapAction: ArtworkGestureAction? = null,
        longPressAction: ArtworkGestureAction? = null
    ) {
        context.mikaDataStore.edit { prefs ->
            doubleTapToToggleLyrics?.let {
                prefs[Keys.DOUBLE_TAP_LYRICS] = it
                prefs[Keys.PLAYER_ARTWORK_DOUBLE_TAP_ACTION] = if (it) ArtworkGestureAction.OPEN_LYRICS.name else ArtworkGestureAction.NONE.name
            }
            tapAction?.let {
                prefs[Keys.ARTWORK_TAP_ACTION] = it.name
                prefs[Keys.PLAYER_ARTWORK_TAP_ACTION] = it.name
            }
            longPressAction?.let {
                prefs[Keys.ARTWORK_LONG_PRESS_ACTION] = it.name
                prefs[Keys.PLAYER_ARTWORK_LONG_PRESS_ACTION] = it.name
            }
        }
    }

    suspend fun updatePlayerArtworkGestures(
        tapAction: ArtworkGestureAction? = null,
        doubleTapAction: ArtworkGestureAction? = null,
        longPressAction: ArtworkGestureAction? = null,
        swipeAction: ArtworkGestureAction? = null
    ) {
        context.mikaDataStore.edit { prefs ->
            tapAction?.let {
                prefs[Keys.PLAYER_ARTWORK_TAP_ACTION] = it.name
                prefs[Keys.ARTWORK_TAP_ACTION] = it.name
            }
            doubleTapAction?.let {
                prefs[Keys.PLAYER_ARTWORK_DOUBLE_TAP_ACTION] = it.name
                prefs[Keys.DOUBLE_TAP_LYRICS] = (it == ArtworkGestureAction.OPEN_LYRICS)
            }
            longPressAction?.let {
                prefs[Keys.PLAYER_ARTWORK_LONG_PRESS_ACTION] = it.name
                prefs[Keys.ARTWORK_LONG_PRESS_ACTION] = it.name
            }
            swipeAction?.let {
                prefs[Keys.PLAYER_ARTWORK_SWIPE_ACTION] = it.name
            }
        }
    }

    suspend fun updateListArtworkGestures(
        tapAction: ArtworkGestureAction? = null,
        doubleTapAction: ArtworkGestureAction? = null,
        longPressAction: ArtworkGestureAction? = null,
        swipeAction: ArtworkGestureAction? = null
    ) {
        context.mikaDataStore.edit { prefs ->
            tapAction?.let { prefs[Keys.LIST_ARTWORK_TAP_ACTION] = it.name }
            doubleTapAction?.let { prefs[Keys.LIST_ARTWORK_DOUBLE_TAP_ACTION] = it.name }
            longPressAction?.let { prefs[Keys.LIST_ARTWORK_LONG_PRESS_ACTION] = it.name }
            swipeAction?.let { prefs[Keys.LIST_ARTWORK_SWIPE_ACTION] = it.name }
        }
    }

    suspend fun savePlaybackState(songId: Long, positionMs: Long, shuffle: Boolean, repeat: RepeatMode) {
        context.mikaDataStore.edit {
            it[Keys.LAST_SONG_ID] = songId
            it[Keys.LAST_POSITION_MS] = positionMs
            it[Keys.SHUFFLE_ENABLED] = shuffle
            it[Keys.REPEAT_MODE] = repeat.name
        }
    }

    suspend fun saveEqualizerState(state: EqualizerState) {
        context.mikaDataStore.edit {
            it[Keys.EQ_ENABLED] = state.enabled
            it[Keys.EQ_PRESET] = state.preset.name
            it[Keys.EQ_BANDS] = state.bandLevelsMb.joinToString(",")
            it[Keys.EQ_BASS] = state.bassBoostStrength
            it[Keys.EQ_VIRTUALIZER] = state.virtualizerStrength
        }
    }

    suspend fun updateFontScale(scale: Float) {
        context.mikaDataStore.edit {
            it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.30f)
        }
    }

    suspend fun updateGeneralFont(font: MikaFontOption) {
        context.mikaDataStore.edit {
            it[Keys.GENERAL_FONT] = font.name
        }
    }

    suspend fun updateHeadingFont(font: MikaFontOption) {
        context.mikaDataStore.edit {
            it[Keys.HEADING_FONT] = font.name
        }
    }

    suspend fun updateAppIconScale(scale: Float) {
        context.mikaDataStore.edit {
            it[Keys.APP_ICON_SCALE] = scale.coerceIn(0.80f, 1.30f)
        }
    }

    suspend fun updateCornerRadiusDp(radiusDp: Int) {
        context.mikaDataStore.edit {
            it[Keys.CORNER_RADIUS_DP] = radiusDp.coerceIn(4, 28)
        }
    }

    suspend fun updateSeekBarStyle(style: SeekBarStyle) {
        context.mikaDataStore.edit { prefs ->
            prefs[Keys.SEEK_BAR_STYLE] = style.name
            prefs[Keys.SHOW_ACTUAL_WAVEFORM] = (style == SeekBarStyle.REAL_WAVEFORM)
            prefs[Keys.SHOW_LIVE_WAVEFORM] = false
            val currentCfg = prefs[Keys.FULL_PLAYER_CONFIG_JSON]?.let { raw ->
                runCatching { widgetJson.decodeFromString<FullPlayerConfig>(raw) }.getOrNull()
            } ?: FullPlayerConfig()
            prefs[Keys.FULL_PLAYER_CONFIG_JSON] = widgetJson.encodeToString(
                currentCfg.copy(seekBarStyle = style)
            )
        }
    }

    suspend fun updateShowActualWaveformSeekbar(enabled: Boolean) {
        context.mikaDataStore.edit { prefs ->
            prefs[Keys.SHOW_ACTUAL_WAVEFORM] = enabled
            if (enabled) {
                prefs[Keys.SHOW_LIVE_WAVEFORM] = false
                prefs[Keys.SEEK_BAR_STYLE] = SeekBarStyle.REAL_WAVEFORM.name
            } else if (prefs[Keys.SEEK_BAR_STYLE] == SeekBarStyle.REAL_WAVEFORM.name) {
                prefs[Keys.SEEK_BAR_STYLE] = SeekBarStyle.SLEEK_CAPSULE.name
            }
        }
    }

    suspend fun updateShowLiveWaveformSeekbar(enabled: Boolean) {
        context.mikaDataStore.edit { prefs ->
            prefs[Keys.SHOW_LIVE_WAVEFORM] = false
            if (prefs[Keys.SEEK_BAR_STYLE] == "LIVE_FLOW_WAVEFORM") {
                prefs[Keys.SEEK_BAR_STYLE] = SeekBarStyle.REAL_WAVEFORM.name
            }
        }
    }

    suspend fun updatePlaybackIconStyle(style: PlaybackIconStyle) {
        context.mikaDataStore.edit {
            it[Keys.PLAYBACK_ICON_STYLE] = style.name
        }
    }

    suspend fun updateEnabledTabs(tabs: List<MainTab>) {
        val ordered = tabs.distinct().ifEmpty { listOf(MainTab.SONGS) }
        context.mikaDataStore.edit { prefs ->
            prefs[Keys.ENABLED_TABS] = ordered.joinToString(",") { it.name }
            val currentDefault = prefs[Keys.DEFAULT_TAB]
                ?.takeIf { it != "PLAYLISTS" }
                ?.let { runCatching { MainTab.valueOf(it) }.getOrNull() }
            if (currentDefault == null || currentDefault !in ordered) {
                prefs[Keys.DEFAULT_TAB] = (MainTab.SONGS.takeIf { it in ordered } ?: ordered.first()).name
            }
        }
    }

    suspend fun updateDefaultTab(tab: MainTab) {
        context.mikaDataStore.edit {
            it[Keys.DEFAULT_TAB] = tab.name
        }
    }

    suspend fun updateTabActions(tapAction: TabTapAction? = null, longPressAction: TabLongPressAction? = null) {
        context.mikaDataStore.edit { prefs ->
            tapAction?.let { prefs[Keys.TAB_TAP_ACTION] = it.name }
            longPressAction?.let { prefs[Keys.TAB_LONG_PRESS_ACTION] = it.name }
        }
    }

    suspend fun updateExcludedFolders(folders: Set<String>) {
        context.mikaDataStore.edit {
            it[Keys.EXCLUDED_FOLDERS] = folders
        }
    }

    suspend fun updatePinnedPlaylistKeys(keys: Set<String>) {
        context.mikaDataStore.edit {
            it[Keys.PINNED_PLAYLIST_KEYS] = keys
        }
    }

    suspend fun updateIncludedFolderUris(uris: Set<String>) {
        context.mikaDataStore.edit {
            it[Keys.INCLUDED_FOLDER_URIS] = uris
        }
    }

    suspend fun updateVideoFolderUris(uris: Set<String>) {
        context.mikaDataStore.edit {
            it[Keys.VIDEO_FOLDER_URIS] = uris
        }
    }

    suspend fun updateHiddenVideoUris(uris: Set<String>) {
        context.mikaDataStore.edit {
            it[Keys.HIDDEN_VIDEO_URIS] = uris
        }
    }

    suspend fun updateAutoScan(audio: Boolean? = null, video: Boolean? = null) {
        context.mikaDataStore.edit { prefs ->
            audio?.let { prefs[Keys.AUTO_SCAN_AUDIO] = it }
            video?.let { prefs[Keys.AUTO_SCAN_VIDEO] = it }
        }
    }

    suspend fun updateIncludeVideosInLibrary(include: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.INCLUDE_VIDEOS_IN_LIBRARY] = include
        }
    }

    suspend fun updateVideoGridView(grid: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.VIDEO_GRID_VIEW] = grid
            it[Keys.VIDEO_VIEW_MODE] = if (grid) "GRID" else "LIST"
        }
    }

    suspend fun updateVideoViewMode(mode: String) {
        context.mikaDataStore.edit {
            it[Keys.VIDEO_VIEW_MODE] = mode
            it[Keys.VIDEO_GRID_VIEW] = mode == "GRID" || mode == "COMPACT_GRID"
        }
    }

    suspend fun updateRememberVideoPosition(remember: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.REMEMBER_VIDEO_POSITION] = remember
        }
    }

    suspend fun updateAutoRotateVideo(autoRotate: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.AUTO_ROTATE_VIDEO] = autoRotate
        }
    }

    suspend fun updateDefaultVideoSpeed(speed: Float) {
        context.mikaDataStore.edit {
            it[Keys.DEFAULT_VIDEO_SPEED] = speed.coerceIn(0.25f, 2.5f)
        }
    }

    suspend fun updateVideoSeekStepSec(seconds: Int) {
        context.mikaDataStore.edit {
            it[Keys.VIDEO_SEEK_STEP_SEC] = seconds.coerceIn(3, 60)
        }
    }

    suspend fun updateAutoPlayOnNextPrevious(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.AUTO_PLAY_ON_NEXT_PREVIOUS] = enabled
        }
    }

    suspend fun updateVideoDoubleTapToSeek(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.VIDEO_DOUBLE_TAP_SEEK] = enabled
        }
    }

    suspend fun updateVideoLongPress2xSpeed(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.VIDEO_LONG_PRESS_2X] = enabled
        }
    }

    suspend fun updateVideoDoubleTapToPause(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.VIDEO_DOUBLE_TAP_PAUSE] = enabled
        }
    }

    suspend fun updateVideoHorizontalSwipeSeek(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.VIDEO_HORIZONTAL_SWIPE_SEEK] = enabled
        }
    }

    suspend fun updateVideoRightSwipeVolume(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.VIDEO_RIGHT_SWIPE_VOLUME] = enabled
        }
    }

    suspend fun updateVideoLeftSwipeBrightness(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.VIDEO_LEFT_SWIPE_BRIGHTNESS] = enabled
        }
    }

    suspend fun updateAutoPlayNextVideo(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.AUTO_PLAY_NEXT_VIDEO] = enabled
        }
    }

    suspend fun updateEnablePipOnMinimize(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.ENABLE_PIP_ON_MINIMIZE] = enabled
        }
    }

    suspend fun updateVideoOrientationMode(mode: VideoOrientationMode) {
        context.mikaDataStore.edit {
            it[Keys.VIDEO_ORIENTATION_MODE] = mode.name
        }
    }

    suspend fun updateVideoSort(field: VideoSortField, direction: SortDirection) {
        context.mikaDataStore.edit {
            it[Keys.VIDEO_SORT_FIELD] = field.name
            it[Keys.VIDEO_SORT_DIRECTION] = direction.name
        }
    }

    suspend fun updateFoldersHierarchy(enableHierarchy: Boolean, skipSingleSubfolder: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.ENABLE_FOLDERS_HIERARCHY] = enableHierarchy
            it[Keys.SKIP_SINGLE_SUBFOLDER] = skipSingleSubfolder
        }
    }

    suspend fun updateMinDurationSec(seconds: Int) {
        context.mikaDataStore.edit {
            it[Keys.MIN_DURATION_SEC] = seconds.coerceIn(0, 300)
        }
    }

    suspend fun updateMinFileSizeKb(kb: Int) {
        context.mikaDataStore.edit {
            it[Keys.MIN_FILE_SIZE_KB] = kb.coerceIn(0, 10240)
        }
    }

    suspend fun updateObeyNoMedia(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.OBEY_NO_MEDIA] = enabled }
    }

    suspend fun updateAutoScanOnStartup(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.AUTO_SCAN_STARTUP] = enabled }
    }

    suspend fun updateExtensionBlacklist(extensions: Set<String>) {
        context.mikaDataStore.edit { prefs ->
            prefs[Keys.EXTENSION_BLACKLIST] = extensions
                .map { it.trim().trimStart('.').lowercase() }
                .filter { it.isNotBlank() }
                .toSet()
        }
    }

    suspend fun updateExtensionBlacklistEnabled(enabled: Boolean) {
        context.mikaDataStore.edit { prefs ->
            prefs[Keys.EXTENSION_BLACKLIST_ENABLED] = enabled
        }
    }

    suspend fun updateGroupArtworkByAlbum(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.GROUP_ARTWORK_BY_ALBUM] = enabled }
    }

    suspend fun updateEnableArtworkCache(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.ENABLE_ARTWORK_CACHE] = enabled }
    }

    suspend fun updateUniqueArtworkHash(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.UNIQUE_ARTWORK_HASH] = enabled }
    }

    suspend fun updateForceSquaredTrackThumbnail(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.FORCE_SQUARED_TRACK_THUMBNAIL] = enabled }
    }

    suspend fun updateTrackThumbnailSizeDp(sizeDp: Int) {
        context.mikaDataStore.edit {
            it[Keys.TRACK_THUMBNAIL_SIZE_DP] = if (sizeDp <= 0) 0 else sizeDp.coerceIn(36, 80)
        }
    }

    suspend fun updateTrackTileHeightDp(heightDp: Int) {
        context.mikaDataStore.edit {
            it[Keys.TRACK_TILE_HEIGHT_DP] = if (heightDp <= 0) 0 else heightDp.coerceIn(48, 96)
        }
    }

    suspend fun updateSubpageHeaderStyles(
        album: SubpageHeaderStyle? = null,
        artist: SubpageHeaderStyle? = null,
        genre: SubpageHeaderStyle? = null,
        playlist: SubpageHeaderStyle? = null
    ) {
        context.mikaDataStore.edit {
            if (album != null) it[Keys.ALBUM_HEADER_STYLE] = album.name
            if (artist != null) it[Keys.ARTIST_HEADER_STYLE] = artist.name
            if (genre != null) it[Keys.GENRE_HEADER_STYLE] = genre.name
            if (playlist != null) it[Keys.PLAYLIST_HEADER_STYLE] = playlist.name
        }
    }

    suspend fun updateShowActualArtworkRatio(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.SHOW_ACTUAL_ARTWORK_RATIO] = enabled }
    }

    suspend fun updateShowActualArtworkInLists(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.SHOW_ACTUAL_ARTWORK_LISTS] = enabled }
    }

    suspend fun updateShowLikeButtonInList(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.SHOW_LIKE_BUTTON_IN_LIST] = enabled }
    }

    suspend fun updateTrackSwipeEnabled(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.TRACK_SWIPE_ENABLED] = enabled }
    }

    suspend fun updateQueueSwipeEnabled(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.QUEUE_SWIPE_ENABLED] = enabled }
    }

    suspend fun updateTrackSwipeActions(left: TrackSwipeAction? = null, right: TrackSwipeAction? = null) {
        context.mikaDataStore.edit { prefs ->
            left?.let { prefs[Keys.SWIPE_LEFT_ACTION] = it.name }
            right?.let { prefs[Keys.SWIPE_RIGHT_ACTION] = it.name }
        }
    }

    suspend fun updateQueueSwipeActions(left: TrackSwipeAction? = null, right: TrackSwipeAction? = null) {
        context.mikaDataStore.edit { prefs ->
            left?.let { prefs[Keys.QUEUE_SWIPE_LEFT_ACTION] = it.name }
            right?.let { prefs[Keys.QUEUE_SWIPE_RIGHT_ACTION] = it.name }
        }
    }

    suspend fun updateLibraryTabStyle(style: LibraryTabStyle) {
        context.mikaDataStore.edit { it[Keys.LIBRARY_TAB_STYLE] = style.name }
    }

    suspend fun updatePlayingTrackHighlightStyle(style: PlayingTrackHighlightStyle) {
        context.mikaDataStore.edit { it[Keys.PLAYING_TRACK_HIGHLIGHT_STYLE] = style.name }
    }

    suspend fun updateSongTileStyle(style: SongTileStyle) {
        context.mikaDataStore.edit { it[Keys.SONG_TILE_STYLE] = style.name }
    }

    suspend fun updateStatsSectionLayout(order: List<StatsSectionId>, hidden: Set<StatsSectionId>) {
        val cleanOrder = (order.distinct() + StatsSectionId.entries.filter { it !in order })
        val safeHidden = if (hidden.size >= StatsSectionId.entries.size) {
            hidden - StatsSectionId.OVERVIEW
        } else hidden
        context.mikaDataStore.edit {
            it[Keys.STATS_SECTION_ORDER] = cleanOrder.joinToString(",") { s -> s.name }
            it[Keys.HIDDEN_STATS_SECTIONS] = safeHidden.joinToString(",") { s -> s.name }
        }
    }

    suspend fun updateSwipeToOpenDrawer(enabled: Boolean) {
        context.mikaDataStore.edit { it[Keys.SWIPE_TO_OPEN_DRAWER] = enabled }
    }

    suspend fun updateColorTargets(onApp: Boolean? = null, onPlayer: Boolean? = null) {
        context.mikaDataStore.edit { prefs ->
            onApp?.let { prefs[Keys.APPLY_COLOR_ON_APP] = it }
            onPlayer?.let { prefs[Keys.APPLY_COLOR_ON_PLAYER] = it }
        }
    }

    suspend fun updateAppIconPreset(preset: AppIconPreset) {
        context.mikaDataStore.edit { prefs ->
            prefs[Keys.APP_ICON_PRESET] = preset.name
        }
    }

    suspend fun updatePlaylistSort(field: PlaylistSortField, direction: SortDirection) {
        context.mikaDataStore.edit {
            it[Keys.PLAYLIST_SORT_FIELD] = field.name
            it[Keys.PLAYLIST_SORT_DIRECTION] = direction.name
        }
    }

    suspend fun updateFolderListSort(field: FolderSortField, direction: SortDirection) {
        context.mikaDataStore.edit {
            it[Keys.FOLDER_LIST_SORT_FIELD] = field.name
            it[Keys.FOLDER_LIST_SORT_DIRECTION] = direction.name
        }
    }

    suspend fun updateAlbumSort(field: AlbumSortField, direction: SortDirection) {
        context.mikaDataStore.edit {
            it[Keys.ALBUM_SORT_FIELD] = field.name
            it[Keys.ALBUM_SORT_DIRECTION] = direction.name
        }
    }

    suspend fun updateArtistSort(field: ArtistSortField, direction: SortDirection) {
        context.mikaDataStore.edit {
            it[Keys.ARTIST_SORT_FIELD] = field.name
            it[Keys.ARTIST_SORT_DIRECTION] = direction.name
        }
    }

    suspend fun updateShowBottomNavBar(show: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.SHOW_BOTTOM_NAV_BAR] = show
        }
    }

    suspend fun updateBottomNavMode(mode: BottomNavMode) {
        context.mikaDataStore.edit {
            it[Keys.BOTTOM_NAV_MODE] = mode.name
            it[Keys.HIDE_TOP_LIBRARY_TABS] = (mode == BottomNavMode.DESTINATIONS)
        }
    }

    suspend fun updateHideTopLibraryTabs(hide: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.HIDE_TOP_LIBRARY_TABS] = hide
        }
    }

    suspend fun updateBottomNavStyle(style: BottomNavStyle) {
        context.mikaDataStore.edit {
            it[Keys.BOTTOM_NAV_STYLE] = style.name
        }
    }

    suspend fun updateNavBarPosition(position: NavBarPosition) {
        context.mikaDataStore.edit {
            it[Keys.NAV_BAR_POSITION] = position.name
        }
    }

    suspend fun updateBottomNavOrder(order: List<BottomNavDest>) {
        val clean = (order.distinct() + BottomNavDest.entries.filter { it !in order })
        context.mikaDataStore.edit {
            it[Keys.BOTTOM_NAV_ORDER] = clean.joinToString(",") { d -> d.name }
        }
    }

    suspend fun updateHiddenBottomNavItems(hidden: Set<BottomNavDest>) {
        context.mikaDataStore.edit { prefs ->
            val currentOrder = prefs[Keys.BOTTOM_NAV_ORDER]
                ?.split(",")
                ?.mapNotNull { name -> runCatching { BottomNavDest.valueOf(name) }.getOrNull() }
                ?.distinct()
                .orEmpty()
                .let { list -> list + BottomNavDest.entries.filter { d -> d !in list } }
            val safeHidden = dev.sagor.mika.model.normalizeHiddenBottomNavItems(currentOrder, hidden)
            prefs[Keys.HIDDEN_BOTTOM_NAV_ITEMS] = safeHidden.joinToString(",") { d -> d.name }
        }
    }

    suspend fun updateAllowSimultaneousPlayback(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.ALLOW_SIMULTANEOUS_PLAYBACK] = enabled
        }
    }

    suspend fun updateKillPlayerOnDismiss(mode: KillPlayerOnDismissMode) {
        context.mikaDataStore.edit {
            it[Keys.KILL_PLAYER_ON_DISMISS] = mode.name
        }
    }

    suspend fun updateOnNotificationTap(action: NotificationTapAction) {
        context.mikaDataStore.edit {
            it[Keys.ON_NOTIFICATION_TAP] = action.name
        }
    }

    suspend fun updateDismissibleMiniplayer(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.DISMISSIBLE_MINIPLAYER] = enabled
        }
    }

    suspend fun updateAutoKillIdleMinutes(minutes: Int) {
        context.mikaDataStore.edit {
            it[Keys.AUTO_KILL_IDLE_MINUTES] = clampAutoKillIdleMinutes(minutes)
        }
    }

    suspend fun updateNotificationStyle(style: NotificationStyle) {
        context.mikaDataStore.edit {
            it[Keys.NOTIFICATION_STYLE] = style.name
        }
    }

    suspend fun updateNotificationLockScreenControls(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.NOTIFICATION_LOCK_SCREEN_CONTROLS] = enabled
        }
    }

    suspend fun updateNotificationShowArtwork(show: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.NOTIFICATION_SHOW_ARTWORK] = show
        }
    }

    suspend fun updateNotificationButtons(
        showPrevious: Boolean? = null,
        showPlayPause: Boolean? = null,
        showNext: Boolean? = null,
        showFavorite: Boolean? = null,
        showClose: Boolean? = null
    ) {
        context.mikaDataStore.edit { prefs ->
            showPrevious?.let { prefs[Keys.NOTIFICATION_SHOW_PREVIOUS] = it }
            showPlayPause?.let { prefs[Keys.NOTIFICATION_SHOW_PLAY_PAUSE] = it }
            showNext?.let { prefs[Keys.NOTIFICATION_SHOW_NEXT] = it }
            showFavorite?.let { prefs[Keys.NOTIFICATION_SHOW_FAVORITE] = it }
            showClose?.let { prefs[Keys.NOTIFICATION_SHOW_CLOSE] = it }
            if (showFavorite != null || showClose != null) {
                val baseList = prefs[Keys.NOTIFICATION_CUSTOM_BUTTONS]?.let { raw ->
                    if (raw.isBlank()) emptyList()
                    else raw.split(",")
                        .filter { it.isNotBlank() }
                        .mapNotNull { runCatching { NotificationActionButton.valueOf(it) }.getOrNull() }
                } ?: defaultNotificationCustomButtons
                val mutable = baseList.toMutableList()
                showFavorite?.let { enabled ->
                    if (enabled && NotificationActionButton.FAVORITE !in mutable) {
                        mutable.add(0, NotificationActionButton.FAVORITE)
                    } else if (!enabled) {
                        mutable.remove(NotificationActionButton.FAVORITE)
                    }
                }
                showClose?.let { enabled ->
                    if (enabled && NotificationActionButton.STOP !in mutable) {
                        mutable.add(NotificationActionButton.STOP)
                    } else if (!enabled) {
                        mutable.remove(NotificationActionButton.STOP)
                    }
                }
                prefs[Keys.NOTIFICATION_CUSTOM_BUTTONS] = mutable.distinct().joinToString(",") { it.name }
            }
        }
    }

    suspend fun updateNotificationCustomButtons(buttons: List<NotificationActionButton>) {
        val clean = buttons.distinct()
        context.mikaDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_CUSTOM_BUTTONS] = clean.joinToString(",") { it.name }
            prefs[Keys.NOTIFICATION_SHOW_FAVORITE] = NotificationActionButton.FAVORITE in clean
            prefs[Keys.NOTIFICATION_SHOW_CLOSE] = NotificationActionButton.STOP in clean
        }
    }

    suspend fun updateLibraryFabAction(action: LibraryFabAction) {
        context.mikaDataStore.edit { prefs ->
            prefs[Keys.LIBRARY_FAB_ACTION] = action.name
        }
    }

    suspend fun updateEnabledPipModes(modes: Set<PipContentMode>) {
        context.mikaDataStore.edit { prefs ->
            prefs[Keys.ENABLED_PIP_MODES] = modes.map { it.name }.toSet()
            if (PipContentMode.VIDEO in modes) {
                prefs[Keys.ENABLE_PIP_ON_MINIMIZE] = true
            }
        }
    }

    suspend fun updateAutoBackupIntervalDays(days: Int) {
        context.mikaDataStore.edit {
            it[Keys.AUTO_BACKUP_INTERVAL_DAYS] = days.coerceIn(0, 90)
        }
    }

    suspend fun updateLastAutoBackupAtMs(timestampMs: Long) {
        context.mikaDataStore.edit {
            it[Keys.LAST_AUTO_BACKUP_AT_MS] = timestampMs
        }
    }

    suspend fun updateBackupLocation(uri: String, label: String) {
        context.mikaDataStore.edit {
            it[Keys.BACKUP_LOCATION_URI] = uri
            it[Keys.BACKUP_LOCATION_LABEL] = label
        }
    }

    suspend fun updateWidgetConfig(config: WidgetConfig) {
        context.mikaDataStore.edit {
            it[Keys.WIDGET_CONFIG_JSON] = widgetJson.encodeToString(config)
        }
    }

    suspend fun updateMiniPlayerConfig(config: MiniPlayerConfig) {
        context.mikaDataStore.edit {
            it[Keys.MINI_PLAYER_CONFIG_JSON] = widgetJson.encodeToString(config)
        }
    }

    suspend fun updateFullPlayerConfig(config: FullPlayerConfig) {
        context.mikaDataStore.edit {
            it[Keys.FULL_PLAYER_CONFIG_JSON] = widgetJson.encodeToString(config)
        }
    }

    suspend fun updateLyricsConfig(config: LyricsCustomizationConfig) {
        context.mikaDataStore.edit {
            it[Keys.LYRICS_CONFIG_JSON] = widgetJson.encodeToString(config.sanitized())
        }
    }

    suspend fun updateAppBackgroundWallpaper(wallpaper: AppBackgroundWallpaper) {
        context.mikaDataStore.edit {
            it[Keys.APP_BG_WALLPAPER] = wallpaper.name
        }
    }

    suspend fun updateAppBackgroundApplyTarget(target: BackgroundApplyTarget) {
        context.mikaDataStore.edit {
            it[Keys.APP_BG_APPLY_TARGET] = target.name
        }
    }

    suspend fun updateAppBackgroundBlurEnabled(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.APP_BG_BLUR_ENABLED] = enabled
        }
    }

    suspend fun updateAppBackgroundBlurIntensity(intensity: Float) {
        context.mikaDataStore.edit {
            it[Keys.APP_BG_BLUR_INTENSITY] = intensity.coerceIn(0f, 1f)
        }
    }

    suspend fun updateAppBackgroundAnimated(animated: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.APP_BG_ANIMATED] = animated
        }
    }

    suspend fun updateAppBackgroundAnimationSpeed(speed: Float) {
        context.mikaDataStore.edit {
            it[Keys.APP_BG_ANIMATION_SPEED] = speed.coerceIn(0.3f, 2.5f)
        }
    }

    suspend fun updateUserProfile(name: String, bio: String, avatarUri: String) {
        context.mikaDataStore.edit {
            it[Keys.USER_PROFILE_NAME] = name.trim().ifBlank { "Music Lover" }
            it[Keys.USER_PROFILE_BIO] = bio.trim()
            it[Keys.USER_PROFILE_AVATAR_URI] = avatarUri.trim()
        }
    }

    suspend fun updateSoundControl(soundControl: SoundControlSettings) {
        context.mikaDataStore.edit {
            it[Keys.SOUND_CONTROL_JSON] = widgetJson.encodeToString(soundControl)
        }
    }

    suspend fun updateAutoPurgeTrash30Days(enabled: Boolean) {
        context.mikaDataStore.edit {
            it[Keys.AUTO_PURGE_TRASH_30_DAYS] = enabled
        }
    }

    suspend fun hasNormalizedDuplicatePlaylists(): Boolean =
        context.mikaDataStore.data.first()[Keys.HAS_NORMALIZED_DUPLICATE_PLAYLISTS] == true

    suspend fun markDuplicatePlaylistsNormalized() {
        context.mikaDataStore.edit {
            it[Keys.HAS_NORMALIZED_DUPLICATE_PLAYLISTS] = true
        }
    }

    suspend fun resetAllSettings() {
        context.mikaDataStore.edit { it.clear() }
    }

    suspend fun resetAppearanceSettings() {
        context.mikaDataStore.edit { prefs ->
            prefs.remove(Keys.THEME_MODE)
            prefs.remove(Keys.ACCENT_COLOR_ID)
            prefs.remove(Keys.CUSTOM_ACCENT_ARGB)
            prefs.remove(Keys.CUSTOM_DARK_ACCENT_ARGB)
            prefs.remove(Keys.AUTO_COLORING)
            prefs.remove(Keys.APPLY_COLOR_ON_APP)
            prefs.remove(Keys.APPLY_COLOR_ON_PLAYER)
            prefs.remove(Keys.PICK_COLORS_WALLPAPER)
            prefs.remove(Keys.FORCE_MINI_TRACK_COLORS)
            prefs.remove(Keys.USE_PITCH_BLACK)
            prefs.remove(Keys.GRADIENT_STYLE)
            prefs.remove(Keys.GRADIENT_MINI_PLAYER)
            prefs.remove(Keys.GRADIENT_FULL_PLAYER)
            prefs.remove(Keys.GRADIENT_SURFACES)
            prefs.remove(Keys.FONT_SCALE)
            prefs.remove(Keys.GENERAL_FONT)
            prefs.remove(Keys.HEADING_FONT)
            prefs.remove(Keys.APP_ICON_SCALE)
            prefs.remove(Keys.APP_ICON_PRESET)
            prefs.remove(Keys.CORNER_RADIUS_DP)
            prefs.remove(Keys.SEEK_BAR_STYLE)
            prefs.remove(Keys.SHOW_ACTUAL_WAVEFORM)
            prefs.remove(Keys.SHOW_LIVE_WAVEFORM)
            prefs.remove(Keys.PLAYBACK_ICON_STYLE)
            prefs.remove(Keys.LIBRARY_TAB_STYLE)
            prefs.remove(Keys.PLAYING_TRACK_HIGHLIGHT_STYLE)
            prefs.remove(Keys.SONG_TILE_STYLE)
            prefs.remove(Keys.SHOW_ACTUAL_ARTWORK_RATIO)
            prefs.remove(Keys.SHOW_ACTUAL_ARTWORK_LISTS)
            prefs.remove(Keys.SHOW_LIKE_BUTTON_IN_LIST)
            prefs.remove(Keys.ENABLE_BLUR_EFFECT)
            prefs.remove(Keys.ENABLE_GLOW_EFFECT)
            prefs.remove(Keys.ENABLE_PARALLAX_EFFECT)
            prefs.remove(Keys.BACKGROUND_EFFECT)
            prefs.remove(Keys.PLAYER_BG_MODE)
            prefs.remove(Keys.PLAYER_BG_CUSTOM_URI)
            prefs.remove(Keys.PLAYER_BG_VIGNETTE)
            prefs.remove(Keys.PLAYER_BG_ANIMATED)
            prefs.remove(Keys.PLAYER_BG_COLOR_EXPANDED)
            prefs.remove(Keys.PLAYER_BG_BLUR_DP)
            prefs.remove(Keys.PLAYER_BG_DIM_ALPHA)
            prefs.remove(Keys.PLAYER_BG_INTENSITY)
            prefs.remove(Keys.SHOW_HOME_GREETING)
            prefs.remove(Keys.HOME_SECTION_ORDER)
            prefs.remove(Keys.HIDDEN_HOME_SECTIONS)
            prefs.remove(Keys.STATS_SECTION_ORDER)
            prefs.remove(Keys.HIDDEN_STATS_SECTIONS)
            prefs.remove(Keys.SHOW_STATISTICS_FEATURE)
            prefs.remove(Keys.HIDE_STATUS_BAR)
            prefs.remove(Keys.WIDGET_CONFIG_JSON)
            prefs.remove(Keys.MINI_PLAYER_CONFIG_JSON)
            prefs.remove(Keys.FULL_PLAYER_CONFIG_JSON)
            prefs.remove(Keys.LYRICS_CONFIG_JSON)
            prefs.remove(Keys.APP_BG_WALLPAPER)
            prefs.remove(Keys.APP_BG_APPLY_TARGET)
            prefs.remove(Keys.APP_BG_BLUR_ENABLED)
            prefs.remove(Keys.APP_BG_BLUR_INTENSITY)
            prefs.remove(Keys.APP_BG_ANIMATED)
            prefs.remove(Keys.APP_BG_ANIMATION_SPEED)
            prefs.remove(Keys.PARTY_MODE_ENABLED)
            prefs.remove(Keys.PARTY_MODE_EDGE_COLORS_SWITCHING)
            prefs.remove(Keys.RESUME_UI_ENABLED)
        }
    }

    suspend fun restoreSettings(restored: AppSettings) {
        val orderedTabs = restored.enabledTabs.distinct().ifEmpty { defaultLibraryTabs }
        val defaultTab = if (restored.defaultTab in orderedTabs) restored.defaultTab else orderedTabs.first()
        val navOrder = (restored.bottomNavOrder.distinct() + BottomNavDest.entries.filter { it !in restored.bottomNavOrder })
        val safeHiddenNav = dev.sagor.mika.model.normalizeHiddenBottomNavItems(navOrder, restored.hiddenBottomNavItems)
        val safeHiddenStats = if (restored.hiddenStatsSections.size >= StatsSectionId.entries.size) {
            restored.hiddenStatsSections - StatsSectionId.OVERVIEW
        } else restored.hiddenStatsSections
        val safeHiddenHome = if (restored.hiddenHomeSections.size >= HomeSectionId.entries.size) {
            restored.hiddenHomeSections - HomeSectionId.QUICK_ACCESS
        } else restored.hiddenHomeSections
        context.mikaDataStore.edit {
            it[Keys.THEME_MODE] = restored.themeMode.name
            it[Keys.ACCENT_COLOR_ID] = restored.accentColorId
            it[Keys.CUSTOM_ACCENT_ARGB] = restored.customAccentArgb
            it[Keys.CUSTOM_DARK_ACCENT_ARGB] = restored.customDarkAccentArgb
            it[Keys.AUTO_COLORING] = restored.autoColoring
            it[Keys.APPLY_COLOR_ON_APP] = restored.applyColorOnApp
            it[Keys.APPLY_COLOR_ON_PLAYER] = restored.applyColorOnPlayer
            it[Keys.PICK_COLORS_WALLPAPER] = restored.pickColorsFromWallpaper
            it[Keys.FORCE_MINI_TRACK_COLORS] = restored.forceMiniPlayerTrackColors
            it[Keys.USE_PITCH_BLACK] = restored.usePitchBlack
            it[Keys.GRADIENT_STYLE] = restored.gradientStyle.name
            it[Keys.GRADIENT_MINI_PLAYER] = restored.applyGradientToMiniPlayer
            it[Keys.GRADIENT_FULL_PLAYER] = restored.applyGradientToFullPlayer
            it[Keys.GRADIENT_SURFACES] = restored.applyGradientToSurfaces
            it[Keys.SORT_FIELD] = restored.sortField.name
            it[Keys.SORT_DIRECTION] = restored.sortDirection.name
            it[Keys.GAPLESS_PLAYBACK] = restored.gaplessPlayback
            it[Keys.SKIP_SILENCE] = restored.skipSilence
            it[Keys.CROSSFADE_ENABLED] = restored.crossfadeEnabled
            it[Keys.CROSSFADE_SEC] = restored.crossfadeDurationSec.coerceIn(0, 12)
            it[Keys.CROSSFADE_DURATION_MS] = restored.crossfadeDurationMs.coerceIn(200, 12000)
            it[Keys.CROSSFADE_TRIGGER_SEC] = restored.crossfadeTriggerLastSec.coerceIn(1, 15)
            it[Keys.CROSSFADE_STYLE] = restored.crossfadeStyle.name
            it[Keys.PLAY_PAUSE_FADE_ENABLED] = restored.playPauseFadeEnabled
            it[Keys.PLAY_FADE_MS] = restored.playFadeDurationMs.coerceIn(0, 3000)
            it[Keys.PAUSE_FADE_MS] = restored.pauseFadeDurationMs.coerceIn(0, 3000)
            it[Keys.JUMP_TO_FIRST_AFTER_QUEUE] = restored.jumpToFirstAfterQueue
            it[Keys.PREVIOUS_BUTTON_REPLAYS] = restored.previousButtonReplays
            it[Keys.AUTO_PLAY_ON_NEXT_PREVIOUS] = restored.autoPlayOnNextPrevious
            it[Keys.RESTORE_MIN_DURATION_MIN] = restored.restorePositionMinDurationMin.coerceIn(0, 60)
            it[Keys.KILL_PLAYER_ON_DISMISS] = restored.killPlayerOnDismiss.name
            it[Keys.ON_NOTIFICATION_TAP] = restored.onNotificationTap.name
            it[Keys.DISMISSIBLE_MINIPLAYER] = restored.dismissibleMiniplayer
            it[Keys.AUTO_KILL_IDLE_MINUTES] = clampAutoKillIdleMinutes(restored.autoKillIdleMinutes)
            it[Keys.NOTIFICATION_STYLE] = restored.notificationStyle.name
            it[Keys.NOTIFICATION_LOCK_SCREEN_CONTROLS] = restored.showNotificationControlsOnLockScreen
            it[Keys.NOTIFICATION_SHOW_ARTWORK] = restored.showNotificationArtwork
            it[Keys.NOTIFICATION_SHOW_PREVIOUS] = restored.notificationShowPrevious
            it[Keys.NOTIFICATION_SHOW_PLAY_PAUSE] = restored.notificationShowPlayPause
            it[Keys.NOTIFICATION_SHOW_NEXT] = restored.notificationShowNext
            it[Keys.NOTIFICATION_SHOW_FAVORITE] = restored.notificationShowFavorite
            it[Keys.NOTIFICATION_SHOW_CLOSE] = restored.notificationShowClose
            it[Keys.NOTIFICATION_CUSTOM_BUTTONS] = restored.notificationCustomButtons
                .distinct()
                .joinToString(",") { btn -> btn.name }
            it[Keys.PLAYBACK_SPEED] = restored.playbackSpeed.finiteOr(1.0f).coerceIn(0.25f, 2.5f)
            it[Keys.PLAYBACK_PITCH] = restored.playbackPitch.finiteOr(1.0f).coerceIn(0.5f, 2.0f)
            it[Keys.SKIP_INTERVAL_SEC] = restored.skipIntervalSec.coerceIn(3, 60)
            it[Keys.REMEMBER_LAST_POSITION] = restored.rememberLastPosition
            it[Keys.SHOW_LYRICS_BADGES] = restored.showLyricsBadges
            it[Keys.FONT_SCALE] = restored.fontScale.finiteOr(0.90f).coerceIn(0.85f, 1.30f)
            it[Keys.GENERAL_FONT] = restored.generalFont.name
            it[Keys.HEADING_FONT] = restored.headingFont.name
            it[Keys.APP_ICON_SCALE] = restored.appIconScale.finiteOr(0.90f).coerceIn(0.80f, 1.30f)
            it[Keys.CORNER_RADIUS_DP] = restored.cornerRadiusDp.coerceIn(4, 28)
            it[Keys.SEEK_BAR_STYLE] = restored.seekBarStyle.name
            it[Keys.SHOW_ACTUAL_WAVEFORM] = restored.showActualWaveformSeekbar
            it[Keys.SHOW_LIVE_WAVEFORM] = restored.showLiveWaveformSeekbar
            it[Keys.PLAYBACK_ICON_STYLE] = restored.playbackIconStyle.name
            it[Keys.ENABLED_TABS] = orderedTabs.joinToString(",") { tab -> tab.name }
            it[Keys.DEFAULT_TAB] = defaultTab.name
            it[Keys.TAB_TAP_ACTION] = restored.tabTapAction.name
            it[Keys.TAB_LONG_PRESS_ACTION] = restored.tabLongPressAction.name
            it[Keys.EXCLUDED_FOLDERS] = restored.excludedFolders
            it[Keys.HIDDEN_VIDEO_URIS] = restored.hiddenVideoUris
            it[Keys.ENABLE_FOLDERS_HIERARCHY] = restored.enableFoldersHierarchy
            it[Keys.SKIP_SINGLE_SUBFOLDER] = restored.skipSingleSubfolder
            it[Keys.MIN_DURATION_SEC] = restored.minDurationSec.coerceIn(0, 300)
            it[Keys.MIN_FILE_SIZE_KB] = restored.minFileSizeKb.coerceIn(0, 10240)
            it[Keys.OBEY_NO_MEDIA] = restored.obeyNoMedia
            it[Keys.AUTO_SCAN_STARTUP] = restored.autoScanOnStartup
            it[Keys.EXTENSION_BLACKLIST] = restored.extensionBlacklist
            it[Keys.EXTENSION_BLACKLIST_ENABLED] = restored.extensionBlacklistEnabled
            it[Keys.GROUP_ARTWORK_BY_ALBUM] = restored.groupArtworkByAlbum
            it[Keys.ENABLE_ARTWORK_CACHE] = restored.enableArtworkCache
            it[Keys.UNIQUE_ARTWORK_HASH] = restored.uniqueArtworkHash
            it[Keys.FORCE_SQUARED_TRACK_THUMBNAIL] = restored.forceSquaredTrackThumbnail
            it[Keys.TRACK_THUMBNAIL_SIZE_DP] = if (restored.trackThumbnailSizeDp <= 0) 0 else restored.trackThumbnailSizeDp.coerceIn(36, 80)
            it[Keys.TRACK_TILE_HEIGHT_DP] = if (restored.trackTileHeightDp <= 0) 0 else restored.trackTileHeightDp.coerceIn(48, 96)
            it[Keys.ALBUM_HEADER_STYLE] = restored.albumHeaderStyle.name
            it[Keys.ARTIST_HEADER_STYLE] = restored.artistHeaderStyle.name
            it[Keys.GENRE_HEADER_STYLE] = restored.genreHeaderStyle.name
            it[Keys.PLAYLIST_HEADER_STYLE] = restored.playlistHeaderStyle.name
            it[Keys.SHOW_ACTUAL_ARTWORK_RATIO] = restored.showActualArtworkRatio
            it[Keys.SHOW_ACTUAL_ARTWORK_LISTS] = restored.showActualArtworkInLists
            it[Keys.SHOW_LIKE_BUTTON_IN_LIST] = restored.showLikeButtonInList
            it[Keys.TRACK_SWIPE_ENABLED] = restored.trackSwipeEnabled
            it[Keys.QUEUE_SWIPE_ENABLED] = restored.queueSwipeEnabled
            it[Keys.SWIPE_LEFT_ACTION] = restored.swipeLeftAction.name
            it[Keys.SWIPE_RIGHT_ACTION] = restored.swipeRightAction.name
            it[Keys.QUEUE_SWIPE_LEFT_ACTION] = restored.queueSwipeLeftAction.name
            it[Keys.QUEUE_SWIPE_RIGHT_ACTION] = restored.queueSwipeRightAction.name
            it[Keys.LIBRARY_TAB_STYLE] = restored.libraryTabStyle.name
            it[Keys.PLAYING_TRACK_HIGHLIGHT_STYLE] = restored.playingTrackHighlightStyle.name
            it[Keys.SONG_TILE_STYLE] = restored.songTileStyle.name
            it[Keys.STATS_SECTION_ORDER] = (restored.statsSectionOrder.distinct() + StatsSectionId.entries.filter { s -> s !in restored.statsSectionOrder }).joinToString(",") { s -> s.name }
            it[Keys.HIDDEN_STATS_SECTIONS] = safeHiddenStats.joinToString(",") { s -> s.name }
            it[Keys.SWIPE_TO_OPEN_DRAWER] = restored.swipeToOpenDrawer
            it[Keys.AUTO_SCAN_AUDIO] = restored.autoScanAudio
            it[Keys.AUTO_SCAN_VIDEO] = restored.autoScanVideo
            it[Keys.INCLUDE_VIDEOS_IN_LIBRARY] = restored.includeVideosInLibrary
            it[Keys.VIDEO_GRID_VIEW] = restored.videoGridView
            it[Keys.VIDEO_VIEW_MODE] = restored.videoViewMode
            it[Keys.VIDEO_SORT_FIELD] = restored.videoSortField.name
            it[Keys.VIDEO_SORT_DIRECTION] = restored.videoSortDirection.name
            it[Keys.REMEMBER_VIDEO_POSITION] = restored.rememberVideoPosition
            it[Keys.AUTO_ROTATE_VIDEO] = restored.autoRotateVideo
            it[Keys.DEFAULT_VIDEO_SPEED] = restored.defaultVideoSpeed.finiteOr(1.0f).coerceIn(0.25f, 2.5f)
            it[Keys.VIDEO_SEEK_STEP_SEC] = restored.videoSeekStepSec.coerceIn(3, 60)
            it[Keys.VIDEO_DOUBLE_TAP_SEEK] = restored.videoDoubleTapToSeek
            it[Keys.VIDEO_LONG_PRESS_2X] = restored.videoLongPress2xSpeed
            it[Keys.VIDEO_DOUBLE_TAP_PAUSE] = restored.videoDoubleTapToPause
            it[Keys.VIDEO_HORIZONTAL_SWIPE_SEEK] = restored.videoHorizontalSwipeSeek
            it[Keys.VIDEO_RIGHT_SWIPE_VOLUME] = restored.videoRightSwipeVolume
            it[Keys.VIDEO_LEFT_SWIPE_BRIGHTNESS] = restored.videoLeftSwipeBrightness
            it[Keys.AUTO_PLAY_NEXT_VIDEO] = restored.autoPlayNextVideo
            it[Keys.ENABLE_PIP_ON_MINIMIZE] = restored.enablePipOnMinimize
            it[Keys.VIDEO_ORIENTATION_MODE] = restored.videoOrientationMode.name
            it[Keys.ENABLE_BLUR_EFFECT] = restored.enableBlurEffect
            it[Keys.ENABLE_GLOW_EFFECT] = restored.enableGlowEffect
            it[Keys.ENABLE_PARALLAX_EFFECT] = restored.enableParallaxEffect
            it[Keys.BACKGROUND_EFFECT] = restored.backgroundEffect.name
            it[Keys.PLAYER_BG_MODE] = restored.playerBackgroundMode.name
            it[Keys.PLAYER_BG_VIGNETTE] = restored.playerBackgroundVignette
            it[Keys.PLAYER_BG_ANIMATED] = restored.playerBackgroundAnimated
            it[Keys.PLAYER_BG_COLOR_EXPANDED] = restored.playerBackgroundColorWhenExpanded
            it[Keys.PLAYER_BG_BLUR_DP] = restored.playerBackgroundBlurDp.coerceIn(0, 40)
            it[Keys.PLAYER_BG_DIM_ALPHA] = restored.playerBackgroundDimAlpha.finiteOr(0.40f).coerceIn(0.15f, 0.75f)
            it[Keys.PLAYER_BG_INTENSITY] = restored.playerBackgroundIntensity.finiteOr(1.0f).coerceIn(0.4f, 1.6f)
            it[Keys.SHOW_HOME_GREETING] = restored.showHomeGreeting
            it[Keys.HOME_SECTION_ORDER] = (restored.homeSectionOrder.distinct() + HomeSectionId.entries.filter { s -> s !in restored.homeSectionOrder }).joinToString(",") { s -> s.name }
            it[Keys.HIDDEN_HOME_SECTIONS] = safeHiddenHome.joinToString(",") { s -> s.name }
            it[Keys.SHOW_STATISTICS_FEATURE] = restored.showStatisticsFeature
            it[Keys.HIDE_STATUS_BAR] = restored.hideStatusBar
            it[Keys.PINNED_FOLDERS] = restored.pinnedFolders
            it[Keys.DOUBLE_TAP_LYRICS] = restored.doubleTapToToggleLyrics
            it[Keys.ARTWORK_TAP_ACTION] = restored.artworkTapAction.name
            it[Keys.ARTWORK_LONG_PRESS_ACTION] = restored.artworkLongPressAction.name
            it[Keys.PLAYER_ARTWORK_TAP_ACTION] = restored.playerArtworkTapAction.name
            it[Keys.PLAYER_ARTWORK_DOUBLE_TAP_ACTION] = restored.playerArtworkDoubleTapAction.name
            it[Keys.PLAYER_ARTWORK_LONG_PRESS_ACTION] = restored.playerArtworkLongPressAction.name
            it[Keys.PLAYER_ARTWORK_SWIPE_ACTION] = restored.playerArtworkSwipeAction.name
            it[Keys.LIST_ARTWORK_TAP_ACTION] = restored.listArtworkTapAction.name
            it[Keys.LIST_ARTWORK_DOUBLE_TAP_ACTION] = restored.listArtworkDoubleTapAction.name
            it[Keys.LIST_ARTWORK_LONG_PRESS_ACTION] = restored.listArtworkLongPressAction.name
            it[Keys.LIST_ARTWORK_SWIPE_ACTION] = restored.listArtworkSwipeAction.name
            it[Keys.PLAYLIST_SORT_FIELD] = restored.playlistSortField.name
            it[Keys.PLAYLIST_SORT_DIRECTION] = restored.playlistSortDirection.name
            it[Keys.FOLDER_LIST_SORT_FIELD] = restored.folderListSortField.name
            it[Keys.FOLDER_LIST_SORT_DIRECTION] = restored.folderListSortDirection.name
            it[Keys.ALBUM_SORT_FIELD] = restored.albumSortField.name
            it[Keys.ALBUM_SORT_DIRECTION] = restored.albumSortDirection.name
            it[Keys.ARTIST_SORT_FIELD] = restored.artistSortField.name
            it[Keys.ARTIST_SORT_DIRECTION] = restored.artistSortDirection.name
            it[Keys.SHOW_BOTTOM_NAV_BAR] = restored.showBottomNavBar
            it[Keys.BOTTOM_NAV_MODE] = restored.bottomNavMode.name
            it[Keys.HIDE_TOP_LIBRARY_TABS] = restored.hideTopLibraryTabs
            it[Keys.BOTTOM_NAV_STYLE] = restored.bottomNavStyle.name
            it[Keys.NAV_BAR_POSITION] = restored.navBarPosition.name
            it[Keys.BOTTOM_NAV_ORDER] = navOrder.joinToString(",") { d -> d.name }
            it[Keys.HIDDEN_BOTTOM_NAV_ITEMS] = safeHiddenNav.joinToString(",") { d -> d.name }
            it[Keys.LIBRARY_FAB_ACTION] = restored.libraryFabAction.name
            it[Keys.ENABLED_PIP_MODES] = restored.enabledPipModes.map { mode -> mode.name }.toSet()
            it[Keys.ALLOW_SIMULTANEOUS_PLAYBACK] = restored.allowSimultaneousPlayback
            it[Keys.AUTO_BACKUP_INTERVAL_DAYS] = restored.autoBackupIntervalDays.coerceIn(0, 90)
            it[Keys.BACKUP_LOCATION_LABEL] = restored.backupLocationLabel.ifBlank { "Internal Storage/Mika Player/Backups" }
            it[Keys.APP_ICON_PRESET] = restored.appIconPreset.name
            it[Keys.WIDGET_CONFIG_JSON] = widgetJson.encodeToString(restored.widgetConfig.sanitized())
            it[Keys.MINI_PLAYER_CONFIG_JSON] = widgetJson.encodeToString(restored.miniPlayerConfig.sanitized())
            it[Keys.FULL_PLAYER_CONFIG_JSON] = widgetJson.encodeToString(restored.fullPlayerConfig.sanitized())
            it[Keys.LYRICS_CONFIG_JSON] = widgetJson.encodeToString(restored.lyricsConfig.sanitized())
            it[Keys.APP_BG_WALLPAPER] = restored.appBackgroundWallpaper.name
            it[Keys.APP_BG_APPLY_TARGET] = restored.appBackgroundApplyTarget.name
            it[Keys.APP_BG_BLUR_ENABLED] = restored.appBackgroundBlurEnabled
            it[Keys.APP_BG_BLUR_INTENSITY] = restored.appBackgroundBlurIntensity.coerceIn(0f, 1f)
            it[Keys.APP_BG_ANIMATED] = restored.appBackgroundAnimated
            it[Keys.APP_BG_ANIMATION_SPEED] = restored.appBackgroundAnimationSpeed.coerceIn(0.3f, 2.5f)
            it[Keys.USER_PROFILE_NAME] = restored.userProfileName.ifBlank { "Music Lover" }
            it[Keys.USER_PROFILE_BIO] = restored.userProfileBio
            it[Keys.USER_PROFILE_AVATAR_URI] = restored.userProfileAvatarUri
            it[Keys.SOUND_CONTROL_JSON] = widgetJson.encodeToString(restored.soundControl.sanitized())
            it[Keys.AUTO_PURGE_TRASH_30_DAYS] = restored.autoPurgeTrash30Days
            it[Keys.PARTY_MODE_ENABLED] = restored.partyModeEnabled
            it[Keys.PARTY_MODE_EDGE_COLORS_SWITCHING] = restored.partyModeEdgeColorsSwitching
            it[Keys.PARTY_MODE_PULSE_ENABLED] = restored.partyModePulseEnabled
            it[Keys.PARTY_MODE_COLOR_PRESET] = restored.partyModeColorPreset.name
            it[Keys.PARTY_MODE_THICKNESS_DP] = restored.partyModeThicknessDp.coerceIn(1.5f, 10f)
            it[Keys.PARTY_MODE_ROTATION_ENABLED] = restored.partyModeRotationEnabled
            it[Keys.PARTY_MODE_ROTATION_SPEED] = restored.partyModeRotationSpeed.coerceIn(0.25f, 3.0f)
            it[Keys.FLOATING_MINI_PLAYER_ENABLED] = restored.floatingMiniPlayerEnabled
            it[Keys.RESUME_UI_ENABLED] = restored.resumeUiEnabled
        }
    }

    private fun decodeFullPlayerConfigResilient(raw: String): FullPlayerConfig? {
        val base = runCatching { widgetJson.decodeFromString<FullPlayerConfig>(raw) }.getOrNull()
            ?: return null
        val obj = runCatching { widgetJson.parseToJsonElement(raw).jsonObject }.getOrNull()
            ?: return base
        val legacyStyle = obj["style"]?.jsonPrimitive?.content ?: return base
        return when (legacyStyle) {
            "VINYL" -> base.copy(vinylTurntableArtwork = true)
            "IMMERSIVE" -> base.copy(immersiveArtworkBackdrop = true)
            "EDITORIAL" -> base.copy(centerMetadata = false)
            else -> base
        }
    }
}
