package dev.sagor.mika.ui.components

import android.content.Context
import android.media.AudioFormat
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.theme.LocalMikaColors
import dev.sagor.mika.util.Formatters
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Technical metadata extracted asynchronously via MediaMetadataRetriever / MediaExtractor.
 * Null fields indicate metadata was not present in the media container.
 */
@Immutable
data class ExtractedMediaTechInfo(
    val formatLabel: String? = null,
    val sampleRateHz: Int? = null,
    val bitDepthBits: Int? = null,
    val bitrateBps: Int? = null,
    val channelCount: Int? = null,
    val durationMs: Long? = null,
    val mimeType: String? = null,
    val audioCodec: String? = null,
    val videoCodec: String? = null,
    val frameRateFps: Float? = null,
    val width: Int? = null,
    val height: Int? = null,
    val rotationDeg: Int? = null,
    val albumArtist: String? = null,
    val composer: String? = null,
    val discNumber: String? = null,
    val trackNumber: String? = null,
    val bpm: String? = null,
    val hasEmbeddedArt: Boolean = false,
    val fileLastModifiedMs: Long? = null
)

data class MediaInfoCardPalette(
    val lightBg: Color,
    val darkBg: Color,
    val badgeStart: Color,
    val badgeEnd: Color,
    val lightLabel: Color,
    val darkLabel: Color
)

data class MediaInfoTileSpec(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val palette: MediaInfoCardPalette
)

object MediaInfoPalettes {
    val Violet = MediaInfoCardPalette(
        lightBg = Color(0xFFEEEAFC),
        darkBg = Color(0xFF211C33),
        badgeStart = Color(0xFF8B5CF6),
        badgeEnd = Color(0xFFC026D3),
        lightLabel = Color(0xFF5B21B6),
        darkLabel = Color(0xFFC4B5FD)
    )
    val Blue = MediaInfoCardPalette(
        lightBg = Color(0xFFE7F4FD),
        darkBg = Color(0xFF152436),
        badgeStart = Color(0xFF38BDF8),
        badgeEnd = Color(0xFF2563EB),
        lightLabel = Color(0xFF0369A1),
        darkLabel = Color(0xFF7DD3FC)
    )
    val Rose = MediaInfoCardPalette(
        lightBg = Color(0xFFFBEAF1),
        darkBg = Color(0xFF311A26),
        badgeStart = Color(0xFFF43F5E),
        badgeEnd = Color(0xFFE11D48),
        lightLabel = Color(0xFF9F1239),
        darkLabel = Color(0xFFFDA4AF)
    )
    val Amber = MediaInfoCardPalette(
        lightBg = Color(0xFFFBF1E4),
        darkBg = Color(0xFF2F2316),
        badgeStart = Color(0xFFFBBF24),
        badgeEnd = Color(0xFFEA580C),
        lightLabel = Color(0xFF92400E),
        darkLabel = Color(0xFFFCD34D)
    )
    val Emerald = MediaInfoCardPalette(
        lightBg = Color(0xFFE6F6F0),
        darkBg = Color(0xFF142B24),
        badgeStart = Color(0xFF10B981),
        badgeEnd = Color(0xFF0D9488),
        lightLabel = Color(0xFF065F46),
        darkLabel = Color(0xFF6EE7B7)
    )
    val Indigo = MediaInfoCardPalette(
        lightBg = Color(0xFFEAEFFD),
        darkBg = Color(0xFF1B2038),
        badgeStart = Color(0xFF6366F1),
        badgeEnd = Color(0xFF4338CA),
        lightLabel = Color(0xFF3730A3),
        darkLabel = Color(0xFFA5B4FC)
    )
    val Cyan = MediaInfoCardPalette(
        lightBg = Color(0xFFE4F4F7),
        darkBg = Color(0xFF13272E),
        badgeStart = Color(0xFF06B6D4),
        badgeEnd = Color(0xFF1D4ED8),
        lightLabel = Color(0xFF155E75),
        darkLabel = Color(0xFF67E8F9)
    )
    val Gold = MediaInfoCardPalette(
        lightBg = Color(0xFFF8F1E1),
        darkBg = Color(0xFF2D2514),
        badgeStart = Color(0xFFEAB308),
        badgeEnd = Color(0xFFD97706),
        lightLabel = Color(0xFF854D0E),
        darkLabel = Color(0xFFFDE047)
    )
}

