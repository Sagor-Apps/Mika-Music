package dev.sagor.mika.media

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.util.LruCache
import dev.sagor.mika.cache.MikaPersistentCache
import dev.sagor.mika.cache.MikaPersistentCache.CacheCategory
import dev.sagor.mika.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Extracts and caches normalized audio amplitude waveforms (48 bars) per track
 * so seek bars can render real track envelope peaks cleanly across both short and long files.
 */
object WaveformExtractor {
    const val BAR_COUNT = 48
    private const val CACHE_DIR = "waveform_cache"
    private val memoryCache = LruCache<String, FloatArray>(64)

    suspend fun getOrExtractWaveform(context: Context, song: Song): FloatArray = withContext(Dispatchers.IO) {
        val memKey = "v2_${song.id}_${song.dateModifiedSec}_${song.durationMs}"
        memoryCache.get(memKey)?.let { return@withContext it }

        val cachedBytes = MikaPersistentCache.getOrPutBytes(
            context = context,
            category = CacheCategory.WAVEFORMS,
            key = memKey
        ) {
            val extracted = extractPeaksFast(context, song) ?: return@getOrPutBytes null
            encodeBinaryWaveform(extracted)
        }

        if (cachedBytes != null) {
            val decoded = decodeBinaryWaveform(cachedBytes)
            if (decoded != null) {
                memoryCache.put(memKey, decoded)
                return@withContext decoded
            }
        }

        val fallback = deterministicFallbackWaveform(song)
        memoryCache.put(memKey, fallback)
        fallback
    }

    internal fun encodeBinaryWaveform(values: FloatArray): ByteArray {
        val baos = ByteArrayOutputStream(values.size * 4)
        DataOutputStream(baos).use { dos ->
            for (v in values) {
                dos.writeFloat(v.coerceIn(0.10f, 1.0f))
            }
        }
        return baos.toByteArray()
    }

    internal fun decodeBinaryWaveform(bytes: ByteArray): FloatArray? {
        if (bytes.size != BAR_COUNT * 4) return null
        return runCatching {
            DataInputStream(ByteArrayInputStream(bytes)).use { dis ->
                FloatArray(BAR_COUNT) { dis.readFloat().coerceIn(0.10f, 1.0f) }
            }
        }.getOrNull()
    }

    internal fun formatWaveformCsv(values: FloatArray): String =
        values.joinToString(",") { String.format(Locale.US, "%.3f", it) }

    internal fun normalizeWaveformPeaks(rawPeaks: FloatArray): FloatArray {
        if (rawPeaks.isEmpty()) return FloatArray(BAR_COUNT) { 0.22f }
        val nonZero = rawPeaks.filter { it > 0.0001f }.sorted()
        if (nonZero.isEmpty()) return FloatArray(rawPeaks.size) { 0.16f }
        // Use 95th percentile peak so a single transient in long tracks never crushes all other bars
        val p95Index = ((nonZero.size - 1) * 0.95).toInt().coerceIn(0, nonZero.lastIndex)
        val refPeak = nonZero[p95Index].coerceAtLeast(0.015f)
        return FloatArray(rawPeaks.size) { idx ->
            val ratio = (rawPeaks[idx] / refPeak).coerceIn(0f, 1.25f)
            val shaped = ratio.toDouble().pow(0.75).toFloat()
            max(0.12f, shaped.coerceIn(0.12f, 1.0f))
        }
    }

