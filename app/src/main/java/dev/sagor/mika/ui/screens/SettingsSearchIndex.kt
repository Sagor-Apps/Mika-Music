package dev.sagor.mika.ui.screens

import androidx.compose.ui.graphics.vector.ImageVector
import dev.sagor.mika.ui.icons.MikaIcons
import kotlin.math.min

enum class SettingsCategory(
    val title: String,
    val subtitle: String,
    val badgeLabel: String
) {
    THEME(
        title = "Theme",
        subtitle = "Mode, colors & gradients",
        badgeLabel = "Theme"
    ),
    APPEARANCE(
        title = "Appearance",
        subtitle = "Icons, typography, tiles & layouts",
        badgeLabel = "Appearance"
    ),
    NAVIGATION(
        title = "Navigation",
        subtitle = "Bottom bar, visible tabs & tap actions",
        badgeLabel = "Navigation"
    ),
    NOTIFICATION(
        title = "Notification",
        subtitle = "Style & controls",
        badgeLabel = "Notification"
    ),
    GESTURES(
        title = "Gestures",
        subtitle = "Artwork, track & queue swipes",
        badgeLabel = "Gestures"
    ),
    PLAYBACK(
        title = "Audio",
        subtitle = "Gapless, crossfade, mixing & skip step",
        badgeLabel = "Audio"
    ),
    VIDEO(
        title = "Video",
        subtitle = "Scanning, layout, speed & rotation",
        badgeLabel = "Video"
    ),
    LIBRARY(
        title = "Library",
        subtitle = "Rescan, folders, blacklist & duplicates",
        badgeLabel = "Library"
    ),
    STORAGE(
        title = "Storage",
        subtitle = "Cache & history",
        badgeLabel = "Storage"
    ),
    ADVANCED(
        title = "Advanced",
        subtitle = "Reset & experiments",
        badgeLabel = "Advanced"
    )
}

fun resolveSettingsCategory(rawName: String?): SettingsCategory? {
    val clean = rawName?.trim()?.uppercase() ?: return null
    return when (clean) {
        "CUSTOMIZATION" -> SettingsCategory.APPEARANCE
        "AUDIO" -> SettingsCategory.PLAYBACK
        "CACHE", "CACHE_VIEWER" -> SettingsCategory.STORAGE
        else -> SettingsCategory.entries.firstOrNull { it.name == clean }
    }
}

data class SettingsSearchItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val icon: ImageVector,
    val category: SettingsCategory? = null,
    val sectionKey: String = "",
    val collapsibleGroupKey: String? = null,
    val actionKey: String = "",
    val testTag: String = "settings_search_result_${title.lowercase().replace(" ", "_")}"
)

