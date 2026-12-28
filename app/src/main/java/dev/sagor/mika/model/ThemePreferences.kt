package dev.sagor.mika.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

enum class ThemeMode(val label: String) {
    DARK("Dark Mode"),
    LIGHT("Light Mode"),
    SYSTEM("System Default")
}

@Immutable
data class AccentColorOption(
    val id: String,
    val name: String,
    val color: Color,
    val secondaryColor: Color
)

@Immutable
data class HarmonicAccentShades(
    val primary: Color,
    val secondary: Color,
    val container: Color,
    val gradientStart: Color,
    val gradientEnd: Color
)

object AccentPalette {
    val options: List<AccentColorOption> = listOf(
        AccentColorOption("electric_blue", "Electric Blue", Color(0xFF1E88FF), Color(0xFF38BDF8)),
        AccentColorOption("cyan_pulse", "Cyan Pulse", Color(0xFF00BCD4), Color(0xFF22D3EE)),
        AccentColorOption("indigo_glow", "Indigo Glow", Color(0xFF6366F1), Color(0xFF818CF8)),
        AccentColorOption("violet_bloom", "Violet Bloom", Color(0xFF8B5CF6), Color(0xFFA78BFA)),
        AccentColorOption("rose_coral", "Rose Coral", Color(0xFFF43F5E), Color(0xFFFB7185)),
        AccentColorOption("crimson_ember", "Crimson Ember", Color(0xFFEF4444), Color(0xFFF87171)),
        AccentColorOption("amber_gold", "Amber Gold", Color(0xFFF59E0B), Color(0xFFFBBF24)),
        AccentColorOption("emerald_mint", "Emerald Mint", Color(0xFF10B981), Color(0xFF34D399)),
        AccentColorOption("teal_wave", "Teal Wave", Color(0xFF14B8A6), Color(0xFF2DD4BF)),
        AccentColorOption("sunset_orange", "Sunset Orange", Color(0xFFF97316), Color(0xFFFB923C))
    )

    fun byId(id: String): AccentColorOption =
        options.firstOrNull { it.id == id } ?: options.first()

    fun deriveCustomOption(argb: Long): AccentColorOption {
        val base = if (argb != 0L) Color(argb.toInt()) else options.first().color
        val shades = deriveHarmonicThemeColors(base, isDark = true)
        return AccentColorOption(
            id = "custom",
            name = "Custom Color",
            color = base,
            secondaryColor = shades.secondary
        )
    }

    /**
     * Generates refined multi-shades of a SINGLE harmonic hue tuned separately
     * for Dark vs Light mode so colors remain balanced, velvety, and legible.
     */
    fun deriveHarmonicThemeColors(seedColor: Color, isDark: Boolean): HarmonicAccentShades {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(seedColor.toArgb(), hsv)
        val hue = hsv[0]
        val rawSat = hsv[1]
        val isNearNeutral = rawSat < 0.08f

        return if (isDark) {
            val primarySat = if (isNearNeutral) 0.16f else rawSat.coerceIn(0.42f, 0.78f)
            val primaryVal = if (isNearNeutral) 0.84f else 0.92f
            val secondarySat = if (isNearNeutral) 0.12f else (primarySat * 0.68f).coerceIn(0.24f, 0.58f)
            val containerSat = if (isNearNeutral) 0.14f else (primarySat * 0.56f).coerceIn(0.20f, 0.46f)
            val gradSat = if (isNearNeutral) 0.12f else (primarySat * 0.65f).coerceIn(0.22f, 0.56f)

            HarmonicAccentShades(
                primary = Color.hsv(hue, primarySat, primaryVal),
                secondary = Color.hsv(hue, secondarySat, 0.96f),
                container = Color.hsv(hue, containerSat, 0.29f),
                gradientStart = Color.hsv(hue, gradSat, 0.12f),
                gradientEnd = Color.hsv(hue, (gradSat * 1.12f).coerceIn(0.14f, 0.62f), 0.27f)
            )
        } else {
            val brightHuePenalty = if (hue in 40f..170f) 0.14f else 0f
            val primarySat = if (isNearNeutral) 0.20f else rawSat.coerceIn(0.48f, 0.82f)
            val primaryVal = (if (isNearNeutral) 0.40f else 0.60f - brightHuePenalty).coerceIn(0.36f, 0.62f)
            val secondarySat = if (isNearNeutral) 0.16f else (primarySat * 0.72f).coerceIn(0.30f, 0.60f)
            val secondaryVal = (primaryVal + 0.12f).coerceIn(0.46f, 0.74f)

            HarmonicAccentShades(
                primary = Color.hsv(hue, primarySat, primaryVal),
                secondary = Color.hsv(hue, secondarySat, secondaryVal),
                container = Color.hsv(hue, (primarySat * 0.24f).coerceIn(0.08f, 0.22f), 0.94f),
                gradientStart = Color.hsv(hue, (primarySat * 0.10f).coerceIn(0.03f, 0.10f), 0.98f),
                gradientEnd = Color.hsv(hue, (primarySat * 0.22f).coerceIn(0.08f, 0.20f), 0.91f)
            )
        }
    }

