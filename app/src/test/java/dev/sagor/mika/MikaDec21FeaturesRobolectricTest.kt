package dev.sagor.mika

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.BottomNavDest
import dev.sagor.mika.model.EqPreset
import dev.sagor.mika.model.EqualizerState
import dev.sagor.mika.model.FolderItem
import dev.sagor.mika.model.MAX_BOTTOM_NAV_TABS
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.defaultHiddenBottomNavItems
import dev.sagor.mika.model.folderPathCanonicalKey
import dev.sagor.mika.model.normalizeFolderPath
import dev.sagor.mika.model.normalizeHiddenBottomNavItems
import dev.sagor.mika.model.resolveUnifiedVideoFolderPath
import dev.sagor.mika.ui.components.BottomNavCustomizationSheet
import dev.sagor.mika.ui.screens.EqualizerStudioTab
import dev.sagor.mika.ui.theme.MikaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class MikaDec21FeaturesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun unifiedFolderPathHelpers_collapseMixedAudioAndVideoPaths() {
        assertEquals("/storage/emulated/0/# Admission", normalizeFolderPath("storage\\emulated\\0//# Admission/"))
        assertEquals(
            folderPathCanonicalKey("/storage/emulated/0/# Admission/"),
            folderPathCanonicalKey("/Storage/Emulated/0/# admission")
        )

        val videoWithExplicitPath = VideoItem(
            id = "v1",
            contentUri = "content://media/external/video/1",
            title = "Lecture 1",
            durationMs = 10_000L,
            width = 1920,
            height = 1080,
            sizeBytes = 2048L,
            mimeType = "video/mp4",
            folderName = "# Admission",
            dateAddedSec = 100L,
            folderPath = "storage/emulated/0/# Admission/"
        )
        assertEquals("/storage/emulated/0/# Admission", resolveUnifiedVideoFolderPath(videoWithExplicitPath))

        val videoWithoutPath = videoWithExplicitPath.copy(folderPath = "")
        val resolved = resolveUnifiedVideoFolderPath(
            video = videoWithoutPath,
            uniqueAudioPathByLowerName = mapOf("# admission" to "/storage/emulated/0/# Admission")
        )
        assertEquals("/storage/emulated/0/# Admission", resolved)

        val mixedFolder = FolderItem(
            name = "# Admission",
            path = "/storage/emulated/0/# Admission",
            songCount = 1,
            subfolderCount = 0,
            representativeSong = null,
            videoCount = 4,
            representativeVideo = videoWithExplicitPath
        )
        assertEquals(5, mixedFolder.totalCount)
    }

    @Test
    fun bottomNavDest_hasAll17OptionsAndEnforcesMax6Visible() {
        assertEquals(17, BottomNavDest.entries.size)
        assertEquals(6, MAX_BOTTOM_NAV_TABS)

        val expectedLabels = setOf(
            "Home", "Folders", "Tracks", "Playlists", "Videos", "YouTube",
            "Albums", "Artists", "Genres", "Queues", "Favourites", "History",
            "Most Played", "Moods", "Tags", "Rating", "Statistics"
        )
        assertEquals(expectedLabels, BottomNavDest.entries.map { it.label }.toSet())

        val defaultVisible = BottomNavDest.entries.filter { it !in defaultHiddenBottomNavItems }
        assertEquals(5, defaultVisible.size)
        assertTrue(defaultVisible.size <= MAX_BOTTOM_NAV_TABS)

        // All visible input must be capped at 6
        val capped = normalizeHiddenBottomNavItems(BottomNavDest.entries, emptySet())
        val cappedVisible = BottomNavDest.entries.filter { it !in capped }
        assertEquals(6, cappedVisible.size)

        // All hidden input must keep HOME visible
        val allHiddenNormalized = normalizeHiddenBottomNavItems(
            BottomNavDest.entries,
            BottomNavDest.entries.toSet()
        )
        assertEquals(listOf(BottomNavDest.HOME), BottomNavDest.entries.filter { it !in allHiddenNormalized })
    }

    @Test
    fun equalizerStudioTab_rendersCoreControlsAndKnobs() {
        val state = EqualizerState(
            enabled = true,
            preset = EqPreset.ROCK,
            bandFrequenciesHz = listOf(60, 230, 910, 3600, 14000),
            bandLevelsMb = listOf(400, 200, -100, 300, 500),
            bassBoostStrength = 450,
            virtualizerStrength = 300
        )

        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                EqualizerStudioTab(
                    equalizerState = state,
                    eqCurveMode = true,
                    onToggleCurveMode = {},
                    accent = MaterialTheme.colorScheme.primary,
                    secondary = MaterialTheme.colorScheme.secondary,
                    onEqToggle = {},
                    onEqSelectPreset = {},
                    onEqBandChange = { _, _ -> },
                    onEqBassBoostChange = {},
                    onEqVirtualizerChange = {},
                    onEqReset = {}
                )
            }
        }

        composeRule.onNodeWithTag("sound_control_eq_reset_button").assertIsDisplayed()
        composeRule.onNodeWithTag("sound_control_eq_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("sound_control_eq_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("sound_control_eq_preset_row").assertIsDisplayed()
        composeRule.onNodeWithTag("sound_control_frequency_bands").assertExists()
        composeRule.onNodeWithTag("sound_control_bass_knob").assertExists()
        composeRule.onNodeWithTag("sound_control_virtualizer_knob").assertExists()
    }

    @Test
    fun bottomNavCustomizationSheet_showsVisibleCountBadgeAndList() {
        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                BottomNavCustomizationSheet(
                    settings = AppSettings(),
                    onToggleShowBar = {},
                    onMoveDest = { _, _ -> },
                    onToggleDestHidden = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("bottom_nav_visible_count_badge").assertIsDisplayed()
        composeRule.onNodeWithText("5/6").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_dest_list").assertExists()
    }
}
