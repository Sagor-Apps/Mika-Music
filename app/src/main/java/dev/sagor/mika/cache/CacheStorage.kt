package dev.sagor.mika.cache

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Canonical storage root registry for all Mika Player files, databases, caches, logs, and user assets.
 *
 * Uses app-specific external storage:
 * - Persistent files (`baseDir`): `context.getExternalFilesDir(null)` (fallback `context.filesDir`)
 * - Caches/logs/temp (`cacheBaseDir`): `context.externalCacheDir` (fallback `context.cacheDir`)
 *
 * Never creates folders or writes internal app data in public shared storage.
 */
object CacheStorage {
    private const val MIGRATION_MARKER_FILE = ".ext_cache_migrated_v1"
    private const val STORAGE_UNIFIED_MARKER_FILE = ".ext_storage_unified_v1"

    private val legacyInternalCacheNames = listOf(
        "mika_cache",
        "artwork_full",
        "artwork_thumb",
        "cache_version.txt"
    )

    @Volatile
    private var dbMigrationChecked = false

    fun baseDir(context: Context): File {
        val appContext = context.applicationContext ?: context
        return appContext.getExternalFilesDir(null) ?: appContext.filesDir
    }

    fun cacheBaseDir(context: Context): File {
        val appContext = context.applicationContext ?: context
        return appContext.externalCacheDir ?: appContext.cacheDir
    }