/**
 * Extracts real technical metadata from a local content URI or file path.
 * Must be invoked off the main thread.
 */
fun extractMediaTechInfo(
    context: Context,
    contentUri: String,
    filePath: String,
    isVideo: Boolean
): ExtractedMediaTechInfo {
    var sampleRateHz: Int? = null
    var bitDepthBits: Int? = null
    var bitrateBps: Int? = null
    var channelCount: Int? = null
    var durationMs: Long? = null
    var mimeType: String? = null
    var audioCodec: String? = null
    var videoCodec: String? = null
    var frameRateFps: Float? = null
    var width: Int? = null
    var height: Int? = null
    var rotationDeg: Int? = null
    var albumArtist: String? = null
    var composer: String? = null
    var discNumber: String? = null
    var trackNumber: String? = null
    var bpm: String? = null
    var hasEmbeddedArt = false

    val parsedUri = runCatching { Uri.parse(contentUri) }.getOrNull()
    val localFile = filePath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    val fileLastModifiedMs = localFile?.lastModified()?.takeIf { it > 0L }

    // 1. MediaMetadataRetriever pass
    val retriever = MediaMetadataRetriever()
    try {
        val opened = when {
            parsedUri != null && parsedUri.scheme.equals("content", ignoreCase = true) -> {
                runCatching { retriever.setDataSource(context, parsedUri) }.isSuccess
            }
            localFile != null -> {
                runCatching { retriever.setDataSource(localFile.absolutePath) }.isSuccess
            }
            parsedUri != null && parsedUri.scheme.equals("file", ignoreCase = true) -> {
                parsedUri.path?.let { p -> runCatching { retriever.setDataSource(p) }.isSuccess } ?: false
            }
            else -> false
        }
        if (opened) {
            mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.trim()?.ifBlank { null }
            bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.takeIf { it > 0 }
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.takeIf { it > 0L }
            albumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)?.trim()?.ifBlank { null }
            composer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER)?.trim()?.ifBlank { null }
            discNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)?.trim()?.ifBlank { null }
            trackNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)?.trim()?.ifBlank { null }
            hasEmbeddedArt = runCatching { retriever.embeddedPicture?.isNotEmpty() == true }.getOrDefault(false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()?.takeIf { it > 0 }
                bitDepthBits = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()?.takeIf { it > 0 }
            }
            if (isVideo) {
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()?.takeIf { it > 0 }
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()?.takeIf { it > 0 }
                rotationDeg = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val frameCount = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toFloatOrNull()
                    val durSec = (durationMs ?: 0L) / 1000f
                    if (frameCount != null && frameCount > 0f && durSec > 0f) {
                        frameRateFps = (frameCount / durSec).takeIf { it in 1f..240f }
                    }
                }
            }
        }
    } catch (_: Throwable) {
    } finally {
        runCatching { retriever.release() }
    }

    // 2. MediaExtractor pass for exact sample rate, channels, codecs, PCM bit depth, and FPS
    val extractor = MediaExtractor()
    try {
        val opened = when {
            parsedUri != null && parsedUri.scheme.equals("content", ignoreCase = true) -> {
                runCatching { extractor.setDataSource(context, parsedUri, null) }.isSuccess
            }
            localFile != null -> {
                runCatching { extractor.setDataSource(localFile.absolutePath) }.isSuccess
            }
            parsedUri != null && parsedUri.scheme.equals("file", ignoreCase = true) -> {
                parsedUri.path?.let { p -> runCatching { extractor.setDataSource(p) }.isSuccess } ?: false
            }
            else -> false
        }
        if (opened) {
            for (i in 0 until extractor.trackCount) {
                val format = runCatching { extractor.getTrackFormat(i) }.getOrNull() ?: continue
                val trackMime = runCatching { format.getString(MediaFormat.KEY_MIME) }.getOrNull().orEmpty()
                if (trackMime.startsWith("audio/") && audioCodec == null) {
                    audioCodec = formatCodecName(trackMime)
                    if (sampleRateHz == null && format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRateHz = runCatching { format.getInteger(MediaFormat.KEY_SAMPLE_RATE) }.getOrNull()?.takeIf { it > 0 }
                    }
                    if (channelCount == null && format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channelCount = runCatching { format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }.getOrNull()?.takeIf { it > 0 }
                    }
                    if (bitrateBps == null && format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                        bitrateBps = runCatching { format.getInteger(MediaFormat.KEY_BIT_RATE) }.getOrNull()?.takeIf { it > 0 }
                    }
                    if (bitDepthBits == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        bitDepthBits = when (runCatching { format.getInteger(MediaFormat.KEY_PCM_ENCODING) }.getOrNull()) {
                            AudioFormat.ENCODING_PCM_8BIT -> 8
                            AudioFormat.ENCODING_PCM_16BIT -> 16
                            AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                            AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 32
                            else -> null
                        }
                    }
                    if (bitDepthBits == null && trackMime.equals("audio/flac", ignoreCase = true)) {
                        // MediaExtractor sometimes omits KEY_PCM_ENCODING for FLAC; leave null if unknown.
                    }
                } else if (trackMime.startsWith("video/") && videoCodec == null) {
                    videoCodec = formatCodecName(trackMime)
                    if (width == null && format.containsKey(MediaFormat.KEY_WIDTH)) {
                        width = runCatching { format.getInteger(MediaFormat.KEY_WIDTH) }.getOrNull()?.takeIf { it > 0 }
                    }
                    if (height == null && format.containsKey(MediaFormat.KEY_HEIGHT)) {
                        height = runCatching { format.getInteger(MediaFormat.KEY_HEIGHT) }.getOrNull()?.takeIf { it > 0 }
                    }
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        val fps = runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }.getOrNull()
                            ?: runCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE) }.getOrNull()
                        if (fps != null && fps in 1f..240f) {
                            frameRateFps = fps
                        }
                    }
                    if (rotationDeg == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && format.containsKey(MediaFormat.KEY_ROTATION)) {
                        rotationDeg = runCatching { format.getInteger(MediaFormat.KEY_ROTATION) }.getOrNull()
                    }
                }
            }
        }
    } catch (_: Throwable) {
    } finally {
        runCatching { extractor.release() }
    }

    val ext = resolveExtension(filePath = filePath, contentUri = contentUri)
    val formatLabel = ext?.uppercase(Locale.US)?.takeIf { it.length in 2..6 }
        ?: formatFromMime(mimeType)

    return ExtractedMediaTechInfo(
        formatLabel = formatLabel,
        sampleRateHz = sampleRateHz,
        bitDepthBits = bitDepthBits,
        bitrateBps = bitrateBps,
        channelCount = channelCount,
        durationMs = durationMs,
        mimeType = mimeType,
        audioCodec = audioCodec,
        videoCodec = videoCodec,
        frameRateFps = frameRateFps,
        width = width,
        height = height,
        rotationDeg = rotationDeg,
        albumArtist = albumArtist,
        composer = composer,
        discNumber = discNumber,
        trackNumber = trackNumber,
        bpm = bpm,
        hasEmbeddedArt = hasEmbeddedArt,
        fileLastModifiedMs = fileLastModifiedMs
    )
}

