package dev.sagor.mika.youtube.data.newpipe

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
    val expiresHintMs: Long = System.currentTimeMillis() + DEFAULT_EXPIRY_HINT_MS
) {
    val isPlayable: Boolean
        get() = !videoUrl.isNullOrBlank() || !audioUrl.isNullOrBlank()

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
 */
class NewPipeStreamResolver(
    private val serviceProvider: () -> org.schabi.newpipe.extractor.StreamingService = {
        NewPipeInit.youTubeService
    }
) {
    suspend fun resolvePlayableStream(
        videoId: String,
        preferredQuality: YouTubeVideoQuality = YouTubeVideoQuality.AUTO,
        audioOnly: Boolean = false
    ): ResolvedStream = withContext(Dispatchers.IO) {
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val info = try {
            StreamInfo.getInfo(serviceProvider(), watchUrl)
        } catch (e: AgeRestrictedContentException) {
            throw IOException("This video is age-restricted and cannot be played anonymously.", e)
        } catch (e: GeographicRestrictionException) {
            throw IOException("This video is blocked in your region.", e)
        } catch (e: PrivateContentException) {
            throw IOException("This video is private or unavailable.", e)
        } catch (e: ContentNotAvailableException) {
            throw IOException(e.message?.takeIf { it.isNotBlank() } ?: "This video is unavailable.", e)
        } catch (e: IOException) {
            throw e
        } catch (t: Throwable) {
            throw IOException("Could not resolve playable stream: ${t.message}", t)
        }

        selectBestStream(
            videoId = videoId,
            info = info,
            preferredQuality = preferredQuality,
            audioOnly = audioOnly
        )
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
                durationSec = info.duration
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

        val useAdaptiveOverProgressive =
            pickedProgressive == null ||
                (bestAudio != null &&
                    pickedAdaptive != null &&
                    targetHeight >= 720 &&
                    progressiveHeight < targetHeight &&
                    adaptiveHeight >= targetHeight)

        if (!useAdaptiveOverProgressive && pickedProgressive != null) {
            return ResolvedStream(
                videoId = videoId,
                title = info.name.orEmpty(),
                videoUrl = pickedProgressive.content,
                audioUrl = null,
                isProgressive = true,
                isAudioOnly = false,
                resolutionLabel = pickedProgressive.resolution.ifBlank { "${progressiveHeight}p" },
                durationSec = info.duration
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
                durationSec = info.duration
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
                durationSec = info.duration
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
        val preferredContainer = streams.sortedWith(
            compareByDescending<VideoStream> {
                val mime = it.format?.mimeType.orEmpty()
                mime.contains("mp4", ignoreCase = true)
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
}