fun buildSettingsSearchCatalog(): List<SettingsSearchItem> = listOf(
    // Theme
    SettingsSearchItem(
        id = "theme_mode",
        title = "Theme Mode",
        subtitle = "Dark, Light or System",
        keywords = "theme dark light system mode appearance",
        icon = MikaIcons.Palette,
        category = SettingsCategory.THEME,
        sectionKey = "theme_colors"
    ),
    SettingsSearchItem(
        id = "accent_color",
        title = "Accent Color",
        subtitle = "Preset or custom color picker",
        keywords = "accent color custom picker hex hue swatch palette",
        icon = MikaIcons.Palette,
        category = SettingsCategory.THEME,
        sectionKey = "theme_colors"
    ),
    SettingsSearchItem(
        id = "gradients",
        title = "Gradients",
        subtitle = "Linear & aurora surface styles",
        keywords = "gradient surface player mini full card linear aurora",
        icon = MikaIcons.Palette,
        category = SettingsCategory.THEME,
        sectionKey = "gradients"
    ),
    SettingsSearchItem(
        id = "auto_coloring",
        title = "Auto Coloring & Color Targets",
        subtitle = "Match artwork, wallpaper, pitch black & targets",
        keywords = "auto coloring palette artwork tint apply app player pitch black amoled wallpaper default color",
        icon = MikaIcons.Palette,
        category = SettingsCategory.THEME,
        sectionKey = "color_extras"
    ),
    SettingsSearchItem(
        id = "pitch_black",
        title = "Use Pitch Black",
        subtitle = "Pure AMOLED black background in Dark Mode",
        keywords = "amoled pitch black dark mode background",
        icon = MikaIcons.Moon,
        category = SettingsCategory.THEME,
        sectionKey = "color_extras"
    ),
    SettingsSearchItem(
        id = "wallpaper_colors",
        title = "Pick Colors from Device Wallpaper",
        subtitle = "Dynamic Material You wallpaper colors",
        keywords = "wallpaper dynamic color material you monet",
        icon = MikaIcons.SystemTheme,
        category = SettingsCategory.THEME,
        sectionKey = "color_extras"
    ),

    // Appearance
    SettingsSearchItem(
        id = "launcher_icon",
        title = "Launcher App Icon",
        subtitle = "Switch between built-in Mika launcher icon presets",
        keywords = "app icon preset aurora violet mono crystal classic mika girl boy",
        icon = MikaIcons.MagicPen,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "launcher_icon"
    ),
    SettingsSearchItem(
        id = "general_font",
        title = "Font Style, Size & Corners",
        subtitle = "Change general & heading fonts, scale text, icons & corners",
        keywords = "font style general font heading font lexend deca quicksand archivo rubik wallpoet nunito outfit font size text scale typography app icon size corner border radius rounded",
        icon = MikaIcons.Lyrics,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "typography_sizing"
    ),
    SettingsSearchItem(
        id = "font_scale",
        title = "Font Size & Text Scale",
        subtitle = "Scale song titles, menus and labels globally",
        keywords = "font scale text size compact large small",
        icon = MikaIcons.Lyrics,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "typography_sizing"
    ),
    SettingsSearchItem(
        id = "corner_radius",
        title = "Corner Border Radius",
        subtitle = "Adjust sharp, rounded or pill card corners",
        keywords = "corner radius sharp rounded pill shape",
        icon = MikaIcons.MagicPen,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "typography_sizing"
    ),
    SettingsSearchItem(
        id = "library_tab_style",
        title = "Library Top Tab Style",
        subtitle = "Floating pills, underline, glass, segmented or outline tabs",
        keywords = "library tab style pills underline glass segmented outline top tabs",
        icon = MikaIcons.Category,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "library_tab_style"
    ),
    SettingsSearchItem(
        id = "playing_highlight_style",
        title = "Now Playing Highlight Style",
        subtitle = "Aurora glow, accent bar, frosted pill, neon or tint",
        keywords = "now playing highlight track style active song glow bar neon tint",
        icon = MikaIcons.MusicPlay,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "playing_highlight_style"
    ),
    SettingsSearchItem(
        id = "song_tile_style",
        title = "Song Tile Style",
        subtitle = "Classic list, elevated card, glass capsule, compact & showcase",
        keywords = "song tile track row layout card glass compact dense showcase style",
        icon = MikaIcons.MusicNote,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "song_tile_style"
    ),
    SettingsSearchItem(
        id = "playback_icons",
        title = "Playback Control Icons",
        subtitle = "Normal, broken, outline, capsule & minimal",
        keywords = "playback icon style normal broken outline capsule play pause",
        icon = MikaIcons.PlayLinear,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "playback_icons"
    ),
    SettingsSearchItem(
        id = "seek_bar_style",
        title = "Seek Bar Styles",
        subtitle = "Capsule, waveform, live flow, wavy or minimal glow in Player settings",
        keywords = "seek bar slider progress style waveform live flow wavy pulse minimal glow player",
        icon = MikaIcons.SliderHorizontal,
        actionKey = "full_player"
    ),
    SettingsSearchItem(
        id = "list_display_options",
        title = "Track List Display Options",
        subtitle = "Actual artwork, artwork proportions & list favorite button",
        keywords = "actual artwork lists ratio square like button favorite heart music list",
        icon = MikaIcons.MusicNote,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "list_display"
    ),
    SettingsSearchItem(
        id = "home_customization",
        title = "Home Screen Layout",
        subtitle = "Greeting banner, show/hide & reorder Home sections",
        keywords = "home greeting sections mixes layout reorder hide",
        icon = MikaIcons.HomeLinear,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "home_customization",
        collapsibleGroupKey = "home_sections"
    ),
    SettingsSearchItem(
        id = "home_sections_reorder",
        title = "Home Sections Visibility & Order",
        subtitle = "Show, hide, or reorder Home screen sections",
        keywords = "home sections reorder visibility hide quick mixes recent",
        icon = MikaIcons.HomeLinear,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "home_sections",
        collapsibleGroupKey = "home_sections"
    ),
    SettingsSearchItem(
        id = "statistics_layout",
        title = "Statistics Layout",
        subtitle = "Toggle header Statistics button, show, hide or reorder cards",
        keywords = "statistics stats layout header button hide reorder visibility cards analytics",
        icon = MikaIcons.Chart,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "statistics_layout",
        collapsibleGroupKey = "stats_sections"
    ),

    // Notification
    SettingsSearchItem(
        id = "notification_style",
        title = "Notification Style",
        subtitle = "Default media, compact or minimal controls",
        keywords = "notification media style compact minimal lock screen artwork",
        icon = MikaIcons.NotificationBell,
        category = SettingsCategory.NOTIFICATION,
        sectionKey = "notification_style"
    ),
    SettingsSearchItem(
        id = "notification_lock_screen",
        title = "Lock Screen Notification Controls",
        subtitle = "Show or hide playback controls on the lock screen",
        keywords = "notification lock screen controls privacy visibility",
        icon = MikaIcons.NotificationCard,
        category = SettingsCategory.NOTIFICATION,
        sectionKey = "notification_visibility"
    ),
    SettingsSearchItem(
        id = "notification_artwork",
        title = "Notification Artwork",
        subtitle = "Display album cover inside the media notification",
        keywords = "notification artwork cover image",
        icon = MikaIcons.NotificationCard,
        category = SettingsCategory.NOTIFICATION,
        sectionKey = "notification_visibility"
    ),
    SettingsSearchItem(
        id = "notification_controls",
        title = "Notification buttons (Reorderable)",
        subtitle = "Customize order & active media notification action buttons",
        keywords = "notification buttons reorderable previous next favorite stop shuffle repeat seek chapter sleep timer playlist bookmark",
        icon = MikaIcons.NotificationBell,
        category = SettingsCategory.NOTIFICATION,
        sectionKey = "notification_controls"
    ),

    // Player & Visual Effects
    SettingsSearchItem(
        id = "visual_effects",
        title = "Visual Effects & Status Bar",
        subtitle = "Blur, glow, parallax, hide status bar & seasonal effects",
        keywords = "blur glow parallax snow sakura status bar hide fullscreen ambient effect player",
        icon = MikaIcons.Star,
        actionKey = "full_player"
    ),
    SettingsSearchItem(
        id = "hide_status_bar",
        title = "Hide Status Bar",
        subtitle = "Fullscreen immersive mode across the app",
        keywords = "status bar hide fullscreen immersive top bar player",
        icon = MikaIcons.EyeSlash,
        actionKey = "full_player"
    ),
    SettingsSearchItem(
        id = "studios_visual_polish",
        title = "Player Background & Widget Studios",
        subtitle = "Customize player background art and home screen widget",
        keywords = "player background mesh bokeh vignette custom photo widget home screen studio",
        icon = MikaIcons.Palette,
        actionKey = "full_player"
    ),

    // Gestures
    SettingsSearchItem(
        id = "player_artwork_gestures",
        title = "Full-Screen Player Artwork Gestures",
        subtitle = "Tap, double-tap, long-press & swipe actions on player cover",
        keywords = "player artwork gesture tap double tap long press swipe lyrics zoom",
        icon = MikaIcons.Disc,
        category = SettingsCategory.GESTURES,
        sectionKey = "player_artwork_gestures",
        collapsibleGroupKey = "player_artwork_gestures"
    ),
    SettingsSearchItem(
        id = "list_artwork_gestures",
        title = "Song List Artwork Gestures",
        subtitle = "Tap, double-tap, long-press & swipe actions on list thumbnails",
        keywords = "song list artwork gesture tap double tap long press swipe thumbnail cover",
        icon = MikaIcons.MusicNote,
        category = SettingsCategory.GESTURES,
        sectionKey = "list_artwork_gestures",
        collapsibleGroupKey = "list_artwork_gestures"
    ),
    SettingsSearchItem(
        id = "track_swipe",
        title = "Track Swipe Actions",
        subtitle = "Swipe song rows left or right & drawer edge swipe",
        keywords = "track swipe left right play next queue playlist favorite share delete ringtone hide drawer edge",
        icon = MikaIcons.SwapHorizontal,
        category = SettingsCategory.GESTURES,
        sectionKey = "track_swipe"
    ),
    SettingsSearchItem(
        id = "queue_swipe",
        title = "Queue Swipe Actions",
        subtitle = "Separate left & right swipe actions inside Play Queue",
        keywords = "queue swipe left right remove from queue play next favorite share playlist",
        icon = MikaIcons.SwapHorizontal,
        category = SettingsCategory.GESTURES,
        sectionKey = "queue_swipe"
    ),

    // Navigation
    SettingsSearchItem(
        id = "bottom_nav",
        title = "Bottom Navigation Bar",
        subtitle = "Toggle bottom bar, destinations vs library tabs & dock style",
        keywords = "bottom navigation bar library tabs style capsule pill classic minimal video home folders",
        icon = MikaIcons.Category,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "bottom_nav"
    ),
    SettingsSearchItem(
        id = "bottom_destinations_list",
        title = "Bottom Destinations Order",
        subtitle = "Show, hide, or reorder bottom bar destinations",
        keywords = "bottom destinations order hide reorder home folders library videos",
        icon = MikaIcons.Category,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "bottom_destinations",
        collapsibleGroupKey = "bottom_destinations"
    ),
    SettingsSearchItem(
        id = "visible_tabs",
        title = "Visible Tabs & Top Bar",
        subtitle = "Hide top tabs, reorder tabs & default startup tab",
        keywords = "tabs order visible hide top startup tab songs albums artists genres",
        icon = MikaIcons.Category,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "visible_tabs",
        collapsibleGroupKey = "visible_tabs_list"
    ),
    SettingsSearchItem(
        id = "enable_pip_modes",
        title = "Enable Picture-in-Picture",
        subtitle = "Choose Video, Lyrics & Artwork Picture-in-Picture modes",
        keywords = "picture in picture pip video lyrics artwork multi mode minimize",
        icon = MikaIcons.PictureInPicture,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "bottom_nav"
    ),
    SettingsSearchItem(
        id = "library_fab_action",
        title = "Floating Action Button",
        subtitle = "Quick Play, Shuffle, Play Next, Play Last or Search button in Library",
        keywords = "floating action button fab play shuffle next last search library",
        icon = MikaIcons.PlayBold,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "bottom_nav"
    ),
    SettingsSearchItem(
        id = "tab_actions",
        title = "Tab Interaction Actions",
        subtitle = "Configure tab tap & long-press actions",
        keywords = "tab tap long press shuffle scroll top customize",
        icon = MikaIcons.Category,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "tab_actions"
    ),

    // Audio
    SettingsSearchItem(
        id = "background_playback",
        title = "Background & Playback",
        subtitle = "Kill player on dismiss, notification tap, dismissible miniplayer & idle auto-kill",
        keywords = "background playback kill player dismiss notification tap miniplayer idle battery saver timer",
        icon = MikaIcons.Clock,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "background_playback"
    ),
    SettingsSearchItem(
        id = "kill_player_dismiss",
        title = "Kill player after dismissing app",
        subtitle = "Always, If not playing or Never when swiping from recents",
        keywords = "kill player dismiss swipe recent apps stop service background",
        icon = MikaIcons.Stop,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "background_playback"
    ),
    SettingsSearchItem(
        id = "notification_tap",
        title = "On Notification Tap",
        subtitle = "Open App, Open Miniplayer or Open Queue",
        keywords = "notification tap action open app miniplayer queue",
        icon = MikaIcons.NotificationCard,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "background_playback"
    ),
    SettingsSearchItem(
        id = "dismissible_miniplayer",
        title = "Dismissible Miniplayer",
        subtitle = "Swipe down on Miniplayer to dismiss UI and stop playback",
        keywords = "dismissible miniplayer swipe down dismiss stop playback",
        icon = MikaIcons.MiniplayerDismiss,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "background_playback"
    ),
    SettingsSearchItem(
        id = "auto_kill_idle",
        title = "Auto-kill when idle",
        subtitle = "Stop service and close app after inactivity when paused",
        keywords = "auto kill idle battery saver timeout minutes timer stop service",
        icon = MikaIcons.Clock,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "background_playback"
    ),
    SettingsSearchItem(
        id = "playback_audio",
        title = "Gapless, Crossfade & Mixing",
        subtitle = "Skip silence, fade curve, auto play on next/previous & seek step",
        keywords = "gapless crossfade fade play pause skip interval silence queue previous replay restore auto play next",
        icon = MikaIcons.Equalizer,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "playback_audio"
    ),
    SettingsSearchItem(
        id = "session_focus",
        title = "Session & Audio Focus",
        subtitle = "Remember last position & simultaneous playback",
        keywords = "remember last position audio focus simultaneous other apps",
        icon = MikaIcons.MusicNote,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "session_focus"
    ),

    // Library
    SettingsSearchItem(
        id = "auto_scan_folders",
        title = "Auto-Scan & Folders",
        subtitle = "Startup scan, audio auto-scan, hierarchy & .nomedia",
        keywords = "auto scan startup audio hierarchy subfolder nomedia album artwork",
        icon = MikaIcons.Folder,
        category = SettingsCategory.LIBRARY,
        sectionKey = "auto_scan_folders"
    ),
    SettingsSearchItem(
        id = "indexing_filters",
        title = "Library Filters & Excluded Folders",
        subtitle = "Rescan, excluded folders, min duration & file size",
        keywords = "exclude folder rescan duration file size lyrics badges",
        icon = MikaIcons.Filter,
        category = SettingsCategory.LIBRARY,
        sectionKey = "indexing_filters"
    ),
    SettingsSearchItem(
        id = "extension_blacklist",
        title = "Extension Blacklist",
        subtitle = "Exclude specific audio extensions from library scans",
        keywords = "extension blacklist amr 3gp mid wma ogg filter ignore",
        icon = MikaIcons.FolderExclude,
        category = SettingsCategory.LIBRARY,
        sectionKey = "extension_blacklist"
    ),
    SettingsSearchItem(
        id = "hidden_songs",
        title = "Hidden Songs",
        subtitle = "View, restore or manage hidden audio tracks and videos",
        keywords = "hidden songs videos unhide private",
        icon = MikaIcons.EyeSlash,
        category = SettingsCategory.LIBRARY,
        sectionKey = "indexing_filters"
    ),
    SettingsSearchItem(
        id = "duplicate_detector",
        title = "Duplicate File Detector",
        subtitle = "Find and remove duplicate tracks",
        keywords = "duplicate file detector clean storage",
        icon = MikaIcons.Copy,
        category = SettingsCategory.LIBRARY,
        sectionKey = "duplicate_detector"
    ),

    // Video
    SettingsSearchItem(
        id = "video_scanning",
        title = "Auto-Scan Device Videos",
        subtitle = "Automatically detect videos & rescan library",
        keywords = "video scan auto detect refresh folder",
        icon = MikaIcons.VideoLinear,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_scanning"
    ),
    SettingsSearchItem(
        id = "include_videos_library",
        title = "Include Videos in Library",
        subtitle = "Show supported device videos inside the Library songs list",
        keywords = "videos include library songs list mp4 mkv",
        icon = MikaIcons.VideoLinear,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_scanning"
    ),
    SettingsSearchItem(
        id = "video_display",
        title = "Video Grid Layout",
        subtitle = "Toggle grid or list view on the Videos screen",
        keywords = "video grid list layout view thumbnails",
        icon = MikaIcons.VideoLinear,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_display"
    ),
    SettingsSearchItem(
        id = "video_playback",
        title = "Video Playback & Auto-Play Next",
        subtitle = "Remember playback position, auto-play next video & default speed",
        keywords = "video remember position resume auto play next video default speed",
        icon = MikaIcons.VideoPlay,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_playback"
    ),
    SettingsSearchItem(
        id = "video_touch_gestures",
        title = "Video Touch Gestures",
        subtitle = "Double tap to seek, skip duration, long press 2x speed & double tap to pause",
        keywords = "video touch gesture double tap seek skip duration long press 2x speed pause",
        icon = MikaIcons.TouchTap,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_touch_gestures"
    ),
    SettingsSearchItem(
        id = "video_swipe_gestures",
        title = "Video Swipe Gestures",
        subtitle = "Horizontal seek swipe, right volume swipe & left brightness swipe",
        keywords = "video swipe gesture horizontal seek right volume left brightness",
        icon = MikaIcons.SwapHorizontal,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_swipe_gestures"
    ),
    SettingsSearchItem(
        id = "video_other",
        title = "Picture-in-Picture & Screen Orientation",
        subtitle = "Enable pip after minimizing & force screen orientation",
        keywords = "pip picture in picture minimize orientation force video system landscape portrait rotate",
        icon = MikaIcons.PictureInPicture,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_other"
    ),

    // Storage
    SettingsSearchItem(
        id = "cache_breakdown",
        title = "Cache Breakdown",
        subtitle = "Artwork, video thumbnail, waveform, lyrics, YouTube, metadata & disk caches",
        keywords = "cache viewer breakdown size artwork video thumbnail waveform lyrics youtube metadata coil disk clear",
        icon = MikaIcons.Database,
        category = SettingsCategory.STORAGE,
        sectionKey = "cache_breakdown"
    ),
    SettingsSearchItem(
        id = "cache_history",
        title = "History",
        subtitle = "Clear playback history or recent search queries",
        keywords = "history search playback recently played clear",
        icon = MikaIcons.Cleaning,
        category = SettingsCategory.STORAGE,
        sectionKey = "cache_history"
    ),
    SettingsSearchItem(
        id = "trash_retention",
        title = "Auto-empty Trash after 30 days",
        subtitle = "Automatically remove trashed items older than 30 days",
        keywords = "trash auto empty purge delete 30 days retention",
        icon = MikaIcons.Trash,
        category = SettingsCategory.STORAGE,
        sectionKey = "trash_retention"
    ),

    // Advanced
    SettingsSearchItem(
        id = "reset_appearance",
        title = "Reset Layout & Appearance Only",
        subtitle = "Restore theme colors, typography, tabs & player layout",
        keywords = "reset layout appearance theme styling defaults",
        icon = MikaIcons.Brush,
        category = SettingsCategory.ADVANCED,
        sectionKey = "reset_options"
    ),
    SettingsSearchItem(
        id = "reset_data",
        title = "Reset All Settings",
        subtitle = "Restore all preferences to factory defaults",
        keywords = "reset default settings factory",
        icon = MikaIcons.Refresh,
        category = SettingsCategory.ADVANCED,
        sectionKey = "reset_options"
    ),
    SettingsSearchItem(
        id = "diagnostics_logs",
        title = "Diagnostics & Logs",
        subtitle = "View runtime breadcrumbs, crash trace & export logs",
        keywords = "diagnostics logs crash trace bug report breadcrumbs export",
        icon = MikaIcons.Advanced,
        category = SettingsCategory.ADVANCED,
        sectionKey = "diagnostics"
    ),
    SettingsSearchItem(
        id = "clear_all_app_data",
        title = "Clear All App Data",
        subtitle = "Wipe playlists, favorites, history, overrides & settings",
        keywords = "clear all data storage wipe reset",
        icon = MikaIcons.Trash,
        category = SettingsCategory.ADVANCED,
        sectionKey = "danger_zone"
    ),

    // Quick Actions
    SettingsSearchItem(
        id = "qa_mini_player",
        title = "Mini Player",
        subtitle = "Customize Mini Player, Micro Mini Player & dock layout",
        keywords = "mini player micro mini player compact orb dock pill artwork",
        icon = MikaIcons.MusicPlay,
        actionKey = "mini_player"
    ),
    SettingsSearchItem(
        id = "qa_full_player",
        title = "Player",
        subtitle = "Frequency bars, layout & effects",
        keywords = "full player vinyl turntable immersive artwork visualizer waveform blur glow parallax background widget",
        icon = MikaIcons.StyleTune,
        actionKey = "full_player"
    ),
    SettingsSearchItem(
        id = "qa_widget",
        title = "Widget",
        subtitle = "Home screen widget",
        keywords = "widget home screen style controls preview",
        icon = MikaIcons.HomeLinear,
        actionKey = "widget"
    ),
    SettingsSearchItem(
        id = "qa_player_bg",
        title = "Player Background",
        subtitle = "Mesh gradient, ambient lights, bokeh or photo",
        keywords = "player background mesh bokeh vignette custom photo",
        icon = MikaIcons.Palette,
        actionKey = "player_bg"
    ),
    SettingsSearchItem(
        id = "qa_backup",
        title = "Backup",
        subtitle = "Backup & restore",
        keywords = "backup restore export import location zip",
        icon = MikaIcons.BackupUpload,
        actionKey = "backup"
    ),
    SettingsSearchItem(
        id = "qa_stats",
        title = "Statistics",
        subtitle = "Listening stats, pulse, codec efficiency & leaderboards",
        keywords = "statistics stats analytics listening pulse 7 day streak codec efficiency leaderboard top tracks",
        icon = MikaIcons.Chart,
        actionKey = "stats"
    ),
    SettingsSearchItem(
        id = "app_subpage_header_style",
        title = "Subpage Header Style",
        subtitle = "Compact, banner, hero, layered or blur backdrop headers",
        keywords = "subpage header style album artist genre playlist banner hero layered blur backdrop",
        icon = MikaIcons.ArtworkImage,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "list_display"
    ),
    SettingsSearchItem(
        id = "app_track_tile_customization",
        title = "Track Tile Customization",
        subtitle = "Squared thumbnail, thumbnail size, tile height, swipe & artwork gestures",
        keywords = "track tile customization squared thumbnail size height swipe artwork gestures",
        icon = MikaIcons.TrackTile,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "track_tile_customization",
        collapsibleGroupKey = "track_tile_customization"
    ),
    SettingsSearchItem(
        id = "storage_enable_artwork_cache",
        title = "Enable Artwork Cache",
        subtitle = "Faster loading and improved performance using cached covers",
        keywords = "artwork cache enable cover image storage group album",
        icon = MikaIcons.GalleryCache,
        category = SettingsCategory.STORAGE,
        sectionKey = "artwork_cache"
    ),
    SettingsSearchItem(
        id = "storage_unique_artwork_hash",
        title = "Unique Artwork Hash",
        subtitle = "Deduplicate cached artworks by content hash",
        keywords = "unique artwork hash deduplicate cache cover image storage",
        icon = MikaIcons.GalleryCache,
        category = SettingsCategory.STORAGE,
        sectionKey = "artwork_cache"
    ),
    SettingsSearchItem(
        id = "qa_about",
        title = "About",
        subtitle = "Support, app info, share logs & version",
        keywords = "about developer sagor support email github share logs app info",
        icon = MikaIcons.InfoCircle,
        actionKey = "about"
    ),
    SettingsSearchItem(
        id = "youtube_settings",
        title = "YouTube",
        subtitle = "Quality, privacy & cache",
        keywords = "youtube video quality autoplay pip privacy watch history cache storage offline",
        icon = MikaIcons.Youtube,
        actionKey = "youtube"
    )
)

