package dev.sagor.mika.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

enum class CrossfadeStyle(val label: String) {
    DEFAULT("Default"),
    EQUAL_POWER("Equal Power"),
    LINEAR("Linear"),
    SMOOTH("Smooth Curve")
}

enum class NotificationStyle(val label: String, val description: String) {
    MEDIA_DEFAULT("Media Default", "Full system media notification with expanded controls"),
    COMPACT("Compact", "Compact playback controls layout"),
    MINIMAL("Minimal", "Clean essential transport actions only")
}

enum class BackgroundEffect(val label: String) {
    NONE("None"),
    AUTO_SEASON("Auto (Season)"),
    SNOW("Snow"),
    SAKURA("Sakura"),
    RAIN("Rain"),
    FIREFLIES("Fireflies"),
    AUTUMN_LEAVES("Leaves"),
    STARS("Stars")
}

enum class PlayerBackgroundMode(val label: String) {
    NONE("None"),
    ARTWORK("Artwork"),
    CUSTOM("Custom"),
    MESH_GRADIENT("Mesh gradient"),
    AMBIENT_LIGHTS("Ambient lights"),
    BOKEH("Bokeh")
}

enum class ArtworkGestureAction(val label: String) {
    NONE("None"),
    PLAY_PAUSE("Play / Pause"),
    OPEN_LYRICS("Lyrics"),
    ARTWORK_OPEN("Artwork (Open)"),
    NEXT_TRACK("Next Track"),
    PREVIOUS_TRACK("Previous Track"),
    OPEN_QUEUE("Queue"),
    SLEEP_TIMER("Sleep Timer"),
    SPEED_PITCH("Speed & Pitch"),
    COPY_OR_MOVE("Copy / Move"),
    INFO("Info"),
    EQUALIZER("Equalizer"),
    FAVORITE("Favorite"),
    SHARE("Share"),
    SWITCH_TRACK("Switch Track (Prev / Next)")
}

enum class VisualizerStyle(val label: String) {
    BARS("Frequency Bars"),
    WAVEFORM("Smooth Wave"),
    CIRCULAR("Circular Halo"),
    MIRROR_PEAKS("Mirror Peaks"),
    DOT_MATRIX("Dot Matrix")
}

const val MAX_BOTTOM_NAV_TABS = 6