    fun resolve(id: String, customArgb: Long): AccentColorOption {
        return if (id == "custom" && customArgb != 0L) {
            deriveCustomOption(customArgb)
        } else {
            byId(id)
        }
    }
}

enum class GradientStyle(val label: String) {
    NONE("Solid Surface"),
    SUBTLE_LINEAR("Subtle Linear"),
    AURORA_DUAL("Aurora Blend")
}

enum class MikaFontOption(val label: String, val description: String) {
    LEXEND_DECA("Lexend Deca", "Balanced geometric sans"),
    QUICKSAND("Quicksand", "Smooth rounded sans"),
    NUNITO("Nunito ExtraBold", "Bold warm rounded sans"),
    MERIENDA("Merienda", "Expressive brush handwriting"),
    SYSTEM_DEFAULT("System Default", "Device default font")
}

enum class VideoOrientationMode(val label: String) {
    VIDEO("Video"),
    SYSTEM("System"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait")
}

enum class KillPlayerOnDismissMode(val label: String) {
    ALWAYS("Always"),
    IF_NOT_PLAYING("If not playing"),
    NEVER("Never")
}

enum class NotificationTapAction(val label: String) {
    OPEN_APP("Open App"),
    OPEN_MINIPLAYER("Open Full Player"),
    OPEN_QUEUE("Open Queue")
}

enum class PartyModeColorPreset(val label: String) {
    THEME("Theme"),
    NEON_PINK("Neon Pink"),
    ELECTRIC_CYAN("Electric Cyan"),
    SUNSET_GOLD("Sunset Gold"),
    EMERALD("Emerald"),
    ROYAL_VIOLET("Royal Violet"),
    CRIMSON("Crimson"),
    ICE_BLUE("Ice Blue")
}

const val MIN_AUTO_KILL_IDLE_MINUTES = 1
const val MAX_AUTO_KILL_IDLE_MINUTES = 120
const val DEFAULT_AUTO_KILL_IDLE_MINUTES = 30

fun clampAutoKillIdleMinutes(minutes: Int): Int =
    if (minutes <= 0) 0 else minutes.coerceIn(MIN_AUTO_KILL_IDLE_MINUTES, MAX_AUTO_KILL_IDLE_MINUTES)

val defaultHiddenStatsSections: Set<StatsSectionId> = emptySet()

@Immutable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColorId: String = "electric_blue",
    val customAccentArgb: Long = 0L,
    val autoColoring: Boolean = false,
    val applyColorOnApp: Boolean = true,
    val applyColorOnPlayer: Boolean = true,
    val gradientStyle: GradientStyle = GradientStyle.AURORA_DUAL,
    val applyGradientToMiniPlayer: Boolean = true,
    val applyGradientToFullPlayer: Boolean = true,
    val applyGradientToSurfaces: Boolean = true,
    val sortField: SortField = SortField.TITLE,
    val sortDirection: SortDirection = SortDirection.ASCENDING,
    val gaplessPlayback: Boolean = true,
    val crossfadeDurationSec: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val skipIntervalSec: Int = 5,
    val rememberLastPosition: Boolean = true,
    val showLyricsBadges: Boolean = true,
    val fontScale: Float = 0.90f,
    val generalFont: MikaFontOption = MikaFontOption.LEXEND_DECA,
    val headingFont: MikaFontOption = MikaFontOption.LEXEND_DECA,
    val appIconScale: Float = 0.90f,
    val cornerRadiusDp: Int = 12,
    val seekBarStyle: SeekBarStyle = SeekBarStyle.REAL_WAVEFORM,
    val showActualWaveformSeekbar: Boolean = false,
    val showLiveWaveformSeekbar: Boolean = false,
    val playbackIconStyle: PlaybackIconStyle = PlaybackIconStyle.BROKEN,
    val enabledTabs: List<MainTab> = listOf(
        MainTab.SONGS,
        MainTab.ALBUMS,
        MainTab.ARTISTS,
        MainTab.GENRES
    ),
    val defaultTab: MainTab = MainTab.SONGS,
    val tabTapAction: TabTapAction = TabTapAction.SCROLL_TOP,
    val tabLongPressAction: TabLongPressAction = TabLongPressAction.CUSTOMIZE_TABS,
    val excludedFolders: Set<String> = emptySet(),
    val pinnedPlaylistKeys: Set<String> = emptySet(),
    val minDurationSec: Int = 0,
    val minFileSizeKb: Int = 0,
    val obeyNoMedia: Boolean = true,
    val autoScanOnStartup: Boolean = true,
    val extensionBlacklist: Set<String> = emptySet(),
    val extensionBlacklistEnabled: Boolean = false,
    val groupArtworkByAlbum: Boolean = false,
    val enableArtworkCache: Boolean = true,
    val uniqueArtworkHash: Boolean = true,
    val forceSquaredTrackThumbnail: Boolean = false,
    val trackThumbnailSizeDp: Int = 0,
    val trackTileHeightDp: Int = 0,
    val albumHeaderStyle: SubpageHeaderStyle = SubpageHeaderStyle.COMPACT,
    val artistHeaderStyle: SubpageHeaderStyle = SubpageHeaderStyle.COMPACT,
    val genreHeaderStyle: SubpageHeaderStyle = SubpageHeaderStyle.COMPACT,
    val playlistHeaderStyle: SubpageHeaderStyle = SubpageHeaderStyle.COMPACT,
    val showActualArtworkRatio: Boolean = false,
    val showActualArtworkInLists: Boolean = false,
    val showLikeButtonInList: Boolean = false,
    val trackSwipeEnabled: Boolean = false,
    val queueSwipeEnabled: Boolean = true,
    val swipeLeftAction: TrackSwipeAction = TrackSwipeAction.ADD_TO_QUEUE,
    val swipeRightAction: TrackSwipeAction = TrackSwipeAction.FAVORITE,
    val libraryTabStyle: LibraryTabStyle = LibraryTabStyle.PILLS,
    val playingTrackHighlightStyle: PlayingTrackHighlightStyle = PlayingTrackHighlightStyle.AURORA_GLOW,
    val songTileStyle: SongTileStyle = SongTileStyle.CLASSIC_ROW,
    val statsSectionOrder: List<StatsSectionId> = StatsSectionId.entries,
    val hiddenStatsSections: Set<StatsSectionId> = defaultHiddenStatsSections,
    val swipeToOpenDrawer: Boolean = true,
    // Independent per-tab sorting
    val playlistSortField: PlaylistSortField = PlaylistSortField.CREATED_AT,
    val playlistSortDirection: SortDirection = SortDirection.DESCENDING,
    val folderListSortField: FolderSortField = FolderSortField.NAME,
    val folderListSortDirection: SortDirection = SortDirection.ASCENDING,
    val albumSortField: AlbumSortField = AlbumSortField.NAME,
    val albumSortDirection: SortDirection = SortDirection.ASCENDING,
    val artistSortField: ArtistSortField = ArtistSortField.NAME,
    val artistSortDirection: SortDirection = SortDirection.ASCENDING,
    // Customizable bottom navigation bar
    val showBottomNavBar: Boolean = true,
    val bottomNavMode: BottomNavMode = BottomNavMode.DESTINATIONS,
    val hideTopLibraryTabs: Boolean = true,
    val bottomNavStyle: BottomNavStyle = BottomNavStyle.CLASSIC_BAR,
    val navBarPosition: NavBarPosition = NavBarPosition.BOTTOM,
    val bottomNavOrder: List<BottomNavDest> = BottomNavDest.entries,
    val hiddenBottomNavItems: Set<BottomNavDest> = defaultHiddenBottomNavItems,
    val libraryFabAction: LibraryFabAction = LibraryFabAction.NONE,
    val enabledPipModes: Set<PipContentMode> = emptySet(),
    // Simultaneous / mixed playback with other player apps
    val allowSimultaneousPlayback: Boolean = false,
    // Auto Scan & Manual Folder additions
    val autoScanAudio: Boolean = true,
    val autoScanVideo: Boolean = true,
    val includeVideosInLibrary: Boolean = false,
    val videoGridView: Boolean = false,
    val videoViewMode: String = "LIST",
    val videoSortField: VideoSortField = VideoSortField.DATE_ADDED,
    val videoSortDirection: SortDirection = SortDirection.DESCENDING,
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
    val videoOrientationMode: VideoOrientationMode = VideoOrientationMode.VIDEO,
    // Backup & Restore schedule & default location
    val autoBackupIntervalDays: Int = 0,
    val lastAutoBackupAtMs: Long = 0L,
    val backupLocationUri: String = "",
    val backupLocationLabel: String = "Internal Storage/Mika Player/Backups",
    // App Icon Customization
    val appIconPreset: AppIconPreset = AppIconPreset.DEFAULT,
    // Included SAF audio & video folder URIs
    val includedFolderUris: Set<String> = emptySet(),
    val videoFolderUris: Set<String> = emptySet(),
    val hiddenVideoUris: Set<String> = emptySet(),
    // Folders Hierarchy options
    val enableFoldersHierarchy: Boolean = false,
    val skipSingleSubfolder: Boolean = true,
    // Playback & Audio Effects
    val skipSilence: Boolean = false,
    val crossfadeEnabled: Boolean = false,
    val crossfadeDurationMs: Int = 500,
    val crossfadeTriggerLastSec: Int = 5,
    val crossfadeStyle: CrossfadeStyle = CrossfadeStyle.DEFAULT,
    val playPauseFadeEnabled: Boolean = false,
    val playFadeDurationMs: Int = 800,
    val pauseFadeDurationMs: Int = 200,
    val soundControl: SoundControlSettings = SoundControlSettings(),
    // Queue & Seek Behavior
    val jumpToFirstAfterQueue: Boolean = true,
    val previousButtonReplays: Boolean = false,
    val autoPlayOnNextPrevious: Boolean = true,
    val restorePositionMinDurationMin: Int = 10,
    // Background & Notification Playback
    val killPlayerOnDismiss: KillPlayerOnDismissMode = KillPlayerOnDismissMode.IF_NOT_PLAYING,
    val onNotificationTap: NotificationTapAction = NotificationTapAction.OPEN_MINIPLAYER,
    val dismissibleMiniplayer: Boolean = true,
    val autoKillIdleMinutes: Int = DEFAULT_AUTO_KILL_IDLE_MINUTES,
    val notificationStyle: NotificationStyle = NotificationStyle.MEDIA_DEFAULT,
    val showNotificationControlsOnLockScreen: Boolean = true,
    val showNotificationArtwork: Boolean = true,
    val notificationShowPrevious: Boolean = true,
    val notificationShowPlayPause: Boolean = true,
    val notificationShowNext: Boolean = true,
    val notificationShowFavorite: Boolean = true,
    val notificationShowClose: Boolean = true,
    val notificationCustomButtons: List<NotificationActionButton> = defaultNotificationCustomButtons,
    // Visual Effects & Player Background
    val enableBlurEffect: Boolean = false,
    val enableGlowEffect: Boolean = false,
    val enableParallaxEffect: Boolean = false,
    val backgroundEffect: BackgroundEffect = BackgroundEffect.NONE,
    val playerBackgroundMode: PlayerBackgroundMode = PlayerBackgroundMode.NONE,
    val playerBackgroundCustomUri: String = "",
    val playerBackgroundVignette: Boolean = true,
    val playerBackgroundAnimated: Boolean = true,
    val playerBackgroundColorWhenExpanded: Boolean = true,
    val playerBackgroundBlurDp: Int = 20,
    val playerBackgroundDimAlpha: Float = 0.40f,
    val playerBackgroundIntensity: Float = 1.0f,
    // Home Screen, Status Bar, Pinned Folders & Optional Statistics
    val showHomeGreeting: Boolean = true,
    val homeSectionOrder: List<HomeSectionId> = HomeSectionId.entries,
    val hiddenHomeSections: Set<HomeSectionId> = emptySet(),
    val showStatisticsFeature: Boolean = false,
    val hideStatusBar: Boolean = false,
    val pinnedFolders: Set<String> = emptySet(),
    // Color & Theme Extras
    val pickColorsFromWallpaper: Boolean = false,
    val forceMiniPlayerTrackColors: Boolean = false,
    val usePitchBlack: Boolean = false,
    val customDarkAccentArgb: Long = 0L,
    // Party Mode & Resume UI
    val partyModeEnabled: Boolean = false,
    val partyModeEdgeColorsSwitching: Boolean = false,
    val partyModePulseEnabled: Boolean = true,
    val partyModeColorPreset: PartyModeColorPreset = PartyModeColorPreset.THEME,
    val partyModeThicknessDp: Float = 3.5f,
    val partyModeRotationEnabled: Boolean = true,
    val partyModeRotationSpeed: Float = 1.0f,
    val floatingMiniPlayerEnabled: Boolean = false,
    val resumeUiEnabled: Boolean = false,
    // Artwork Gestures (legacy fields kept synced + separate Player vs Song List contexts)
    val doubleTapToToggleLyrics: Boolean = true,
    val artworkTapAction: ArtworkGestureAction = ArtworkGestureAction.ARTWORK_OPEN,
    val artworkLongPressAction: ArtworkGestureAction = ArtworkGestureAction.INFO,
    val playerArtworkTapAction: ArtworkGestureAction = ArtworkGestureAction.ARTWORK_OPEN,
    val playerArtworkDoubleTapAction: ArtworkGestureAction = ArtworkGestureAction.OPEN_LYRICS,
    val playerArtworkLongPressAction: ArtworkGestureAction = ArtworkGestureAction.INFO,
    val playerArtworkSwipeAction: ArtworkGestureAction = ArtworkGestureAction.SWITCH_TRACK,
    val listArtworkTapAction: ArtworkGestureAction = ArtworkGestureAction.NONE,
    val listArtworkDoubleTapAction: ArtworkGestureAction = ArtworkGestureAction.NONE,
    val listArtworkLongPressAction: ArtworkGestureAction = ArtworkGestureAction.ARTWORK_OPEN,
    val listArtworkSwipeAction: ArtworkGestureAction = ArtworkGestureAction.NONE,
    // Queue Swipe Actions (separate left/right configurable actions)
    val queueSwipeLeftAction: TrackSwipeAction = TrackSwipeAction.TRASH,
    val queueSwipeRightAction: TrackSwipeAction = TrackSwipeAction.FAVORITE,
    // Home Screen Widget Configuration
    val widgetConfig: WidgetConfig = WidgetConfig(),
    // Mini Player & Full Screen Player Customization
    val miniPlayerConfig: MiniPlayerConfig = MiniPlayerConfig(),
    val fullPlayerConfig: FullPlayerConfig = FullPlayerConfig(),
    // Lyrics View Customization
    val lyricsConfig: LyricsCustomizationConfig = LyricsCustomizationConfig(),
    // Code-generated App Background Wallpaper
    val appBackgroundWallpaper: AppBackgroundWallpaper = AppBackgroundWallpaper.NONE,
    val appBackgroundApplyTarget: BackgroundApplyTarget = BackgroundApplyTarget.BOTH,
    val appBackgroundBlurEnabled: Boolean = true,
    val appBackgroundBlurIntensity: Float = 0.5f,
    val appBackgroundAnimated: Boolean = false,
    val appBackgroundAnimationSpeed: Float = 1.0f,
    // Local User Profile
    val userProfileName: String = "Music Lover",
    val userProfileBio: String = "Personal listening dashboard",
    val userProfileAvatarUri: String = "",
    // Trash maintenance
    val autoPurgeTrash30Days: Boolean = false
)