    private fun extractPeaksFast(context: Context, song: Song): FloatArray? {
        val extractor = MediaExtractor()
        return runCatching {
            var opened = false
            if (song.contentUri.isNotBlank()) {
                opened = runCatching {
                    extractor.setDataSource(context, Uri.parse(song.contentUri), null)
                }.isSuccess
            }
            if (!opened && song.filePath.isNotBlank() && File(song.filePath).exists()) {
                opened = runCatching { extractor.setDataSource(song.filePath) }.isSuccess
            }
            if (!opened) return null

            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val tf = extractor.getTrackFormat(i)
                val mime = tf.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = tf
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return null

            extractor.selectTrack(audioTrackIndex)
            val formatDurationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else 0L
            val songDurationUs = song.durationMs.coerceAtLeast(0L) * 1000L
            val durationUs = max(formatDurationUs, songDurationUs).coerceAtLeast(1_000_000L)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val codec = MediaCodec.createDecoderByType(mime)
            val peaks = FloatArray(BAR_COUNT)
            val barHasSignal = BooleanArray(BAR_COUNT)
            var validBars = 0
            try {
                codec.configure(format, null, null, 0)
                codec.start()

                var pcmEncoding = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                    format.containsKey(MediaFormat.KEY_PCM_ENCODING)
                ) {
                    format.getInteger(MediaFormat.KEY_PCM_ENCODING)
                } else {
                    AudioFormat.ENCODING_PCM_16BIT
                }

                val bufferInfo = MediaCodec.BufferInfo()
                val rawBuf = java.nio.ByteBuffer.allocate(96 * 1024).order(ByteOrder.LITTLE_ENDIAN)
                val maxProbeUs = (durationUs * 0.985).toLong().coerceAtLeast(0L)

                // Probe BAR_COUNT evenly spaced windows across the track; clamp end to avoid instant EOS on long tracks
                for (barIdx in 0 until BAR_COUNT) {
                    val targetUs = (((barIdx + 0.5) / BAR_COUNT) * durationUs)
                        .toLong()
                        .coerceIn(0L, maxProbeUs)
                    extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    codec.flush()

                    var rmsSum = 0.0
                    var sampleCount = 0
                    var iterations = 0
                    var inputDone = false
                    while (iterations < 48 && sampleCount < 4096) {
                        iterations++
                        if (!inputDone) {
                            val inIdx = codec.dequeueInputBuffer(10_000L)
                            if (inIdx >= 0) {
                                val inBuf = codec.getInputBuffer(inIdx)
                                rawBuf.clear()
                                val readSize = extractor.readSampleData(rawBuf, 0)
                                if (readSize < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputDone = true
                                } else {
                                    rawBuf.limit(readSize)
                                    inBuf?.clear()
                                    inBuf?.put(rawBuf)
                                    codec.queueInputBuffer(inIdx, 0, readSize, extractor.sampleTime, 0)
                                    extractor.advance()
                                }
                            }
                        }

                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                        if (outIdx >= 0) {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val dup = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN)
                                when (pcmEncoding) {
                                    AudioFormat.ENCODING_PCM_FLOAT -> {
                                        while (dup.remaining() >= 4 && sampleCount < 4096) {
                                            val pcm = dup.float.toDouble().coerceIn(-1.0, 1.0)
                                            rmsSum += pcm * pcm
                                            sampleCount++
                                        }
                                    }
                                    AudioFormat.ENCODING_PCM_8BIT -> {
                                        while (dup.remaining() >= 1 && sampleCount < 4096) {
                                            val pcm = ((dup.get().toInt() and 0xFF) - 128) / 128.0
                                            rmsSum += pcm * pcm
                                            sampleCount++
                                        }
                                    }
                                    32 /* AudioFormat.ENCODING_PCM_32BIT */ -> {
                                        while (dup.remaining() >= 4 && sampleCount < 4096) {
                                            val pcm = dup.int / 2147483648.0
                                            rmsSum += pcm * pcm
                                            sampleCount++
                                        }
                                    }
                                    21 /* AudioFormat.ENCODING_PCM_24BIT_PACKED */ -> {
                                        while (dup.remaining() >= 3 && sampleCount < 4096) {
                                            val b0 = dup.get().toInt() and 0xFF
                                            val b1 = dup.get().toInt() and 0xFF
                                            val b2 = dup.get().toInt()
                                            val sample = (b2 shl 16) or (b1 shl 8) or b0
                                            val pcm = sample / 8388608.0
                                            rmsSum += pcm * pcm
                                            sampleCount++
                                        }
                                    }
                                    else -> {
                                        while (dup.remaining() >= 2 && sampleCount < 4096) {
                                            val pcm = dup.short / 32768.0
                                            rmsSum += pcm * pcm
                                            sampleCount++
                                        }
                                    }
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                            runCatching {
                                val outFmt = codec.outputFormat
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                                    outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                                ) {
                                    pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                                }
                            }
                            continue
                        }
                    }

                    if (sampleCount > 0) {
                        peaks[barIdx] = sqrt(rmsSum / sampleCount).toFloat()
                        barHasSignal[barIdx] = true
                        validBars++
                    }
                }
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
            }

            if (validBars < BAR_COUNT / 4) return null
            // Smoothly interpolate any isolated un-decoded probe frames using neighbors
            for (i in 0 until BAR_COUNT) {
                if (!barHasSignal[i]) {
                    val left = (i - 1 downTo 0).firstOrNull { barHasSignal[it] }?.let { peaks[it] }
                    val right = (i + 1 until BAR_COUNT).firstOrNull { barHasSignal[it] }?.let { peaks[it] }
                    peaks[i] = when {
                        left != null && right != null -> (left + right) * 0.5f
                        left != null -> left
                        right != null -> right
                        else -> 0.08f
                    }
                }
            }
            normalizeWaveformPeaks(peaks)
        }.also {
            runCatching { extractor.release() }
        }.getOrNull()
    }

    private fun deterministicFallbackWaveform(song: Song): FloatArray {
        var seed = song.id xor (song.durationMs * 31L)
        return FloatArray(BAR_COUNT) { idx ->
            seed = seed * 6364136223846793005L + 1442695040888963407L
            val rand = ((abs(seed shr 32) % 1000).toFloat() / 1000f)
            val env = 0.35f + 0.45f * kotlin.math.sin((idx.toFloat() / BAR_COUNT) * Math.PI).toFloat()
            (env * 0.65f + rand * 0.35f).coerceIn(0.14f, 0.98f)
        }
    }

    fun clearCache(context: Context): Long {
        memoryCache.evictAll()
        var freed = MikaPersistentCache.clearCategory(context, CacheCategory.WAVEFORMS)
        val dir = File(context.cacheDir, CACHE_DIR)
        if (dir.exists()) {
            dir.listFiles()?.forEach {
                freed += it.length()
                it.delete()
            }
        }
        return freed
    }
}
