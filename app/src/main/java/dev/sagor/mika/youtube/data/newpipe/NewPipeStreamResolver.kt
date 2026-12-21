package dev.sagor.mika.youtube.data.newpipe

import android.util.Log
import dev.sagor.mika.youtube.model.YouTubeVideoQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream
import java.io.IOException

/**
 * Playable stream URLs resolved anonymously via NewPipeExtractor.
 *
 * These URLs are short-lived and **must never be persisted to disk**.
 * When [audioUrl] is non-null alongside [videoUrl], the video stream is video-only (adaptive)
 * and should be merged with [audioUrl] via Media3 `MergingMediaSource`.
 */
data class ResolvedStream(
    val videoId: String,
    val title: String,
    val videoUrl: String?,
    val audioUrl: String?,
    val isProgressive: Boolean,
    val isAudioOnly: Boolean,
    val resolutionLabel: String,
    val durationSec: Long,
    val fallbackProgressiveUrl: String? = null,
    val fallbackAudioUrl: String? = null,
    val dashManifestUrl: String? = null,
    val expiresHintMs: Long = System.currentTimeMillis() + DEFAULT_EXPIRY_HINT_MS
) {
    val isPlayable: Boolean
        get() = !videoUrl.isNullOrBlank() ||
            !audioUrl.isNullOrBlank() ||
            !fallbackProgressiveUrl.isNullOrBlank() ||
            !fallbackAudioUrl.isNullOrBlank()

    companion object {
        const val DEFAULT_EXPIRY_HINT_MS = 4 * 60 * 60 * 1000L
    }
}

/**
 * Resolves anonymous playable audio/video stream URLs using NewPipeExtractor.
 *
 * Strategy:
 * 1. When [audioOnly] is true, return the highest-quality audio stream.
 * 2. Otherwise prefer a progressive (muxed audio+video) stream matching [preferredQuality].
 * 3. Fall back to adaptive video-only + best audio stream (for Media3 `MergingMediaSource`).
 * 4. If YouTube rejects extraction with a bot-check / "page needs to be reloaded" error,
 *    invalidate the cached poToken and retry once before surfacing a friendly verification error.
 */
