package dev.sagor.mika.cache

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Shared storage root helper for regenerable disk caches.
 *
 * Uses app-specific external files storage (`context.getExternalFilesDir(null)`) when mounted,
 * falling back to `context.filesDir` only if external storage is unavailable.
 * User-authored assets (`custom_artwork/`, `lyrics/`, `custom_lyrics/`, `custom_app_icon.png`,
 * custom player backgrounds, and local backups) remain strictly inside `context.filesDir`.
 */
object CacheStorage {
    private const val MIGRATION_MARKER_FILE = ".ext_cache_migrated_v1"

    private val legacyInternalCacheNames = listOf(
        "mika_cache",
        "artwork_full",
        "artwork_thumb",
        "cache_version.txt"
    )

    fun baseDir(context: Context): File {
        val appContext = context.applicationContext ?: context
        return appContext.getExternalFilesDir(null) ?: appContext.filesDir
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
}
