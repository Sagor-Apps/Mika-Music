package dev.sagor.mika.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        PlayHistoryEntity::class,
        SearchHistoryEntity::class,
        SavedQueueEntity::class,
        TrackTagOverrideEntity::class,
        VideoEntity::class,
        SmartPlaylistEntity::class,
        SongStatsEntity::class,
        SongTextFtsEntity::class,
        FavoriteRadioStationEntity::class
    ],
    version = 17,
    exportSchema = false
)
abstract class MikaDatabase : RoomDatabase() {
    abstract fun mikaDao(): MikaDao
    abstract fun radioStationDao(): RadioStationDao

    companion object {
        @Volatile
        private var INSTANCE: MikaDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN isTrashed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE songs ADD COLUMN trashedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN genre TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_tag_overrides` (
                        `songId` INTEGER NOT NULL,
                        `title` TEXT,
                        `artist` TEXT,
                        `album` TEXT,
                        `genre` TEXT,
                        `year` INTEGER,
                        `trackNumber` INTEGER,
                        `customArtworkPath` TEXT,
                        `artworkCleared` INTEGER NOT NULL DEFAULT 0,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`songId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_isTrashed` ON `songs` (`isTrashed`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_isFavorite` ON `songs` (`isFavorite`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_lastPlayedAt` ON `songs` (`lastPlayedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_playCount` ON `songs` (`playCount`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_dateAddedSec` ON `songs` (`dateAddedSec`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_history_playedAt` ON `play_history` (`playedAt`)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_isHidden` ON `songs` (`isHidden`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN mood TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE songs ADD COLUMN rating INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN lastPlaybackPositionMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_isTrashed_isHidden_dateAddedSec` ON `songs` (`isTrashed`, `isHidden`, `dateAddedSec`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_isTrashed_isHidden_lastPlayedAt` ON `songs` (`isTrashed`, `isHidden`, `lastPlayedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_isTrashed_isHidden_playCount_lastPlayedAt` ON `songs` (`isTrashed`, `isHidden`, `playCount`, `lastPlayedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_isTrashed_isHidden_isFavorite` ON `songs` (`isTrashed`, `isHidden`, `isFavorite`)")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN trackKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE songs ADD COLUMN albumArtist TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE songs ADD COLUMN bitrate INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE songs ADD COLUMN hasArtwork INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE songs ADD COLUMN artworkExtracted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE songs ADD COLUMN extractedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_title` ON `songs` (`title`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_artist` ON `songs` (`artist`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_album` ON `songs` (`album`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_trackKey` ON `songs` (`trackKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_artworkExtracted` ON `songs` (`artworkExtracted`)")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `videos` (
                        `id` TEXT NOT NULL,
                        `contentUri` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `folderName` TEXT NOT NULL,
                        `dateAddedSec` INTEGER NOT NULL,
                        `dateModifiedSec` INTEGER NOT NULL,
                        `thumbnailPath` TEXT,
                        `lastPositionMs` INTEGER NOT NULL,
                        `lastPlayedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_videos_contentUri` ON `videos` (`contentUri`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_folderName` ON `videos` (`folderName`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_dateAddedSec` ON `videos` (`dateAddedSec`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_lastPlayedAt` ON `videos` (`lastPlayedAt`)")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE videos ADD COLUMN rating INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE videos ADD COLUMN mood TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `smart_playlists` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `groupMatchType` TEXT NOT NULL,
                        `groupsJson` TEXT NOT NULL,
                        `trackLimit` INTEGER,
                        `sortBy` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastPlayedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_smart_playlists_createdAt` ON `smart_playlists` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_smart_playlists_lastPlayedAt` ON `smart_playlists` (`lastPlayedAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `song_stats` (
                        `songId` INTEGER NOT NULL,
                        `totalListens` INTEGER NOT NULL,
                        `firstPlayedAt` INTEGER NOT NULL,
                        `lastPlayedAt` INTEGER NOT NULL,
                        `favouritedAt` INTEGER NOT NULL,
                        `playedPercentage` REAL NOT NULL,
                        `sampleRate` INTEGER NOT NULL,
                        `bitDepth` INTEGER NOT NULL,
                        `trackTotal` INTEGER NOT NULL,
                        `discNumber` INTEGER NOT NULL,
                        `discTotal` INTEGER NOT NULL,
                        `composer` TEXT NOT NULL,
                        `style` TEXT NOT NULL,
                        `comment` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `format` TEXT NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `fileNameNoExt` TEXT NOT NULL,
                        `fileExtension` TEXT NOT NULL,
                        `isLossless` INTEGER NOT NULL,
                        `isSingle` INTEGER NOT NULL,
                        `isExplicit` INTEGER NOT NULL,
                        `lyricsText` TEXT NOT NULL,
                        `moodsText` TEXT NOT NULL,
                        PRIMARY KEY(`songId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_totalListens` ON `song_stats` (`totalListens`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_firstPlayedAt` ON `song_stats` (`firstPlayedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_lastPlayedAt` ON `song_stats` (`lastPlayedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_favouritedAt` ON `song_stats` (`favouritedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_playedPercentage` ON `song_stats` (`playedPercentage`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_sampleRate` ON `song_stats` (`sampleRate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_bitDepth` ON `song_stats` (`bitDepth`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_composer` ON `song_stats` (`composer`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_format` ON `song_stats` (`format`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_fileName` ON `song_stats` (`fileName`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_fileExtension` ON `song_stats` (`fileExtension`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_isLossless` ON `song_stats` (`isLossless`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_isSingle` ON `song_stats` (`isSingle`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_isExplicit` ON `song_stats` (`isExplicit`)")

                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `song_text_fts` USING FTS4(`lyricsText` TEXT NOT NULL, `moodsText` TEXT NOT NULL, tokenize=unicode61)"
                )

                // Backfill song_stats and song_text_fts for existing library songs
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `song_stats` (
                        songId, totalListens, firstPlayedAt, lastPlayedAt, favouritedAt, playedPercentage,
                        sampleRate, bitDepth, trackTotal, discNumber, discTotal,
                        composer, style, comment, language, format,
                        fileName, fileNameNoExt, fileExtension,
                        isLossless, isSingle, isExplicit, lyricsText, moodsText
                    )
                    SELECT
                        s.id,
                        s.playCount,
                        COALESCE((SELECT MIN(ph.playedAt) FROM play_history ph WHERE ph.songId = s.id), s.lastPlayedAt),
                        s.lastPlayedAt,
                        CASE WHEN s.isFavorite = 1 THEN (s.dateAddedSec * 1000) ELSE 0 END,
                        CASE
                            WHEN s.durationMs > 0 AND s.lastPlaybackPositionMs > 0
                            THEN MIN(100.0, (s.lastPlaybackPositionMs * 100.0) / s.durationMs)
                            ELSE 0.0
                        END,
                        0, 0, 0, 0, 0,
                        '', '', '', '',
                        CASE
                            WHEN LOWER(s.mimeType) LIKE '%flac%' THEN 'FLAC'
                            WHEN LOWER(s.mimeType) LIKE '%mp4%' OR LOWER(s.mimeType) LIKE '%aac%' THEN 'M4A'
                            WHEN LOWER(s.mimeType) LIKE '%ogg%' OR LOWER(s.mimeType) LIKE '%opus%' THEN 'OGG'
                            WHEN LOWER(s.mimeType) LIKE '%wav%' THEN 'WAV'
                            WHEN LOWER(s.mimeType) LIKE '%mpeg%' OR LOWER(s.mimeType) LIKE '%mp3%' THEN 'MP3'
                            ELSE UPPER(REPLACE(s.mimeType, 'audio/', ''))
                        END,
                        '', '', '',
                        CASE
                            WHEN LOWER(s.mimeType) LIKE '%flac%' OR LOWER(s.mimeType) LIKE '%alac%' OR LOWER(s.mimeType) LIKE '%wav%' THEN 1
                            ELSE 0
                        END,
                        0, 0, '', s.mood
                    FROM songs s
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO `song_text_fts` (`rowid`, `lyricsText`, `moodsText`)
                    SELECT s.id, '', s.mood FROM songs s
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN customAccentArgb INTEGER NOT NULL DEFAULT 0")
            }
        }

        private fun hasColumn(db: SupportSQLiteDatabase, tableName: String, columnName: String): Boolean {
            db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
                val nameIdx = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIdx >= 0 && cursor.getString(nameIdx).equals(columnName, ignoreCase = true)) {
                        return true
                    }
                }
            }
            return false
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasColumn(db, "playlists", "updatedAt")) {
                    db.execSQL("ALTER TABLE playlists ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("UPDATE playlists SET updatedAt = createdAt WHERE updatedAt = 0")
                }
                if (!hasColumn(db, "smart_playlists", "updatedAt")) {
                    db.execSQL("ALTER TABLE smart_playlists ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("UPDATE smart_playlists SET updatedAt = createdAt WHERE updatedAt = 0")
                }
                if (!hasColumn(db, "smart_playlists", "extraConfigJson")) {
                    db.execSQL("ALTER TABLE smart_playlists ADD COLUMN extraConfigJson TEXT NOT NULL DEFAULT '{}'")
                }
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasColumn(db, "songs", "artworkFailCount")) {
                    db.execSQL("ALTER TABLE songs ADD COLUMN artworkFailCount INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `favorite_radio_stations` (
                        `stationUuid` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `streamUrl` TEXT NOT NULL,
                        `country` TEXT NOT NULL,
                        `countryCode` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `faviconUrl` TEXT NOT NULL,
                        `bitrate` INTEGER NOT NULL,
                        `codec` TEXT NOT NULL,
                        `homepage` TEXT NOT NULL,
                        `votes` INTEGER NOT NULL,
                        `savedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`stationUuid`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): MikaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appContext = context.applicationContext ?: context
                    dev.sagor.mika.cache.CacheStorage.migrateDatabaseIfNeededSync(appContext, "mika_music.db")
                    val dbPath = dev.sagor.mika.cache.CacheStorage.databaseFile(appContext, "mika_music.db").absolutePath
                    Room.databaseBuilder(
                        appContext,
                        MikaDatabase::class.java,
                        dbPath
                    )
                        .addMigrations(
                            MIGRATION_1_2,
                            MIGRATION_2_3,
                            MIGRATION_3_4,
                            MIGRATION_4_5,
                            MIGRATION_5_6,
                            MIGRATION_6_7,
                            MIGRATION_7_8,
                            MIGRATION_8_9,
                            MIGRATION_9_10,
                            MIGRATION_10_11,
                            MIGRATION_11_12,
                            MIGRATION_12_13,
                            MIGRATION_13_14,
                            MIGRATION_14_15,
                            MIGRATION_15_16,
                            MIGRATION_16_17
                        )
                        .build()
                        .also { INSTANCE = it }
                }
            }
        }
    }
}