private fun resolveExtension(filePath: String, contentUri: String): String? {
    val cleanPath = filePath.substringBefore('?')
    val fromPath = cleanPath.substringAfterLast('/', "").substringAfterLast('.', "")
    if (fromPath.isNotBlank() && fromPath.length <= 6 && fromPath.all { it.isLetterOrDigit() }) {
        return fromPath
    }
    val cleanUri = runCatching { Uri.decode(contentUri) }.getOrDefault(contentUri).substringBefore('?')
    val fromUri = cleanUri.substringAfterLast('/', "").substringAfterLast('.', "")
    if (fromUri.isNotBlank() && fromUri.length <= 6 && fromUri.all { it.isLetterOrDigit() }) {
        return fromUri
    }
    return null
}

private fun formatFromMime(mime: String?): String? {
    val normalized = mime?.lowercase(Locale.US)?.trim().orEmpty()
    return when {
        normalized.isBlank() -> null
        normalized.contains("flac") -> "FLAC"
        normalized.contains("alac") -> "ALAC"
        normalized.contains("mp4a") || normalized == "audio/mp4" -> "M4A"
        normalized.contains("mpeg") -> "MP3"
        normalized.contains("opus") -> "OPUS"
        normalized.contains("ogg") || normalized.contains("vorbis") -> "OGG"
        normalized.contains("wav") || normalized.contains("x-wav") -> "WAV"
        normalized.contains("aac") -> "AAC"
        normalized.contains("matroska") || normalized.contains("mkv") -> "MKV"
        normalized.contains("webm") -> "WEBM"
        normalized.contains("mp4") -> "MP4"
        normalized.contains("quicktime") -> "MOV"
        normalized.contains("3gpp") -> "3GP"
        else -> normalized.substringAfter('/', normalized).uppercase(Locale.US).take(6)
    }
}

