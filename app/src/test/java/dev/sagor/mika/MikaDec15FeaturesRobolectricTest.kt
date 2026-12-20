package dev.sagor.mika

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.cache.PerTrackArtworkCache
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.PlaylistSortField
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartPlaylistWithSongs
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.SubpageHeaderStyle
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.ui.components.MikaSlimSlider
import dev.sagor.mika.ui.components.MikaSortDropdownMenu
import dev.sagor.mika.ui.components.SubpageHeaderStyleDialog
import dev.sagor.mika.ui.screens.PlaylistsScreen
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.ui.theme.MikaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MikaDec15FeaturesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `playlists 3-tab switcher filters normal and smart playlists and hides quick play buttons`() {
        val normal = Playlist(id = 1L, name = "Focus Mix", songs = emptyList(), createdAt = 1L, lastPlayedAt = 1L)
        val smart = SmartPlaylistWithSongs(
            smartPlaylist = SmartPlaylist(id = "spl_1", name = "Auto Chill"),
            songs = emptyList(),
            matchingCount = 0
        )

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                PlaylistsScreen(
                    playlists = listOf(normal),
                    smartPlaylists = listOf(smart),
                    favoritesCount = 3,
                    lyricsCount = 2,
                    mostPlayedCount = 1,
                    recentlyPlayedCount = 1,
                    onCreatePlaylist = {},
                    onRenamePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onOpenPlaylist = {},
                    onOpenCollection = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // No quick-collection play buttons
        composeTestRule.onNodeWithTag("default_playlist_play_favorites").assertDoesNotExist()
        composeTestRule.onNodeWithTag("default_playlist_play_lyrics").assertDoesNotExist()
        composeTestRule.onNodeWithTag("default_playlist_play_most_played").assertDoesNotExist()
        composeTestRule.onNodeWithTag("default_playlist_play_recently_played").assertDoesNotExist()

        // Default tab is All: both normal and smart appear
        composeTestRule.onNodeWithTag("playlists_screen").performScrollToNode(hasTestTag("playlist_card_1"))
        composeTestRule.onNodeWithTag("playlist_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("playlists_screen").performScrollToNode(hasTestTag("smart_playlist_card_spl_1"))
        composeTestRule.onNodeWithTag("smart_playlist_card_spl_1").assertIsDisplayed()

        // Switch to Normal
        composeTestRule.onNodeWithTag("playlists_screen").performScrollToNode(hasTestTag("playlists_tab_normal"))
        composeTestRule.onNodeWithTag("playlists_tab_normal").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playlists_screen").performScrollToNode(hasTestTag("playlist_card_1"))
        composeTestRule.onNodeWithTag("playlist_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_playlist_card_spl_1").assertDoesNotExist()

        // Switch to Smart
        composeTestRule.onNodeWithTag("playlists_screen").performScrollToNode(hasTestTag("playlists_tab_smart"))
        composeTestRule.onNodeWithTag("playlists_tab_smart").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playlists_screen").performScrollToNode(hasTestTag("smart_playlist_card_spl_1"))
        composeTestRule.onNodeWithTag("smart_playlist_card_spl_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("playlist_card_1").assertDoesNotExist()
    }

    @Test
    fun `slim slider updates value and fires finish callback via SetProgress semantics`() {
        var sliderValue by mutableFloatStateOf(0.2f)
        var finished = false
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                MikaSlimSlider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    onValueChangeFinished = { finished = true },
                    valueRange = 0f..100f,
                    modifier = Modifier.testTag("test_slim_slider")
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("test_slim_slider")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(65f) }
        composeTestRule.waitForIdle()
        assertEquals(65f, sliderValue, 0.01f)
        assertTrue(finished)
    }

    @Test
    fun `sort dropdown switches direction and selects field`() {
        var expanded by mutableStateOf(true)
        var selectedField by mutableStateOf(PlaylistSortField.NAME)
        var selectedDir by mutableStateOf(SortDirection.ASCENDING)

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                MikaSortDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    fields = PlaylistSortField.entries,
                    currentField = selectedField,
                    currentDirection = selectedDir,
                    labelProvider = { it.label },
                    onSelect = { field, dir ->
                        selectedField = field
                        selectedDir = dir
                    }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sort_direction_descending").performClick()
        composeTestRule.waitForIdle()
        assertEquals(SortDirection.DESCENDING, selectedDir)

        val target = PlaylistSortField.TRACK_COUNT
        val tag = "sort_option_${target.label.lowercase().replace(" ", "_")}"
        composeTestRule.onNodeWithTag(tag).performClick()
        composeTestRule.waitForIdle()
        assertEquals(PlaylistSortField.TRACK_COUNT, selectedField)
        assertEquals(SortDirection.DESCENDING, selectedDir)
        assertFalse(expanded)
    }

    @Test
    fun `theme actionDialogSurface adapts across accent palettes`() {
        var accentId by mutableStateOf("electric_blue")
        var capturedSurface = Color.Unspecified
        composeTestRule.setContent {
            MikaTheme(
                settings = AppSettings(
                    themeMode = ThemeMode.DARK,
                    accentColorId = accentId,
                    autoColoring = false
                )
            ) {
                capturedSurface = LocalMikaColors.current.actionDialogSurface
            }
        }
        composeTestRule.waitForIdle()
        val blueSurface = capturedSurface

        accentId = "sunset_orange"
        composeTestRule.waitForIdle()
        val orangeSurface = capturedSurface

        assertNotEquals(Color.Unspecified, blueSurface)
        assertNotEquals(blueSurface, orangeSurface)
    }

    @Test
    fun `subpage header style dialog updates section style and dismisses on Done`() {
        var albumStyle = SubpageHeaderStyle.HERO_BANNER
        var genreStyle = SubpageHeaderStyle.COMPACT
        var dismissed = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SubpageHeaderStyleDialog(
                    albumStyle = albumStyle,
                    artistStyle = SubpageHeaderStyle.COMPACT,
                    genreStyle = genreStyle,
                    playlistStyle = SubpageHeaderStyle.BANNER,
                    onSelect = { album, _, genre, _ ->
                        if (album != null) albumStyle = album
                        if (genre != null) genreStyle = genre
                    },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("header_style_albums_layered").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("header_style_genres_blur_backdrop").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("subpage_header_style_done").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(SubpageHeaderStyle.LAYERED, albumStyle)
        assertEquals(SubpageHeaderStyle.BLUR_BACKDROP, genreStyle)
        assertTrue(dismissed)
    }

    @Test
    fun `artwork cache respects enable flag and deduplicates identical bytes when hash enabled`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prevEnabled = ArtworkManager.artworkCacheEnabled
        val prevHash = ArtworkManager.uniqueArtworkHashEnabled
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.MAGENTA)
        val payload = "identical-cover-art-bytes-for-dedup-test".toByteArray()

        try {
            PerTrackArtworkCache.clearAll(context)

            // Disabled cache refuses writes
            ArtworkManager.artworkCacheEnabled = false
            ArtworkManager.uniqueArtworkHashEnabled = false
            assertFalse(PerTrackArtworkCache.writeBitmapForTrack(context, "track_off", bmp, payload))
            assertNull(PerTrackArtworkCache.thumbArtworkFileIfExists(context, "track_off"))

            // Enabled with unique hash deduplicates two distinct tracks into one shared thumb file
            ArtworkManager.artworkCacheEnabled = true
            ArtworkManager.uniqueArtworkHashEnabled = true
            assertTrue(PerTrackArtworkCache.writeBitmapForTrack(context, "track_a", bmp, payload))
            assertTrue(PerTrackArtworkCache.writeBitmapForTrack(context, "track_b", bmp, payload))

            val thumbFiles = PerTrackArtworkCache.thumbDir(context)
                .listFiles()
                ?.filter { it.isFile && it.name.endsWith(".webp") }
                .orEmpty()
            assertEquals(1, thumbFiles.size)
            assertTrue(thumbFiles.first().name.startsWith("hash_"))

            val fileA = PerTrackArtworkCache.thumbArtworkFileIfExists(context, "track_a")
            val fileB = PerTrackArtworkCache.thumbArtworkFileIfExists(context, "track_b")
            assertNotNull(fileA)
            assertEquals(fileA, fileB)

            // Deleting track_a removes only its link; track_b remains intact
            PerTrackArtworkCache.deleteTrackArtwork(context, "track_a")
            assertNull(PerTrackArtworkCache.thumbArtworkFileIfExists(context, "track_a"))
            assertNotNull(PerTrackArtworkCache.thumbArtworkFileIfExists(context, "track_b"))
        } finally {
            PerTrackArtworkCache.clearAll(context)
            bmp.recycle()
            ArtworkManager.artworkCacheEnabled = prevEnabled
            ArtworkManager.uniqueArtworkHashEnabled = prevHash
        }
    }
}
