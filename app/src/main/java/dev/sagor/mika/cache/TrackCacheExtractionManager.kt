package dev.sagor.mika.cache

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dev.sagor.mika.data.db.ArtworkExtractionStatus
import dev.sagor.mika.data.db.MikaDao
import dev.sagor.mika.data.db.TrackExtractionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

object TrackCacheExtractionManager {
    private const val BATCH_SIZE = 50
    private const val MAX_CONCURRENT_EXTRACTORS = 2
    private const val WORK_NAME = "mika_library_cache_sync"

    private val extractionMutex = Mutex()
    private val playbackActiveFlow = MutableStateFlow(false)
    private val isExtractingFlow = MutableStateFlow(false)

    val isPlaybackActive = playbackActiveFlow.asStateFlow()
    val isExtracting = isExtractingFlow.asStateFlow()

    fun setPlaybackActive(active: Boolean) {
        playbackActiveFlow.value = active
    }

    fun enqueueBackgroundSync(context: Context) {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .build()
            val request = OneTimeWorkRequestBuilder<LibraryCacheSyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }
    }

    suspend fun extractPendingTracks(
        context: Context,
        dao: MikaDao,
        pauseAware: Boolean = true
    ): Int = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        PerTrackArtworkCache.ensureCacheVersionReady(appContext, dao)

        extractionMutex.withLock {
            isExtractingFlow.value = true
            var totalProcessed = 0
            try {
                val semaphore = Semaphore(MAX_CONCURRENT_EXTRACTORS)
                val overridesById = runCatching { dao.getAllTagOverridesOnce() }
                    .getOrDefault(emptyList())
                    .associateBy { it.songId }

                while (true) {
                    if (pauseAware && playbackActiveFlow.value) {
                        delay(450L)
                    }
                    val batch = dao.getTracksNeedingExtraction(BATCH_SIZE)
                    if (batch.isEmpty()) break

                    val results: List<TrackExtractionResult> = coroutineScope {
                        batch.map { entity ->
                            async(Dispatchers.IO) {
                                semaphore.withPermit {
                                    if (pauseAware && playbackActiveFlow.value) {
                                        delay(120L)
                                    }
                                    val domain = entity.toDomain()
                                    val cleared = overridesById[entity.id]?.artworkCleared == true
                                    try {
                                        PerTrackArtworkCache.extractTrackAndPersist(
                                            context = appContext,
                                            song = domain,
                                            isArtworkCleared = cleared
                                        )
                                    } catch (_: Throwable) {
                                        TrackExtractionResult(
                                            songId = entity.id,
                                            trackKey = domain.resolvedTrackKey(),
                                            albumArtist = domain.albumArtist,
                                            bitrate = domain.bitrate,
                                            genre = domain.genre,
                                            year = domain.year,
                                            trackNumber = domain.trackNumber,
                                            hasArtwork = false,
                                            artworkExtracted = false,
                                            extractedAt = System.currentTimeMillis(),
                                            hasLyrics = domain.hasLyrics,
                                            extractionStatus = ArtworkExtractionStatus.FAILED
                                        )
                                    }
                                }
                            }
                        }.awaitAll()
                    }

                    if (results.isNotEmpty()) {
                        dao.applyExtractionBatch(results)
                        totalProcessed += results.size
                    }

                    if (batch.size < BATCH_SIZE) break
                }

                // Throttled orphan cleanup once per extraction session
                runCatching {
                    val validKeys = dao.getAllValidTrackKeys().toSet()
                    if (validKeys.isNotEmpty()) {
                        PerTrackArtworkCache.runGarbageCollection(appContext, validKeys, force = false)
                    }
                }
            } finally {
                isExtractingFlow.value = false
            }
            totalProcessed
        }
    }
}