private fun formatCodecName(trackMime: String): String {
    val lower = trackMime.lowercase(Locale.US)
    return when {
        lower.contains("mp4a-latm") || lower == "audio/mp4a" || lower.contains("aac") -> "AAC"
        lower.contains("mpeg") -> "MP3"
        lower.contains("flac") -> "FLAC"
        lower.contains("alac") -> "ALAC"
        lower.contains("opus") -> "Opus"
        lower.contains("vorbis") -> "Vorbis"
        lower.contains("raw") -> "PCM"
        lower.contains("ac3") && !lower.contains("eac3") -> "AC-3"
        lower.contains("eac3") -> "E-AC-3"
        lower.contains("avc") || lower.contains("h264") -> "H.264 / AVC"
        lower.contains("hevc") || lower.contains("h265") -> "H.265 / HEVC"
        lower.contains("av01") || lower.contains("av1") -> "AV1"
        lower.contains("vp9") -> "VP9"
        lower.contains("vp8") -> "VP8"
        lower.contains("mpeg4") -> "MPEG-4"
        else -> lower.substringAfter('/', lower).uppercase(Locale.US)
    }
}

fun classifyCompression(formatLabel: String?, mimeType: String?, audioCodec: String?): String {
    val joined = listOfNotNull(formatLabel, mimeType, audioCodec).joinToString(" ").lowercase(Locale.US)
    return when {
        joined.contains("flac") || joined.contains("alac") || joined.contains("wav") ||
            joined.contains("aiff") || joined.contains("ape") || joined.contains("dsd") ||
            joined.contains("pcm") || joined.contains("raw") -> "Lossless"
        joined.contains("mp3") || joined.contains("m4a") || joined.contains("aac") ||
            joined.contains("ogg") || joined.contains("opus") || joined.contains("vorbis") ||
            joined.contains("wma") || joined.contains("mp4") || joined.contains("mpeg") -> "Lossy"
        else -> "—"
    }
}

fun formatSampleRate(hz: Int?): String {
    if (hz == null || hz <= 0) return "—"
    val khz = hz / 1000.0
    return if (hz % 1000 == 0) {
        "${hz / 1000} kHz"
    } else {
        String.format(Locale.US, "%.1f kHz", khz)
    }
}

fun formatChannels(count: Int?): String = when (count) {
    null -> "—"
    1 -> "Mono"
    2 -> "Stereo"
    6 -> "5.1 Surround"
    8 -> "7.1 Surround"
    else -> "$count ch"
}

fun formatBitrateLabel(bps: Int?, fallbackDurationMs: Long = 0L, sizeBytes: Long = 0L): String {
    val resolvedBps = bps?.takeIf { it > 0 } ?: if (fallbackDurationMs > 0L && sizeBytes > 0L) {
        ((sizeBytes * 8L) / (fallbackDurationMs / 1000.0)).toInt().takeIf { it > 0 }
    } else {
        null
    }
    return if (resolvedBps != null && resolvedBps > 0) {
        "${(resolvedBps / 1000.0).roundToInt()} kbps"
    } else {
        "—"
    }
}

