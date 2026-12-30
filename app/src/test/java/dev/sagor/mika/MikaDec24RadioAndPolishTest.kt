package dev.sagor.mika

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.db.MikaDatabase
import dev.sagor.mika.data.db.toFavoriteEntity
import dev.sagor.mika.data.db.toModel
import dev.sagor.mika.data.radio.RadioBrowserApi
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.NotificationTapAction
import dev.sagor.mika.model.PartyModeColorPreset
import dev.sagor.mika.model.PlayingTrackHighlightStyle
import dev.sagor.mika.model.RadioStation
import dev.sagor.mika.model.SongTileStyle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MikaDec24RadioAndPolishTest {

    @Test
    fun radioBrowserApi_parseStationsJson_filtersInvalidAndDeduplicatesUrls() {
        val raw = """
            [
              {
                "stationuuid": "u1",
                "name": "Dhaka FM",
                "url_resolved": "https://stream.example.com/live.mp3",
                "url": "http://fallback.example.com/live.mp3",
                "country": "Bangladesh",
                "countrycode": "BD",
                "tags": "pop,bangla",
                "favicon": "https://stream.example.com/logo.png",
                "bitrate": 128,
                "codec": "MP3",
                "votes": 42
              },
              {
                "stationuuid": "u2",
                "name": "Duplicate URL",
                "url_resolved": "HTTPS://stream.example.com/live.mp3",
                "country": "Bangladesh"
              },
              {
                "stationuuid": "u3",
                "name": "Unsupported Scheme",
                "url_resolved": "rtsp://stream.example.com/bad",
                "country": "USA"
              },
              {
                "stationuuid": "",
                "name": "Missing UUID",
                "url": "https://stream.example.com/no-uuid.mp3"
              }
            ]
        """.trimIndent()

        val parsed = RadioBrowserApi.parseStationsJson(raw)
        assertEquals(1, parsed.size)
        val station = parsed.first()
        assertEquals("u1", station.stationUuid)
        assertEquals("Dhaka FM", station.name)
        assertEquals("https://stream.example.com/live.mp3", station.streamUrl)
        assertEquals("Bangladesh", station.country)
        assertEquals(128, station.bitrate)
        assertEquals("MP3", station.codec)
    }

    @Test
    fun radioStation_toLiveSong_setsNegativeStableIdAndLiveFlags() {
        val station = RadioStation(
            stationUuid = "abc-123",
            name = "Lo-Fi Radio",
            streamUrl = "https://lofi.example.com/stream",
            country = "United States",
            tags = "lofi,chill",
            faviconUrl = "https://lofi.example.com/icon.png",
            bitrate = 192,
            codec = "AAC"
        )
        val songA = station.toLiveSong()
        val songB = station.toLiveSong()
        assertEquals(songA.id, songB.id)
        assertTrue(songA.id < 0L)
        assertTrue(songA.isLiveStream)
        assertEquals("abc-123", songA.radioStationUuid)
        assertEquals("https://lofi.example.com/stream", songA.contentUri)
        assertEquals("https://lofi.example.com/icon.png", songA.streamLogoUrl)
        assertEquals(0L, songA.durationMs)
    }

    @Test
    fun roomDatabase_favoriteRadioStations_roundTripWorks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.radioStationDao()
            val station = RadioStation(
                stationUuid = "fav-1",
                name = "Classic Jazz",
                streamUrl = "https://jazz.example.com/stream.mp3",
                country = "UK",
                countryCode = "GB",
                tags = "jazz",
                faviconUrl = "",
                bitrate = 128,
                codec = "MP3",
                homepage = "https://jazz.example.com",
                votes = 10
            )
            dao.upsert(station.toFavoriteEntity(savedAtMs = 1_000L))
            assertTrue(dao.isFavorite("fav-1"))
            val saved = dao.observeFavorites().first()
            assertEquals(1, saved.size)
            assertEquals(station, saved.first().toModel())
            assertEquals(listOf("fav-1"), dao.observeFavoriteIds().first())

            dao.deleteById("fav-1")
            assertFalse(dao.isFavorite("fav-1"))
            assertTrue(dao.observeFavorites().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun settingsPolish_enumsAndDefaultsMatchRequirements() {
        assertEquals("Open Full Player", NotificationTapAction.OPEN_MINIPLAYER.label)
        assertEquals("Full Block", PlayingTrackHighlightStyle.FULL_RECTANGLE.label)
        assertEquals("Clean Divider", SongTileStyle.DIVIDER_FLAT.label)
        assertTrue(PartyModeColorPreset.entries.size >= 8)

        val defaults = AppSettings()
        assertTrue(defaults.partyModePulseEnabled)
        assertEquals(PartyModeColorPreset.THEME, defaults.partyModeColorPreset)
    }

    @Test
    fun radioBrowserApi_parseStationsJson_rejectsBlankAndMismatchedCountryCode() {
        val raw = """
            [
              {
                "stationuuid": "us-1",
                "name": "US Station",
                "url_resolved": "https://us.example.com/live.mp3",
                "country": "United States",
                "countrycode": "US"
              },
              {
                "stationuuid": "blank-1",
                "name": "No Code Station",
                "url_resolved": "https://unknown.example.com/live.mp3",
                "country": "United States",
                "countrycode": ""
              },
              {
                "stationuuid": "bd-1",
                "name": "BD Station",
                "url_resolved": "https://bd.example.com/live.mp3",
                "country": "Bangladesh",
                "countrycode": "BD"
              }
            ]
        """.trimIndent()

        val parsed = RadioBrowserApi.parseStationsJson(raw, expectedCountryCode = "US")
        assertEquals(listOf("us-1"), parsed.map { it.stationUuid })
    }

    @Test
    fun radioBrowserApi_resolveCountryCodeAndFilterByCountryName_workAccurately() {
        assertEquals("BD", RadioBrowserApi.resolveCountryCode("Bangladesh"))
        assertEquals("US", RadioBrowserApi.resolveCountryCode("usa"))
        assertEquals("GB", RadioBrowserApi.resolveCountryCode("UK"))
        assertEquals("IN", RadioBrowserApi.resolveCountryCode("in"))
        assertEquals(null, RadioBrowserApi.resolveCountryCode("nonexistent-land"))

        val stations = listOf(
            RadioStation(stationUuid = "1", name = "A", streamUrl = "https://a/1", country = "United States"),
            RadioStation(stationUuid = "2", name = "B", streamUrl = "https://b/2", country = "United Kingdom"),
            RadioStation(stationUuid = "3", name = "C", streamUrl = "https://c/3", country = "Bangladesh"),
            RadioStation(stationUuid = "4", name = "D", streamUrl = "https://d/4", country = "")
        )

        assertEquals(
            listOf("1"),
            RadioBrowserApi.filterByCountryName(stations, "united states", exact = true).map { it.stationUuid }
        )
        assertEquals(
            listOf("1", "2"),
            RadioBrowserApi.filterByCountryName(stations, "united", exact = false).map { it.stationUuid }
        )
    }

    @Test
    fun radioBrowserApi_parseClickResolveJson_handlesValidUnavailableAndPlaylistUrls() {
        assertEquals(
            "https://stream.example.com/live.mp3",
            RadioBrowserApi.parseClickResolveJson(
                """{"ok":true,"message":"retrieved station url","stationuuid":"u1","url":"https://stream.example.com/live.mp3"}"""
            )
        )
        assertEquals(
            "http://stream.example.com/aac",
            RadioBrowserApi.parseClickResolveJson("""{"ok":"true","url":"http://stream.example.com/aac"}""")
        )
        assertEquals(null, RadioBrowserApi.parseClickResolveJson("""{"ok":false,"message":"not found","url":"https://x.com/a.mp3"}"""))
        assertEquals(null, RadioBrowserApi.parseClickResolveJson("""{"ok":true,"url":""}"""))
        assertEquals(null, RadioBrowserApi.parseClickResolveJson("""{"ok":true,"url":"https://x.com/playlist.pls"}"""))
        assertEquals(null, RadioBrowserApi.parseClickResolveJson("""{"ok":true,"url":"https://x.com/live.m3u8"}"""))
        assertEquals(null, RadioBrowserApi.parseClickResolveJson("not json"))
    }
}
