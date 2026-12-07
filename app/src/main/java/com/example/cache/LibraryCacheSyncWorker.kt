package com.example.cache

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.db.MikaDatabase
import com.example.data.prefs.SettingsDataStore
import com.example.data.repository.MusicRepository

class LibraryCacheSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val database = MikaDatabase.getInstance(applicationContext)
            val dao = database.mikaDao()
            CacheStorage.migrateLegacyInternalCachesIfNeeded(applicationContext)
            PerTrackArtworkCache.ensureCacheVersionReady(applicationContext, dao)

            val settingsDataStore = SettingsDataStore(applicationContext)
            val repository = MusicRepository(applicationContext, dao, settingsDataStore)
            repository.scanLibrary()
            TrackCacheExtractionManager.extractPendingTracks(
                context = applicationContext,
                dao = dao,
                pauseAware = true
            )
            Result.success()
        }.getOrElse {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}
