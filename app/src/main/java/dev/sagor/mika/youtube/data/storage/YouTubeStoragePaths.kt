package dev.sagor.mika.youtube.data.storage

import android.content.Context
import dev.sagor.mika.cache.CacheStorage
import java.io.File

/**
 * Resolves all YouTube storage directories strictly inside `CacheStorage.baseDir(context)/youtube/`,
 * which uses `getExternalFilesDir(null)` with graceful fallback to `filesDir`.
 */
class YouTubeStoragePaths(context: Context) {
    private val appContext = context.applicationContext

    fun youtubeRootDir(): File = resolveRootDir().also { if (!it.exists()) it.mkdirs() }

    fun isUsingExternalStorage(): Boolean {
        val ext = appContext.getExternalFilesDir(null) ?: return false
        return youtubeRootDir().absolutePath.startsWith(ext.absolutePath)
    }

    fun imagesDir(): File = File(youtubeRootDir(), "images").also { if (!it.exists()) it.mkdirs() }

    /** Dedicated DiskCache directory for Coil so it never collides with YouTubeFileStore image files. */
    fun imagesCoilDir(): File = File(youtubeRootDir(), "images_coil").also { if (!it.exists()) it.mkdirs() }

    fun dataDir(): File = File(youtubeRootDir(), "data").also { if (!it.exists()) it.mkdirs() }

    fun videosDir(): File = File(dataDir(), "videos").also { if (!it.exists()) it.mkdirs() }

    fun channelsDir(): File = File(dataDir(), "channels").also { if (!it.exists()) it.mkdirs() }

    fun playlistsDir(): File = File(dataDir(), "playlists").also { if (!it.exists()) it.mkdirs() }

    fun feedsDir(): File = File(dataDir(), "feeds").also { if (!it.exists()) it.mkdirs() }

    fun searchDir(): File = File(dataDir(), "search").also { if (!it.exists()) it.mkdirs() }

    fun historyDir(): File = File(youtubeRootDir(), "history").also { if (!it.exists()) it.mkdirs() }

    fun metaDir(): File = File(youtubeRootDir(), "meta").also { if (!it.exists()) it.mkdirs() }

    fun watchHistoryFile(): File = File(historyDir(), "watch_history.json")

    fun searchHistoryFile(): File = File(historyDir(), "search_history.json")

    fun libraryFile(): File = File(historyDir(), "library.json")

    fun cacheIndexFile(): File = File(metaDir(), "cache_index.json")

    fun settingsDataStoreFile(): File = File(metaDir(), "youtube_settings.preferences_pb")

    private fun resolveRootDir(): File {
        val base = CacheStorage.baseDir(appContext)
        return File(base, "youtube")
    }
}
