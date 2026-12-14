package dev.sagor.mika.ui.screens.settings

import com.example.BuildConfig
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.CacheBreakdown
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.SettingsCategory
import dev.sagor.mika.util.Formatters

internal data class SettingsHubRegistry(
    val mainGroup: List<SettingsHubEntry>,
    val systemGroup: List<SettingsHubEntry>
)

internal fun buildSettingsHubRegistry(
    settings: AppSettings,
    cacheSizeBytes: Long,
    cacheBreakdown: CacheBreakdown,
    isCacheLoading: Boolean
): SettingsHubRegistry {
    val totalCacheBytes = maxOf(cacheSizeBytes, cacheBreakdown.totalBytes)
    val miniPlayerSubtitle = if (settings.miniPlayerConfig.enableMicroMiniPlayer) {
        "Micro: ${settings.miniPlayerConfig.microStyle.label}"
    } else {
        settings.miniPlayerConfig.style.label
    }
    val formattedCacheSize = if (totalCacheBytes <= 0L) "0 B" else Formatters.formatFileSize(totalCacheBytes)
    val storageSubtitle = if (isCacheLoading && totalCacheBytes == 0L) {
        "Cache & history · Calculating…"
    } else {
        "Cache & history · $formattedCacheSize"
    }

    val mainGroup = listOf(
        SettingsHubEntry(
            id = "theme",
            group = SettingsHubGroup.MAIN,
            icon = MikaIcons.Palette,
            title = "Theme",
            subtitle = "Mode, colors & gradients",
            category = SettingsCategory.THEME,
            testTag = "settings_cat_theme"
        ),
        SettingsHubEntry(
            id = "appearance",
            group = SettingsHubGroup.MAIN,
            icon = MikaIcons.Brush,
            title = "Appearance",
            subtitle = "Icons, typography, tiles & layouts",
            category = SettingsCategory.APPEARANCE,
            testTag = "settings_cat_appearance"
        ),
        SettingsHubEntry(
            id = "navigation",
            group = SettingsHubGroup.MAIN,
            icon = MikaIcons.Category,
            title = "Navigation",
            subtitle = "Bottom bar, visible tabs & tap actions",
            category = SettingsCategory.NAVIGATION,
            testTag = "settings_cat_navigation"
        ),
        SettingsHubEntry(
            id = "player",
            group = SettingsHubGroup.MAIN,
            icon = MikaIcons.StyleTune,
            title = "Player",
            subtitle = "Frequency bars, layout & effects",
            actionKey = "full_player",
            testTag = "settings_hub_player"
        ),
        SettingsHubEntry(
            id = "mini_player",
            group = SettingsHubGroup.MAIN,
            icon = MikaIcons.MusicPlay,
            title = "Mini Player",
            subtitle = miniPlayerSubtitle,
            actionKey = "mini_player",
            testTag = "settings_hub_mini_player"
        ),
        SettingsHubEntry(
            id = "notification",
            group = SettingsHubGroup.MAIN,
            icon = MikaIcons.NotificationBell,
            title = "Notification",
            subtitle = "Style & controls",
            category = SettingsCategory.NOTIFICATION,
            testTag = "settings_cat_notification"
        ),
        SettingsHubEntry(
            id = "gestures",
            group = SettingsHubGroup.MAIN,
            icon = MikaIcons.SwapHorizontal,
            title = "Gestures",
            subtitle = "Artwork, track & queue swipes",
            category = SettingsCategory.GESTURES,
            testTag = "settings_cat_gestures"
        ),
        SettingsHubEntry(
            id = "audio",
            group = SettingsHubGroup.MAIN,
            icon = MikaIcons.Equalizer,
            title = "Audio",
            subtitle = "Gapless, crossfade, mixing & skip step",
            category = SettingsCategory.PLAYBACK,
            testTag = "settings_cat_playback"
        ),
        SettingsHubEntry(
            id = "video",
            group = SettingsHubGroup.MAIN,
            icon = MikaIcons.VideoLinear,
            title = "Video",
            subtitle = "Scanning, layout, speed & rotation",
            category = SettingsCategory.VIDEO,
            testTag = "settings_cat_video"
        ),
        SettingsHubEntry(
            id = "youtube",
            group = SettingsHubGroup.MAIN,
            icon = MikaIcons.Youtube,
            title = "YouTube",
            subtitle = "Quality, privacy & cache",
            actionKey = "youtube",
            testTag = "settings_hub_youtube"
        ),
        SettingsHubEntry(
            id = "library",
            group = SettingsHubGroup.MAIN,
            icon = MikaIcons.Folder,
            title = "Library",
            subtitle = "Rescan, folders, blacklist & duplicates",
            category = SettingsCategory.LIBRARY,
            testTag = "settings_cat_library"
        )
    )

    val systemGroup = listOf(
        SettingsHubEntry(
            id = "widget",
            group = SettingsHubGroup.SYSTEM,
            icon = MikaIcons.HomeLinear,
            title = "Widget",
            subtitle = "Home screen widget",
            actionKey = "widget",
            testTag = "settings_hub_widget"
        ),
        SettingsHubEntry(
            id = "storage",
            group = SettingsHubGroup.SYSTEM,
            icon = MikaIcons.Cleaning,
            title = "Storage",
            subtitle = storageSubtitle,
            category = SettingsCategory.STORAGE,
            testTag = "settings_cat_storage"
        ),
        SettingsHubEntry(
            id = "backup",
            group = SettingsHubGroup.SYSTEM,
            icon = MikaIcons.BackupUpload,
            title = "Backup",
            subtitle = "Backup & restore",
            actionKey = "backup",
            testTag = "settings_hub_backup"
        ),
        SettingsHubEntry(
            id = "statistics",
            group = SettingsHubGroup.SYSTEM,
            icon = MikaIcons.Chart,
            title = "Statistics",
            subtitle = "Your listening numbers",
            actionKey = "stats",
            testTag = "settings_hub_stats"
        ),
        SettingsHubEntry(
            id = "analytics",
            group = SettingsHubGroup.SYSTEM,
            icon = MikaIcons.PresentionChart,
            title = "Analytics",
            subtitle = "7-day pulse, codec efficiency & leaderboards",
            actionKey = "listening_analytics",
            testTag = "settings_hub_listening_analytics"
        ),
        SettingsHubEntry(
            id = "advanced",
            group = SettingsHubGroup.SYSTEM,
            icon = MikaIcons.Advanced,
            title = "Advanced",
            subtitle = "Reset & experiments",
            category = SettingsCategory.ADVANCED,
            testTag = "settings_cat_advanced"
        ),
        SettingsHubEntry(
            id = "about",
            group = SettingsHubGroup.SYSTEM,
            icon = MikaIcons.InfoCircle,
            title = "About",
            subtitle = "v${BuildConfig.VERSION_NAME}",
            actionKey = "about",
            testTag = "settings_hub_about"
        )
    )

    return SettingsHubRegistry(
        mainGroup = mainGroup,
        systemGroup = systemGroup
    )
}
