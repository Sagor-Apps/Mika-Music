package dev.sagor.mika

import com.example.R
import com.example.BuildConfig
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.text.font.FontWeight
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.backup.BackupManager
import dev.sagor.mika.data.backup.BackupPlaylistDto
import dev.sagor.mika.data.backup.BackupPlaylistTrackRefDto
import dev.sagor.mika.data.backup.BackupSettingsDto
import dev.sagor.mika.data.backup.BackupSongUserStateDto
import dev.sagor.mika.data.backup.MikaBackupPayload
import dev.sagor.mika.data.db.MikaDatabase
import dev.sagor.mika.data.db.SongEntity
import dev.sagor.mika.data.db.TrackTagOverrideEntity
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.media.LyricsParser
import dev.sagor.mika.media.MediaScanner
import dev.sagor.mika.media.SongFallbackArtworkGenerator
import dev.sagor.mika.media.TrackArtworkRequest
import dev.sagor.mika.model.AccentPalette
import dev.sagor.mika.model.AlbumSortField
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.Artist
import dev.sagor.mika.model.ArtistSortField
import dev.sagor.mika.model.CollectionType
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.sagor.mika.model.FolderItem
import dev.sagor.mika.model.FolderSortField
import dev.sagor.mika.model.FullPlayerConfig
import dev.sagor.mika.model.GenreSortField
import dev.sagor.mika.model.HomeSectionId
import dev.sagor.mika.model.MainTab
import dev.sagor.mika.model.MicroMiniPlayerPosition
import dev.sagor.mika.model.MicroMiniPlayerStyle
import dev.sagor.mika.model.MiniPlayerConfig
import dev.sagor.mika.model.MikaFontOption
import dev.sagor.mika.model.PlayMode
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.PlaylistSortField
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.SleepTimerState
import dev.sagor.mika.model.resolvedPlayMode
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SongTileStyle
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.SortField
import dev.sagor.mika.model.ThemeMode
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoSortField
import dev.sagor.mika.model.isVideoTrack
import dev.sagor.mika.playback.AudioSpectrumAnalyzer
import dev.sagor.mika.ui.screens.FoldersScreen
import dev.sagor.mika.ui.screens.settings.sections.PlaybackAudioAndQueueExtras
import dev.sagor.mika.ui.screens.SearchScreen
import dev.sagor.mika.ui.viewmodel.FolderBrowserState
import dev.sagor.mika.ui.viewmodel.SearchResultsState
import dev.sagor.mika.ui.theme.mikaTypography
import dev.sagor.mika.cache.MikaPersistentCache
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MediaAndLyricsRobolectricTest {

    @Test
    fun `lrc parser parses synchronized timestamps accurately`() {
        val lrc = """
            [00:12.50]First line
            [01:05.00]Second line
        """.trimIndent()
        val parsed = LyricsParser.parseRawText(lrc, "Test LRC")
        assertTrue(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals(12_500L, parsed.lines[0].timestampMs)
        assertEquals("First line", parsed.lines[0].text)
        assertEquals(65_000L, parsed.lines[1].timestampMs)
    }

    @Test
    fun `embedded ID3v2 parser finds USLT even after 600KB APIC frame`() {
        val lyricsText = "[00:05.00]Streaming ID3 lyrics\n[00:10.00]Beyond 600KB artwork"
        val apicSize = 600 * 1024
        val usltPayload = ByteArrayOutputStream().apply {
            write(3) // UTF-8
            write("eng".toByteArray(StandardCharsets.US_ASCII))
            write(0) // empty descriptor terminator
            write(lyricsText.toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()

        val tagBodySize = (10 + apicSize) + (10 + usltPayload.size)
        val out = ByteArrayOutputStream()
        // ID3v2.4 header
        out.write("ID3".toByteArray(StandardCharsets.US_ASCII))
        out.write(4)
        out.write(0)
        out.write(0)
        out.write(encodeSyncSafe(tagBodySize))

        // Large APIC frame
        out.write("APIC".toByteArray(StandardCharsets.US_ASCII))
        out.write(encodeSyncSafe(apicSize))
        out.write(0)
        out.write(0)
        out.write(ByteArray(apicSize))

        // USLT frame after APIC
        out.write("USLT".toByteArray(StandardCharsets.US_ASCII))
        out.write(encodeSyncSafe(usltPayload.size))
        out.write(0)
        out.write(0)
        out.write(usltPayload)

        val extracted = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(out.toByteArray())),
            "mp3"
        )
        assertEquals(lyricsText, extracted)
    }

    @Test
    fun `embedded ID3v2 parser reads TXXX LYRICS frame`() {
        val lyricsText = "Line one of TXXX\nLine two of TXXX"
        val payload = ByteArrayOutputStream().apply {
            write(3) // UTF-8
            write("LYRICS".toByteArray(StandardCharsets.UTF_8))
            write(0)
            write(lyricsText.toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()

        val tagBodySize = 10 + payload.size
        val out = ByteArrayOutputStream()
        out.write("ID3".toByteArray(StandardCharsets.US_ASCII))
        out.write(3) // ID3v2.3
        out.write(0)
        out.write(0)
        out.write(encodeSyncSafe(tagBodySize))

        out.write("TXXX".toByteArray(StandardCharsets.US_ASCII))
        out.write(encodeBigEndianInt(payload.size))
        out.write(0)
        out.write(0)
        out.write(payload)

        val extracted = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(out.toByteArray())),
            "mp3"
        )
        assertEquals(lyricsText, extracted)
    }

    @Test
    fun `embedded FLAC VorbisComment parser reads LYRICS field`() {
        val lyricsText = "FLAC verse line 1\nFLAC verse line 2"
        val vendor = "MikaTest".toByteArray(StandardCharsets.UTF_8)
        val comment = "LYRICS=$lyricsText".toByteArray(StandardCharsets.UTF_8)

        val vorbisBlock = ByteArrayOutputStream().apply {
            write(encodeLittleEndianInt(vendor.size))
            write(vendor)
            write(encodeLittleEndianInt(1))
            write(encodeLittleEndianInt(comment.size))
            write(comment)
        }.toByteArray()

        val flacStream = ByteArrayOutputStream().apply {
            write("fLaC".toByteArray(StandardCharsets.US_ASCII))
            write(0x80 or 4) // last block + VorbisComment type 4
            write((vorbisBlock.size ushr 16) and 0xFF)
            write((vorbisBlock.size ushr 8) and 0xFF)
            write(vorbisBlock.size and 0xFF)
            write(vorbisBlock)
        }.toByteArray()

        val extracted = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(flacStream)),
            "flac"
        )
        assertEquals(lyricsText, extracted)
    }

    @Test
    fun `embedded MP4 atom parser reads ©lyr inside moov udta meta ilst`() {
        val lyricsText = "M4A embedded lyric line"
        val dataAtomPayload = ByteArrayOutputStream().apply {
            write(byteArrayOf(0, 0, 0, 1, 0, 0, 0, 0)) // version/type UTF-8 + locale
            write(lyricsText.toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()
        val dataAtom = wrapAtom("data", dataAtomPayload)
        val lyrAtom = wrapAtom("\u00A9lyr", dataAtom)
        val ilstAtom = wrapAtom("ilst", lyrAtom)
        val metaPayload = ByteArrayOutputStream().apply {
            write(byteArrayOf(0, 0, 0, 0)) // FullBox flags
            write(ilstAtom)
        }.toByteArray()
        val metaAtom = wrapAtom("meta", metaPayload)
        val udtaAtom = wrapAtom("udta", metaAtom)
        val moovAtom = wrapAtom("moov", udtaAtom)
        val ftypAtom = wrapAtom("ftyp", "M4A \u0000\u0000\u0000\u0000".toByteArray(StandardCharsets.ISO_8859_1))

        val mp4Bytes = ftypAtom + moovAtom
        val extracted = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(mp4Bytes)),
            "m4a"
        )
        assertEquals(lyricsText, extracted)
    }

    @Test
    fun `fallback artwork generator produces distinct visual signatures per song`() {
        val trackA = TrackArtworkRequest(1L, "content://1", "/a.mp3", 100L, "Alpha Echo", "Artist A")
        val trackB = TrackArtworkRequest(2L, "content://2", "/b.mp3", 100L, "Midnight Pulse", "Artist B")
        val sigA = SongFallbackArtworkGenerator.deriveVisualSignature(trackA)
        val sigB = SongFallbackArtworkGenerator.deriveVisualSignature(trackB)
        assertFalse("Songs with different metadata must not share identical fallback signature", sigA == sigB)
        val bmpA = SongFallbackArtworkGenerator.generate(trackA, 64)
        val bmpB = SongFallbackArtworkGenerator.generate(trackB, 64)
        assertEquals(64, bmpA.width)
        assertEquals(64, bmpB.width)
    }

    @Test
    fun `media and video scanners support wide range of formats`() {
        assertTrue(
            MediaScanner.supportedExtensions.containsAll(
                listOf("mp3", "m4a", "flac", "opus", "alac", "aiff", "wav", "dsf", "ogg", "wma")
            )
        )
        assertTrue(
            dev.sagor.mika.media.VideoScanner.videoExtensions.containsAll(
                listOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "ts")
            )
        )
    }

    @Test
    fun `lyrics parser studio helpers format shift strip and stamp timestamps cleanly`() {
        assertEquals("[01:05.50]", LyricsParser.formatLrcTimestamp(65_500L))

        val raw = "[00:10.00]Line one\nLine two"
        val stamped = LyricsParser.stampLineTimestamp(raw, 1, 14_250L)
        assertEquals("[00:10.00]Line one\n[00:14.25]Line two", stamped)

        val shifted = LyricsParser.shiftLrcTimestamps(stamped, -500L)
        assertEquals("[00:09.50]Line one\n[00:13.75]Line two", shifted)

        val stripped = LyricsParser.stripLrcTimestamps(shifted)
        assertEquals("Line one\nLine two", stripped)
    }

    @Test
    fun `video seek clamping respects duration bounds and non-negative floor`() {
        assertEquals(60_000L, dev.sagor.mika.playback.VideoPlaybackController.clampSeekTarget(55_000L, 10_000L, 60_000L))
        assertEquals(0L, dev.sagor.mika.playback.VideoPlaybackController.clampSeekTarget(3_000L, -10_000L, 60_000L))
        assertEquals(25_000L, dev.sagor.mika.playback.VideoPlaybackController.clampSeekTarget(15_000L, 10_000L, 60_000L))
        assertEquals(15_000L, dev.sagor.mika.playback.VideoPlaybackController.clampSeekTarget(5_000L, 10_000L, 0L))
        assertEquals(0L, dev.sagor.mika.playback.VideoPlaybackController.clampSeekTarget(5_000L, -10_000L, 0L))
    }

    @Test
    fun `embedded ID3v2 parser recovers USLT after non-syncsafe big-endian APIC in v2_4 and reads SYLT`() {
        val lyricsText = "[00:08.00]Non-syncsafe v2.4 line\n[00:14.00]Second line"
        val apicSize = 300 // > 127 so syncsafe and big-endian differ!
        val usltPayload = ByteArrayOutputStream().apply {
            write(1) // UTF-16 with BOM
            write("eng".toByteArray(StandardCharsets.US_ASCII))
            write(byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x00, 0x00)) // empty UTF-16LE descriptor
            write(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))
            write(lyricsText.toByteArray(Charsets.UTF_16LE))
        }.toByteArray()

        val tagBodySize = (10 + apicSize) + (10 + usltPayload.size)
        val out = ByteArrayOutputStream()
        out.write("ID3".toByteArray(StandardCharsets.US_ASCII))
        out.write(4) // v2.4 header
        out.write(0)
        out.write(0)
        out.write(encodeSyncSafe(tagBodySize))

        // Deliberately write non-syncsafe big-endian frame sizes (real-world tagger quirk in v2.4)
        out.write("APIC".toByteArray(StandardCharsets.US_ASCII))
        out.write(encodeBigEndianInt(apicSize))
        out.write(0)
        out.write(0)
        out.write(ByteArray(apicSize))

        out.write("USLT".toByteArray(StandardCharsets.US_ASCII))
        out.write(encodeBigEndianInt(usltPayload.size))
        out.write(0)
        out.write(0)
        out.write(usltPayload)

        val extracted = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(out.toByteArray())),
            "mp3"
        )
        assertEquals(lyricsText, extracted)

        // Also test SYLT synced frame extraction
        val syltPayload = ByteArrayOutputStream().apply {
            write(0) // ISO-8859-1
            write("eng".toByteArray(StandardCharsets.US_ASCII))
            write(2) // milliseconds timestamp format
            write(1) // content type: lyrics
            write(0) // empty descriptor
            write("Hello SYLT\n".toByteArray(StandardCharsets.ISO_8859_1))
            write(0)
            write(encodeBigEndianInt(2500))
            write("Second SYLT\n".toByteArray(StandardCharsets.ISO_8859_1))
            write(0)
            write(encodeBigEndianInt(7250))
        }.toByteArray()
        val syltTagSize = 10 + syltPayload.size
        val syltOut = ByteArrayOutputStream().apply {
            write("ID3".toByteArray(StandardCharsets.US_ASCII))
            write(3)
            write(0)
            write(0)
            write(encodeSyncSafe(syltTagSize))
            write("SYLT".toByteArray(StandardCharsets.US_ASCII))
            write(encodeBigEndianInt(syltPayload.size))
            write(0)
            write(0)
            write(syltPayload)
        }.toByteArray()
        val extractedSylt = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(syltOut)),
            "mp3"
        )
        assertNotNull(extractedSylt)
        assertTrue(extractedSylt!!.contains("[00:02.50]"))
        assertTrue(extractedSylt.contains("Hello SYLT"))
    }

    @Test
    fun `embedded MP4 parser reads UTF16BE ©lyr inside headerless meta box`() {
        val lyricsText = "M4A UTF-16BE line"
        val dataPayload = ByteArrayOutputStream().apply {
            write(byteArrayOf(0, 0, 0, 2, 0, 0, 0, 0)) // type 2 = UTF-16BE
            write(lyricsText.toByteArray(Charsets.UTF_16BE))
        }.toByteArray()
        val lyrAtom = wrapAtom("\u00A9lyr", wrapAtom("data", dataPayload))
        val ilstAtom = wrapAtom("ilst", lyrAtom)
        // Headerless meta box (no 4-byte FullBox flags)
        val metaAtom = wrapAtom("meta", ilstAtom)
        val moovAtom = wrapAtom("moov", wrapAtom("udta", metaAtom))
        val mp4 = wrapAtom("ftyp", "M4A \u0000\u0000\u0000\u0000".toByteArray(StandardCharsets.ISO_8859_1)) + moovAtom

        val extracted = LyricsParser.extractEmbeddedLyricsFromStream(
            BufferedInputStream(ByteArrayInputStream(mp4)),
            "m4a"
        )
        assertEquals(lyricsText, extracted)
    }

}
