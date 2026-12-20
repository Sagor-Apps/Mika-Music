package dev.sagor.mika

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.cache.CacheStorage
import dev.sagor.mika.data.db.ArtworkExtractionStatus
import dev.sagor.mika.data.db.MikaDatabase
import dev.sagor.mika.data.db.SongEntity
import dev.sagor.mika.data.db.TrackExtractionResult
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.media.AudioTagWriter
import dev.sagor.mika.media.EmbeddedMediaArtworkExtractor
import dev.sagor.mika.media.FlacTagWriter
import dev.sagor.mika.media.Mp4TagWriter
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.youtube.data.storage.YouTubeFileStore
import dev.sagor.mika.youtube.data.storage.YouTubeStoragePaths
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MikaThreePhaseOverhaulRobolectricTest {

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "three_phase_test_${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    // -------------------------------------------------------------------------
    // Phase 1: Room 3-state extraction, retry cap & migration 15->16
    // -------------------------------------------------------------------------

    @Test
    fun migration15To16AddsArtworkFailCountDefaultZero() {
        val dbFile = File(tempDir, "mig_15_16.db")
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(15) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE songs (
                                id INTEGER PRIMARY KEY NOT NULL,
                                title TEXT NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL("INSERT INTO songs (id, title) VALUES (42, 'Old Song')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            MikaDatabase.MIGRATION_15_16.migrate(db)

            db.query("SELECT artworkFailCount FROM songs WHERE id = 42").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(0, c.getInt(0))
            }

            // Re-running migration should be idempotent via hasColumn check
            MikaDatabase.MIGRATION_15_16.migrate(db)
        } finally {
            helper.close()
        }
    }

    @Test
    fun threeStateExtractionEnforcesRetryCapAndResets() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, MikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.mikaDao()
            val songFail = testSongEntity(id = 1L, trackKey = "tk_fail")
            val songHasArt = testSongEntity(id = 2L, trackKey = "tk_art")
            val songNoArt = testSongEntity(id = 3L, trackKey = "tk_none")
            dao.upsertSongs(listOf(songFail, songHasArt, songNoArt))

            assertEquals(3, dao.countTracksNeedingExtraction())

            // Fail song 1 three times -> should drop out of extraction queue
            repeat(3) {
                dao.applyExtractionBatch(
                    listOf(
                        TrackExtractionResult(
                            songId = 1L,
                            trackKey = "tk_fail",
                            albumArtist = "",
                            bitrate = 0,
                            genre = "",
                            year = 0,
                            trackNumber = 0,
                            hasArtwork = false,
                            artworkExtracted = false,
                            extractedAt = 100L + it,
                            extractionStatus = ArtworkExtractionStatus.FAILED
                        )
                    )
                )
            }

            // Mark song 2 HAS_ART and song 3 NO_ART
            dao.applyExtractionBatch(
                listOf(
                    TrackExtractionResult(
                        songId = 2L,
                        trackKey = "tk_art",
                        albumArtist = "Artist A",
                        bitrate = 256,
                        genre = "Pop",
                        year = 2024,
                        trackNumber = 1,
                        hasArtwork = true,
                        artworkExtracted = true,
                        extractedAt = 200L,
                        extractionStatus = ArtworkExtractionStatus.HAS_ART
                    ),
                    TrackExtractionResult(
                        songId = 3L,
                        trackKey = "tk_none",
                        albumArtist = "",
                        bitrate = 192,
                        genre = "",
                        year = 0,
                        trackNumber = 0,
                        hasArtwork = false,
                        artworkExtracted = true,
                        extractedAt = 201L,
                        extractionStatus = ArtworkExtractionStatus.NO_ART
                    )
                )
            )

            assertEquals(0, dao.countTracksNeedingExtraction())
            assertTrue(dao.getTracksNeedingExtraction().isEmpty())
            val keys = dao.getAllValidTrackKeys().toSet()
            assertEquals(setOf("tk_fail", "tk_art", "tk_none"), keys)

            val failedRow = dao.getSongById(1L)!!
            assertFalse(failedRow.artworkExtracted)
            assertFalse(failedRow.hasArtwork)
            assertEquals(3, failedRow.artworkFailCount)

            val artRow = dao.getSongById(2L)!!
            assertTrue(artRow.artworkExtracted)
            assertTrue(artRow.hasArtwork)
            assertEquals(0, artRow.artworkFailCount)

            val noArtRow = dao.getSongById(3L)!!
            assertTrue(noArtRow.artworkExtracted)
            assertFalse(noArtRow.hasArtwork)
            assertEquals(0, noArtRow.artworkFailCount)

            // Per-song reset restores song 1
            dao.resetArtworkExtractionFlagsForSong(1L)
            assertEquals(1, dao.countTracksNeedingExtraction())
            assertEquals(0, dao.getSongById(1L)!!.artworkFailCount)

            // Global reset restores all 3
            dao.resetArtworkExtractionFlags()
            assertEquals(3, dao.countTracksNeedingExtraction())
            assertEquals(0, dao.getSongById(2L)!!.artworkFailCount)
        } finally {
            db.close()
        }
    }

    @Test
    fun phase1AndErrorStringDefaultsMatchSpec() {
        val prefs = AppSettings()
        assertTrue(prefs.uniqueArtworkHash)
        assertFalse(prefs.groupArtworkByAlbum)
        assertTrue(ArtworkManager.uniqueArtworkHashEnabled)
        assertEquals("Tag editing is not supported for this format.", AudioTagWriter.MSG_UNSUPPORTED_FORMAT)
        assertEquals("Permission to write to this file was denied.", AudioTagWriter.MSG_PERMISSION_DENIED)
        assertEquals("Could not write tags. The original file is unchanged.", AudioTagWriter.MSG_WRITE_FAILED)
    }

    // -------------------------------------------------------------------------
    // Phase 2: Pure-Kotlin artwork extractors & MP4/FLAC tag writers
    // -------------------------------------------------------------------------

    @Test
    fun mp4WriterAndExtractorRoundTripMoovAtEndAndBeforeMdat() {
        val jpeg1 = makeTinyJpeg(Color.RED)
        val jpeg2 = makeTinyJpeg(Color.BLUE)

        // 1) moov at end
        val srcEnd = File(tempDir, "end.m4a")
        srcEnd.writeBytes(buildMinimalMp4(moovBeforeMdat = false, freePaddingBytes = 0, existingStcoOffset = 40))
        val outEnd = File(tempDir, "end_out.m4a")
        assertTrue(
            Mp4TagWriter.writeTags(
                srcFile = srcEnd,
                destFile = outEnd,
                request = AudioTagWriter.TagWriteRequest(
                    title = "End Title",
                    artist = "End Artist",
                    artworkJpegBytes = jpeg1
                )
            )
        )
        val extractedEnd = EmbeddedMediaArtworkExtractor.extractFromFile(outEnd)
        assertNotNull(extractedEnd)
        assertArrayEquals(jpeg1, extractedEnd)

        // 2) moov before mdat with `free` absorption (no stco shift required)
        val srcFree = File(tempDir, "free.m4a")
        srcFree.writeBytes(buildMinimalMp4(moovBeforeMdat = true, freePaddingBytes = 4096, existingStcoOffset = 4500))
        val outFree = File(tempDir, "free_out.m4a")
        assertTrue(
            Mp4TagWriter.writeTags(
                srcFile = srcFree,
                destFile = outFree,
                request = AudioTagWriter.TagWriteRequest(title = "Free Title", artworkJpegBytes = jpeg1)
            )
        )
        assertArrayEquals(jpeg1, EmbeddedMediaArtworkExtractor.extractFromFile(outFree))
        // Verify mdat offset did NOT move when absorbed by `free`
        assertEquals(srcFree.length(), outFree.length())

        // 3) moov before mdat WITHOUT `free` -> stco offset must be patched forward by sizeDelta
        val srcShift = File(tempDir, "shift.m4a")
        val initialBytes = buildMinimalMp4(moovBeforeMdat = true, freePaddingBytes = 0, existingStcoOffset = 200)
        srcShift.writeBytes(initialBytes)
        val initialMdatPos = findTopLevelAtomOffset(initialBytes, "mdat")
        val outShift = File(tempDir, "shift_out.m4a")
        assertTrue(
            Mp4TagWriter.writeTags(
                srcFile = srcShift,
                destFile = outShift,
                request = AudioTagWriter.TagWriteRequest(title = "Shift Title", artworkJpegBytes = jpeg2)
            )
        )
        val updatedBytes = outShift.readBytes()
        val updatedMdatPos = findTopLevelAtomOffset(updatedBytes, "mdat")
        val delta = updatedMdatPos - initialMdatPos
        assertTrue(delta > 0)
        val patchedStco = readFirstStcoOffset(updatedBytes)
        assertEquals(200 + delta, patchedStco)
        assertArrayEquals(jpeg2, EmbeddedMediaArtworkExtractor.extractFromFile(outShift))

        // 4) fragmented MP4 (`moof`) must be rejected
        val srcFrag = File(tempDir, "frag.m4a")
        srcFrag.writeBytes(initialBytes + atom("moof", ByteArray(16)))
        val outFrag = File(tempDir, "frag_out.m4a")
        assertFalse(
            Mp4TagWriter.writeTags(
                srcFile = srcFrag,
                destFile = outFrag,
                request = AudioTagWriter.TagWriteRequest(title = "No", artworkJpegBytes = jpeg1)
            )
        )
    }

    @Test
    fun flacWriterAndExtractorRoundTripPreservesStreamInfo() {
        val jpeg = makeTinyJpeg(Color.GREEN)
        val streamInfo = ByteArray(34) { (it + 1).toByte() }
        val audioPayload = byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0x11, 0x22, 0x33, 0x44)
        val src = File(tempDir, "sample.flac")
        src.writeBytes(buildMinimalFlac(streamInfo, audioPayload))

        val out = File(tempDir, "sample_out.flac")
        assertTrue(
            FlacTagWriter.writeTags(
                srcFile = src,
                destFile = out,
                request = AudioTagWriter.TagWriteRequest(
                    title = "FLAC Song",
                    artist = "FLAC Artist",
                    artworkJpegBytes = jpeg
                )
            )
        )

        val outBytes = out.readBytes()
        assertEquals("fLaC", String(outBytes, 0, 4, StandardCharsets.US_ASCII))
        assertEquals(0, outBytes[4].toInt() and 0x7F) // STREAMINFO first
        val outStreamInfo = outBytes.copyOfRange(8, 8 + 34)
        assertArrayEquals(streamInfo, outStreamInfo)

        val extracted = EmbeddedMediaArtworkExtractor.extractFromFile(out)
        assertNotNull(extracted)
        assertArrayEquals(jpeg, extracted)
    }

    @Test
    fun pureKotlinExtractorReadsId3v22Id3v23OggAndWavArtwork() {
        val jpeg = makeTinyJpeg(Color.MAGENTA)

        // ID3v2.3 APIC
        val mp3v23 = File(tempDir, "v23.mp3")
        mp3v23.writeBytes(buildId3v23WithApic(jpeg) + ByteArray(64))
        assertArrayEquals(jpeg, EmbeddedMediaArtworkExtractor.extractFromFile(mp3v23))

        // ID3v2.2 PIC
        val mp3v22 = File(tempDir, "v22.mp3")
        mp3v22.writeBytes(buildId3v22WithPic(jpeg) + ByteArray(64))
        assertArrayEquals(jpeg, EmbeddedMediaArtworkExtractor.extractFromFile(mp3v22))

        // WAV with `ID3 ` chunk
        val wavFile = File(tempDir, "test.wav")
        wavFile.writeBytes(buildWavWithId3Chunk(buildId3v23WithApic(jpeg)))
        assertArrayEquals(jpeg, EmbeddedMediaArtworkExtractor.extractFromFile(wavFile))

        // Ogg Vorbis with base64 METADATA_BLOCK_PICTURE
        val oggFile = File(tempDir, "test.ogg")
        oggFile.writeBytes(buildMinimalOggWithPicture(jpeg))
        assertArrayEquals(jpeg, EmbeddedMediaArtworkExtractor.extractFromFile(oggFile))
    }

    // -------------------------------------------------------------------------
    // Phase 3: YouTube Coil dir separation & legacy trash migration
    // -------------------------------------------------------------------------

    @Test
    fun youtubeImagesCoilDirIsSeparateAndIncludedInBreakdownAndClear() = runBlocking {
        val paths = YouTubeStoragePaths(context)
        val store = YouTubeFileStore(paths)
        store.clearEverything()

        assertTrue(paths.imagesCoilDir().absolutePath != paths.imagesDir().absolutePath)
        val manualImg = File(paths.imagesDir(), "thumb1.png").apply { writeBytes(ByteArray(120)) }
        val coilImg = File(paths.imagesCoilDir(), "coil_entry.0").apply { writeBytes(ByteArray(340)) }

        val breakdown = store.computeStorageBreakdown()
        assertEquals(460L, breakdown.imagesBytes)

        store.clearImages()
        assertFalse(manualImg.exists())
        assertFalse(coilImg.exists())
        assertEquals(0L, store.computeStorageBreakdown().imagesBytes)
    }

    @Test
    fun migrateLegacyTrashDirResolvesCollisionsAndRewritesManifest() {
        val legacyDir = File(tempDir, "legacy_mika_trash").apply { mkdirs() }
        val unifiedDir = File(tempDir, "unified_trash").apply { mkdirs() }

        val existing = File(unifiedDir, "clip.mp4").apply { writeBytes(ByteArray(10) { 1 }) }
        val legacySameNameDiffSize = File(legacyDir, "clip.mp4").apply { writeBytes(ByteArray(25) { 2 }) }
        val legacyManifest = File(legacyDir, "manifest.properties").apply {
            writeText("1=${legacySameNameDiffSize.absolutePath}\n")
        }

        CacheStorage.migrateLegacyTrashDir(legacyDir, unifiedDir)

        assertTrue(existing.exists())
        assertEquals(10L, existing.length())
        assertFalse(legacySameNameDiffSize.exists())
        assertFalse(legacyManifest.exists())

        val migratedFile = File(unifiedDir, "clip_migrated_1.mp4")
        assertTrue(migratedFile.exists())
        assertEquals(25L, migratedFile.length())

        val unifiedManifest = File(unifiedDir, "manifest.properties")
        assertTrue(unifiedManifest.exists())
        assertTrue(unifiedManifest.readText().contains(migratedFile.absolutePath))
    }

    // -------------------------------------------------------------------------
    // Helpers / binary fixture builders
    // -------------------------------------------------------------------------

    private fun testSongEntity(id: Long, trackKey: String) = SongEntity(
        id = id,
        title = "Song $id",
        artist = "Artist",
        artistId = 1L,
        album = "Album",
        albumId = 10L,
        durationMs = 120_000L,
        filePath = "/storage/emulated/0/Music/song_$id.m4a",
        folderPath = "/storage/emulated/0/Music",
        folderName = "Music",
        contentUri = "content://media/external/audio/media/$id",
        mimeType = "audio/mp4",
        sizeBytes = 1024L,
        dateAddedSec = 1000L,
        dateModifiedSec = 1000L,
        trackKey = trackKey,
        artworkExtracted = false,
        hasArtwork = false,
        artworkFailCount = 0
    )

    private fun makeTinyJpeg(color: Int): ByteArray {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(color)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
        bmp.recycle()
        return out.toByteArray()
    }

    private fun atom(type: String, payload: ByteArray): ByteArray {
        val buf = ByteBuffer.allocate(8 + payload.size).order(ByteOrder.BIG_ENDIAN)
        buf.putInt(8 + payload.size)
        buf.put(type.toByteArray(StandardCharsets.ISO_8859_1))
        buf.put(payload)
        return buf.array()
    }

    private fun buildMinimalMp4(
        moovBeforeMdat: Boolean,
        freePaddingBytes: Int,
        existingStcoOffset: Int
    ): ByteArray {
        val ftyp = atom("ftyp", "M4A ".toByteArray(StandardCharsets.ISO_8859_1) + ByteArray(8))
        val stcoPayload = ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN)
            .putInt(0) // version + flags
            .putInt(1) // entry count
            .putInt(existingStcoOffset)
            .array()
        val stco = atom("stco", stcoPayload)
        val stbl = atom("stbl", stco)
        val minf = atom("minf", stbl)
        val mdia = atom("mdia", minf)
        val trak = atom("trak", mdia)
        val moov = atom("moov", trak)
        val free = if (freePaddingBytes >= 8) atom("free", ByteArray(freePaddingBytes - 8)) else ByteArray(0)
        val mdat = atom("mdat", ByteArray(64) { 0x55 })
        return if (moovBeforeMdat) {
            ftyp + moov + free + mdat
        } else {
            ftyp + mdat + moov
        }
    }

    private fun findTopLevelAtomOffset(data: ByteArray, type: String): Int {
        var pos = 0
        while (pos + 8 <= data.size) {
            val size = ByteBuffer.wrap(data, pos, 4).order(ByteOrder.BIG_ENDIAN).int
            val atomType = String(data, pos + 4, 4, StandardCharsets.ISO_8859_1)
            if (atomType == type) return pos
            if (size < 8) break
            pos += size
        }
        return -1
    }

    private fun readFirstStcoOffset(data: ByteArray): Int {
        val target = "stco".toByteArray(StandardCharsets.ISO_8859_1)
        for (i in 4 until data.size - 16) {
            if (data[i] == target[0] && data[i + 1] == target[1] &&
                data[i + 2] == target[2] && data[i + 3] == target[3]
            ) {
                return ByteBuffer.wrap(data, i + 12, 4).order(ByteOrder.BIG_ENDIAN).int
            }
        }
        return -1
    }

    private fun buildMinimalFlac(streamInfo: ByteArray, audioData: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write("fLaC".toByteArray(StandardCharsets.US_ASCII))
        // STREAMINFO block marked as last (0x80)
        out.write(0x80)
        out.write(0)
        out.write(0)
        out.write(streamInfo.size)
        out.write(streamInfo)
        out.write(audioData)
        return out.toByteArray()
    }

    private fun encodeSynchsafe(value: Int): ByteArray = byteArrayOf(
        ((value ushr 21) and 0x7F).toByte(),
        ((value ushr 14) and 0x7F).toByte(),
        ((value ushr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )

    private fun buildId3v23WithApic(jpeg: ByteArray): ByteArray {
        val apicPayload = ByteArrayOutputStream().apply {
            write(0) // ISO-8859-1 encoding
            write("image/jpeg".toByteArray(StandardCharsets.ISO_8859_1))
            write(0) // mime terminator
            write(3) // front cover
            write(0) // empty description terminator
            write(jpeg)
        }.toByteArray()
        val frame = ByteArrayOutputStream().apply {
            write("APIC".toByteArray(StandardCharsets.ISO_8859_1))
            write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(apicPayload.size).array())
            write(byteArrayOf(0, 0)) // flags
            write(apicPayload)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            write("ID3".toByteArray(StandardCharsets.ISO_8859_1))
            write(byteArrayOf(3, 0, 0)) // v2.3.0, flags=0
            write(encodeSynchsafe(frame.size))
            write(frame)
        }.toByteArray()
    }

    private fun buildId3v22WithPic(jpeg: ByteArray): ByteArray {
        val picPayload = ByteArrayOutputStream().apply {
            write(0) // ISO-8859-1
            write("JPG".toByteArray(StandardCharsets.ISO_8859_1))
            write(3) // front cover
            write(0) // description terminator
            write(jpeg)
        }.toByteArray()
        val size = picPayload.size
        val frame = ByteArrayOutputStream().apply {
            write("PIC".toByteArray(StandardCharsets.ISO_8859_1))
            write((size ushr 16) and 0xFF)
            write((size ushr 8) and 0xFF)
            write(size and 0xFF)
            write(picPayload)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            write("ID3".toByteArray(StandardCharsets.ISO_8859_1))
            write(byteArrayOf(2, 0, 0)) // v2.2.0, flags=0
            write(encodeSynchsafe(frame.size))
            write(frame)
        }.toByteArray()
    }

    private fun buildWavWithId3Chunk(id3Bytes: ByteArray): ByteArray {
        val pad = if (id3Bytes.size % 2 == 1) byteArrayOf(0) else ByteArray(0)
        val id3Chunk = ByteArrayOutputStream().apply {
            write("ID3 ".toByteArray(StandardCharsets.ISO_8859_1))
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(id3Bytes.size).array())
            write(id3Bytes)
            write(pad)
        }.toByteArray()
        val waveBody = "WAVE".toByteArray(StandardCharsets.ISO_8859_1) + id3Chunk
        return ByteArrayOutputStream().apply {
            write("RIFF".toByteArray(StandardCharsets.ISO_8859_1))
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(waveBody.size).array())
            write(waveBody)
        }.toByteArray()
    }

    private fun buildMinimalOggWithPicture(jpeg: ByteArray): ByteArray {
        val mime = "image/jpeg".toByteArray(StandardCharsets.UTF_8)
        val picBlock = ByteBuffer.allocate(32 + mime.size + jpeg.size).order(ByteOrder.BIG_ENDIAN)
            .putInt(3) // front cover
            .putInt(mime.size)
            .put(mime)
            .putInt(0) // description len
            .putInt(0).putInt(0).putInt(0).putInt(0) // w, h, depth, colors
            .putInt(jpeg.size)
            .put(jpeg)
            .array()
        val b64 = Base64.encodeToString(picBlock, Base64.NO_WRAP)
        val comment = "METADATA_BLOCK_PICTURE=$b64".toByteArray(StandardCharsets.UTF_8)

        val vendor = "mika".toByteArray(StandardCharsets.UTF_8)
        val vorbisPacket = ByteArrayOutputStream().apply {
            write(0x03)
            write("vorbis".toByteArray(StandardCharsets.ISO_8859_1))
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(vendor.size).array())
            write(vendor)
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(1).array())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(comment.size).array())
            write(comment)
            write(0x01)
        }.toByteArray()

        fun wrapOggPage(packet: ByteArray, pageSeq: Int, headerType: Int = 0): ByteArray {
            val lacing = ByteArrayOutputStream()
            var rem = packet.size
            while (rem >= 255) {
                lacing.write(255)
                rem -= 255
            }
            lacing.write(rem)
            val segTable = lacing.toByteArray()
            return ByteArrayOutputStream().apply {
                write("OggS".toByteArray(StandardCharsets.ISO_8859_1))
                write(0) // version
                write(headerType)
                write(ByteArray(8)) // granule pos
                write(ByteArray(4)) // serial
                write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(pageSeq).array())
                write(ByteArray(4)) // crc
                write(segTable.size)
                write(segTable)
                write(packet)
            }.toByteArray()
        }

        val idHeaderPacket = ByteArrayOutputStream().apply {
            write(0x01)
            write("vorbis".toByteArray(StandardCharsets.ISO_8859_1))
            write(ByteArray(23)) // minimal identification header body
        }.toByteArray()

        return wrapOggPage(idHeaderPacket, pageSeq = 0, headerType = 0x02) +
            wrapOggPage(vorbisPacket, pageSeq = 1, headerType = 0x00)
    }
}