class NewPipeStreamResolver(
    private val serviceProvider: () -> org.schabi.newpipe.extractor.StreamingService = {
        NewPipeInit.youTubeService
    },
    private val poTokenInvalidator: ((String) -> Unit)? = null,
    private val lastPoTokenFailure: (() -> Throwable?)? = null,
    private val streamInfoFetcher: (String) -> StreamInfo = { watchUrl ->
        StreamInfo.getInfo(serviceProvider(), watchUrl)
    }
) {
    suspend fun resolvePlayableStream(
        videoId: String,
        preferredQuality: YouTubeVideoQuality = YouTubeVideoQuality.AUTO,
        audioOnly: Boolean = false
    ): ResolvedStream = withContext(Dispatchers.IO) {
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val info = fetchStreamInfoWithPoTokenRetry(watchUrl)

        selectBestStream(
            videoId = videoId,
            info = info,
            preferredQuality = preferredQuality,
            audioOnly = audioOnly
        )
    }

    private fun fetchStreamInfoWithPoTokenRetry(watchUrl: String): StreamInfo {
        var lastError: Throwable? = null
        val maxAttempts = if (poTokenInvalidator != null) 2 else 1

        for (attempt in 1..maxAttempts) {
            try {
                return streamInfoFetcher(watchUrl)
            } catch (e: AgeRestrictedContentException) {
                throw IOException("This video is age-restricted and cannot be played anonymously.", e)
            } catch (e: GeographicRestrictionException) {
                throw IOException("This video is blocked in your region.", e)
            } catch (e: PrivateContentException) {
                throw IOException("This video is private or unavailable.", e)
            } catch (e: PoTokenGenerationException) {
                lastError = e
                Log.w(LOG_TAG, "poToken generation failed on attempt=$attempt: ${e.message}")
                if (attempt < maxAttempts) {
                    poTokenInvalidator?.invoke("po_token_generation_exception")
                    continue
                }
                throw IOException(VERIFICATION_ERROR_MESSAGE, e)
            } catch (e: ContentNotAvailableException) {
                lastError = e
                val raw = e.message.orEmpty()
                if (isBotOrReloadError(raw)) {
                    Log.w(LOG_TAG, "YouTube bot/reload rejection on attempt=$attempt: $raw")
                    if (attempt < maxAttempts) {
                        poTokenInvalidator?.invoke("content_unavailable_reload")
                        continue
                    }
                    throw IOException(VERIFICATION_ERROR_MESSAGE, lastPoTokenFailure?.invoke() ?: e)
                }
                throw IOException(raw.takeIf { it.isNotBlank() } ?: "This video is unavailable.", e)
            } catch (t: Throwable) {
                lastError = t
                val raw = t.message.orEmpty()
                if (isBotOrReloadError(raw)) {
                    val poFailure = lastPoTokenFailure?.invoke()
                    Log.w(LOG_TAG, "Stream resolution verification failure on attempt=$attempt: $raw (poCause=${poFailure?.message})")
                    if (attempt < maxAttempts) {
                        poTokenInvalidator?.invoke("stream_verification_retry")
                        continue
                    }
                    throw IOException(VERIFICATION_ERROR_MESSAGE, poFailure ?: t)
                }
                if (t is IOException) throw t
                throw IOException("Could not resolve playable stream: $raw", t)
            }
        }
        throw IOException(VERIFICATION_ERROR_MESSAGE, lastError)
    }

    internal fun isBotOrReloadError(message: String): Boolean {
        if (message.isBlank()) return false
        val m = message.lowercase()
        return m.contains("page needs to be reloaded") ||
            m.contains("not a bot") ||
            m.contains("sign in to confirm") ||
            m.contains("po_token") ||
            m.contains("potoken") ||
            m.contains("login_required")
    }

    internal fun selectBestStream(
        videoId: String,
        info: StreamInfo,
        preferredQuality: YouTubeVideoQuality,
        audioOnly: Boolean
    ): ResolvedStream {
        if (info.streamType == StreamType.LIVE_STREAM || info.streamType == StreamType.AUDIO_LIVE_STREAM) {
            throw IOException("Live streams are not supported yet in this build.")
        }

        val audioStreams = info.audioStreams
            .orEmpty()
            .filter { it.isUrl && !it.content.isNullOrBlank() }

        val bestAudio = pickBestAudio(audioStreams)
        val dashUrl = info.dashMpdUrl?.takeIf { it.isNotBlank() }

        if (audioOnly) {
            if (bestAudio == null) {
                throw IOException("No playable audio stream was found for this video.")
            }
            return ResolvedStream(
                videoId = videoId,
                title = info.name.orEmpty(),
                videoUrl = null,
                audioUrl = bestAudio.content,
                isProgressive = false,
                isAudioOnly = true,
                resolutionLabel = "${bestAudio.averageBitrate}kbps",
                durationSec = info.duration,
                dashManifestUrl = dashUrl
            )
        }

        val targetHeight = preferredQuality.targetHeightPx()

        // 1. Progressive (muxed) first — most reliable, single ExoPlayer MediaItem
        val progressiveStreams = info.videoStreams
            .orEmpty()
            .filter { it.isUrl && !it.content.isNullOrBlank() }
        val pickedProgressive = pickVideoByQuality(progressiveStreams, targetHeight)

        // If user asked for 1080p+ and only 360p/720p progressive exists, prefer adaptive HD when audio is available
        val adaptiveStreams = info.videoOnlyStreams
            .orEmpty()
            .filter { it.isUrl && !it.content.isNullOrBlank() }
        val pickedAdaptive = pickVideoByQuality(adaptiveStreams, targetHeight)

        val progressiveHeight = pickedProgressive?.let { parseHeight(it) } ?: 0
        val adaptiveHeight = pickedAdaptive?.let { parseHeight(it) } ?: 0

        Log.d(
            LOG_TAG,
            "selectBestStream videoId=$videoId quality=$preferredQuality progressive=${progressiveStreams.size} adaptive=${adaptiveStreams.size} audio=${audioStreams.size} dash=${!dashUrl.isNullOrBlank()}"
        )

        val explicitHdRequested = preferredQuality == YouTubeVideoQuality.Q720P ||
            preferredQuality == YouTubeVideoQuality.Q1080P
        val useAdaptiveOverProgressive =
            pickedProgressive == null ||
                (explicitHdRequested &&
                    bestAudio != null &&
                    pickedAdaptive != null &&
                    progressiveHeight < targetHeight &&
                    adaptiveHeight >= targetHeight)

        if (!useAdaptiveOverProgressive && pickedProgressive != null) {
            val altProgressive = progressiveStreams
                .firstOrNull { it.content != pickedProgressive.content }
                ?.content
            return ResolvedStream(
                videoId = videoId,
                title = info.name.orEmpty(),
                videoUrl = pickedProgressive.content,
                audioUrl = null,
                isProgressive = true,
                isAudioOnly = false,
                resolutionLabel = pickedProgressive.resolution.ifBlank { "${progressiveHeight}p" },
                durationSec = info.duration,
                fallbackProgressiveUrl = altProgressive,
                fallbackAudioUrl = bestAudio?.content,
                dashManifestUrl = dashUrl
            )
        }

        if (pickedAdaptive != null && bestAudio != null) {
            return ResolvedStream(
                videoId = videoId,
                title = info.name.orEmpty(),
                videoUrl = pickedAdaptive.content,
                audioUrl = bestAudio.content,
                isProgressive = false,
                isAudioOnly = false,
                resolutionLabel = pickedAdaptive.resolution.ifBlank { "${adaptiveHeight}p" },
                durationSec = info.duration,
                fallbackProgressiveUrl = pickedProgressive?.content,
                fallbackAudioUrl = bestAudio.content,
                dashManifestUrl = dashUrl
            )
        }

        if (bestAudio != null) {
            return ResolvedStream(
                videoId = videoId,
                title = info.name.orEmpty(),
                videoUrl = null,
                audioUrl = bestAudio.content,
                isProgressive = false,
                isAudioOnly = true,
                resolutionLabel = "${bestAudio.averageBitrate}kbps",
                durationSec = info.duration,
                dashManifestUrl = dashUrl
            )
        }

        throw IOException("No playable stream found for this video.")
    }

    private fun pickBestAudio(streams: List<AudioStream>): AudioStream? {
        if (streams.isEmpty()) return null
        return streams.sortedWith(
            compareByDescending<AudioStream> {
                val mime = it.format?.mimeType.orEmpty()
                mime.contains("mp4", ignoreCase = true) || mime.contains("m4a", ignoreCase = true)
            }.thenByDescending { it.averageBitrate }
        ).firstOrNull()
    }

    private fun pickVideoByQuality(streams: List<VideoStream>, targetHeight: Int): VideoStream? {
        if (streams.isEmpty()) return null
        // Prefer MP4/H.264 (avc1) for widest hardware decoder support across Android devices.
        val preferredContainer = streams.sortedWith(
            compareByDescending<VideoStream> {
                val mime = it.format?.mimeType.orEmpty()
                val codec = it.codec.orEmpty()
                mime.contains("mp4", ignoreCase = true) &&
                    (codec.isBlank() || codec.contains("avc", ignoreCase = true) || codec.contains("h264", ignoreCase = true))
            }.thenByDescending {
                it.format?.mimeType.orEmpty().contains("mp4", ignoreCase = true)
            }.thenByDescending {
                !it.codec.orEmpty().contains("av01", ignoreCase = true)
            }
        )
        val exactOrBelow = preferredContainer
            .filter { parseHeight(it) in 1..targetHeight }
            .maxByOrNull { parseHeight(it) }
        if (exactOrBelow != null) return exactOrBelow
        return preferredContainer.minByOrNull {
            val h = parseHeight(it)
            if (h <= 0) Int.MAX_VALUE else kotlin.math.abs(h - targetHeight)
        }
    }

    private fun parseHeight(stream: VideoStream): Int {
        val h = stream.height
        if (h > 0) return h
        return Regex("(\\d{3,4})p").find(stream.resolution.orEmpty())
            ?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    private fun YouTubeVideoQuality.targetHeightPx(): Int = when (this) {
        YouTubeVideoQuality.AUTO -> 720
        YouTubeVideoQuality.Q1080P -> 1080
        YouTubeVideoQuality.Q720P -> 720
        YouTubeVideoQuality.Q480P -> 480
        YouTubeVideoQuality.Q360P -> 360
    }

    companion object {
        private const val LOG_TAG = "YouTubePoToken"
        const val VERIFICATION_ERROR_MESSAGE =
            "Couldn't verify playback with YouTube — try again in a moment"
    }
}