fun fuzzySearchSettings(
    query: String,
    entries: List<SettingsSearchItem>
): List<SettingsSearchItem> {
    val cleanQuery = query.trim().lowercase()
    if (cleanQuery.isEmpty()) return entries

    val tokens = cleanQuery.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return entries

    return entries.mapIndexedNotNull { index, entry ->
        val score = scoreSearchEntry(cleanQuery, tokens, entry)
        if (score > 0) ScoredSearchEntry(entry, score, index) else null
    }
        .sortedWith(compareByDescending<ScoredSearchEntry> { it.score }.thenBy { it.originalIndex })
        .map { it.entry }
}

private data class ScoredSearchEntry(
    val entry: SettingsSearchItem,
    val score: Int,
    val originalIndex: Int
)

private fun scoreSearchEntry(
    cleanQuery: String,
    tokens: List<String>,
    entry: SettingsSearchItem
): Int {
    val title = entry.title.lowercase()

    var score = 0
    when {
        title == cleanQuery -> score += 1200
        title.startsWith(cleanQuery) -> score += 850
        title.contains(cleanQuery) -> score += 620
    }

    val titleWords = title.split(Regex("[^a-z0-9.]+")).filter { it.isNotEmpty() }

    var matchedTokens = 0
    for (token in tokens) {
        val tokenScore = bestTokenScore(
            token = token,
            title = title,
            titleWords = titleWords
        )
        if (tokenScore > 0) {
            matchedTokens++
            score += tokenScore
        }
    }

    if (matchedTokens == tokens.size && tokens.size > 1) {
        score += 180
    }

    if (score == 0 && cleanQuery.length >= 3 && isSubsequence(cleanQuery, title)) {
        score = 95
    }

    val requiredTokens = if (tokens.size <= 1) 1 else (tokens.size + 1) / 2
    return if (matchedTokens >= requiredTokens || score >= 95) score else 0
}