    private fun ensureDir(dir: File): File {
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun dbDir(context: Context): File = ensureDir(File(baseDir(context), "db"))

    fun databaseFile(context: Context, dbName: String = "mika_music.db"): File =
        File(dbDir(context), dbName)

    fun customArtworkDir(context: Context): File = ensureDir(File(baseDir(context), "custom_artwork"))

    fun customLyricsDir(context: Context): File = ensureDir(File(baseDir(context), "custom_lyrics"))

    fun backgroundsDir(context: Context): File = ensureDir(File(baseDir(context), "backgrounds"))

    fun backupDir(context: Context): File = ensureDir(File(baseDir(context), "backup"))

    fun trashDir(context: Context): File = ensureDir(File(baseDir(context), "trash"))

    fun trashedVideosFile(context: Context): File = File(trashDir(context), "mika_trashed_videos.json")

    fun exportedArtworksDir(context: Context): File = ensureDir(File(baseDir(context), "artworks"))

    fun logsDir(context: Context): File = ensureDir(File(cacheBaseDir(context), "logs"))

    fun tempDir(context: Context): File = ensureDir(File(cacheBaseDir(context), "temp"))

    fun migrateDatabaseIfNeededSync(context: Context, dbName: String = "mika_music.db") {
        if (dbMigrationChecked) return
        synchronized(this) {
            if (dbMigrationChecked) return
            val appContext = context.applicationContext ?: context
            val targetDb = databaseFile(appContext, dbName)
            val legacyDb = runCatching { appContext.getDatabasePath(dbName) }.getOrNull()
                ?: File(File(appContext.filesDir.parentFile ?: appContext.filesDir, "databases"), dbName)
            if (
                legacyDb.absolutePath != targetDb.absolutePath &&
                legacyDb.isFile &&
                legacyDb.length() > 0L &&
                (!targetDb.exists() || targetDb.length() == 0L)
            ) {
                runCatching {
                    targetDb.parentFile?.mkdirs()
                    listOf("", "-wal", "-shm").forEach { suffix ->
                        val src = File("${legacyDb.absolutePath}$suffix")
                        val dst = File("${targetDb.absolutePath}$suffix")
                        if (src.isFile && src.length() > 0L && !dst.exists()) {
                            src.copyTo(dst, overwrite = true)
                        }
                    }
                    if (targetDb.isFile && targetDb.length() > 0L) {
                        listOf("", "-wal", "-shm").forEach { suffix ->
                            runCatching { File("${legacyDb.absolutePath}$suffix").delete() }
                        }
                    }
                }
            }
            dbMigrationChecked = true
        }
    }

    suspend fun migrateLegacyInternalCachesIfNeeded(context: Context) = withContext(Dispatchers.IO) {
        migrateLegacyInternalCachesSync(context)
    }

    fun migrateLegacyInternalCachesSync(context: Context) {
        val appContext = context.applicationContext ?: context
        val internalDir = appContext.filesDir
        val targetBase = baseDir(appContext)
        if (targetBase.absolutePath == internalDir.absolutePath) return

        val marker = File(internalDir, MIGRATION_MARKER_FILE)
        if (marker.exists()) return

        legacyInternalCacheNames.forEach { name ->
            val legacyEntry = File(internalDir, name)
            if (legacyEntry.exists()) {
                runCatching { legacyEntry.deleteRecursively() }
            }
        }

        runCatching {
            if (!internalDir.exists()) internalDir.mkdirs()
            marker.writeText("1")
        }
    }

    suspend fun migrateLegacyInternalStorageIfNeeded(context: Context) = withContext(Dispatchers.IO) {
        migrateLegacyInternalStorageSync(context)
    }

    fun migrateLegacyInternalStorageSync(context: Context) {
        val appContext = context.applicationContext ?: context
        val internalFiles = appContext.filesDir
        val internalCache = appContext.cacheDir
        val targetBase = baseDir(appContext)
        val targetCache = cacheBaseDir(appContext)
        if (targetBase.absolutePath == internalFiles.absolutePath && targetCache.absolutePath == internalCache.absolutePath) {
            return
        }

        val marker = File(targetBase, STORAGE_UNIFIED_MARKER_FILE)
        if (marker.exists()) return

        fun moveFileIfAbsent(src: File, dst: File) {
            if (!src.isFile || src.length() <= 0L) return
            dst.parentFile?.mkdirs()
            if (!dst.exists() || dst.length() == 0L) {
                runCatching {
                    src.copyTo(dst, overwrite = true)
                    if (dst.isFile && dst.length() == src.length()) {
                        src.delete()
                    }
                }
            } else {
                runCatching { src.delete() }
            }
        }

        fun moveDirContents(srcDir: File, dstDir: File, filter: ((File) -> Boolean)? = null) {
            if (!srcDir.isDirectory || srcDir.absolutePath == dstDir.absolutePath) return
            dstDir.mkdirs()
            srcDir.listFiles()?.forEach { child ->
                if (child.isFile && (filter == null || filter(child))) {
                    moveFileIfAbsent(child, File(dstDir, child.name))
                }
            }
            if (srcDir.list()?.isEmpty() == true) {
                runCatching { srcDir.delete() }
            }
        }

        // 1. Custom artwork
        moveDirContents(File(internalFiles, "custom_artwork"), customArtworkDir(appContext))

        // 2. Custom lyrics (both legacy "lyrics" and "custom_lyrics" unified into customLyricsDir)
        val unifiedLyricsDir = customLyricsDir(appContext)
        moveDirContents(File(internalFiles, "lyrics"), unifiedLyricsDir)
        moveDirContents(File(internalFiles, "custom_lyrics"), unifiedLyricsDir)

        // 3. Custom player backgrounds
        val bgDir = backgroundsDir(appContext)
        internalFiles.listFiles { f -> f.isFile && f.name.startsWith("player_bg_custom_") }?.forEach { file ->
            moveFileIfAbsent(file, File(bgDir, file.name))
        }

        // 4. Trashed video metadata
        moveFileIfAbsent(File(internalFiles, "mika_trashed_videos.json"), trashedVideosFile(appContext))

        // 5. Internal backups
        val unifiedBackupDir = backupDir(appContext)
        listOf(
            File(File(internalFiles, "Mika"), "Backups"),
            File(File(internalFiles, "Mika"), "Backup"),
            File(File(internalFiles, "mika"), "backup"),
            File(internalFiles, "mika"),
            File(internalFiles, "backups")
        ).forEach { legacyDir ->
            moveDirContents(legacyDir, unifiedBackupDir) { f ->
                f.extension.equals("zip", ignoreCase = true) || f.extension.equals("json", ignoreCase = true)
            }
        }

        // 6. Logs & temp
        moveDirContents(File(internalCache, "logs"), logsDir(appContext))
        val tmpDir = tempDir(appContext)
        internalCache.listFiles { f -> f.isFile && f.name.startsWith("cropped_art_") }?.forEach { file ->
            moveFileIfAbsent(file, File(tmpDir, file.name))
        }

        runCatching {
            targetBase.mkdirs()
            marker.writeText("1")
        }
    }
}

