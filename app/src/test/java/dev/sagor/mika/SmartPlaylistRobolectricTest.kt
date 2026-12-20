package dev.sagor.mika

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.data.db.MikaDao
import dev.sagor.mika.data.db.MikaDatabase
import dev.sagor.mika.data.db.PlayHistoryEntity
import dev.sagor.mika.data.db.PlaylistEntity
import dev.sagor.mika.data.db.PlaylistSongCrossRef
import dev.sagor.mika.data.db.SmartPlaylistEntity
import dev.sagor.mika.data.db.SmartPlaylistQueryBuilder
import dev.sagor.mika.data.db.SongEntity
import dev.sagor.mika.data.db.SongStatsEntity
import dev.sagor.mika.data.db.SongTextFtsEntity
import dev.sagor.mika.data.prefs.SettingsDataStore
import dev.sagor.mika.data.repository.MusicRepository
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.DateRelativeUnit
import dev.sagor.mika.model.LimitSelectionMode
import dev.sagor.mika.model.MatchType
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.PlaylistSortField
import dev.sagor.mika.model.Rule
import dev.sagor.mika.model.RuleField
import dev.sagor.mika.model.RuleGroup
import dev.sagor.mika.model.RuleOperator
import dev.sagor.mika.model.RuleValue
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartPlaylistWithSongs
import dev.sagor.mika.model.SmartSortOption
import dev.sagor.mika.model.SortDirection
import dev.sagor.mika.model.WidgetConfig
import dev.sagor.mika.model.WidgetPreviewSize
import dev.sagor.mika.ui.screens.PlaylistsScreen
import dev.sagor.mika.ui.screens.SmartPlaylistBuilderContent
import dev.sagor.mika.ui.screens.SmartPlaylistBuilderDialog
import dev.sagor.mika.ui.screens.SmartPlaylistDetailScreen
import dev.sagor.mika.ui.screens.WidgetSettingsScreen
import dev.sagor.mika.ui.theme.MikaTheme
import dev.sagor.mika.ui.viewmodel.UnifiedPlaylistEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule as JUnitRule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartPlaylistRobolectricTest {

    @get:JUnitRule
    val composeTestRule = createComposeRule()

    private lateinit var db: MikaDatabase
    private lateinit var dao: MikaDao

    private val nowMs = 1_760_000_000_000L // fixed anchor for deterministic date tests
    private val nowSec = nowMs / 1000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.mikaDao()
        seedSampleLibrary()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun seedSampleLibrary() = runBlocking {
        val songs = listOf(
            SongEntity(
                id = 1L,
                title = "Midnight Rain",
                artist = "Aurora Synth",
                albumArtist = "Aurora Collective",
                album = "Midnight Echoes",
                albumId = 101L,
                artistId = 201L,
                genre = "Synthwave",
                year = 2024,
                durationMs = 240_000L, // 240 sec
                contentUri = "content://media/external/audio/media/1",
                filePath = "/storage/emulated/0/Music/Lossless/midnight_rain.flac",
                folderPath = "/storage/emulated/0/Music/Lossless",
                folderName = "Lossless",
                mimeType = "audio/flac",
                sizeBytes = 32L * 1024L * 1024L, // 32 MB
                dateAddedSec = nowSec - (3L * 86_400L), // 3 days ago
                dateModifiedSec = nowSec - (2L * 86_400L),
                isFavorite = true,
                playCount = 0, // Never listened
                lastPlayedAt = 0L,
                trackNumber = 1,
                bitrate = 1411,
                mood = "Chill Nocturnal",
                rating = 5,
                lastPlaybackPositionMs = 120_000L // 50%
            ),
            SongEntity(
                id = 2L,
                title = "Sunburst Drive",
                artist = "Neon Pulse",
                albumArtist = "Neon Pulse",
                album = "Daylight",
                albumId = 102L,
                artistId = 202L,
                genre = "Electronic",
                year = 2021,
                durationMs = 180_000L, // 180 sec
                contentUri = "content://media/external/audio/media/2",
                filePath = "/storage/emulated/0/Music/MP3/sunburst_drive.mp3",
                folderPath = "/storage/emulated/0/Music/MP3",
                folderName = "MP3",
                mimeType = "audio/mpeg",
                sizeBytes = 6L * 1024L * 1024L, // 6 MB
                dateAddedSec = nowSec - (5L * 86_400L), // 5 days ago
                dateModifiedSec = nowSec - (4L * 86_400L),
                isFavorite = false,
                playCount = 12,
                lastPlayedAt = nowMs - (2L * 86_400_000L),
                trackNumber = 4,
                bitrate = 320,
                mood = "Upbeat Energetic",
                rating = 4,
                lastPlaybackPositionMs = 162_000L // 90%
            ),
            SongEntity(
                id = 3L,
                title = "Acoustic Quiet",
                artist = "Folk Hollow",
                albumArtist = "Folk Hollow",
                album = "Wooden Strings",
                albumId = 103L,
                artistId = 203L,
                genre = "Acoustic",
                year = 2015,
                durationMs = 310_000L, // 310 sec
                contentUri = "content://media/external/audio/media/3",
                filePath = "/storage/emulated/0/Music/Acoustic/acoustic_quiet.m4a",
                folderPath = "/storage/emulated/0/Music/Acoustic",
                folderName = "Acoustic",
                mimeType = "audio/mp4",
                sizeBytes = 8L * 1024L * 1024L, // 8 MB
                dateAddedSec = nowSec - (90L * 86_400L), // 90 days ago (~3 months)
                dateModifiedSec = nowSec - (80L * 86_400L),
                isFavorite = true,
                playCount = 25,
                lastPlayedAt = nowMs - (15L * 86_400_000L),
                trackNumber = 1,
                bitrate = 256,
                mood = "Calm Melancholy",
                rating = 3,
                lastPlaybackPositionMs = 31_000L // 10%
            ),
            SongEntity(
                id = 4L,
                title = "Deep Bass Club",
                artist = "SubZero",
                albumArtist = "SubZero",
                album = "Late Night",
                albumId = 104L,
                artistId = 204L,
                genre = "Bass",
                year = 2025,
                durationMs = 150_000L, // 150 sec
                contentUri = "content://media/external/audio/media/4",
                filePath = "/storage/emulated/0/Music/Lossless/deep_bass_club.wav",
                folderPath = "/storage/emulated/0/Music/Lossless",
                folderName = "Lossless",
                mimeType = "audio/wav",
                sizeBytes = 40L * 1024L * 1024L, // 40 MB
                dateAddedSec = nowSec - (20L * 86_400L), // 20 days ago
                dateModifiedSec = nowSec - (20L * 86_400L),
                isFavorite = false,
                playCount = 0, // Never listened
                lastPlayedAt = 0L,
                trackNumber = 2,
                bitrate = 2116,
                mood = "Dark",
                rating = 2,
                lastPlaybackPositionMs = 0L
            )
        )
        dao.upsertSongs(songs)

        val stats = listOf(
            SongStatsEntity(
                songId = 1L,
                totalListens = 0,
                firstPlayedAt = 0L,
                lastPlayedAt = 0L,
                favouritedAt = nowMs - (1L * 86_400_000L),
                playedPercentage = 50.0,
                sampleRate = 96000,
                bitDepth = 24,
                trackTotal = 1, // Single!
                discNumber = 1,
                discTotal = 1,
                composer = "Mika Composer",
                style = "Dreamwave",
                comment = "Mastered 24-bit",
                language = "English",
                format = "FLAC",
                fileName = "midnight_rain.flac",
                fileNameNoExt = "midnight_rain",
                fileExtension = "flac",
                isLossless = true,
                isSingle = true,
                isExplicit = false,
                lyricsText = "Dancing under neon midnight rain tonight",
                moodsText = "Chill Nocturnal"
            ),
            SongStatsEntity(
                songId = 2L,
                totalListens = 12,
                firstPlayedAt = nowMs - (4L * 86_400_000L),
                lastPlayedAt = nowMs - (2L * 86_400_000L),
                favouritedAt = 0L,
                playedPercentage = 90.0,
                sampleRate = 44100,
                bitDepth = 16,
                trackTotal = 10,
                discNumber = 1,
                discTotal = 2,
                composer = "Pulse Studio",
                style = "ElectroPop",
                comment = "Radio edit",
                language = "English",
                format = "MP3",
                fileName = "sunburst_drive.mp3",
                fileNameNoExt = "sunburst_drive",
                fileExtension = "mp3",
                isLossless = false,
                isSingle = false,
                isExplicit = true,
                lyricsText = "Sunlight speeding down the coastal highway",
                moodsText = "Upbeat Energetic"
            ),
            SongStatsEntity(
                songId = 3L,
                totalListens = 25,
                firstPlayedAt = nowMs - (60L * 86_400_000L),
                lastPlayedAt = nowMs - (15L * 86_400_000L),
                favouritedAt = nowMs - (45L * 86_400_000L),
                playedPercentage = 10.0,
                sampleRate = 48000,
                bitDepth = 16,
                trackTotal = 12,
                discNumber = 2,
                discTotal = 2,
                composer = "Elena Folk",
                style = "Indie Folk",
                comment = "Unplugged session",
                language = "Bangla",
                format = "M4A",
                fileName = "acoustic_quiet.m4a",
                fileNameNoExt = "acoustic_quiet",
                fileExtension = "m4a",
                isLossless = false,
                isSingle = false,
                isExplicit = false,
                lyricsText = "Silent river whispers through old wooden pines",
                moodsText = "Calm Melancholy"
            ),
            SongStatsEntity(
                songId = 4L,
                totalListens = 0,
                firstPlayedAt = 0L,
                lastPlayedAt = 0L,
                favouritedAt = 0L,
                playedPercentage = 0.0,
                sampleRate = 48000,
                bitDepth = 24,
                trackTotal = 8,
                discNumber = 1,
                discTotal = 1,
                composer = "SubZero",
                style = "Dubstep",
                comment = "Club mix",
                language = "Instrumental",
                format = "WAV",
                fileName = "deep_bass_club.wav",
                fileNameNoExt = "deep_bass_club",
                fileExtension = "wav",
                isLossless = true,
                isSingle = false,
                isExplicit = true,
                lyricsText = "",
                moodsText = "Dark"
            )
        )
        dao.upsertSongStatsList(stats)

        dao.upsertSongTextFtsList(
            stats.map { SongTextFtsEntity(rowId = it.songId, lyricsText = it.lyricsText, moodsText = it.moodsText) }
        )

        val plId = dao.insertPlaylist(PlaylistEntity(name = "Workout"))
        dao.insertPlaylistSongs(listOf(PlaylistSongCrossRef(playlistId = plId, songId = 2L, sortOrder = 0)))

        // Play history entries for between-dates & first/last listen tests
        dao.insertPlayHistory(PlayHistoryEntity(songId = 2L, playedAt = nowMs - (4L * 86_400_000L)))
        dao.insertPlayHistory(PlayHistoryEntity(songId = 2L, playedAt = nowMs - (2L * 86_400_000L)))
        dao.insertPlayHistory(PlayHistoryEntity(songId = 3L, playedAt = nowMs - (60L * 86_400_000L)))
        dao.insertPlayHistory(PlayHistoryEntity(songId = 3L, playedAt = nowMs - (15L * 86_400_000L)))
    }

    private suspend fun evalIds(playlist: SmartPlaylist): List<Long> {
        val query = SmartPlaylistQueryBuilder.buildSongsQuery(playlist, nowMs)
        return dao.observeSongsByRawQuery(query).first().map { it.id }
    }

    private suspend fun evalCount(playlist: SmartPlaylist): Int {
        val query = SmartPlaylistQueryBuilder.buildCountQuery(playlist, nowMs)
        return dao.observeCountByRawQuery(query).first()
    }

    @Test
    fun nestedGroupsAndRecentUnlistenedRuleEvaluatesAccurately() = runBlocking {
        // Matches screenshot logic: Group 1 (Any Listen Missing) AND Group 2 (Date Added Within Last 10 Days)
        val smart = SmartPlaylist(
            id = "recent_unlistened",
            name = "Recent Unlistened 10d",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.ANY_LISTEN, operator = RuleOperator.MISSING, value = RuleValue.EmptyDatePresenceValue)
                    )
                ),
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(
                            field = RuleField.DATE_ADDED,
                            operator = RuleOperator.WITHIN_LAST,
                            value = RuleValue.RelativeDateValue(amount = 10, unit = DateRelativeUnit.DAYS)
                        )
                    )
                )
            )
        )
        // Song 1 is 3d old + unlistened; Song 4 is 20d old + unlistened; Song 2 is 5d old + listened -> only Song 1 matches
        assertEquals(listOf(1L), evalIds(smart))
        assertEquals(1, evalCount(smart))

        // Switch top-level to ANY (OR): matches (1, 4) unlistened OR (1, 2) within last 10d -> 1, 2, 4
        val anyTop = smart.copy(groupMatchType = MatchType.ANY, sortBy = SmartSortOption.TITLE_ASC)
        assertEquals(listOf(4L, 1L, 2L), evalIds(anyTop)) // Deep Bass Club, Midnight Rain, Sunburst Drive
    }

    @Test
    fun evaluatesDateNumberBooleanTextAndFts4Rules() = runBlocking {
        // 1. FTS4 Lyrics CONTAINS + DOES_NOT_CONTAIN
        val lyricsMatch = SmartPlaylist(
            name = "Neon Lyrics",
            groups = listOf(
                RuleGroup(
                    rules = listOf(
                        Rule(field = RuleField.LYRICS, operator = RuleOperator.CONTAINS, value = RuleValue.TextValue("neon"))
                    )
                )
            )
        )
        assertEquals(listOf(1L), evalIds(lyricsMatch))

        val moodNotDark = SmartPlaylist(
            name = "No Dark Mood",
            sortBy = SmartSortOption.TITLE_ASC,
            groups = listOf(
                RuleGroup(
                    rules = listOf(
                        Rule(field = RuleField.MOODS, operator = RuleOperator.DOES_NOT_CONTAIN, value = RuleValue.TextValue("dark"))
                    )
                )
            )
        )
        assertEquals(listOf(3L, 1L, 2L), evalIds(moodNotDark))

        // 2. Boolean conditions: Lossless IS True AND Explicit IS False
        val cleanLossless = SmartPlaylist(
            name = "Clean Lossless",
            groups = listOf(
                RuleGroup(
                    rules = listOf(
                        Rule(field = RuleField.LOSSLESS, operator = RuleOperator.IS, value = RuleValue.BooleanValue(true)),
                        Rule(field = RuleField.EXPLICIT, operator = RuleOperator.IS, value = RuleValue.BooleanValue(false))
                    )
                )
            )
        )
        assertEquals(listOf(1L), evalIds(cleanLossless))

        // Single IS True
        val singlesOnly = SmartPlaylist(
            name = "Singles",
            groups = listOf(
                RuleGroup(
                    rules = listOf(
                        Rule(field = RuleField.SINGLE, operator = RuleOperator.IS, value = RuleValue.BooleanValue(true))
                    )
                )
            )
        )
        assertEquals(listOf(1L), evalIds(singlesOnly))

        // 3. Numeric: Bit Depth >= 24 AND Sample Rate >= 48000, sorted by duration DESC
        val hiRes = SmartPlaylist(
            name = "Hi-Res",
            sortBy = SmartSortOption.DURATION_DESC,
            groups = listOf(
                RuleGroup(
                    rules = listOf(
                        Rule(field = RuleField.BIT_DEPTH, operator = RuleOperator.GREATER_OR_EQUAL, value = RuleValue.NumberValue(24.0)),
                        Rule(field = RuleField.SAMPLE_RATE, operator = RuleOperator.GREATER_OR_EQUAL, value = RuleValue.NumberValue(48000.0))
                    )
                )
            )
        )
        assertEquals(listOf(1L, 4L), evalIds(hiRes))

        // 4. Playlists count == 1 (only Song 2)
        val inPlaylist = SmartPlaylist(
            name = "In Playlists",
            groups = listOf(
                RuleGroup(
                    rules = listOf(
                        Rule(field = RuleField.PLAYLISTS_COUNT, operator = RuleOperator.EQUALS_NUM, value = RuleValue.NumberValue(1.0))
                    )
                )
            )
        )
        assertEquals(listOf(2L), evalIds(inPlaylist))

        // 5. Total Listens Between Dates: last 7 days >= 2 plays -> Song 2 has 2 plays in last 7 days
        val recentBurst = SmartPlaylist(
            name = "Weekly Replay",
            groups = listOf(
                RuleGroup(
                    rules = listOf(
                        Rule(
                            field = RuleField.TOTAL_LISTENS_BETWEEN_DATES,
                            operator = RuleOperator.GREATER_OR_EQUAL,
                            value = RuleValue.NumberValue(
                                number = 2.0,
                                startDateEpochMs = nowMs - 7L * 86_400_000L,
                                endDateEpochMs = nowMs
                            )
                        )
                    )
                )
            )
        )
        assertEquals(listOf(2L), evalIds(recentBurst))

        // 6. Extended Text fields & Limit
        val limitedFavs = SmartPlaylist(
            name = "Top Rated",
            limit = 2,
            sortBy = SmartSortOption.RATING_DESC,
            groups = listOf(
                RuleGroup(
                    rules = listOf(
                        Rule(field = RuleField.RATING, operator = RuleOperator.GREATER_OR_EQUAL, value = RuleValue.NumberValue(3.0))
                    )
                )
            )
        )
        assertEquals(listOf(1L, 2L), evalIds(limitedFavs))
        assertEquals(2, evalCount(limitedFavs))

        // 7. Language & Extension
        val banglaSongs = SmartPlaylist(
            name = "Bangla Tracks",
            groups = listOf(
                RuleGroup(
                    rules = listOf(
                        Rule(field = RuleField.LANGUAGE, operator = RuleOperator.EQUALS_TEXT, value = RuleValue.TextValue("bangla")),
                        Rule(field = RuleField.EXTENSION, operator = RuleOperator.EQUALS_TEXT, value = RuleValue.TextValue("m4a"))
                    )
                )
            )
        )
        assertEquals(listOf(3L), evalIds(banglaSongs))
    }

    @Test
    fun reactiveFlowUpdatesImmediatelyWhenSongStatsOrFavoriteChanges() = runBlocking {
        val favSmart = SmartPlaylist(
            name = "Favourites",
            sortBy = SmartSortOption.TITLE_ASC,
            groups = listOf(
                RuleGroup(
                    rules = listOf(
                        Rule(field = RuleField.FAVOURITE, operator = RuleOperator.IS, value = RuleValue.BooleanValue(true))
                    )
                )
            )
        )
        // Initially songs 1 & 3 are favorite
        assertEquals(listOf(3L, 1L), evalIds(favSmart))

        // Toggle favorite on Song 2
        dao.setFavorite(2L, true)
        assertEquals(listOf(3L, 1L, 2L), evalIds(favSmart))
    }

    @Test
    fun smartPlaylistEntityRoundTripsAllFieldsAndRules() = runBlocking {
        val original = SmartPlaylist(
            id = "smart_persist_1",
            name = "Gym Mix",
            groupMatchType = MatchType.ANY,
            groups = listOf(
                RuleGroup(
                    id = "g1",
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(
                            id = "r1",
                            field = RuleField.BITRATE,
                            operator = RuleOperator.GREATER_OR_EQUAL,
                            value = RuleValue.NumberValue(320.0)
                        ),
                        Rule(
                            id = "r2",
                            field = RuleField.MOODS,
                            operator = RuleOperator.CONTAINS,
                            value = RuleValue.TextValue("Energetic")
                        )
                    )
                )
            ),
            limit = 25,
            sortBy = SmartSortOption.MOST_PLAYED,
            createdAt = 1_700_000_000_000L,
            lastPlayedAt = 1_700_000_100_000L
        )
        dao.upsertSmartPlaylist(SmartPlaylistEntity.fromDomain(original))
        val loaded = dao.getSmartPlaylistById("smart_persist_1")?.toDomain()
        assertEquals(original, loaded)
    }

    @Test
    fun migration12To13CreatesSmartTablesAndBackfillsStats() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_12_13_test.db"
        context.deleteDatabase(dbName)

        // Create a v12 database manually using FrameworkSQLiteOpenHelperFactory
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(12) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE songs (
                            id INTEGER PRIMARY KEY NOT NULL,
                            title TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumArtist TEXT NOT NULL,
                            album TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            artistId INTEGER NOT NULL,
                            genre TEXT NOT NULL,
                            year INTEGER NOT NULL,
                            durationMs INTEGER NOT NULL,
                            contentUri TEXT NOT NULL,
                            filePath TEXT NOT NULL,
                            folderPath TEXT NOT NULL,
                            folderName TEXT NOT NULL,
                            mimeType TEXT NOT NULL,
                            sizeBytes INTEGER NOT NULL,
                            dateAddedSec INTEGER NOT NULL,
                            dateModifiedSec INTEGER NOT NULL,
                            isFavorite INTEGER NOT NULL,
                            playCount INTEGER NOT NULL,
                            lastPlayedAt INTEGER NOT NULL,
                            trackNumber INTEGER NOT NULL,
                            bitrate INTEGER NOT NULL,
                            hasLyrics INTEGER NOT NULL,
                            isTrashed INTEGER NOT NULL,
                            trashedAt INTEGER NOT NULL,
                            isHidden INTEGER NOT NULL,
                            mood TEXT NOT NULL,
                            rating INTEGER NOT NULL,
                            lastPlaybackPositionMs INTEGER NOT NULL,
                            trackKey TEXT NOT NULL,
                            hasArtwork INTEGER NOT NULL,
                            artworkExtracted INTEGER NOT NULL,
                            extractedAt INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX index_songs_albumId ON songs (albumId)")
                    db.execSQL("CREATE INDEX index_songs_artistId ON songs (artistId)")
                    db.execSQL("CREATE INDEX index_songs_folderPath ON songs (folderPath)")
                    db.execSQL("CREATE INDEX index_songs_title ON songs (title)")
                    db.execSQL("CREATE INDEX index_songs_artist ON songs (artist)")
                    db.execSQL("CREATE INDEX index_songs_album ON songs (album)")
                    db.execSQL("CREATE INDEX index_songs_trackKey ON songs (trackKey)")
                    db.execSQL("CREATE INDEX index_songs_artworkExtracted ON songs (artworkExtracted)")
                    db.execSQL("CREATE INDEX index_songs_isTrashed ON songs (isTrashed)")
                    db.execSQL("CREATE INDEX index_songs_isHidden ON songs (isHidden)")
                    db.execSQL("CREATE INDEX index_songs_isFavorite ON songs (isFavorite)")
                    db.execSQL("CREATE INDEX index_songs_lastPlayedAt ON songs (lastPlayedAt)")
                    db.execSQL("CREATE INDEX index_songs_playCount ON songs (playCount)")
                    db.execSQL("CREATE INDEX index_songs_dateAddedSec ON songs (dateAddedSec)")
                    db.execSQL("CREATE INDEX index_songs_isTrashed_isHidden_dateAddedSec ON songs (isTrashed, isHidden, dateAddedSec)")
                    db.execSQL("CREATE INDEX index_songs_isTrashed_isHidden_lastPlayedAt ON songs (isTrashed, isHidden, lastPlayedAt)")
                    db.execSQL("CREATE INDEX index_songs_isTrashed_isHidden_playCount_lastPlayedAt ON songs (isTrashed, isHidden, playCount, lastPlayedAt)")
                    db.execSQL("CREATE INDEX index_songs_isTrashed_isHidden_isFavorite ON songs (isTrashed, isHidden, isFavorite)")
                    db.execSQL("CREATE UNIQUE INDEX index_songs_contentUri ON songs (contentUri)")
                    db.execSQL("CREATE TABLE playlists (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, createdAt INTEGER NOT NULL, lastPlayedAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE playlist_songs (playlistId INTEGER NOT NULL, songId INTEGER NOT NULL, sortOrder INTEGER NOT NULL, PRIMARY KEY(playlistId, songId))")
                    db.execSQL("CREATE INDEX index_playlist_songs_playlistId ON playlist_songs (playlistId)")
                    db.execSQL("CREATE INDEX index_playlist_songs_songId ON playlist_songs (songId)")
                    db.execSQL("CREATE TABLE play_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, songId INTEGER NOT NULL, playedAt INTEGER NOT NULL)")
                    db.execSQL("CREATE INDEX index_play_history_playedAt ON play_history (playedAt)")
                    db.execSQL("CREATE TABLE search_history (query TEXT PRIMARY KEY NOT NULL, searchedAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE saved_queue (positionIndex INTEGER PRIMARY KEY NOT NULL, songId INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE track_tag_overrides (songId INTEGER PRIMARY KEY NOT NULL, title TEXT, artist TEXT, album TEXT, genre TEXT, year INTEGER, trackNumber INTEGER, customArtworkPath TEXT, artworkCleared INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE videos (id TEXT PRIMARY KEY NOT NULL, contentUri TEXT NOT NULL, title TEXT NOT NULL, durationMs INTEGER NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, sizeBytes INTEGER NOT NULL, mimeType TEXT NOT NULL, folderName TEXT NOT NULL, dateAddedSec INTEGER NOT NULL, dateModifiedSec INTEGER NOT NULL, thumbnailPath TEXT, lastPositionMs INTEGER NOT NULL, lastPlayedAt INTEGER NOT NULL, isFavorite INTEGER NOT NULL, rating INTEGER NOT NULL, mood TEXT NOT NULL)")
                    db.execSQL("CREATE UNIQUE INDEX index_videos_contentUri ON videos (contentUri)")
                    db.execSQL("CREATE INDEX index_videos_folderName ON videos (folderName)")
                    db.execSQL("CREATE INDEX index_videos_dateAddedSec ON videos (dateAddedSec)")
                    db.execSQL("CREATE INDEX index_videos_lastPlayedAt ON videos (lastPlayedAt)")

                    db.execSQL(
                        """
                        INSERT INTO songs (
                            id, title, artist, albumArtist, album, albumId, artistId, genre, year,
                            durationMs, contentUri, filePath, folderPath, folderName, mimeType,
                            sizeBytes, dateAddedSec, dateModifiedSec, isFavorite, playCount, lastPlayedAt,
                            trackNumber, bitrate, hasLyrics, isTrashed, trashedAt, isHidden, mood,
                            rating, lastPlaybackPositionMs, trackKey, hasArtwork, artworkExtracted, extractedAt
                        ) VALUES (
                            101, 'Legacy FLAC', 'Artist', 'Artist', 'Album', 1, 1, 'Rock', 2020,
                            200000, 'content://audio/101', '/Music/legacy.flac', '/Music', 'Music', 'audio/flac',
                            10000000, 1700000000, 1700000000, 1, 7, 1700050000000,
                            1, 1411, 0, 0, 0, 0, 'Energetic',
                            5, 100000, 'key101', 0, 0, 0
                        )
                        """.trimIndent()
                    )
                    db.execSQL("INSERT INTO play_history (songId, playedAt) VALUES (101, 1700010000000)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        factory.create(config).writableDatabase.close()

        // Open via Room at v13 with MIGRATION_12_13
        val migratedDb = Room.databaseBuilder(context, MikaDatabase::class.java, dbName)
            .addMigrations(
                MikaDatabase.MIGRATION_12_13,
                MikaDatabase.MIGRATION_13_14,
                MikaDatabase.MIGRATION_14_15,
                MikaDatabase.MIGRATION_15_16
            )
            .allowMainThreadQueries()
            .build()

        try {
            val writable = migratedDb.openHelper.writableDatabase
            writable.query("SELECT isLossless, moodsText, format, firstPlayedAt FROM song_stats WHERE songId = 101").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
                assertEquals("Energetic", c.getString(1))
                assertEquals("FLAC", c.getString(2))
                assertEquals(1_700_010_000_000L, c.getLong(3))
            }
            writable.query("SELECT rowid FROM song_text_fts WHERE song_text_fts MATCH 'moodsText:energetic*'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(101L, c.getLong(0))
            }
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun builderUiUpdatesMatchModeAddsGroupAndRuleAndSaves() {
        var currentDraft = SmartPlaylist(
            id = "builder_test",
            name = "My Mix",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    id = "g0",
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(
                            id = "r0",
                            field = RuleField.ANY_LISTEN,
                            operator = RuleOperator.MISSING,
                            value = RuleValue.EmptyDatePresenceValue
                        )
                    )
                )
            )
        )
        var savedCalled = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                val state = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(currentDraft) }
                SmartPlaylistBuilderContent(
                    draft = state.value,
                    isEditingExisting = false,
                    liveCount = 13,
                    onUpdateDraft = {
                        state.value = it
                        currentDraft = it
                    },
                    onSave = { savedCalled = true },
                    onCancel = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("smart_builder_live_count").assertTextContains("13 Tracks")
        composeTestRule.onNodeWithTag("smart_group_match_any").performClick()
        composeTestRule.waitForIdle()
        assertEquals(MatchType.ANY, currentDraft.groupMatchType)

        composeTestRule.onNodeWithTag("add_group_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(2, currentDraft.groups.size)

        // Open Rule Editor on first group
        composeTestRule.onNodeWithTag("add_rule_btn_0").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_rule_editor_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rule_editor_save").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(2, currentDraft.groups[0].rules.size)

        // Update name and save
        composeTestRule.onNodeWithTag("smart_playlist_name_input").performScrollTo().performTextReplacement("Night Vibes")
        composeTestRule.onNodeWithTag("smart_builder_save").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(savedCalled)
        assertEquals("Night Vibes", currentDraft.name)
    }

    @Test
    fun detailScreenShowsFriendlyBanglaEmptyStateWhenZeroMatches() {
        val emptySmart = SmartPlaylistWithSongs(
            smartPlaylist = SmartPlaylist(id = "empty_1", name = "No Match"),
            songs = emptyList(),
            matchingCount = 0
        )
        var editClicked = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SmartPlaylistDetailScreen(
                    smartPlaylistWithSongs = emptySmart,
                    currentSongId = null,
                    isPlaying = false,
                    onBack = {},
                    onPlayAll = { _, _ -> },
                    onPlaySong = { _, _ -> },
                    onEditRules = { editClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("smart_detail_play_all").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("smart_playlist_detail_screen")
            .performScrollToNode(hasTestTag("smart_playlist_empty_state"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_playlist_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("কোনো গান মিলেনি, নিয়ম পরিবর্তন করে দেখুন").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_detail_edit_rules_empty").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(editClicked)
    }

    @Test
    fun playlistsScreenDisplaysSmartButtonAndSmartBadgeCard() {
        val item = SmartPlaylistWithSongs(
            smartPlaylist = SmartPlaylist(
                id = "spl_ui_1",
                name = "Resent Unlisten = 10d",
                groups = listOf(RuleGroup(rules = listOf(Rule(field = RuleField.ANY_LISTEN, operator = RuleOperator.MISSING, value = RuleValue.EmptyDatePresenceValue))))
            ),
            songs = emptyList(),
            matchingCount = 0
        )
        var createSmartClicked = false
        var openedId: String? = null

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                PlaylistsScreen(
                    playlists = emptyList(),
                    favoritesCount = 0,
                    lyricsCount = 0,
                    mostPlayedCount = 0,
                    recentlyPlayedCount = 0,
                    onCreatePlaylist = {},
                    onRenamePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onOpenPlaylist = {},
                    onOpenCollection = {},
                    smartPlaylists = listOf(item),
                    onCreateSmartPlaylist = { createSmartClicked = true },
                    onOpenSmartPlaylist = { openedId = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("playlists_screen")
            .performScrollToNode(hasTestTag("playlists_tab_smart"))
        composeTestRule.onNodeWithTag("playlists_tab_smart").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("playlists_screen")
            .performScrollToNode(hasTestTag("create_playlist_button"))
        composeTestRule.onNodeWithTag("create_playlist_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_menu_smart").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(createSmartClicked)

        composeTestRule.onNodeWithTag("playlists_screen")
            .performScrollToNode(hasTestTag("smart_playlist_card_spl_ui_1"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_playlist_badge_spl_ui_1", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_playlist_card_spl_ui_1").performClick()
        composeTestRule.waitForIdle()
        assertEquals("spl_ui_1", openedId)
    }

    @Test
    fun `database migrates cleanly from v14 to v15 preserving playlists and smart_playlists`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "mika_test_v14_to_v15.db"
        context.deleteDatabase(dbName)

        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(14) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE songs (
                            id INTEGER PRIMARY KEY NOT NULL,
                            title TEXT NOT NULL,
                            artist TEXT NOT NULL,
                            albumArtist TEXT NOT NULL,
                            album TEXT NOT NULL,
                            albumId INTEGER NOT NULL,
                            artistId INTEGER NOT NULL,
                            genre TEXT NOT NULL,
                            year INTEGER NOT NULL,
                            durationMs INTEGER NOT NULL,
                            contentUri TEXT NOT NULL,
                            filePath TEXT NOT NULL,
                            folderPath TEXT NOT NULL,
                            folderName TEXT NOT NULL,
                            mimeType TEXT NOT NULL,
                            sizeBytes INTEGER NOT NULL,
                            dateAddedSec INTEGER NOT NULL,
                            dateModifiedSec INTEGER NOT NULL,
                            isFavorite INTEGER NOT NULL,
                            playCount INTEGER NOT NULL,
                            lastPlayedAt INTEGER NOT NULL,
                            trackNumber INTEGER NOT NULL,
                            bitrate INTEGER NOT NULL,
                            hasLyrics INTEGER NOT NULL,
                            isTrashed INTEGER NOT NULL,
                            trashedAt INTEGER NOT NULL,
                            isHidden INTEGER NOT NULL,
                            mood TEXT NOT NULL,
                            rating INTEGER NOT NULL,
                            lastPlaybackPositionMs INTEGER NOT NULL,
                            trackKey TEXT NOT NULL,
                            hasArtwork INTEGER NOT NULL,
                            artworkExtracted INTEGER NOT NULL,
                            extractedAt INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL("CREATE INDEX index_songs_albumId ON songs (albumId)")
                    db.execSQL("CREATE INDEX index_songs_artistId ON songs (artistId)")
                    db.execSQL("CREATE INDEX index_songs_folderPath ON songs (folderPath)")
                    db.execSQL("CREATE INDEX index_songs_title ON songs (title)")
                    db.execSQL("CREATE INDEX index_songs_artist ON songs (artist)")
                    db.execSQL("CREATE INDEX index_songs_album ON songs (album)")
                    db.execSQL("CREATE INDEX index_songs_trackKey ON songs (trackKey)")
                    db.execSQL("CREATE INDEX index_songs_artworkExtracted ON songs (artworkExtracted)")
                    db.execSQL("CREATE INDEX index_songs_isTrashed ON songs (isTrashed)")
                    db.execSQL("CREATE INDEX index_songs_isHidden ON songs (isHidden)")
                    db.execSQL("CREATE INDEX index_songs_isFavorite ON songs (isFavorite)")
                    db.execSQL("CREATE INDEX index_songs_lastPlayedAt ON songs (lastPlayedAt)")
                    db.execSQL("CREATE INDEX index_songs_playCount ON songs (playCount)")
                    db.execSQL("CREATE INDEX index_songs_dateAddedSec ON songs (dateAddedSec)")
                    db.execSQL("CREATE INDEX index_songs_isTrashed_isHidden_dateAddedSec ON songs (isTrashed, isHidden, dateAddedSec)")
                    db.execSQL("CREATE INDEX index_songs_isTrashed_isHidden_lastPlayedAt ON songs (isTrashed, isHidden, lastPlayedAt)")
                    db.execSQL("CREATE INDEX index_songs_isTrashed_isHidden_playCount_lastPlayedAt ON songs (isTrashed, isHidden, playCount, lastPlayedAt)")
                    db.execSQL("CREATE INDEX index_songs_isTrashed_isHidden_isFavorite ON songs (isTrashed, isHidden, isFavorite)")
                    db.execSQL("CREATE UNIQUE INDEX index_songs_contentUri ON songs (contentUri)")
                    db.execSQL("CREATE TABLE playlists (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, createdAt INTEGER NOT NULL, lastPlayedAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE playlist_songs (playlistId INTEGER NOT NULL, songId INTEGER NOT NULL, sortOrder INTEGER NOT NULL, PRIMARY KEY(playlistId, songId))")
                    db.execSQL("CREATE INDEX index_playlist_songs_playlistId ON playlist_songs (playlistId)")
                    db.execSQL("CREATE INDEX index_playlist_songs_songId ON playlist_songs (songId)")
                    db.execSQL("CREATE TABLE play_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, songId INTEGER NOT NULL, playedAt INTEGER NOT NULL)")
                    db.execSQL("CREATE INDEX index_play_history_playedAt ON play_history (playedAt)")
                    db.execSQL("CREATE TABLE search_history (query TEXT PRIMARY KEY NOT NULL, searchedAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE saved_queue (positionIndex INTEGER PRIMARY KEY NOT NULL, songId INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE track_tag_overrides (songId INTEGER PRIMARY KEY NOT NULL, title TEXT, artist TEXT, album TEXT, genre TEXT, year INTEGER, trackNumber INTEGER, customArtworkPath TEXT, artworkCleared INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE videos (id TEXT PRIMARY KEY NOT NULL, contentUri TEXT NOT NULL, title TEXT NOT NULL, durationMs INTEGER NOT NULL, width INTEGER NOT NULL, height INTEGER NOT NULL, sizeBytes INTEGER NOT NULL, mimeType TEXT NOT NULL, folderName TEXT NOT NULL, dateAddedSec INTEGER NOT NULL, dateModifiedSec INTEGER NOT NULL, thumbnailPath TEXT, lastPositionMs INTEGER NOT NULL, lastPlayedAt INTEGER NOT NULL, isFavorite INTEGER NOT NULL, rating INTEGER NOT NULL, mood TEXT NOT NULL)")
                    db.execSQL("CREATE UNIQUE INDEX index_videos_contentUri ON videos (contentUri)")
                    db.execSQL("CREATE INDEX index_videos_folderName ON videos (folderName)")
                    db.execSQL("CREATE INDEX index_videos_dateAddedSec ON videos (dateAddedSec)")
                    db.execSQL("CREATE INDEX index_videos_lastPlayedAt ON videos (lastPlayedAt)")
                    MikaDatabase.MIGRATION_12_13.migrate(db)
                    MikaDatabase.MIGRATION_13_14.migrate(db)
                    db.execSQL("INSERT INTO playlists (id, name, createdAt, lastPlayedAt) VALUES (7, 'Legacy', 123456, 789)")
                    db.execSQL("INSERT INTO smart_playlists (id, name, groupMatchType, groupsJson, trackLimit, sortBy, createdAt, lastPlayedAt) VALUES ('s7', 'Smart7', 'ALL', '[]', NULL, 'DATE_ADDED_DESC', 123456, 0)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        factory.create(config).writableDatabase.close()

        val roomDb = Room.databaseBuilder(context, MikaDatabase::class.java, dbName)
            .addMigrations(MikaDatabase.MIGRATION_14_15, MikaDatabase.MIGRATION_15_16)
            .allowMainThreadQueries()
            .build()
        try {
            val writable = roomDb.openHelper.writableDatabase
            writable.query("SELECT updatedAt FROM playlists WHERE id = 7").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(123456L, c.getLong(0))
            }
            writable.query("SELECT updatedAt, extraConfigJson FROM smart_playlists WHERE id = 's7'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(123456L, c.getLong(0))
                assertEquals("{}", c.getString(1))
            }
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `playlists screen keeps quick collections visible across all tabs and shows mixed unified list without subheaders`() {
        val normal = Playlist(id = 1L, name = "Alpha Mix", createdAt = 100L, lastPlayedAt = 0L, updatedAt = 500L)
        val smart = SmartPlaylistWithSongs(
            smartPlaylist = SmartPlaylist(id = "spl_1", name = "Beta Smart", updatedAt = 600L),
            songs = emptyList(),
            matchingCount = 3
        )
        val unified = listOf(
            UnifiedPlaylistEntry.Smart(smart),
            UnifiedPlaylistEntry.Normal(normal)
        )

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                PlaylistsScreen(
                    playlists = listOf(normal),
                    favoritesCount = 1,
                    lyricsCount = 2,
                    mostPlayedCount = 3,
                    recentlyPlayedCount = 4,
                    onCreatePlaylist = {},
                    onRenamePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onOpenPlaylist = {},
                    onOpenCollection = {},
                    smartPlaylists = listOf(smart),
                    unifiedEntries = unified,
                    currentSortField = PlaylistSortField.UPDATED_AT,
                    currentSortDirection = SortDirection.DESCENDING,
                    onSelectSort = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        // All tab keeps Quick Collections visible and renders both entries without subheaders
        composeTestRule.onNodeWithTag("default_playlists_grid").assertIsDisplayed()
        composeTestRule.onNodeWithText("Normal Playlists").assertDoesNotExist()
        composeTestRule.onNodeWithText("Smart Playlists").assertDoesNotExist()
        composeTestRule.onNodeWithTag("playlists_screen").performScrollToNode(hasTestTag("smart_playlist_card_spl_1"))
        composeTestRule.onNodeWithTag("smart_playlist_card_spl_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("playlists_screen").performScrollToNode(hasTestTag("playlist_card_1"))
        composeTestRule.onNodeWithTag("playlist_card_1").assertIsDisplayed()

        // Switch to Normal tab: Quick Collections remains visible above tabs
        composeTestRule.onNodeWithTag("playlists_screen").performScrollToNode(hasTestTag("playlists_tab_normal"))
        composeTestRule.onNodeWithTag("playlists_tab_normal").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playlists_screen").performScrollToNode(hasTestTag("default_playlists_grid"))
        composeTestRule.onNodeWithTag("default_playlists_grid").assertIsDisplayed()

        // Switch to Smart tab: Quick Collections still remains visible
        composeTestRule.onNodeWithTag("playlists_screen").performScrollToNode(hasTestTag("playlists_tab_smart"))
        composeTestRule.onNodeWithTag("playlists_tab_smart").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playlists_screen").performScrollToNode(hasTestTag("default_playlists_grid"))
        composeTestRule.onNodeWithTag("default_playlists_grid").assertIsDisplayed()
    }

    @Test
    fun `smart builder validates duplicate playlist names case-insensitively and confirms duplicate rules`() {
        val existing = SmartPlaylist(
            id = "spl_existing",
            name = "Existing Rules",
            groups = listOf(
                RuleGroup(
                    id = "g1",
                    rules = listOf(
                        Rule(
                            id = "r1",
                            field = RuleField.FAVOURITE,
                            operator = RuleOperator.IS,
                            value = RuleValue.BooleanValue(true)
                        )
                    )
                )
            )
        )
        val initialDraft = SmartPlaylist(
            id = "spl_new",
            name = "Draft Init",
            groups = existing.groups
        )
        var saveCount = 0

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                SmartPlaylistBuilderDialog(
                    initialPlaylist = initialDraft,
                    observeLiveCount = { kotlinx.coroutines.flow.flowOf(2) },
                    onSave = { saveCount++ },
                    onDismiss = {},
                    existingPlaylists = listOf(existing),
                    existingNamesLowercase = setOf("existing rules")
                )
            }
        }
        composeTestRule.waitForIdle()

        // Typing a duplicate name (case-insensitive) shows Bangla error and disables save
        composeTestRule.onNodeWithTag("smart_playlist_name_input").performScrollTo().performTextReplacement("existing rules")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("এই নামে প্লেলিস্ট আগেই আছে").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_builder_save").assertIsNotEnabled()

        // Change to unique name -> save enabled -> clicking triggers duplicate-rule confirmation
        composeTestRule.onNodeWithTag("smart_playlist_name_input").performScrollTo().performTextReplacement("Unique Name")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_builder_save").performScrollTo().assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("একই নিয়মের প্লেলিস্ট আগেই আছে। তবুও তৈরি করবেন?").assertIsDisplayed()
        assertEquals(0, saveCount)

        composeTestRule.onNodeWithText("তবুও তৈরি করো").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, saveCount)
    }

    @Test
    fun `smart engine supports regex, weeks, negation, disabled rules, nested child groups, duration caps, and manual freeze refresh`() = runBlocking {
        val allSongs = dao.observeAllSongs().first().map { it.toDomain() }
        val statsById = dao.getAllSongStatsOnce().associateBy { it.songId }

        // REGEX + isNegated + disabled + WEEKS + nested childGroup
        val advancedPlaylist = SmartPlaylist(
            id = "adv_1",
            name = "Advanced Query",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    id = "root",
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(
                            id = "regex_title",
                            field = RuleField.TITLE,
                            operator = RuleOperator.REGEX,
                            value = RuleValue.TextValue("^(Midnight|Sunburst)"),
                            isNegated = false,
                            isEnabled = true
                        ),
                        Rule(
                            id = "disabled_ignore",
                            field = RuleField.TITLE,
                            operator = RuleOperator.EQUALS_TEXT,
                            value = RuleValue.TextValue("Impossible"),
                            isEnabled = false
                        )
                    ),
                    childGroups = listOf(
                        RuleGroup(
                            id = "nested",
                            matchType = MatchType.ALL,
                            rules = listOf(
                                Rule(
                                    id = "days_added",
                                    field = RuleField.DATE_ADDED,
                                    operator = RuleOperator.WITHIN_LAST,
                                    value = RuleValue.RelativeDateValue(1, DateRelativeUnit.DAYS)
                                ),
                                Rule(
                                    id = "not_pop",
                                    field = RuleField.GENRE,
                                    operator = RuleOperator.EQUALS_TEXT,
                                    value = RuleValue.TextValue("Synthwave"),
                                    isNegated = true
                                )
                            )
                        )
                    )
                )
            )
        )
        val matched = SmartPlaylistQueryBuilder.evaluateSongs(
            allSongs = allSongs,
            playlist = advancedPlaylist,
            evalContext = SmartPlaylistQueryBuilder.EvaluationContext(statsBySongId = statsById, nowMs = nowMs)
        )
        // Song 1 is 3d ago, Song 2 is 5d ago -> neither matches within last 1 day
        assertTrue(matched.isEmpty())

        val withinOneWeek = advancedPlaylist.copy(
            groups = listOf(
                advancedPlaylist.groups.first().copy(
                    childGroups = listOf(
                        advancedPlaylist.groups.first().childGroups.first().copy(
                            rules = listOf(
                                Rule(
                                    id = "weeks_added",
                                    field = RuleField.DATE_ADDED,
                                    operator = RuleOperator.WITHIN_LAST,
                                    value = RuleValue.RelativeDateValue(1, DateRelativeUnit.WEEKS)
                                ),
                                Rule(
                                    id = "not_synth",
                                    field = RuleField.GENRE,
                                    operator = RuleOperator.EQUALS_TEXT,
                                    value = RuleValue.TextValue("Synthwave"),
                                    isNegated = true
                                )
                            )
                        )
                    )
                )
            )
        )
        val matchedOneWeek = SmartPlaylistQueryBuilder.evaluateSongs(
            allSongs = allSongs,
            playlist = withinOneWeek,
            evalContext = SmartPlaylistQueryBuilder.EvaluationContext(statsBySongId = statsById, nowMs = nowMs)
        )
        assertEquals(listOf(2L), matchedOneWeek.map { it.id })

        // Duration cap (song 1=240s=4m, song 2=180s=3m) -> 4 minutes cap keeps at most 1 song when ordered by duration desc
        val durationCapped = SmartPlaylist(
            id = "cap_1",
            name = "Short Mix",
            sortBy = SmartSortOption.DURATION_DESC,
            maxDurationMinutes = 4,
            limitSelectionMode = LimitSelectionMode.TOP_BY_SORT
        )
        val cappedSongs = SmartPlaylistQueryBuilder.evaluateSongs(
            allSongs = allSongs,
            playlist = durationCapped,
            evalContext = SmartPlaylistQueryBuilder.EvaluationContext(statsBySongId = statsById, nowMs = nowMs)
        )
        assertEquals(1, cappedSongs.size)

        // Manual freeze + refreshSmartPlaylist + normalizeDuplicatePlaylistNamesIfNeeded
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = MusicRepository(context, dao, SettingsDataStore(context))
        val frozen = SmartPlaylist(
            id = "frozen_1",
            name = "Frozen Mix",
            isAutoUpdate = false,
            groups = listOf(
                RuleGroup(
                    rules = listOf(
                        Rule(
                            field = RuleField.FAVOURITE,
                            operator = RuleOperator.IS,
                            value = RuleValue.BooleanValue(true)
                        )
                    )
                )
            )
        )
        repo.saveSmartPlaylist(frozen)
        val initialFrozen = repo.observeSmartPlaylistSongs(repo.getSmartPlaylistById("frozen_1")!!).first()
        val initialIds = initialFrozen.map { it.id }

        // Toggle song 2 to favorite -> frozen playlist shouldn't change until refreshSmartPlaylist()
        dao.setFavorite(2L, true)
        val stillFrozen = repo.observeSmartPlaylistSongs(repo.getSmartPlaylistById("frozen_1")!!).first()
        assertEquals(initialIds, stillFrozen.map { it.id })

        val refreshedCount = repo.refreshSmartPlaylist("frozen_1")
        assertTrue(refreshedCount > initialIds.size)

        // Duplicate name normalization appends (2) cleanly across normal & smart playlists
        dao.insertPlaylist(PlaylistEntity(name = "Shared Name", createdAt = 10L))
        dao.upsertSmartPlaylist(dev.sagor.mika.data.db.SmartPlaylistEntity.fromDomain(SmartPlaylist(id = "dup_s", name = "shared name", createdAt = 20L)))
        repo.normalizeDuplicatePlaylistNamesIfNeeded()
        val savedSmart = repo.getSmartPlaylistById("dup_s")!!
        assertEquals("shared name (2)", savedSmart.name)
    }

    @Test
    fun `widget settings screen omits dead arrangement dropdown and provides wallpaper toggle`() {
        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                WidgetSettingsScreen(
                    initialConfig = WidgetConfig(previewSize = WidgetPreviewSize.WIDE),
                    currentSong = null,
                    isPlaying = false,
                    artworkAccentPair = null,
                    onSave = {},
                    onReset = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_arrangement_dropdown").assertDoesNotExist()
        composeTestRule.onNodeWithTag("widget_preview_wallpaper_toggle").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
    }
}