private fun bestTokenScore(
    token: String,
    title: String,
    titleWords: List<String>
): Int {
    var best = 0
    if (titleWords.any { it == token }) best = maxOf(best, 160)
    if (titleWords.any { it.startsWith(token) }) best = maxOf(best, 120)
    if (title.contains(token)) best = maxOf(best, 95)

    if (best == 0 && token.length >= 3) {
        val maxEdits = if (token.length >= 6) 2 else 1
        var minDist = Int.MAX_VALUE
        for (word in titleWords) {
            if (kotlin.math.abs(word.length - token.length) > maxEdits) continue
            val dist = boundedLevenshtein(token, word, maxEdits)
            if (dist < minDist) minDist = dist
            if (minDist == 0) break
        }
        when (minDist) {
            1 -> best = 52
            2 -> best = 30
        }
        if (best == 0 && isSubsequence(token, title.replace(" ", ""))) {
            best = 24
        }
    }
    return best
}

private fun isSubsequence(needle: String, haystack: String): Boolean {
    if (needle.isEmpty()) return true
    var ni = 0
    for (ch in haystack) {
        if (ch == needle[ni]) {
            ni++
            if (ni == needle.length) return true
        }
    }
    return false
}

private fun boundedLevenshtein(a: String, b: String, maxDistance: Int): Int {
    val n = a.length
    val m = b.length
    if (kotlin.math.abs(n - m) > maxDistance) return maxDistance + 1
    var prev = IntArray(m + 1) { it }
    var curr = IntArray(m + 1)
    for (i in 1..n) {
        curr[0] = i
        var rowMin = curr[0]
        val ac = a[i - 1]
        for (j in 1..m) {
            val cost = if (ac == b[j - 1]) 0 else 1
            curr[j] = min(
                min(curr[j - 1] + 1, prev[j] + 1),
                prev[j - 1] + cost
            )
            if (curr[j] < rowMin) rowMin = curr[j]
        }
        if (rowMin > maxDistance) return maxDistance + 1
        val tmp = prev
        prev = curr
        curr = tmp
    }
    return prev[m]
}
