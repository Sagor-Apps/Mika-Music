package dev.sagor.mika.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin best-effort audio metadata & cover art writer.
 * - For writable local `.mp3` files: reads existing ID3v2 tag frames (preserving USLT/SYLT lyrics, etc.),
 *   writes ID3v2.3 UTF-16 frames (`TIT2`, `TPE1`, `TALB`, `TCON`, `TYER`, `TRCK`, `APIC`),
 *   and rewrites safely before the audio stream.
 * - Also attempts best-effort MediaStore metadata column updates when permitted on the device.
 */
object AudioTagWriter {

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

    fun writeTagsBestEffort(
        context: Context,
        filePath: String,
        contentUri: String,
        mimeType: String,
        request: TagWriteRequest
    ): Boolean {
        var wroteAnything = false

        if (filePath.isNotBlank()) {
            val file = File(filePath)
            val isMp3 = file.extension.equals("mp3", ignoreCase = true) ||
                mimeType.contains("mpeg", ignoreCase = true) ||
                mimeType.contains("mp3", ignoreCase = true)
            if (isMp3 && file.exists() && file.canWrite()) {
                wroteAnything = runCatching { writeMp3Id3v23(file, request) }.getOrDefault(false)
            }
        }

        // Best-effort MediaStore metadata update (title/artist/album/year/track)
        if (contentUri.isNotBlank()) {
            runCatching {
                val uri = Uri.parse(contentUri)
                if (uri.scheme == "content" && uri.authority == MediaStore.AUTHORITY) {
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
                        val updated = context.contentResolver.update(uri, values, null, null)
                        if (updated > 0) wroteAnything = true
                    }
                }
            }
        }

        return wroteAnything
    }

    internal fun writeMp3Id3v23(file: File, request: TagWriteRequest): Boolean {
        val fileBytes = FileInputStream(file).use { it.readBytes() }
        val (oldTagSize, existingFrames) = parseExistingId3v2Frames(fileBytes)
        val audioPayloadOffset = oldTagSize.coerceIn(0, fileBytes.size)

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
        // Preserve untouched ID3v2.3 frames (e.g. USLT, SYLT, COMM, TXXX, APIC if artwork unchanged)
        for ((frameId, frameBytes) in existingFrames) {
            if (frameId !in updatedIds && frameId.length == 4) {
                writeId3v23Frame(framesOut, frameId, frameBytes)
            }
        }

        request.title?.takeIf { it.isNotBlank() }?.let {
            writeId3v23Frame(framesOut, "TIT2", encodeUtf16TextPayload(it))
        }
        request.artist?.takeIf { it.isNotBlank() }?.let {
            writeId3v23Frame(framesOut, "TPE1", encodeUtf16TextPayload(it))
        }
        request.album?.takeIf { it.isNotBlank() }?.let {
            writeId3v23Frame(framesOut, "TALB", encodeUtf16TextPayload(it))
        }
        request.genre?.takeIf { it.isNotBlank() }?.let {
            writeId3v23Frame(framesOut, "TCON", encodeUtf16TextPayload(it))
        }
        request.year?.takeIf { it > 0 }?.let {
            writeId3v23Frame(framesOut, "TYER", encodeUtf16TextPayload(it.toString()))
        }
        request.trackNumber?.takeIf { it > 0 }?.let {
            writeId3v23Frame(framesOut, "TRCK", encodeUtf16TextPayload(it.toString()))
        }
        request.artworkJpegBytes?.takeIf { it.isNotEmpty() }?.let { jpeg ->
            writeId3v23Frame(framesOut, "APIC", encodeApicJpegPayload(jpeg))
        }

        val allFramesBytes = framesOut.toByteArray()
        val paddingSize = 512
        val totalTagPayloadSize = allFramesBytes.size + paddingSize

        val tempFile = File(file.parentFile, ".${file.name}.tmp_${System.currentTimeMillis()}")
        try {
            FileOutputStream(tempFile).use { out ->
                // ID3v2.3 header (10 bytes)
                out.write(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0))
                out.write(encodeSynchsafeInt(totalTagPayloadSize))
                out.write(allFramesBytes)
                out.write(ByteArray(paddingSize))
                out.write(fileBytes, audioPayloadOffset, fileBytes.size - audioPayloadOffset)
            }
            if (tempFile.renameTo(file)) {
                return true
            }
            tempFile.copyTo(file, overwrite = true)
            tempFile.delete()
            return true
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    private fun parseExistingId3v2Frames(data: ByteArray): Pair<Int, List<Pair<String, ByteArray>>> {
        if (data.size < 10) return 0 to emptyList()
        if (data[0] != 'I'.code.toByte() || data[1] != 'D'.code.toByte() || data[2] != '3'.code.toByte()) {
            return 0 to emptyList()
        }
        val major = data[3].toInt() and 0xFF
        val flags = data[5].toInt() and 0xFF
        val payloadSize = decodeSynchsafeInt(data, 6)
        val footerSize = if (major == 4 && (flags and 0x10) != 0) 10 else 0
        val totalTagSize = (10 + payloadSize + footerSize).coerceAtMost(data.size)

        if (major !in 3..4) {
            return totalTagSize to emptyList()
        }

        var pos = 10
        // Skip extended header if present
        if ((flags and 0x40) != 0 && pos + 4 <= totalTagSize) {
            val extSize = if (major == 4) decodeSynchsafeInt(data, pos) else readBigEndianInt(data, pos) + 4
            if (extSize > 0) pos += extSize
        }

        val frames = mutableListOf<Pair<String, ByteArray>>()
        while (pos + 10 <= totalTagSize) {
            if (data[pos] == 0.toByte()) break // padding
            val id = String(data, pos, 4, StandardCharsets.US_ASCII)
            if (!id.all { it in 'A'..'Z' || it in '0'..'9' }) break
            val frameSize = if (major == 4) decodeSynchsafeInt(data, pos + 4) else readBigEndianInt(data, pos + 4)
            pos += 10
            if (frameSize <= 0 || pos + frameSize > totalTagSize) break
            val frameContent = data.copyOfRange(pos, pos + frameSize)
            frames += id to frameContent
            pos += frameSize
        }
        return totalTagSize to frames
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
        out.write(0x01) // UTF-16 with BOM
        out.write(0xFF)
        out.write(0xFE)
        out.write(text.toByteArray(StandardCharsets.UTF_16LE))
        return out.toByteArray()
    }

    private fun encodeApicJpegPayload(jpegBytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x00) // ISO-8859-1
        out.write("image/jpeg".toByteArray(StandardCharsets.US_ASCII))
        out.write(0x00)
        out.write(0x03) // Cover (front)
        out.write(0x00) // empty description
        out.write(jpegBytes)
        return out.toByteArray()
    }

    private fun encodeSynchsafeInt(value: Int): ByteArray = byteArrayOf(
        ((value shr 21) and 0x7F).toByte(),
        ((value shr 14) and 0x7F).toByte(),
        ((value shr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )

    private fun decodeSynchsafeInt(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0x7F) shl 21) or
            ((data[offset + 1].toInt() and 0x7F) shl 14) or
            ((data[offset + 2].toInt() and 0x7F) shl 7) or
            (data[offset + 3].toInt() and 0x7F)
    }

    private fun encodeBigEndianInt(value: Int): ByteArray = byteArrayOf(
        ((value ushr 24) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte()
    )

    private fun readBigEndianInt(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
    }
}