fun formatAspectRatio(width: Int, height: Int): String? {
    if (width <= 0 || height <= 0) return null
    val r = width.toFloat() / height.toFloat()
    return when {
        kotlin.math.abs(r - 16f / 9f) < 0.05f -> "16:9"
        kotlin.math.abs(r - 9f / 16f) < 0.05f -> "9:16"
        kotlin.math.abs(r - 4f / 3f) < 0.05f -> "4:3"
        kotlin.math.abs(r - 3f / 4f) < 0.05f -> "3:4"
        kotlin.math.abs(r - 21f / 9f) < 0.08f -> "21:9"
        kotlin.math.abs(r - 1f) < 0.04f -> "1:1"
        else -> {
            fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
            val d = gcd(width, height).coerceAtLeast(1)
            "${width / d}:${height / d}"
        }
    }
}

/**
 * Builds the 8 primary pastel capsule cards matching the reference design for Audio tracks.
 */
fun buildAudioTechTiles(song: Song, tech: ExtractedMediaTechInfo?): List<MediaInfoTileSpec> {
    val formatVal = tech?.formatLabel
        ?: formatFromMime(song.mimeType)
        ?: "AUDIO"
    val effectiveBitrate = tech?.bitrateBps ?: song.bitrate.takeIf { it > 0 }
    val effectiveDuration = tech?.durationMs ?: song.durationMs
    val effectiveMime = tech?.mimeType ?: song.mimeType
    val compression = classifyCompression(formatVal, effectiveMime, tech?.audioCodec)
    val bitDepthText = tech?.bitDepthBits?.let { "$it-bit" }
        ?: if (compression == "Lossless") "16-bit+" else "—"

    return listOf(
        MediaInfoTileSpec(
            label = "FORMAT",
            value = formatVal,
            icon = MikaIcons.FileFormatBroken,
            palette = MediaInfoPalettes.Violet
        ),
        MediaInfoTileSpec(
            label = "SAMPLE RATE",
            value = formatSampleRate(tech?.sampleRateHz),
            icon = MikaIcons.WaveSineBroken,
            palette = MediaInfoPalettes.Blue
        ),
        MediaInfoTileSpec(
            label = "BIT DEPTH",
            value = bitDepthText,
            icon = MikaIcons.BitDepthStairsBroken,
            palette = MediaInfoPalettes.Rose
        ),
        MediaInfoTileSpec(
            label = "BITRATE",
            value = formatBitrateLabel(effectiveBitrate, effectiveDuration, song.sizeBytes),
            icon = MikaIcons.Speedometer,
            palette = MediaInfoPalettes.Amber
        ),
        MediaInfoTileSpec(
            label = "CHANNELS",
            value = formatChannels(tech?.channelCount),
            icon = MikaIcons.StereoChannelsBroken,
            palette = MediaInfoPalettes.Emerald
        ),
        MediaInfoTileSpec(
            label = "DURATION",
            value = Formatters.formatDuration(effectiveDuration),
            icon = MikaIcons.Clock,
            palette = MediaInfoPalettes.Indigo
        ),
        MediaInfoTileSpec(
            label = "SIZE",
            value = if (song.sizeBytes > 0L) Formatters.formatFileSize(song.sizeBytes) else "—",
            icon = MikaIcons.DiscSimpleBroken,
            palette = MediaInfoPalettes.Cyan
        ),
        MediaInfoTileSpec(
            label = "COMPRESSION",
            value = compression,
            icon = MikaIcons.SparkleBroken,
            palette = MediaInfoPalettes.Gold
        )
    )
}

/**
 * Builds the 8 primary pastel capsule cards matching the reference design for Video tracks.
 */
