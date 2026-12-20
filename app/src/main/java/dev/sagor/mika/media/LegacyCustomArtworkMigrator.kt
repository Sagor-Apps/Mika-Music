package dev.sagor.mika.media

import android.content.Context
import dev.sagor.mika.cache.CacheStorage
import dev.sagor.mika.data.db.MikaDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * One-time migrator for legacy `custom_artwork/cover_<songId>.*` files created by older versions.
 * Writes supported covers directly into the song's embedded tag, deletes only files that succeeded,
 * and leaves failed/unsupported files untouched until user consent.
 */
object LegacyCustomArtworkMigrator {

    data class LegacyCoverFile(val songId: Long, val file: File)

    data class MigrationResult(
        val succeededCount: Int = 0,
        val failedFiles: List<File> = emptyList()
    )

    private val coverRegex = Regex("""^cover_(\d+)\.(jpg|jpeg|png|webp)$""", RegexOption.IGNORE_CASE)

    private fun legacyDirs(context: Context): List<File> = listOf(
        File(CacheStorage.baseDir(context), "custom_artwork"),
        File(context.filesDir, "custom_artwork")
    )

    fun findLegacyCovers(context: Context): List<LegacyCoverFile> {
        val seenIds = mutableSetOf<Long>()
        val results = mutableListOf<LegacyCoverFile>()
        for (dir in legacyDirs(context)) {
            if (!dir.isDirectory) continue
            dir.listFiles()?.forEach { file ->
                if (!file.isFile || file.length() <= 0L) return@forEach
                val match = coverRegex.matchEntire(file.name) ?: return@forEach
                val songId = match.groupValues[1].toLongOrNull() ?: return@forEach
                if (seenIds.add(songId)) {
                    results += LegacyCoverFile(songId, file)
                }
            }
        }
        return results
    }

    suspend fun migrateAll(
        context: Context,
        dao: MikaDao
    ): MigrationResult = withContext(Dispatchers.IO) {
        val covers = findLegacyCovers(context)
        if (covers.isEmpty()) return@withContext MigrationResult()

        var succeeded = 0
        val failed = mutableListOf<File>()

        for (item in covers) {
            val song = runCatching { dao.getSongById(item.songId) }.getOrNull()
            if (song == null) {
                failed += item.file
                continue
            }
            val rawBytes = runCatching { item.file.readBytes() }.getOrNull()
            val preparedJpeg = rawBytes?.let { AudioTagWriter.prepareArtworkJpegForTag(it) }
            if (preparedJpeg == null) {
                failed += item.file
                continue
            }
            val result = AudioTagWriter.writeTags(
                context = context,
                filePath = song.filePath,
                contentUri = song.contentUri,
                mimeType = song.mimeType,
                request = AudioTagWriter.TagWriteRequest(artworkJpegBytes = preparedJpeg),
                preserveDateModified = false
            )
            if (result is AudioTagWriter.WriteResult.Success) {
                runCatching { item.file.delete() }
                succeeded++
            } else {
                failed += item.file
            }
        }

        // Clean up empty legacy custom_artwork folders only when empty
        for (dir in legacyDirs(context)) {
            if (dir.isDirectory && dir.listFiles().isNullOrEmpty()) {
                runCatching { dir.delete() }
            }
        }

        MigrationResult(succeededCount = succeeded, failedFiles = failed)
    }

    fun deleteFiles(files: List<File>) {
        files.forEach { file -> runCatching { file.delete() } }
        files.mapNotNull { it.parentFile }.distinct().forEach { dir ->
            if (dir.isDirectory && dir.listFiles().isNullOrEmpty()) {
                runCatching { dir.delete() }
            }
        }
    }
}
