package dev.sagor.mika

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import dev.sagor.mika.media.LyricsParser
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LyricLine
import dev.sagor.mika.model.StatsSectionId
import dev.sagor.mika.ui.components.HomeLibraryStatsSection
import dev.sagor.mika.ui.components.KaraokeLyricsText
import dev.sagor.mika.ui.components.MikaScreenHeader
import dev.sagor.mika.ui.components.PartyModeEdgeOverlay
import dev.sagor.mika.ui.theme.MikaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class MikaDec23UpdatesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun statsSectionIds_codecEfficiencyRemoved() {
        val names = StatsSectionId.entries.map { it.name }
        assertFalse("CODEC_EFFICIENCY should be removed", names.contains("CODEC_EFFICIENCY"))
        assertTrue(names.isNotEmpty())
    }

    @Test
    fun lyricsParser_parsesEnhancedWordTagsAndSynthesizesFallbackTimings() {
        val enhancedLrc = """
            [00:10.00]<00:10.00>Hello <00:10.50>beautiful <00:11.20>world
            [00:14.00]Simple synced lyric line
        """.trimIndent()

        val parsed = LyricsParser.parseRawText(enhancedLrc, "Local LRC")
        assertTrue(parsed.isSynced)
        assertEquals(2, parsed.lines.size)

        val firstLine = parsed.lines[0]
        assertEquals("Hello beautiful world", firstLine.text)
        assertEquals(3, firstLine.words.size)
        assertEquals(10_000L, firstLine.words[0].timestampMs)
        assertEquals("Hello", firstLine.words[0].text)
        assertEquals(10_500L, firstLine.words[1].timestampMs)
        assertEquals("beautiful", firstLine.words[1].text)
        assertEquals(11_200L, firstLine.words[2].timestampMs)
        assertEquals("world", firstLine.words[2].text)

        val stripped = LyricsParser.stripLrcTimestamps(enhancedLrc)
        assertFalse(stripped.contains("<00:10.00>"))
        assertTrue(stripped.contains("Hello beautiful world"))

        val secondLine = parsed.lines[1]
        assertTrue(secondLine.words.isEmpty())
        val fallbackWords = LyricsParser.resolveWordTimingsForLine(
            line = secondLine,
            nextLineTimestampMs = 18_000L
        )
        assertEquals(4, fallbackWords.size)
        for (i in fallbackWords.indices) {
            assertTrue(fallbackWords[i].endTimestampMs > fallbackWords[i].timestampMs)
            if (i > 0) {
                assertTrue(fallbackWords[i].timestampMs >= fallbackWords[i - 1].timestampMs)
            }
        }
    }

    @Test
    fun appSettings_partyModeAndResumeUiDefaultToFalse() {
        val settings = AppSettings()
        assertFalse(settings.partyModeEnabled)
        assertFalse(settings.partyModeEdgeColorsSwitching)
        assertFalse(settings.resumeUiEnabled)
    }

    @Test
    fun partyModeEdgeOverlay_rendersOnlyWhenEnabledAndPlaying() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                PartyModeEdgeOverlay(
                    enabled = true,
                    edgeColorsSwitching = false,
                    isPlaying = false
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onAllNodesWithTag("party_mode_edge_overlay").assertCountEquals(0)
    }

    @Test
    fun partyModeEdgeOverlay_rendersWhenEnabledAndActivelyPlaying() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                PartyModeEdgeOverlay(
                    enabled = true,
                    edgeColorsSwitching = true,
                    isPlaying = true
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onAllNodesWithTag("party_mode_edge_overlay").assertCountEquals(1)
    }

    @Test
    fun updatedComponents_renderCleanly() {
        val sampleLine = LyricLine(
            timestampMs = 1_000L,
            text = "Dancing in the moonlight"
        )
        composeRule.setContent {
            MikaTheme(settings = AppSettings()) {
                androidx.compose.foundation.layout.Column {
                    MikaScreenHeader(
                        title = "Playlists",
                        subtitle = "4 collections",
                        onNavigationClick = {}
                    )
                    KaraokeLyricsText(
                        line = sampleLine,
                        nextLineTimestampMs = 5_000L,
                        positionMs = 2_200L,
                        accentColor = MaterialTheme.colorScheme.primary,
                        sungColor = Color.White,
                        upcomingColor = Color.Gray
                    )
                    HomeLibraryStatsSection(
                        songsCount = 42,
                        totalDurationMs = 7_200_000L,
                        albumsCount = 6,
                        artistsCount = 12,
                        onSongsClick = {},
                        onShuffleAllClick = {},
                        onAlbumsClick = {},
                        onArtistsClick = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Playlists").assertIsDisplayed()
        composeRule.onNodeWithText("42").assertIsDisplayed()
    }
}