fun buildVideoTechTiles(video: VideoItem, tech: ExtractedMediaTechInfo?): List<MediaInfoTileSpec> {
    val formatVal = tech?.formatLabel
        ?: formatFromMime(video.mimeType)
        ?: "VIDEO"
    val w = tech?.width?.takeIf { it > 0 } ?: video.width
    val h = tech?.height?.takeIf { it > 0 } ?: video.height
    val resText = if (w > 0 && h > 0) "${w}×${h}" else "—"
    val fpsText = tech?.frameRateFps?.let { fps ->
        if (kotlin.math.abs(fps - fps.roundToInt()) < 0.08f) "${fps.roundToInt()} fps"
        else String.format(Locale.US, "%.2f fps", fps)
    } ?: "—"
    val effectiveDuration = tech?.durationMs ?: video.durationMs

    return listOf(
        MediaInfoTileSpec(
            label = "FORMAT",
            value = formatVal,
            icon = MikaIcons.FileFormatBroken,
            palette = MediaInfoPalettes.Violet
        ),
        MediaInfoTileSpec(
            label = "RESOLUTION",
            value = resText,
            icon = MikaIcons.AspectFrameBroken,
            palette = MediaInfoPalettes.Blue
        ),
        MediaInfoTileSpec(
            label = "FRAME RATE",
            value = fpsText,
            icon = MikaIcons.VideoLinear,
            palette = MediaInfoPalettes.Rose
        ),
        MediaInfoTileSpec(
            label = "BITRATE",
            value = formatBitrateLabel(tech?.bitrateBps, effectiveDuration, video.sizeBytes),
            icon = MikaIcons.Speedometer,
            palette = MediaInfoPalettes.Amber
        ),
        MediaInfoTileSpec(
            label = "DURATION",
            value = Formatters.formatDuration(effectiveDuration),
            icon = MikaIcons.Clock,
            palette = MediaInfoPalettes.Indigo
        ),
        MediaInfoTileSpec(
            label = "SIZE",
            value = if (video.sizeBytes > 0L) Formatters.formatFileSize(video.sizeBytes) else "—",
            icon = MikaIcons.DiscSimpleBroken,
            palette = MediaInfoPalettes.Cyan
        ),
        MediaInfoTileSpec(
            label = "VIDEO CODEC",
            value = tech?.videoCodec ?: "—",
            icon = MikaIcons.Cpu,
            palette = MediaInfoPalettes.Emerald
        ),
        MediaInfoTileSpec(
            label = "AUDIO CODEC",
            value = tech?.audioCodec ?: "—",
            icon = MikaIcons.Sound,
            palette = MediaInfoPalettes.Gold
        )
    )
}

/**
 * 2-column grid of pastel pill/capsule cards matching the reference image.
 */
@Composable
fun MediaTechInfoGrid(
    tiles: List<MediaInfoTileSpec>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        tiles.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { spec ->
                    MediaTechInfoCard(
                        spec = spec,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MediaTechInfoCard(
    spec: MediaInfoTileSpec,
    modifier: Modifier = Modifier
) {
    val isDark = LocalMikaColors.current.isDark
    val bgColor = if (isDark) spec.palette.darkBg else spec.palette.lightBg
    val labelColor = if (isDark) spec.palette.darkLabel else spec.palette.lightLabel
    val valueColor = if (isDark) Color(0xFFF3F4F6) else Color(0xFF18181B)
    val border = if (isDark) {
        BorderStroke(0.8.dp, spec.palette.badgeStart.copy(alpha = 0.24f))
    } else {
        BorderStroke(0.5.dp, spec.palette.badgeStart.copy(alpha = 0.12f))
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = bgColor,
        border = border
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(spec.palette.badgeStart, spec.palette.badgeEnd)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = spec.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = spec.value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MediaExtraDetailsSection(
    title: String,
    entries: List<Triple<ImageVector, String, String>>,
    modifier: Modifier = Modifier
) {
    if (entries.isEmpty()) return
    val mikaColors = LocalMikaColors.current
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp)
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.75.dp, mikaColors.glassBorder.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                entries.forEachIndexed { idx, (icon, label, value) ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(accent.copy(alpha = 0.11f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.42f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(0.58f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