enum class BottomNavDest(val label: String) {
    HOME("Home"),
    FOLDERS("Folders"),
    LIBRARY("Tracks"),
    PLAYLISTS("Playlists"),
    VIDEOS("Videos"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    GENRES("Genres"),
    QUEUES("Queues"),
    FAVOURITES("Favourites"),
    HISTORY("History"),
    MOST_PLAYED("Most Played"),
    MOODS("Moods"),
    RATING("Rating"),
    STATISTICS("Statistics")
}

val defaultHiddenBottomNavItems: Set<BottomNavDest> = setOf(
    BottomNavDest.ALBUMS,
    BottomNavDest.ARTISTS,
    BottomNavDest.GENRES,
    BottomNavDest.QUEUES,
    BottomNavDest.FAVOURITES,
    BottomNavDest.HISTORY,
    BottomNavDest.MOST_PLAYED,
    BottomNavDest.MOODS,
    BottomNavDest.RATING,
    BottomNavDest.STATISTICS
)

fun normalizeHiddenBottomNavItems(
    order: List<BottomNavDest>,
    hidden: Set<BottomNavDest>
): Set<BottomNavDest> {
    val ordered = (order.distinct() + BottomNavDest.entries.filter { it !in order })
    val visible = ordered.filter { it !in hidden }
    return when {
        visible.isEmpty() -> ordered.toSet() - BottomNavDest.HOME
        visible.size > MAX_BOTTOM_NAV_TABS -> {
            val allowed = visible.take(MAX_BOTTOM_NAV_TABS).toSet()
            ordered.filter { it !in allowed }.toSet()
        }
        else -> hidden
    }
}

enum class BottomNavMode(val label: String, val description: String) {
    DESTINATIONS("App Destinations", "Home, Folders, Tracks, Playlists & Videos bar"),
    LIBRARY_TABS("Library Tabs", "Use your Library tabs in the bottom bar")
}

enum class BottomNavStyle(val label: String, val description: String) {
    CAPSULE_DOCK("Capsule Dock", "Rounded floating glass dock with pill highlight"),
    FLOATING_PILL("Floating Pill", "Compact centered floating bar with accent dot"),
    CLASSIC_BAR("Classic Bar", "Edge-to-edge bottom navigation bar"),
    MINIMAL_LINE("Minimal Line", "Clean icon bar with crisp active underline")
}

enum class NavBarPosition(val label: String) {
    BOTTOM("Bottom"),
    TOP("Top")
}

enum class SoundEffectType(val label: String) {
    BASS_ENHANCER("Bass enhancer"),
    REVERB("Reverb"),
    VIRTUAL_SURROUND("Virtual surround"),
    EIGHT_D("8D audio"),
    INSTRUMENTAL("Instrumental"),
    COMPRESSOR("Compressor"),
    CROSSFEED("Crossfeed"),
    ECHO("Echo"),
    TUBE_WARMTH("Tube warmth"),
    CHORUS("Chorus")
}

@Serializable
@Immutable
data class SoundControlSettings(
    val pitchSemitones: Float = 0f,
    val linkPitchToSpeed: Boolean = false,
    val playerVolumePct: Float = 100f,
    val loudnessEnhancerEnabled: Boolean = false,
    val preAmpDb: Float = 0f,
    val monoAudio: Boolean = false,
    val reverbEnabled: Boolean = false,
    val eightDEnabled: Boolean = false,
    val instrumentalEnabled: Boolean = false,
    val compressorEnabled: Boolean = false,
    val crossfeedEnabled: Boolean = false,
    val echoEnabled: Boolean = false,
    val tubeWarmthEnabled: Boolean = false,
    val chorusEnabled: Boolean = false
) {
    fun sanitized(): SoundControlSettings = copy(
        pitchSemitones = (if (pitchSemitones.isFinite()) pitchSemitones else 0f).coerceIn(-12f, 12f),
        playerVolumePct = (if (playerVolumePct.isFinite()) playerVolumePct else 100f).coerceIn(0f, 100f),
        preAmpDb = (if (preAmpDb.isFinite()) preAmpDb else 0f).coerceIn(0f, 15f)
    )
}

enum class WidgetPreviewSize(val label: String) {
    WIDE("Wide"),
    LARGE("Large"),
    SQUARE_2X2("Square 2×2"),
    SMALL("Small")
}

enum class WidgetThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class WidgetBackgroundStyle(val label: String) {
    SOLID("Solid"),
    GRADIENT("Gradient"),
    BLURRED_ART("Blurred art")
}

enum class WidgetArtworkEffect(val label: String) {
    NONE("None"),
    GLOW("Glow"),
    SHADOW("Shadow")
}

enum class WidgetArrangement(val label: String) {
    AUTO("Auto"),
    ROW("Row"),
    CARD("Card"),
    COMPACT("Compact")
}

enum class WidgetTapAction(val label: String) {
    OPEN_APP("Open app"),
    PLAY_PAUSE("Play / Pause"),
    NOTHING("Nothing")
}

@Serializable
@Immutable
data class WidgetConfig(
    val previewSize: WidgetPreviewSize = WidgetPreviewSize.WIDE,
    val theme: WidgetThemeMode = WidgetThemeMode.SYSTEM,
    val colorsFromArtwork: Boolean = true,
    val backgroundStyle: WidgetBackgroundStyle = WidgetBackgroundStyle.GRADIENT,
    val artworkEffect: WidgetArtworkEffect = WidgetArtworkEffect.NONE,
    val backgroundOpacity: Float = 1.0f,
    val cornerRadiusDp: Int = 12,
    val artworkRoundingPct: Int = 12,
    val arrangement: WidgetArrangement = WidgetArrangement.AUTO,
    val contentSizePct: Int = 100,
    val artworkSizePct: Int = 100,
    val showArtwork: Boolean = true,
    val showTitle: Boolean = true,
    val showSubtitle: Boolean = false,
    val showFavourite: Boolean = false,
    val showPrevious: Boolean = true,
    val showPlayPause: Boolean = true,
    val showNext: Boolean = true,
    val showRepeat: Boolean = false,
    val showShuffle: Boolean = false,
    val showStop: Boolean = true,
    val widgetTapAction: WidgetTapAction = WidgetTapAction.OPEN_APP,
    val artworkTapAction: WidgetTapAction = WidgetTapAction.PLAY_PAUSE,
    val showBorder: Boolean = false,
    val pillButtons: Boolean = true
) {
    fun sanitized(): WidgetConfig = copy(
        backgroundOpacity = (if (backgroundOpacity.isFinite()) backgroundOpacity else 1.0f).coerceIn(0.1f, 1.0f),
        cornerRadiusDp = cornerRadiusDp.coerceIn(0, 36),
        artworkRoundingPct = artworkRoundingPct.coerceIn(0, 50),
        contentSizePct = contentSizePct.coerceIn(50, 150),
        artworkSizePct = artworkSizePct.coerceIn(50, 150)
    )
}

enum class MiniPlayerStyle(val label: String, val description: String) {
    CLASSIC("Classic Dock", "Frosted glass dock with progress ring"),
    VINYL_SPIN("Vinyl Spin", "Rotating disc artwork with warm gradient"),
    ARTWORK_BANNER("Artwork Banner", "Full-bleed blurred album art backdrop"),
    MINIMAL("Minimalist Bar", "Progress-filled bar with favorite button")
}

enum class MicroMiniPlayerStyle(val label: String, val description: String) {
    FLOATING_CAPSULE("Floating Capsule", "Sleek compact dock pill with progress ring"),
    ORB_DOCK("Dual Orbs", "Circular art & glowing play button pair"),
    MINIMAL_TAG("Minimal Tag", "Ultra-compact corner badge with thin arc"),
    VINYL_DISC("Compact Vinyl", "Spinning mini disc with play/pause orb"),
    AURORA_PILL("Aurora Pill", "Gradient accent capsule with halo border")
}

enum class MicroMiniPlayerPosition(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

@Serializable
@Immutable
data class MiniPlayerConfig(
    val style: MiniPlayerStyle = MiniPlayerStyle.CLASSIC,
    val enableMicroMiniPlayer: Boolean = false,
    val microStyle: MicroMiniPlayerStyle = MicroMiniPlayerStyle.FLOATING_CAPSULE,
    val microPosition: MicroMiniPlayerPosition = MicroMiniPlayerPosition.RIGHT,
    val cornerRadiusDp: Int = 12,
    val artworkSizeDp: Int = 58,
    val artworkCornerDp: Int = 12,
    val showPrevNext: Boolean = true,
    val showFavorite: Boolean = false,
    val showProgressIndicator: Boolean = true,
    val showArtist: Boolean = true,
    val compactHeight: Boolean = false,
    val heightDp: Int = 72,
    val swipeToChangeTrack: Boolean = true
) {
    fun sanitized(): MiniPlayerConfig = copy(
        cornerRadiusDp = cornerRadiusDp.coerceIn(0, 36),
        artworkSizeDp = artworkSizeDp.coerceIn(32, 80),
        artworkCornerDp = artworkCornerDp.coerceIn(0, 32),
        heightDp = heightDp.coerceIn(56, 112)
    )
}

enum class SeekBarStyle(val label: String, val description: String) {
    SLEEK_CAPSULE("Sleek Capsule", "Gradient capsule track with glowing ring thumb"),
    WAVEFORM_BARS("Waveform Bars", "Audio spectrum bars lighting up along playback"),
    REAL_WAVEFORM("Track Waveform", "Actual audio peaks rendered across track"),
    WAVY_PULSE("Wavy Pulse", "Flowing sinusoidal progress wave & capsule thumb"),
    MINIMAL_GLOW("Minimal Glow", "Razor-thin neon beam with crisp ring handle"),
    FLAT_CAPSULE("Split Capsule", "Flat rounded track with tall capsule thumb and clean gaps")
}

enum class PlaybackIconStyle(val label: String) {
    NORMAL("Normal"),
    BROKEN("Broken"),
    OUTLINE("Outline"),
    CAPSULE("Capsule"),
    MINIMAL("Minimal")
}

enum class LibraryTabStyle(val label: String, val description: String) {
    PILLS("Floating Pills", "Soft rounded capsule chips"),
    UNDERLINE("Crisp Underline", "Clean indicator line beneath active tab"),
    GLASS_CHIPS("Frosted Glass", "Translucent glassmorphic tab badges"),
    SEGMENTED("Segmented Dock", "Connected sleek pill rail"),
    OUTLINE_CHIPS("Minimal Outline", "Crisp bordered outline tabs")
}

enum class PlayingTrackHighlightStyle(val label: String, val description: String) {
    AURORA_GLOW("Aurora Glow", "Dual-tone gradient surface & glowing border"),
    LEFT_ACCENT_BAR("Accent Bar", "Crisp left indicator strip with soft tint"),
    GLASS_PILL("Frosted Card", "Elevated glass container with accent ring"),
    NEON_BORDER("Neon Outline", "Luminous accent border with subtle fill"),
    SUBTLE_TINT("Minimal Tint", "Clean soft accent tint with bold title"),
    FULL_RECTANGLE("Full Block", "Solid edge-to-edge rectangular active highlight")
}

enum class StatsSectionId(val label: String) {
    OVERVIEW("Library Overview"),
    PULSE_STREAK_7D("7-Day Pulse & Streak"),
    LISTENING_LEADERBOARD("Listening Leaderboard"),
    TOTAL_LISTENS("Total Listens"),
    LISTENING_CLOCK("Listening Clock"),
    DAYS("Most Active Days"),
    MONTHS("Most Active Months"),
    CHARTS("Activity Charts"),
    HABITS("Listening Habits"),
    DISCOVERY_CURATION("Discovery & Curation"),
    GENRE_BREAKDOWN("Genre Breakdown"),
    YEAR_DISTRIBUTION("Release Year Span"),
    FORMATS("Audio Formats")
}

enum class SubpageHeaderStyle(val label: String) {
    COMPACT("Compact"),
    BANNER("Banner"),
    HERO_BANNER("Hero Banner"),
    LAYERED("Layered"),
    BLUR_BACKDROP("Blur Backdrop")
}

enum class TrackSwipeAction(val label: String) {
    NONE("Off"),
    PLAY_NEXT("Play Next"),
    ADD_TO_QUEUE("Add to Queue"),
    ADD_TO_PLAYLIST("Add to Playlist"),
    FAVORITE("Like / Unlike"),
    SHARE("Share"),
    TRASH("Delete"),
    SONG_INFO("Song Info"),
    EDIT_TAGS("Edit Tags"),
    SET_AS_RINGTONE("Set as Ringtone"),
    HIDE("Hide Track"),
    GO_TO_ALBUM("Go to Album"),
    GO_TO_ARTIST("Go to Artist"),
    RATE_MOOD("Mood & Rating"),
    COPY_OR_MOVE("Copy / Move"),
    SLEEP_TIMER("Sleep Timer"),
    SPEED_PITCH("Speed & Pitch")
}

enum class TabTapAction(val label: String) {
    OPEN_TAB("Switch Tab"),
    SHUFFLE_PLAY("Shuffle Tab"),
    SCROLL_TOP("Scroll Top")
}

enum class TabLongPressAction(val label: String) {
    CUSTOMIZE_TABS("Customize Tabs"),
    SORT_MENU("Sort Menu"),
    SHUFFLE_PLAY("Shuffle Tab"),
    FILTER_INFO("Track Count")
}

enum class AppIconPreset(val label: String, val subtitle: String) {
    DEFAULT("Mika", "Default prism play"),
    BOY("Mika Boy", "Main anime boy"),
    GIRL("Mika Girl", "Anime headphones"),
    BLACK("Mika Dark", "Dark M crest"),
    MI("Ice Line", "Soft ice-blue M"),
    HEADPHONE_M("Mika Violet", "Neon purple M"),
    CYBER("Cyber Pulse", "Neon wave & note"),
    ROYAL("Royal", "Neon glass headphones"),
    SAKURA("Sakura", "Cherry blossom play"),
    AURORA("Aurora Prism", "Teal & violet glass"),
    NEBULA("Cosmic Nebula", "Starlight vinyl disc"),
    MATCHA("Soft Matcha", "Calm sage acoustic"),
    OBSIDIAN("Obsidian Halo", "Matte neon ring")
}

enum class HomeSectionId(val label: String) {
    QUICK_ACCESS("Quick Access"),
    MIXES("Your Mixes"),
    RECENT_LISTENS("Recent Listens"),
    RECENTLY_ADDED("Recently Added"),
    MOST_PLAYED("Most Played"),
    TOP_ARTISTS("Top Artists"),
    TOP_ALBUMS("Top Albums"),
    MOOD_MIXES("Moods & Vibes"),
    RATED_TRACKS("Top Rated"),
    PLAYLISTS("Your Playlists")
}

@Serializable
@Immutable
data class FullPlayerConfig(
    val vinylTurntableArtwork: Boolean = false,
    val immersiveArtworkBackdrop: Boolean = false,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.WAVEFORM,
    val seekBarStyle: SeekBarStyle = SeekBarStyle.REAL_WAVEFORM,
    val showSimpleLyricsInVisualizer: Boolean = true,
    val artworkCornerDp: Int = 12,
    val artworkBorderDp: Int = 2,
    val artworkScale: Float = 1.10f,
    val waveformBarCount: Int = 80,
    val showQueuePosition: Boolean = true,
    val showArtistInTopBar: Boolean = true,
    val showQuickActionsRow: Boolean = true,
    val showSkipChips: Boolean = true,
    val showBottomUtilityBar: Boolean = true,
    val showVisualizerPill: Boolean = true,
    val centerMetadata: Boolean = true,
    val controlsScale: Float = 1.0f,
    val showShuffleRepeat: Boolean = true
) {
    fun sanitized(): FullPlayerConfig = copy(
        artworkCornerDp = artworkCornerDp.coerceIn(0, 48),
        artworkBorderDp = artworkBorderDp.coerceIn(0, 14),
        artworkScale = (if (artworkScale.isFinite()) artworkScale else 1.10f).coerceIn(0.6f, 1.5f),
        waveformBarCount = waveformBarCount.coerceIn(40, 120),
        controlsScale = (if (controlsScale.isFinite()) controlsScale else 1.0f).coerceIn(0.75f, 1.4f)
    )
}

enum class SongTileStyle(val label: String, val description: String) {
    CLASSIC_ROW("Classic List", "Minimal clean row with crisp artwork"),
    ELEVATED_CARD("Card Tile", "Elevated rounded surface card with soft border"),
    GLASS_TILE("Glass Capsule", "Frosted translucent surface with accent border"),
    COMPACT_DENSE("Compact Dense", "Slim spacing & compact 44dp artwork"),
    SHOWCASE_META("Showcase Meta", "Larger 62dp artwork with album & duration badge"),
    DIVIDER_FLAT("Clean Divider", "Flat edge-to-edge rows with subtle hairline dividers")
}

@Immutable
data class CacheBreakdown(
    val artworkBytes: Long = 0L,
    val videoThumbBytes: Long = 0L,
    val waveformBytes: Long = 0L,
    val lyricsBytes: Long = 0L,
    val metadataBytes: Long = 0L,
    val coilDiskBytes: Long = 0L
) {
    val totalBytes: Long
        get() = artworkBytes + videoThumbBytes + waveformBytes + lyricsBytes + metadataBytes + coilDiskBytes
}

enum class NotificationActionButton(val label: String) {
    FAVORITE("Favourite"),
    STOP("Stop"),
    STOP_AFTER_THIS_TRACK("Stop after this track"),
    SHUFFLE("Shuffle"),
    REPEAT_MODE("Repeat mode"),
    SEEK_BACKWARD("Seek backward"),
    SEEK_FORWARD("Seek forward"),
    PREVIOUS_CHAPTER("Previous chapter"),
    NEXT_CHAPTER("Next chapter"),
    SLEEP_TIMER("Sleep timer"),
    ADD_TO_PLAYLIST("Add to Playlist"),
    ADD_BOOKMARK("Add bookmark")
}

val defaultNotificationCustomButtons: List<NotificationActionButton> = listOf(
    NotificationActionButton.FAVORITE,
    NotificationActionButton.STOP
)

enum class PipContentMode(val label: String) {
    VIDEO("Video"),
    LYRICS("Lyrics"),
    ARTWORK("Artwork")
}

enum class LibraryFabAction(val label: String) {
    NONE("None"),
    PLAY("Play"),
    SHUFFLE("Shuffle"),
    PLAY_NEXT("Play Next"),
    PLAY_LAST("Play Last"),
    SEARCH("Search")
}

@Serializable
@Immutable
data class AudioBookmark(
    val songId: Long,
    val songTitle: String = "",
    val positionMs: Long,
    val createdAtMs: Long
)

@Serializable
enum class BackgroundApplyTarget(val label: String) {
    BOTH("Both"),
    APP_ONLY("App only"),
    PLAYER_ONLY("Player only")
}

@Serializable
enum class AppBackgroundWallpaper(val label: String, val description: String) {
    NONE("None", "Clean solid Material background"),
    AURORA_WAVES("Aurora Waves", "Flowing translucent ribbon waves in your accent hues"),
    SOFT_ORBS("Soft Orbs", "Luminous layered radial spheres drifting across the screen"),
    GEOMETRIC_MESH("Geo Mesh", "Crisp code-drawn wireframe triangles and glowing nodes"),
    TOPOGRAPHIC("Contours", "Minimal topographic contour rings tuned to theme colors"),
    PRISM_RIBBONS("Prism", "Diagonal layered glass ribbons with subtle sheen"),
    STARFIELD_NEBULA("Nebula", "Layered cosmic clouds with delicate constellation stars"),
    SILK_DUNES("Silk Dunes", "Smooth layered horizon curves with velvety gradient light"),
    RADIAL_ECHO("Echo Rings", "Concentric acoustic pulse rings radiating softly outward"),
    AURORA_CURTAIN("Curtain", "Vertical shimmering northern-lights beams fading downward"),
    BOKEH_MIST("Bokeh", "Translucent depth-of-field discs with crisp glowing rims"),
    HEX_HIVE("Hex Grid", "Subtle geometric honeycomb lattice with radial glow"),
    HALFTONE_GRADIENT("Halftone", "Diagonal dot halftone fading smoothly across theme hues"),
    DIAMOND_HALFTONE("Diamond Dots", "Rotated diamond halftone lattice with soft center fade"),
    MAZE_CIRCUIT("Circuit Maze", "Geometric circuit-board maze traces and glowing pads"),
    ART_DECO("Art Deco", "Symmetrical stepped fan arches in metallic theme tones"),
    DOT_GRID("Polka Grid", "Rhythmic dot grid pattern softly tinted by your accent"),
    SUNBURST_RAYS("Sunburst", "Asymmetric radiant light beams fanning from a soft glow"),
    LIQUID_MARBLE("Marble", "Flowing fluid marble ribbons with delicate veined seams"),
    ISOMETRIC_CUBES("Iso Cubes", "Architectural 3D isometric cubes with soft tonal shading"),
    SOUND_SPECTRUM("Spectrum", "Sweeping acoustic waveforms with layered equalizer bars"),
    CELESTIAL_ORBITS("Orbits", "Tilted planetary astrolabe arcs with luminous orbital nodes"),
    SEIGAIHA_WAVES("Seigaiha", "Overlapping Japanese wave scales with misty depth fades"),
    TERRAIN_LAYERS("Peaks", "Layered misty mountain ridges beneath a glowing moon"),
    VORONOI_SHARDS("Crystal", "Faceted stained-glass mosaic shards with subtle light sheen"),
    FLOW_FIELD("Currents", "Silky vector-field streamlines drifting across the screen"),
    VINYL_GROOVES("Vinyl", "Fine concentric record grooves with a sweeping light sheen"),
    ISLAMIC_RUB_EL_HIZB("Rub el Hizb", "Interlocking eight-point sacred star lattice"),
    ISLAMIC_GIRIH_STAR("Girih Star", "Ten-point geometric rosette and woven strapwork"),
    ISLAMIC_ARABESQUE_ARCH("Ogee Arch", "Pointed Moorish arches with delicate tracery"),
    ISLAMIC_ZELLIJ_TILE("Zellij Tile", "Moroccan diamond and eight-fold star mosaic"),
    ISLAMIC_KUFIC_LATTICE("Kufic Grid", "Balanced square Kufic geometric weave"),
    ISLAMIC_MASHRABIYA("Mashrabiya", "Carved latticework screen with glowing voids"),
    ISLAMIC_MUQARNAS("Muqarnas", "Layered honeycomb dome vault facets"),
    ISLAMIC_CRESCENT_NIGHT("Crescent Sky", "Slender crescents and twinkling night stars"),
    ISLAMIC_LOTUS_ROSETTE("Medallion", "Symmetrical scalloped arabesque medallions"),
    ISLAMIC_HEX_ROSETTE("Six-Fold Star", "Classic Islamic hexagram and hexagon tessellation"),
    GRADIENT_DAWN_MIST("Dawn Mist", "Soft blush peach melting into serene lavender sky"),
    GRADIENT_OCEAN_BREEZE("Ocean Breeze", "Calm aqua seafoam blending into deep coastal teal"),
    GRADIENT_LAVENDER_HAZE("Lavender Haze", "Dreamy lilac cloud drifting into dusty periwinkle"),
    GRADIENT_PEACH_VELVET("Peach Velvet", "Warm apricot silk fading smoothly into rose cream"),
    GRADIENT_SAGE_DEW("Sage Dew", "Fresh botanical sage easing into soft eucalyptus mist"),
    GRADIENT_TWILIGHT_SILK("Twilight Silk", "Indigo dusk dissolving into plum and soft violet"),
    GRADIENT_ROSE_QUARTZ("Rose Quartz", "Delicate blush petal tinted with cool pearl shimmer"),
    GRADIENT_ARCTIC_SKY("Arctic Sky", "Crisp glacier blue melting into airy silver frost"),
    GRADIENT_AMBER_GLOW("Amber Glow", "Golden honey horizon softening into warm sand"),
    GRADIENT_MINT_CLOUD("Mint Cloud", "Breezy spearmint wash fading into pale sky blue")
}

