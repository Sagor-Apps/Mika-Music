package dev.sagor.mika.util

import android.os.SystemClock
import java.util.concurrent.atomic.AtomicLong

data class StartupProfileSnapshot(
    val processStartElapsedMs: Long,
    val appOnCreateStartMs: Long,
    val appOnCreateDurationMs: Long,
    val activityOnCreateStartMs: Long,
    val activityOnCreateDurationMs: Long,
    val firstComposeMs: Long,
    val firstFrameDrawnMs: Long,
    val deferredWorkReleasedMs: Long,
    val coldStartToFirstFrameMs: Long,
    val youTubeEagerlyInitializedAtStartup: Boolean
)

/**
 * Lightweight, zero-overhead startup timing instrumentation for Mika Player.
 * Uses [SystemClock.elapsedRealtime] so measurements remain monotonic across clock changes.
 */
object MikaStartupProfiler {
    private val processStartMs = AtomicLong(SystemClock.elapsedRealtime())
    private val appOnCreateStartMs = AtomicLong(0L)
    private val appOnCreateDurationMs = AtomicLong(0L)
    private val activityOnCreateStartMs = AtomicLong(0L)
    private val activityOnCreateDurationMs = AtomicLong(0L)
    private val firstComposeMs = AtomicLong(0L)
    private val firstFrameDrawnMs = AtomicLong(0L)
    private val deferredWorkReleasedMs = AtomicLong(0L)

    @Volatile
    private var youTubeInitializedBeforeFirstFrame: Boolean = false

    fun markAppOnCreateStart() {
        val now = SystemClock.elapsedRealtime()
        appOnCreateStartMs.compareAndSet(0L, now)
    }

    fun markAppOnCreateEnd() {
        val start = appOnCreateStartMs.get()
        if (start > 0L) {
            appOnCreateDurationMs.compareAndSet(0L, (SystemClock.elapsedRealtime() - start).coerceAtLeast(0L))
        }
    }

    fun markActivityOnCreateStart() {
        val now = SystemClock.elapsedRealtime()
        activityOnCreateStartMs.compareAndSet(0L, now)
    }

    fun markActivityOnCreateEnd() {
        val start = activityOnCreateStartMs.get()
        if (start > 0L) {
            activityOnCreateDurationMs.compareAndSet(0L, (SystemClock.elapsedRealtime() - start).coerceAtLeast(0L))
        }
    }

    fun markFirstComposeRendered() {
        val now = SystemClock.elapsedRealtime()
        firstComposeMs.compareAndSet(0L, now)
    }

    fun markFirstFrameDrawn() {
        val now = SystemClock.elapsedRealtime()
        firstFrameDrawnMs.compareAndSet(0L, now)
    }

    fun markDeferredWorkReleased() {
        val now = SystemClock.elapsedRealtime()
        deferredWorkReleasedMs.compareAndSet(0L, now)
    }

    fun markYouTubeModuleInitialized() {
        if (firstFrameDrawnMs.get() == 0L) {
            youTubeInitializedBeforeFirstFrame = true
        }
    }

    fun snapshot(): StartupProfileSnapshot {
        val procStart = processStartMs.get()
        val appStart = appOnCreateStartMs.get().takeIf { it > 0L } ?: procStart
        val frameMs = firstFrameDrawnMs.get()
        val coldStart = if (frameMs >= appStart && appStart > 0L) (frameMs - appStart).coerceAtLeast(0L) else 0L
        return StartupProfileSnapshot(
            processStartElapsedMs = procStart,
            appOnCreateStartMs = appOnCreateStartMs.get(),
            appOnCreateDurationMs = appOnCreateDurationMs.get(),
            activityOnCreateStartMs = activityOnCreateStartMs.get(),
            activityOnCreateDurationMs = activityOnCreateDurationMs.get(),
            firstComposeMs = firstComposeMs.get(),
            firstFrameDrawnMs = frameMs,
            deferredWorkReleasedMs = deferredWorkReleasedMs.get(),
            coldStartToFirstFrameMs = coldStart,
            youTubeEagerlyInitializedAtStartup = youTubeInitializedBeforeFirstFrame
        )
    }

    fun resetForTests() {
        processStartMs.set(SystemClock.elapsedRealtime())
        appOnCreateStartMs.set(0L)
        appOnCreateDurationMs.set(0L)
        activityOnCreateStartMs.set(0L)
        activityOnCreateDurationMs.set(0L)
        firstComposeMs.set(0L)
        firstFrameDrawnMs.set(0L)
        deferredWorkReleasedMs.set(0L)
        youTubeInitializedBeforeFirstFrame = false
    }
}
