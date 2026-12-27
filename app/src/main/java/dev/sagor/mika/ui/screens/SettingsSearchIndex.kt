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
    LYRICS(
        title = "Lyrics",
        subtitle = "Simple line, normal & expanded styles",
        badgeLabel = "Lyrics"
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
    // Lyrics
    SettingsSearchItem(
        id = "lyrics_simple_line",
        title = "Simple line lyrics",
        subtitle = "Base style and animation toggles for player lyric line",
        keywords = "lyrics simple line animation glow shimmer sweep reveal bump tint soft edge",
        icon = MikaIcons.Lyrics,
        category = SettingsCategory.LYRICS,
        sectionKey = "lyrics_simple_line",
        testTag = "settings_search_lyrics_simple_line"
    ),
    SettingsSearchItem(
        id = "lyrics_normal_view",
        title = "Normal view lyrics",
        subtitle = "Base style and animation toggles for player lyrics panel",
        keywords = "lyrics normal view panel focal scale depth blur spring pop interlude dots seek glide",
        icon = MikaIcons.Lyrics,
        category = SettingsCategory.LYRICS,
        sectionKey = "lyrics_normal_view",
        testTag = "settings_search_lyrics_normal_view"
    ),
    SettingsSearchItem(
        id = "lyrics_expanded_view",
        title = "Expanded view lyrics",
        subtitle = "Base style and animation toggles for fullscreen lyrics",
        keywords = "lyrics expanded fullscreen view animation focal scale depth blur spring pop",
        icon = MikaIcons.Lyrics,
        category = SettingsCategory.LYRICS,
        sectionKey = "lyrics_expanded_view",
        testTag = "settings_search_lyrics_expanded_view"
    ),
    // App Wallpaper
    SettingsSearchItem(
        id = "app_background_wallpaper",
        title = "App Background & Wallpaper",
        subtitle = "Code-generated and Islamic patterns with blur and animation",
        keywords = "wallpaper background aurora orbs geometric mesh topographic prism sunburst marble isometric cubes spectrum orbits seigaiha peaks crystal currents vinyl islamic rub el hizb girih arabesque zellij kufic mashrabiya muqarnas crescent lotus rosette blur intensity animated motion speed",
        icon = MikaIcons.Brush,
        category = SettingsCategory.THEME,
        sectionKey = "app_wallpaper",
        testTag = "settings_search_app_wallpaper"
    ),
    SettingsSearchItem(
        id = "app_background_animated",
        title = "Animated Background",
        subtitle = "Toggle ambient wallpaper motion and animation speed",
        keywords = "animated background wallpaper motion drift glow speed",
        icon = MikaIcons.MagicPen,
        category = SettingsCategory.THEME,
        sectionKey = "app_wallpaper",
        testTag = "settings_search_app_wallpaper_animated"
    ),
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
        id = "gradient_style",
        title = "Gradient Style",
        subtitle = "Linear & aurora surface styles",
        keywords = "gradient surface player mini full card linear aurora",
        icon = MikaIcons.Palette,
        category = SettingsCategory.THEME,
        sectionKey = "gradients"
    ),
    SettingsSearchItem(
        id = "gradient_mini_player",
        title = "Gradient on Mini-Player",
        subtitle = "Apply gradient styling to the Mini-Player",
        keywords = "gradient mini player",
        icon = MikaIcons.Palette,
        category = SettingsCategory.THEME,
        sectionKey = "gradients"
    ),
    SettingsSearchItem(
        id = "gradient_full_player",
        title = "Gradient on Full-Screen Player",
        subtitle = "Apply gradient styling to the Full-Screen Player",
        keywords = "gradient full screen player",
        icon = MikaIcons.Palette,
        category = SettingsCategory.THEME,
        sectionKey = "gradients"
    ),
    SettingsSearchItem(
        id = "gradient_library_cards",
        title = "Gradient on Library Cards",
        subtitle = "Apply gradient styling to Library cards",
        keywords = "gradient library cards",
        icon = MikaIcons.Palette,
        category = SettingsCategory.THEME,
        sectionKey = "gradients"
    ),
    SettingsSearchItem(
        id = "auto_coloring",
        title = "Auto Coloring",
        subtitle = "Derive harmonic player shades from track artwork",
        keywords = "auto coloring palette artwork tint",
        icon = MikaIcons.Palette,
        category = SettingsCategory.THEME,
        sectionKey = "color_extras"
    ),
    SettingsSearchItem(
        id = "apply_color_app",
        title = "Apply Theme Color to App",
        subtitle = "Tint navigation bars, buttons, and cards across screens",
        keywords = "apply theme color app",
        icon = MikaIcons.Brush,
        category = SettingsCategory.THEME,
        sectionKey = "color_extras"
    ),
    SettingsSearchItem(
        id = "apply_color_player",
        title = "Apply Theme Color to Player",
        subtitle = "Tint Full Player, Mini-Player, and artwork glow",
        keywords = "apply theme color player",
        icon = MikaIcons.Disc,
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
    SettingsSearchItem(
        id = "force_miniplayer_colors",
        title = "Force miniplayer to follow track colors",
        subtitle = "Overrides Auto Coloring, Wallpaper & Default Color",
        keywords = "force miniplayer track colors",
        icon = MikaIcons.Disc,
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
        id = "default_light_color",
        title = "Default Color",
        subtitle = "Base color used in Light Mode",
        keywords = "default light color picker",
        icon = MikaIcons.Sun,
        category = SettingsCategory.THEME,
        sectionKey = "color_extras"
    ),
    SettingsSearchItem(
        id = "default_dark_color",
        title = "Default Color (Dark)",
        subtitle = "Base color used in Dark Mode",
        keywords = "default dark color picker",
        icon = MikaIcons.Moon,
        category = SettingsCategory.THEME,
        sectionKey = "color_extras"
    ),

    // Appearance
    SettingsSearchItem(
        id = "party_mode",
        title = "Enable Party Mode",
        subtitle = "Apply fancy edge breathing effect (Player settings)",
        keywords = "party mode edge breathing glow effect player",
        icon = MikaIcons.MagicPen,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "party_mode_and_resume_ui"
    ),
    SettingsSearchItem(
        id = "party_mode_edge_colors",
        title = "Edge Colors Switching",
        subtitle = "Cycle vibrant colors along screen edges during Party Mode",
        keywords = "party mode edge colors switching rainbow player",
        icon = MikaIcons.Palette,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "party_mode_and_resume_ui"
    ),
    SettingsSearchItem(
        id = "resume_ui",
        title = "Resume button",
        subtitle = "shows the resume button & highlights the last played item in pages like albums & playlists",
        keywords = "resume ui last played album playlist highlight button",
        icon = MikaIcons.PlayBold,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "party_mode_and_resume_ui"
    ),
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
        title = "General App Font",
        subtitle = "Choose font family used across menus, lists and body text",
        keywords = "general font style typography",
        icon = MikaIcons.Lyrics,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "typography_sizing"
    ),
    SettingsSearchItem(
        id = "heading_font",
        title = "App Heading Font",
        subtitle = "Choose font family used for screen titles and headings",
        keywords = "heading font style typography",
        icon = MikaIcons.Lyrics,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "typography_sizing"
    ),
    SettingsSearchItem(
        id = "font_scale",
        title = "Font Size",
        subtitle = "Scale song titles, menus and labels globally",
        keywords = "font scale text size compact large small",
        icon = MikaIcons.Lyrics,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "typography_sizing"
    ),
    SettingsSearchItem(
        id = "app_icon_scale",
        title = "App Icon Size",
        subtitle = "Scale navigation and button icon size across the app",
        keywords = "app icon size scale",
        icon = MikaIcons.MagicPen,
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
        id = "show_actual_artwork_lists",
        title = "Display Actual Artwork in Lists",
        subtitle = "Show embedded track covers instead of album-grouped artwork",
        keywords = "actual artwork lists",
        icon = MikaIcons.MusicNote,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "list_display"
    ),
    SettingsSearchItem(
        id = "show_like_button_list",
        title = "Show Like Button in Music Lists",
        subtitle = "Quickly favorite tracks directly from song rows",
        keywords = "like button favorite music lists",
        icon = MikaIcons.HeartLinear,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "list_display"
    ),
    SettingsSearchItem(
        id = "actual_artwork_ratio",
        title = "Show Actual Artwork Proportions",
        subtitle = "Preserve natural cover aspect ratio instead of forcing square",
        keywords = "actual artwork proportions ratio",
        icon = MikaIcons.ArtworkImage,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "list_display"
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
        id = "force_squared_track_thumbnail",
        title = "Force Squared Track Thumbnail",
        subtitle = "Force 1:1 square thumbnails in track rows",
        keywords = "squared track thumbnail",
        icon = MikaIcons.Crop,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "track_tile_customization",
        collapsibleGroupKey = "track_tile_customization"
    ),
    SettingsSearchItem(
        id = "track_thumbnail_size",
        title = "Size of Track Thumbnail",
        subtitle = "Adjust track row artwork size in dp",
        keywords = "size track thumbnail",
        icon = MikaIcons.MaximizeSquare,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "track_tile_customization",
        collapsibleGroupKey = "track_tile_customization"
    ),
    SettingsSearchItem(
        id = "track_tile_height",
        title = "Height of Track Tile",
        subtitle = "Adjust height of each song row in dp",
        keywords = "height track tile",
        icon = MikaIcons.VerticalResize,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "track_tile_customization",
        collapsibleGroupKey = "track_tile_customization"
    ),
    SettingsSearchItem(
        id = "show_home_greeting",
        title = "Show Time-Based Greeting",
        subtitle = "Display Morning, Afternoon, Evening & Night greeting on Home",
        keywords = "home greeting time based",
        icon = MikaIcons.HomeLinear,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "home_customization"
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
        id = "show_statistics_header",
        title = "Show Statistics in App Header",
        subtitle = "Add a Statistics shortcut button to the Home and Library top bars",
        keywords = "statistics app header",
        icon = MikaIcons.Chart,
        category = SettingsCategory.APPEARANCE,
        sectionKey = "statistics_layout"
    ),
    SettingsSearchItem(
        id = "statistics_layout",
        title = "Statistics Layout & Cards",
        subtitle = "Show, hide or reorder Statistics cards",
        keywords = "statistics stats layout hide reorder visibility cards analytics",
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
        title = "Show Controls on Lock Screen",
        subtitle = "Display playback controls when your device is locked",
        keywords = "notification lock screen controls privacy visibility",
        icon = MikaIcons.NotificationCard,
        category = SettingsCategory.NOTIFICATION,
        sectionKey = "notification_visibility"
    ),
    SettingsSearchItem(
        id = "notification_artwork",
        title = "Show Artwork in Notification",
        subtitle = "Include track album cover inside the media notification shade",
        keywords = "notification artwork cover image",
        icon = MikaIcons.NotificationCard,
        category = SettingsCategory.NOTIFICATION,
        sectionKey = "notification_visibility"
    ),
    SettingsSearchItem(
        id = "notification_controls",
        title = "Notification buttons (Reorderable)",
        subtitle = "Customize order & active media notification action buttons",
        keywords = "notification buttons reorderable",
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
        id = "swipe_open_drawer",
        title = "Swipe Screen Edge to Open Drawer",
        subtitle = "Disable if edge swipes conflict with song row swipe gestures",
        keywords = "swipe edge open drawer",
        icon = MikaIcons.SwapHorizontal,
        category = SettingsCategory.GESTURES,
        sectionKey = "track_swipe"
    ),
    SettingsSearchItem(
        id = "track_swipe",
        title = "Track Swipe Actions",
        subtitle = "Swipe song rows left or right to queue, favorite, tag, or share",
        keywords = "track swipe left right",
        icon = MikaIcons.SwapHorizontal,
        category = SettingsCategory.GESTURES,
        sectionKey = "track_swipe"
    ),
    SettingsSearchItem(
        id = "queue_swipe",
        title = "Queue Swipe Gestures",
        subtitle = "Separate left & right swipe actions inside Play Queue",
        keywords = "queue swipe left right",
        icon = MikaIcons.SwapHorizontal,
        category = SettingsCategory.GESTURES,
        sectionKey = "queue_swipe"
    ),

    // Navigation
    SettingsSearchItem(
        id = "bottom_nav",
        title = "Enable Bottom Navigation Bar",
        subtitle = "Toggle bottom bar, destinations vs library tabs & dock style",
        keywords = "bottom navigation bar",
        icon = MikaIcons.Category,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "bottom_nav"
    ),
    SettingsSearchItem(
        id = "enable_pip_modes",
        title = "Enable Picture-in-Picture",
        subtitle = "Choose Video, Lyrics & Artwork Picture-in-Picture modes",
        keywords = "picture in picture pip",
        icon = MikaIcons.PictureInPicture,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "bottom_nav"
    ),
    SettingsSearchItem(
        id = "library_fab_action",
        title = "Floating Action Button",
        subtitle = "Quick Play, Shuffle, Play Next, Play Last or Search button in Library",
        keywords = "floating action button fab",
        icon = MikaIcons.PlayBold,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "bottom_nav"
    ),
    SettingsSearchItem(
        id = "bottom_nav_style",
        title = "Navigation Bar Style",
        subtitle = "Capsule dock, floating pill, classic bar or minimal line",
        keywords = "navigation bar style",
        icon = MikaIcons.Category,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "bottom_nav"
    ),
    SettingsSearchItem(
        id = "bottom_destinations_list",
        title = "Bottom Destinations Order",
        subtitle = "Show, hide, or reorder bottom bar destinations",
        keywords = "bottom destinations order hide reorder",
        icon = MikaIcons.Category,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "bottom_destinations",
        collapsibleGroupKey = "bottom_destinations"
    ),
    SettingsSearchItem(
        id = "hide_top_library_tabs",
        title = "Navigation Tabs Mode",
        subtitle = "Switch between App Destinations and Library Tabs",
        keywords = "navigation tabs mode hide top library tabs app destinations",
        icon = MikaIcons.Category,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "bottom_nav"
    ),
    SettingsSearchItem(
        id = "visible_tabs",
        title = "Visible Library Tabs & Order",
        subtitle = "Show, hide or reorder Library tabs",
        keywords = "visible tabs order",
        icon = MikaIcons.Category,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "visible_tabs",
        collapsibleGroupKey = "visible_tabs_list"
    ),
    SettingsSearchItem(
        id = "default_startup_tab",
        title = "Default Startup Tab",
        subtitle = "Choose which Library tab opens on launch",
        keywords = "default startup tab",
        icon = MikaIcons.Category,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "visible_tabs"
    ),
    SettingsSearchItem(
        id = "tab_tap_action",
        title = "Tab Tap Action",
        subtitle = "Configure tap action on Library tabs",
        keywords = "tab tap action",
        icon = MikaIcons.Category,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "tab_actions"
    ),
    SettingsSearchItem(
        id = "tab_long_press_action",
        title = "Tab Long-Press Action",
        subtitle = "Configure long-press action on Library tabs",
        keywords = "tab long press action",
        icon = MikaIcons.Category,
        category = SettingsCategory.NAVIGATION,
        sectionKey = "tab_actions"
    ),

    // Audio
    SettingsSearchItem(
        id = "background_playback",
        title = "Background & Playback",
        subtitle = "Kill player on dismiss, notification tap, dismissible miniplayer & idle auto-kill",
        keywords = "background playback",
        icon = MikaIcons.Clock,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "background_playback"
    ),
    SettingsSearchItem(
        id = "kill_player_dismiss",
        title = "Kill player after dismissing app",
        subtitle = "Always, If not playing or Never when swiping from recents",
        keywords = "kill player dismiss",
        icon = MikaIcons.Stop,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "background_playback"
    ),
    SettingsSearchItem(
        id = "notification_tap",
        title = "On Notification Tap",
        subtitle = "Open App, Open Full Player or Open Queue",
        keywords = "notification tap",
        icon = MikaIcons.NotificationCard,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "background_playback"
    ),
    SettingsSearchItem(
        id = "dismissible_miniplayer",
        title = "Dismissible Miniplayer",
        subtitle = "Swipe down on Miniplayer to dismiss UI and stop playback",
        keywords = "dismissible miniplayer",
        icon = MikaIcons.MiniplayerDismiss,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "background_playback"
    ),
    SettingsSearchItem(
        id = "auto_play_on_next_previous",
        title = "Auto Play on Next/Previous",
        subtitle = "Start playing automatically when skipping tracks",
        keywords = "auto play next previous",
        icon = MikaIcons.PlayNext,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "background_playback"
    ),
    SettingsSearchItem(
        id = "auto_kill_idle",
        title = "Auto-kill when idle",
        subtitle = "Stop service and close app after inactivity when paused",
        keywords = "auto kill idle",
        icon = MikaIcons.Clock,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "background_playback"
    ),
    SettingsSearchItem(
        id = "skip_silence",
        title = "Skip Silence",
        subtitle = "Automatically skip silent gaps inside audio tracks",
        keywords = "skip silence",
        icon = MikaIcons.NextBold,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "playback_audio"
    ),
    SettingsSearchItem(
        id = "gapless_playback",
        title = "Gapless Playback",
        subtitle = "Seamless transitions between consecutive tracks",
        keywords = "gapless playback",
        icon = MikaIcons.Disc,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "playback_audio"
    ),
    SettingsSearchItem(
        id = "crossfade_enabled",
        title = "Enable Crossfade Effect",
        subtitle = "Smoothly blend between ending and incoming tracks",
        keywords = "crossfade effect",
        icon = MikaIcons.PlaylistAdd,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "playback_audio"
    ),
    SettingsSearchItem(
        id = "play_pause_fade",
        title = "Enable Fade Effect on Play/Pause",
        subtitle = "Smoothly ramp volume on play and pause",
        keywords = "fade effect play pause",
        icon = MikaIcons.PauseBold,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "playback_audio"
    ),
    SettingsSearchItem(
        id = "jump_first_after_queue",
        title = "Jump to first track after finishing queue",
        subtitle = "Loop back to start when queue ends",
        keywords = "jump first track queue",
        icon = MikaIcons.Repeat,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "playback_audio"
    ),
    SettingsSearchItem(
        id = "previous_button_replays",
        title = "Previous button replays",
        subtitle = "Restart current track instead of skipping back after seek threshold",
        keywords = "previous button replays",
        icon = MikaIcons.Replay,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "playback_audio"
    ),
    SettingsSearchItem(
        id = "seek_duration_sec",
        title = "Seek Duration (Seconds)",
        subtitle = "Tap current time to rewind or total time to fast-forward",
        keywords = "seek duration seconds",
        icon = MikaIcons.Forward,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "playback_audio"
    ),
    SettingsSearchItem(
        id = "restore_min_duration",
        title = "Minimum track duration to restore last played position",
        subtitle = "Only remember position for longer tracks or podcasts",
        keywords = "minimum track duration restore position",
        icon = MikaIcons.Restore,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "playback_audio"
    ),
    SettingsSearchItem(
        id = "remember_last_position",
        title = "Remember Last Position",
        subtitle = "Resume playback from your last timestamp on relaunch",
        keywords = "remember last position",
        icon = MikaIcons.Restore,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "session_focus"
    ),
    SettingsSearchItem(
        id = "simultaneous_playback",
        title = "Play Alongside Other Apps",
        subtitle = "Continue playing even when another player app starts audio",
        keywords = "play alongside other apps audio focus simultaneous",
        icon = MikaIcons.MusicNote,
        category = SettingsCategory.PLAYBACK,
        sectionKey = "session_focus"
    ),

    // Library
    SettingsSearchItem(
        id = "auto_scan_startup",
        title = "Auto-Scan on Startup",
        subtitle = "Automatically refresh library when app launches",
        keywords = "auto scan startup",
        icon = MikaIcons.Folder,
        category = SettingsCategory.LIBRARY,
        sectionKey = "auto_scan_folders"
    ),
    SettingsSearchItem(
        id = "auto_scan_audio",
        title = "Auto-Scan Device Audio",
        subtitle = "Automatically scan and update music from storage",
        keywords = "auto scan device audio",
        icon = MikaIcons.Folder,
        category = SettingsCategory.LIBRARY,
        sectionKey = "auto_scan_folders"
    ),
    SettingsSearchItem(
        id = "obey_nomedia",
        title = "Obey .nomedia Files",
        subtitle = "Skip directories containing a .nomedia marker",
        keywords = "obey nomedia",
        icon = MikaIcons.FolderExclude,
        category = SettingsCategory.LIBRARY,
        sectionKey = "auto_scan_folders"
    ),
    SettingsSearchItem(
        id = "group_artwork_album",
        title = "Group Artwork by Album",
        subtitle = "Reuse album cover when individual track art is missing",
        keywords = "group artwork album",
        icon = MikaIcons.Palette,
        category = SettingsCategory.LIBRARY,
        sectionKey = "auto_scan_folders"
    ),
    SettingsSearchItem(
        id = "enable_folders_hierarchy",
        title = "Enable Folders Hierarchy",
        subtitle = "Browse audio folders nested by directory tree",
        keywords = "folders hierarchy",
        icon = MikaIcons.Hierarchy,
        category = SettingsCategory.LIBRARY,
        sectionKey = "auto_scan_folders"
    ),
    SettingsSearchItem(
        id = "rescan_local_music",
        title = "Rescan Local Music",
        subtitle = "Scan device storage for new or modified audio files",
        keywords = "rescan local music",
        icon = MikaIcons.Refresh,
        category = SettingsCategory.LIBRARY,
        sectionKey = "indexing_filters"
    ),
    SettingsSearchItem(
        id = "excluded_folders",
        title = "Excluded Folders",
        subtitle = "Choose folders to exclude from library indexing",
        keywords = "excluded folders",
        icon = MikaIcons.FolderExclude,
        category = SettingsCategory.LIBRARY,
        sectionKey = "indexing_filters"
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
        id = "extension_blacklist",
        title = "Extension Blacklist",
        subtitle = "Exclude specific audio extensions from library scans",
        keywords = "extension blacklist amr 3gp mid wma ogg filter ignore",
        icon = MikaIcons.FolderExclude,
        category = SettingsCategory.LIBRARY,
        sectionKey = "extension_blacklist"
    ),
    SettingsSearchItem(
        id = "min_track_duration",
        title = "Minimum Track Duration",
        subtitle = "Ignore short audio clips below threshold",
        keywords = "minimum track duration",
        icon = MikaIcons.Clock,
        category = SettingsCategory.LIBRARY,
        sectionKey = "indexing_filters"
    ),
    SettingsSearchItem(
        id = "min_file_size",
        title = "Minimum File Size",
        subtitle = "Ignore small audio files below threshold",
        keywords = "minimum file size",
        icon = MikaIcons.AudioFile,
        category = SettingsCategory.LIBRARY,
        sectionKey = "indexing_filters"
    ),
    SettingsSearchItem(
        id = "show_lyrics_badges",
        title = "Show Lyrics Badges in Lists",
        subtitle = "Display synced lyrics badge on tracks in lists",
        keywords = "show lyrics badges",
        icon = MikaIcons.Lyrics,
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
        subtitle = "Automatically detect videos stored on device",
        keywords = "video scan auto detect",
        icon = MikaIcons.VideoLinear,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_scanning"
    ),
    SettingsSearchItem(
        id = "include_videos_library",
        title = "Include Videos in Library",
        subtitle = "Show supported device videos inside the Library songs list",
        keywords = "videos include library",
        icon = MikaIcons.VideoLinear,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_scanning"
    ),
    SettingsSearchItem(
        id = "rescan_videos",
        title = "Rescan Device Videos",
        subtitle = "Scan device storage for video files",
        keywords = "rescan device videos",
        icon = MikaIcons.VideoLinear,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_scanning"
    ),
    SettingsSearchItem(
        id = "video_display",
        title = "Video Grid Layout",
        subtitle = "Toggle grid or list view on the Videos screen",
        keywords = "video grid layout",
        icon = MikaIcons.VideoLinear,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_display"
    ),
    SettingsSearchItem(
        id = "video_remember_position",
        title = "Remember playback position",
        subtitle = "Resume videos from last watched timestamp",
        keywords = "remember playback position video",
        icon = MikaIcons.Restore,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_playback"
    ),
    SettingsSearchItem(
        id = "video_playback",
        title = "Video Playback & Auto-Play Next",
        subtitle = "Auto-play next video & playback options",
        keywords = "video auto play next",
        icon = MikaIcons.VideoPlay,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_playback"
    ),
    SettingsSearchItem(
        id = "video_default_speed",
        title = "Default Playback Speed",
        subtitle = "Choose default playback speed for videos",
        keywords = "default playback speed video",
        icon = MikaIcons.Speedometer,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_playback"
    ),
    SettingsSearchItem(
        id = "video_touch_gestures",
        title = "Video Touch Gestures",
        subtitle = "Double tap to seek, skip duration, long press 2x speed & double tap to pause",
        keywords = "video touch gestures",
        icon = MikaIcons.TouchTap,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_touch_gestures"
    ),
    SettingsSearchItem(
        id = "video_double_tap_seek",
        title = "Double tap to seek",
        subtitle = "Double tap left or right side of video to seek",
        keywords = "double tap seek",
        icon = MikaIcons.TouchTap,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_touch_gestures"
    ),
    SettingsSearchItem(
        id = "video_skip_duration",
        title = "Skip duration",
        subtitle = "Seconds skipped on double tap in video player",
        keywords = "skip duration",
        icon = MikaIcons.Forward,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_touch_gestures"
    ),
    SettingsSearchItem(
        id = "video_long_press_2x",
        title = "Long press for 2x speed",
        subtitle = "Hold anywhere on video to play at 2x speed",
        keywords = "long press 2x speed",
        icon = MikaIcons.Speedometer,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_touch_gestures"
    ),
    SettingsSearchItem(
        id = "video_double_tap_pause",
        title = "Double tap to pause",
        subtitle = "Double tap center of video to toggle play/pause",
        keywords = "double tap pause",
        icon = MikaIcons.PauseBold,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_touch_gestures"
    ),
    SettingsSearchItem(
        id = "video_swipe_gestures",
        title = "Video Swipe Gestures",
        subtitle = "Horizontal seek, volume & brightness swipe gestures",
        keywords = "video swipe gestures",
        icon = MikaIcons.SwapHorizontal,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_swipe_gestures"
    ),
    SettingsSearchItem(
        id = "video_horizontal_swipe_seek",
        title = "Horizontal swipe to seek",
        subtitle = "Swipe horizontally across video to scrub timeline",
        keywords = "horizontal swipe seek",
        icon = MikaIcons.SwapHorizontal,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_swipe_gestures"
    ),
    SettingsSearchItem(
        id = "video_right_swipe_volume",
        title = "Right side swipe for volume",
        subtitle = "Swipe vertically on right side to adjust volume",
        keywords = "right side swipe volume",
        icon = MikaIcons.VolumeHigh,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_swipe_gestures"
    ),
    SettingsSearchItem(
        id = "video_left_swipe_brightness",
        title = "Left side swipe for brightness",
        subtitle = "Swipe vertically on left side to adjust screen brightness",
        keywords = "left side swipe brightness",
        icon = MikaIcons.Sun,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_swipe_gestures"
    ),
    SettingsSearchItem(
        id = "video_other",
        title = "Picture-in-Picture & Screen Orientation",
        subtitle = "Enable pip after minimizing & force screen orientation",
        keywords = "pip picture in picture orientation",
        icon = MikaIcons.PictureInPicture,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_other"
    ),
    SettingsSearchItem(
        id = "video_pip_minimize",
        title = "Enable pip after minimizing",
        subtitle = "Automatically enter Picture-in-Picture when leaving fullscreen video",
        keywords = "pip minimizing",
        icon = MikaIcons.PictureInPicture,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_other"
    ),
    SettingsSearchItem(
        id = "video_force_orientation",
        title = "Force screen orientation",
        subtitle = "Video, System, Landscape or Portrait orientation mode",
        keywords = "force screen orientation",
        icon = MikaIcons.RotateScreen,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_other"
    ),
    SettingsSearchItem(
        id = "auto_rotate_video",
        title = "Auto-Rotate Fullscreen Video",
        subtitle = "Automatically match video aspect ratio",
        keywords = "auto rotate fullscreen video",
        icon = MikaIcons.RotateScreen,
        category = SettingsCategory.VIDEO,
        sectionKey = "video_other"
    ),

    // Storage
    SettingsSearchItem(
        id = "storage_enable_artwork_cache",
        title = "Enable Artwork Cache",
        subtitle = "Faster loading and improved performance using cached covers",
        keywords = "artwork cache enable cover image storage",
        icon = MikaIcons.GalleryCache,
        category = SettingsCategory.STORAGE,
        sectionKey = "artwork_cache"
    ),
    SettingsSearchItem(
        id = "storage_group_artworks_album",
        title = "Group Artworks by Album",
        subtitle = "Requires clearing image cache and re indexing",
        keywords = "group artworks album cache",
        icon = MikaIcons.Hierarchy,
        category = SettingsCategory.STORAGE,
        sectionKey = "artwork_cache"
    ),
    SettingsSearchItem(
        id = "storage_unique_artwork_hash",
        title = "Unique Artwork Hash",
        subtitle = "Deduplicate cached artworks by content hash",
        keywords = "unique artwork hash",
        icon = MikaIcons.GalleryCache,
        category = SettingsCategory.STORAGE,
        sectionKey = "artwork_cache"
    ),
    SettingsSearchItem(
        id = "cache_breakdown",
        title = "Cache Breakdown",
        subtitle = "Artwork, video thumbnail, waveform, lyrics, metadata & disk caches",
        keywords = "cache viewer breakdown",
        icon = MikaIcons.Database,
        category = SettingsCategory.STORAGE,
        sectionKey = "cache_breakdown"
    ),
    SettingsSearchItem(
        id = "clear_playback_history",
        title = "Clear Playback History",
        subtitle = "Reset recently played and play counts",
        keywords = "clear playback history",
        icon = MikaIcons.Trash,
        category = SettingsCategory.STORAGE,
        sectionKey = "cache_history"
    ),
    SettingsSearchItem(
        id = "clear_search_history",
        title = "Clear Search History",
        subtitle = "Remove saved recent search queries",
        keywords = "clear search history",
        icon = MikaIcons.Trash,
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
        id = "export_diagnostic_report",
        title = "Export Diagnostic Report",
        subtitle = "Share runtime breadcrumbs and system telemetry",
        keywords = "export diagnostic report",
        icon = MikaIcons.Share,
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
        id = "qa_about",
        title = "About",
        subtitle = "Support, app info, share logs & version",
        keywords = "about developer sagor support email github share logs app info",
        icon = MikaIcons.InfoCircle,
        actionKey = "about"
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
    val compactTitle = title.replace(Regex("[^a-z0-9]"), "")
    val titleWords = title.split(Regex("[^a-z0-9.]+")).filter { it.isNotEmpty() }

    var score = 0
    when {
        title == cleanQuery -> score += 1200
        title.startsWith(cleanQuery) -> score += 850
        title.contains(cleanQuery) -> score += 620
    }

    var matchedTokens = 0
    for (token in tokens) {
        val tokenScore = bestTokenScore(
            token = token,
            compactTitle = compactTitle,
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

    // Require every token to match cleanly (or full phrase match) so unrelated items never leak in
    val allTokensMatched = matchedTokens == tokens.size
    return if (allTokensMatched || score >= 620) score else 0
}

private fun bestTokenScore(
    token: String,
    compactTitle: String,
    titleWords: List<String>
): Int {
    var best = 0
    if (titleWords.any { it == token }) best = maxOf(best, 160)
    if (titleWords.any { it.startsWith(token) }) best = maxOf(best, 120)
    if (token.length >= 3 && titleWords.any { it.contains(token) }) best = maxOf(best, 95)
    if (token.length >= 5 && compactTitle.contains(token)) best = maxOf(best, 80)

    if (best == 0 && token.length >= 4) {
        val maxEdits = if (token.length >= 7) 2 else 1
        var minDist = Int.MAX_VALUE
        for (word in titleWords) {
            if (word.length < 3) continue
            if (kotlin.math.abs(word.length - token.length) > maxEdits) continue
            val dist = boundedLevenshtein(token, word, maxEdits)
            if (dist < minDist) minDist = dist
            if (minDist == 0) break
        }
        if (minDist <= maxEdits) {
            when (minDist) {
                1 -> best = 52
                2 -> best = 30
            }
        }
    }
    return best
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
