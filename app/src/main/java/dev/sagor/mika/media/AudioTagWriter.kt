package dev.sagor.mika.media

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import dev.sagor.mika.cache.CacheStorage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin streaming audio tag & embedded cover writer.
 * Priority: M4A/MP4 -> MP3 -> FLAC. OGG/Opus return [WriteResult.UnsupportedFormat].
 * Never requests MANAGE_EXTERNAL_STORAGE; writes via temp file + `openFileDescriptor(uri, "rwt")`
 * (with direct local file fallback for file:// paths).
 */
object AudioTagWriter {

    const val MSG_UNSUPPORTED_FORMAT = "Tag editing is not supported for this format."
    const val MSG_PERMISSION_DENIED = "Permission to write to this file was denied."
    const val MSG_WRITE_FAILED = "Could not write tags. The original file is unchanged."

    private const val MAX_TAG_ARTWORK_DIM_PX = 1200
    private const val TAG_ARTWORK_JPEG_QUALITY = 90

    data class TagWriteRequest(
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val genre: String? = null,
        val year: Int? = null,
        val trackNumber: Int? = null,
        val artworkJpegBytes: ByteArray? = null,
        val removeArtwork: Boolean = false
    )

    sealed class WriteResult {
        data object Success : WriteResult()
        data class UnsupportedFormat(val message: String = MSG_UNSUPPORTED_FORMAT) : WriteResult()
        data class NeedsWritePermission(
            val uri: Uri,
            val recoverable: RecoverableSecurityException? = null,
            val message: String = MSG_PERMISSION_DENIED
        ) : WriteResult()
        data class Failure(val message: String = MSG_WRITE_FAILED) : WriteResult()
    }

    private enum class SupportedFormat { MP4, MP3, FLAC, UNSUPPORTED }

    private fun detectFormat(filePath: String, mimeType: String): SupportedFormat {
        val ext = filePath.substringAfterLast('.', "").lowercase()
        val mime = mimeType.lowercase()
        return when {
            ext in setOf("m4a", "mp4", "m4b", "m4p", "m4v", "mov", "3gp") ||
                mime.contains("mp4") || mime.contains("m4a") || mime.contains("aac") -> SupportedFormat.MP4
            ext == "mp3" || mime.contains("mpeg") || mime.contains("mp3") -> SupportedFormat.MP3
            ext == "flac" || mime.contains("flac") -> SupportedFormat.FLAC
            ext in setOf("ogg", "opus", "oga") || mime.contains("ogg") || mime.contains("opus") -> SupportedFormat.UNSUPPORTED
            else -> SupportedFormat.UNSUPPORTED
        }
    }

    fun isSupportedForTagEditing(filePath: String, mimeType: String): Boolean =
        detectFormat(filePath, mimeType) != SupportedFormat.UNSUPPORTED

    fun prepareArtworkJpegForTag(rawBytes: ByteArray): ByteArray? {
        if (rawBytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds) }
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var sample = 1
        var longest = maxOf(srcW, srcH)
        while ((longest / 2) >= MAX_TAG_ARTWORK_DIM_PX) {
            sample *= 2
            longest /= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = runCatching { BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts) }
            .getOrNull() ?: return null
        val maxSide = maxOf(decoded.width, decoded.height)
        val finalBmp = if (maxSide > MAX_TAG_ARTWORK_DIM_PX) {
            val ratio = MAX_TAG_ARTWORK_DIM_PX.toFloat() / maxSide.toFloat()
            val tw = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val th = (decoded.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, tw, th, true)
        } else {
            decoded
        }
        return try {
            val baos = ByteArrayOutputStream()
            val ok = finalBmp.compress(Bitmap.CompressFormat.JPEG, TAG_ARTWORK_JPEG_QUALITY, baos)
            if (ok && baos.size() > 0) baos.toByteArray() else null
        } finally {
            if (finalBmp !== decoded && !finalBmp.isRecycled) finalBmp.recycle()
            if (!decoded.isRecycled) decoded.recycle()
        }
    }

    fun writeTags(
        context: Context,
        filePath: String,
        contentUri: String,
        mimeType: String,
        request: TagWriteRequest,
        preserveDateModified: Boolean = false,
        safeInPlaceOnlyForVideo: Boolean = false
    ): WriteResult {
        val format = detectFormat(filePath, mimeType)
        if (format == SupportedFormat.UNSUPPORTED) {
            return WriteResult.UnsupportedFormat(MSG_UNSUPPORTED_FORMAT)
        }

        val uri = contentUri.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val localFile = filePath.takeIf { it.isNotBlank() }?.let(::File)
        val originalModifiedMs = localFile?.takeIf { it.exists() }?.lastModified() ?: 0L
        val originalDurationMs = queryDurationMs(context, uri, localFile)

        val tempDir = CacheStorage.tempDir(context)
        val tempExt = localFile?.extension?.takeIf { it.isNotBlank() } ?: when (format) {
            SupportedFormat.MP4 -> "m4a"
            SupportedFormat.MP3 -> "mp3"
            SupportedFormat.FLAC -> "flac"
            else -> "tmp"
        }
        val tempSrc = File(tempDir, "tag_src_${System.nanoTime()}.$tempExt")
        val tempOut = File(tempDir, "tag_out_${System.nanoTime()}.$tempExt")

        try {
            val inputSourceFile: File = when {
                localFile != null && localFile.isFile && localFile.canRead() -> localFile
                uri != null -> {
                    val copied = runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(tempSrc).use { output -> input.copyTo(output, 64 * 1024) }
                        }
                        tempSrc.isFile && tempSrc.length() > 0L
                    }.getOrDefault(false)
                    if (!copied) return WriteResult.Failure(MSG_WRITE_FAILED)
                    tempSrc
                }
                else -> return WriteResult.Failure(MSG_WRITE_FAILED)
            }

            val wroteTemp = when (format) {
                SupportedFormat.MP4 -> Mp4TagWriter.writeTags(
                    srcFile = inputSourceFile,
                    destFile = tempOut,
                    request = request,
                    safeInPlaceOnly = safeInPlaceOnlyForVideo
                )
                SupportedFormat.MP3 -> writeMp3Id3v23Streaming(inputSourceFile, tempOut, request)
                SupportedFormat.FLAC -> FlacTagWriter.writeTags(inputSourceFile, tempOut, request)
                SupportedFormat.UNSUPPORTED -> false
            }
            if (!wroteTemp || !tempOut.isFile || tempOut.length() <= 0L) {
                return WriteResult.Failure(MSG_WRITE_FAILED)
            }

            // Verify temp file before committing to original
            if (!verifyTempOutput(tempOut, originalDurationMs, request)) {
                return WriteResult.Failure(MSG_WRITE_FAILED)
            }

            // Commit temp file to original destination
            val commitResult = commitTempToTarget(context, uri, localFile, tempOut, preserveDateModified, originalModifiedMs)
            if (commitResult !is WriteResult.Success) {
                return commitResult
            }

            // Best-effort MediaStore metadata sync after file write succeeded
            if (uri != null && uri.scheme == "content" && uri.authority == MediaStore.AUTHORITY) {
                runCatching {
                    val values = ContentValues()
                    request.title?.let { values.put(MediaStore.Audio.Media.TITLE, it) }
                    request.artist?.let { values.put(MediaStore.Audio.Media.ARTIST, it) }
                    request.album?.let { values.put(MediaStore.Audio.Media.ALBUM, it) }
                    request.year?.let {
                        if (it > 0) values.put(MediaStore.Audio.Media.YEAR, it)
                        else values.putNull(MediaStore.Audio.Media.YEAR)
                    }
                    request.trackNumber?.let {
                        if (it > 0) values.put(MediaStore.Audio.Media.TRACK, it)
                        else values.put(MediaStore.Audio.Media.TRACK, 0)
                    }
                    if (values.size() > 0) {
                        context.contentResolver.update(uri, values, null, null)
                    }
                }
            }

            return WriteResult.Success
        } catch (sec: SecurityException) {
            if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                return WriteResult.NeedsWritePermission(uri = uri, recoverable = sec)
            }
            return if (uri != null) WriteResult.NeedsWritePermission(uri = uri) else WriteResult.Failure(MSG_PERMISSION_DENIED)
        } catch (_: Throwable) {
            return WriteResult.Failure(MSG_WRITE_FAILED)
        } finally {
            runCatching { tempSrc.delete() }
            runCatching { tempOut.delete() }
        }
    }

    private fun commitTempToTarget(
        context: Context,
        uri: Uri?,
        localFile: File?,
        tempOut: File,
        preserveDateModified: Boolean,
        originalModifiedMs: Long
    ): WriteResult {
        if (uri != null && uri.scheme == "content") {
            try {
                val pfd = context.contentResolver.openFileDescriptor(uri, "rwt")
                    ?: return WriteResult.Failure(MSG_WRITE_FAILED)
                pfd.use { descriptor ->
                    FileOutputStream(descriptor.fileDescriptor).use { out ->
                        out.channel.truncate(0L)
                        FileInputStream(tempOut).use { input ->
                            input.copyTo(out, 64 * 1024)
                        }
                        out.flush()
                        runCatching { out.fd.sync() }
                    }
                }
                if (preserveDateModified && originalModifiedMs > 0L && localFile != null && localFile.exists()) {
                    runCatching { localFile.setLastModified(originalModifiedMs) }
                }
                return WriteResult.Success
            } catch (sec: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                    return WriteResult.NeedsWritePermission(uri = uri, recoverable = sec)
                }
                // If localFile is directly writable, allow fallback for non-MediaStore / file scenarios
                if (localFile == null || !localFile.canWrite()) {
                    return WriteResult.NeedsWritePermission(uri = uri)
                }
            } catch (_: Throwable) {
                if (localFile == null || !localFile.canWrite()) {
                    return WriteResult.Failure(MSG_WRITE_FAILED)
                }
            }
        }

        if (localFile != null && localFile.exists() && localFile.canWrite()) {
            return try {
                val siblingTmp = File(localFile.parentFile, ".${localFile.name}.mika_tmp_${System.nanoTime()}")
                tempOut.copyTo(siblingTmp, overwrite = true)
                val replaced = siblingTmp.renameTo(localFile) || run {
                    siblingTmp.copyTo(localFile, overwrite = true)
                    siblingTmp.delete()
                    true
                }
                if (!replaced) return WriteResult.Failure(MSG_WRITE_FAILED)
                if (preserveDateModified && originalModifiedMs > 0L) {
                    runCatching { localFile.setLastModified(originalModifiedMs) }
                }
                WriteResult.Success
            } catch (_: Throwable) {
                WriteResult.Failure(MSG_WRITE_FAILED)
            }
        }

        return if (uri != null) {
            WriteResult.NeedsWritePermission(uri = uri)
        } else {
            WriteResult.Failure(MSG_PERMISSION_DENIED)
        }
    }

    private fun verifyTempOutput(
        tempOut: File,
        originalDurationMs: Long,
        request: TagWriteRequest
    ): Boolean {
        if (request.artworkJpegBytes != null && request.artworkJpegBytes.isNotEmpty()) {
            val extracted = EmbeddedMediaArtworkExtractor.extractFromFile(tempOut)
            if (extracted == null || extracted.isEmpty()) return false
        }
        if (originalDurationMs > 0L) {
            val newDuration = queryDurationMs(null, null, tempOut)
            if (newDuration > 0L && kotlin.math.abs(newDuration - originalDurationMs) > 2_000L) {
                return false
            }
        }
        return true
    }

    private fun queryDurationMs(context: Context?, uri: Uri?, file: File?): Long {
        val r = MediaMetadataRetriever()
        return try {
            val ok = when {
                file != null && file.isFile && file.canRead() -> runCatching {
                    r.setDataSource(file.absolutePath)
                    true
                }.getOrDefault(false)
                context != null && uri != null -> runCatching {
                    r.setDataSource(context, uri)
                    true
                }.getOrDefault(false)
                else -> false
            }
            if (!ok) 0L else r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { r.release() }
        }
    }

    // -------------------------------------------------------------------------
    // Streaming MP3 ID3v2.3 writer (never loads full audio body into RAM)
    // -------------------------------------------------------------------------

    internal fun writeMp3Id3v23(file: File, request: TagWriteRequest): Boolean {
        val tmp = File(file.parentFile, ".${file.name}.tmp_${System.nanoTime()}")
        return try {
            val ok = writeMp3Id3v23Streaming(file, tmp, request)
            if (!ok) return false
            if (tmp.renameTo(file)) return true
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
            true
        } finally {
            if (tmp.exists()) runCatching { tmp.delete() }
        }
    }

    private fun writeMp3Id3v23Streaming(
        srcFile: File,
        destFile: File,
        request: TagWriteRequest
    ): Boolean {
        if (!srcFile.isFile || !srcFile.canRead()) return false
        var audioOffset = 0L
        var existingFrames: List<Pair<String, ByteArray>> = emptyList()

        FileInputStream(srcFile).use { fis ->
            val hdr = ByteArray(10)
            val n = fis.read(hdr)
            if (n == 10 &&
                hdr[0] == 'I'.code.toByte() &&
                hdr[1] == 'D'.code.toByte() &&
                hdr[2] == '3'.code.toByte()
            ) {
                val major = hdr[3].toInt() and 0xFF
                val flags = hdr[5].toInt() and 0xFF
                val payloadSize = decodeSynchsafeInt(hdr, 6)
                val footerSize = if (major == 4 && (flags and 0x10) != 0) 10 else 0
                audioOffset = (10L + payloadSize + footerSize).coerceAtMost(srcFile.length())
                if (payloadSize in 1..(24 * 1024 * 1024) && major in 3..4) {
                    val tagBytes = ByteArray(payloadSize)
                    var readTotal = 0
                    while (readTotal < payloadSize) {
                        val r = fis.read(tagBytes, readTotal, payloadSize - readTotal)
                        if (r <= 0) break
                        readTotal += r
                    }
                    existingFrames = parseId3v2Frames(tagBytes, readTotal, major, flags)
                }
            }
        }

        val updatedIds = mutableSetOf<String>()
        if (request.title != null) updatedIds += "TIT2"
        if (request.artist != null) updatedIds += "TPE1"
        if (request.album != null) updatedIds += "TALB"
        if (request.genre != null) updatedIds += "TCON"
        if (request.year != null) {
            updatedIds += "TYER"
            updatedIds += "TDRC"
        }
        if (request.trackNumber != null) updatedIds += "TRCK"
        if (request.removeArtwork || request.artworkJpegBytes != null) updatedIds += "APIC"

        val framesOut = ByteArrayOutputStream()
        for ((frameId, frameBytes) in existingFrames) {
            if (frameId !in updatedIds && frameId.length == 4) {
                writeId3v23Frame(framesOut, frameId, frameBytes)
            }
        }

        request.title?.takeIf { it.isNotBlank() }?.let { writeId3v23Frame(framesOut, "TIT2", encodeUtf16TextPayload(it)) }
        request.artist?.takeIf { it.isNotBlank() }?.let { writeId3v23Frame(framesOut, "TPE1", encodeUtf16TextPayload(it)) }
        request.album?.takeIf { it.isNotBlank() }?.let { writeId3v23Frame(framesOut, "TALB", encodeUtf16TextPayload(it)) }
        request.genre?.takeIf { it.isNotBlank() }?.let { writeId3v23Frame(framesOut, "TCON", encodeUtf16TextPayload(it)) }
        request.year?.takeIf { it > 0 }?.let { writeId3v23Frame(framesOut, "TYER", encodeUtf16TextPayload(it.toString())) }
        request.trackNumber?.takeIf { it > 0 }?.let { writeId3v23Frame(framesOut, "TRCK", encodeUtf16TextPayload(it.toString())) }
        request.artworkJpegBytes?.takeIf { it.isNotEmpty() }?.let { jpeg ->
            writeId3v23Frame(framesOut, "APIC", encodeApicJpegPayload(jpeg))
        }

        val allFramesBytes = framesOut.toByteArray()
        val paddingSize = 512
        val totalTagPayloadSize = allFramesBytes.size + paddingSize

        destFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
        return try {
            FileOutputStream(destFile).use { out ->
                out.write(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0))
                out.write(encodeSynchsafeInt(totalTagPayloadSize))
                out.write(allFramesBytes)
                out.write(ByteArray(paddingSize))
                FileInputStream(srcFile).use { fis ->
                    fis.channel.position(audioOffset)
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = fis.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                    }
                }
                out.flush()
                runCatching { out.fd.sync() }
            }
            destFile.isFile && destFile.length() > 0L
        } catch (_: Throwable) {
            runCatching { destFile.delete() }
            false
        }
    }

    private fun parseId3v2Frames(
        tagBytes: ByteArray,
        limit: Int,
        major: Int,
        flags: Int
    ): List<Pair<String, ByteArray>> {
        var pos = 0
        if ((flags and 0x40) != 0 && pos + 4 <= limit) {
            val extSize = if (major == 4) decodeSynchsafeInt(tagBytes, pos) else readBigEndianInt(tagBytes, pos) + 4
            if (extSize > 0) pos += extSize
        }
        val frames = mutableListOf<Pair<String, ByteArray>>()
        while (pos + 10 <= limit) {
            if (tagBytes[pos] == 0.toByte()) break
            val id = String(tagBytes, pos, 4, StandardCharsets.US_ASCII)
            if (!id.all { it in 'A'..'Z' || it in '0'..'9' }) break
            val frameSize = if (major == 4) decodeSynchsafeInt(tagBytes, pos + 4) else readBigEndianInt(tagBytes, pos + 4)
            pos += 10
            if (frameSize <= 0 || pos + frameSize > limit) break
            frames += id to tagBytes.copyOfRange(pos, pos + frameSize)
            pos += frameSize
        }
        return frames
    }

    private fun writeId3v23Frame(out: ByteArrayOutputStream, id: String, payload: ByteArray) {
        val idBytes = id.toByteArray(StandardCharsets.US_ASCII)
        if (idBytes.size != 4) return
        out.write(idBytes)
        out.write(encodeBigEndianInt(payload.size))
        out.write(0)
        out.write(0)
        out.write(payload)
    }

    private fun encodeUtf16TextPayload(text: String): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x01)
        out.write(0xFF)
        out.write(0xFE)
        out.write(text.toByteArray(StandardCharsets.UTF_16LE))
        return out.toByteArray()
    }

    private fun encodeApicJpegPayload(jpegBytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x00)
        out.write("image/jpeg".toByteArray(StandardCharsets.US_ASCII))
        out.write(0x00)
        out.write(0x03)
        out.write(0x00)
        out.write(jpegBytes)
        return out.toByteArray()
    }

    private fun encodeSynchsafeInt(value: Int): ByteArray = byteArrayOf(
        ((value shr 21) and 0x7F).toByte(),
        ((value shr 14) and 0x7F).toByte(),
        ((value shr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )

    private fun decodeSynchsafeInt(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0x7F) shl 21) or
            ((data[offset + 1].toInt() and 0x7F) shl 14) or
            ((data[offset + 2].toInt() and 0x7F) shl 7) or
            (data[offset + 3].toInt() and 0x7F)

    private fun encodeBigEndianInt(value: Int): ByteArray = byteArrayOf(
        ((value ushr 24) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte()
    )

    private fun readBigEndianInt(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
}
