package dev.sagor.mika.media

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin streaming FLAC metadata & PICTURE writer.
 * Preserves STREAMINFO, untouched metadata blocks, and untouched Vorbis comments.
 */
object FlacTagWriter {

    private data class FlacBlock(val type: Int, val payload: ByteArray)

    fun writeTags(
        srcFile: File,
        destFile: File,
        request: AudioTagWriter.TagWriteRequest
    ): Boolean {
        if (!srcFile.isFile || srcFile.length() < 42L) return false
        return FileInputStream(srcFile).use { fis ->
            writeTagsFromChannel(fis.channel, destFile, request)
        }
    }

    fun writeTagsFromChannel(
        channel: FileChannel,
        destFile: File,
        request: AudioTagWriter.TagWriteRequest
    ): Boolean {
        val fileSize = channel.size()
        val sig = readRange(channel, 0L, 4) ?: return false
        if (String(sig, StandardCharsets.US_ASCII) != "fLaC") return false

        val keptBlocks = mutableListOf<FlacBlock>()
        var vorbisPayload: ByteArray? = null
        var pos = 4L
        var audioStart = -1L

        val replaceArt = request.removeArtwork || request.artworkJpegBytes != null
        while (pos + 4L <= fileSize) {
            val hdr = readRange(channel, pos, 4) ?: return false
            val isLast = (hdr[0].toInt() and 0x80) != 0
            val blockType = hdr[0].toInt() and 0x7F
            val length = ((hdr[1].toInt() and 0xFF) shl 16) or
                ((hdr[2].toInt() and 0xFF) shl 8) or
                (hdr[3].toInt() and 0xFF)
            pos += 4L
            if (length < 0 || pos + length > fileSize) return false

            when (blockType) {
                1 -> Unit // padding dropped & regenerated
                4 -> vorbisPayload = if (length > 0) readRange(channel, pos, length) else ByteArray(0)
                6 -> {
                    if (!replaceArt && length > 0) {
                        val payload = readRange(channel, pos, length) ?: return false
                        keptBlocks += FlacBlock(6, payload)
                    }
                }
                else -> {
                    val payload = if (length > 0) (readRange(channel, pos, length) ?: return false) else ByteArray(0)
                    keptBlocks += FlacBlock(blockType, payload)
                }
            }
            pos += length
            if (isLast) {
                audioStart = pos
                break
            }
        }
        if (audioStart < 0L || keptBlocks.none { it.type == 0 }) return false

        val newVorbis = buildVorbisCommentBlock(vorbisPayload, request)
        val outBlocks = mutableListOf<FlacBlock>()
        // STREAMINFO must remain the first block
        keptBlocks.filter { it.type == 0 }.forEach { outBlocks += it }
        keptBlocks.filter { it.type != 0 && it.type != 4 }.forEach { outBlocks += it }
        outBlocks += FlacBlock(4, newVorbis)
        request.artworkJpegBytes?.takeIf { it.isNotEmpty() }?.let { jpeg ->
            outBlocks += FlacBlock(6, buildFlacPicturePayload(jpeg))
        }
        outBlocks += FlacBlock(1, ByteArray(1024)) // trailing padding

        destFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
        return try {
            FileOutputStream(destFile).use { out ->
                out.write("fLaC".toByteArray(StandardCharsets.US_ASCII))
                outBlocks.forEachIndexed { idx, block ->
                    val isLast = idx == outBlocks.lastIndex
                    val first = (if (isLast) 0x80 else 0x00) or (block.type and 0x7F)
                    val len = block.payload.size
                    out.write(first)
                    out.write((len ushr 16) and 0xFF)
                    out.write((len ushr 8) and 0xFF)
                    out.write(len and 0xFF)
                    out.write(block.payload)
                }
                val buf = ByteBuffer.allocate(64 * 1024)
                var remaining = fileSize - audioStart
                var readPos = audioStart
                while (remaining > 0L) {
                    buf.clear()
                    buf.limit(minOf(buf.capacity().toLong(), remaining).toInt())
                    val n = channel.read(buf, readPos)
                    if (n <= 0) break
                    out.write(buf.array(), 0, n)
                    readPos += n
                    remaining -= n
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

    private fun buildVorbisCommentBlock(existing: ByteArray?, request: AudioTagWriter.TagWriteRequest): ByteArray {
        var vendor = "Mika Player"
        val comments = mutableListOf<Pair<String, String>>()
        if (existing != null && existing.size >= 8) {
            val buf = ByteBuffer.wrap(existing).order(ByteOrder.LITTLE_ENDIAN)
            val vendorLen = buf.int
            if (vendorLen in 0..buf.remaining()) {
                val vb = ByteArray(vendorLen)
                buf.get(vb)
                vendor = String(vb, StandardCharsets.UTF_8)
                if (buf.remaining() >= 4) {
                    val count = buf.int
                    if (count in 0..4096) {
                        repeat(count) {
                            if (buf.remaining() < 4) return@repeat
                            val len = buf.int
                            if (len !in 0..buf.remaining()) return@repeat
                            val cb = ByteArray(len)
                            buf.get(cb)
                            val entry = String(cb, StandardCharsets.UTF_8)
                            val eq = entry.indexOf('=')
                            if (eq > 0) {
                                comments += entry.substring(0, eq) to entry.substring(eq + 1)
                            }
                        }
                    }
                }
            }
        }

        val updatedKeys = mutableSetOf<String>()
        if (request.title != null) updatedKeys += "TITLE"
        if (request.artist != null) updatedKeys += "ARTIST"
        if (request.album != null) updatedKeys += "ALBUM"
        if (request.genre != null) updatedKeys += "GENRE"
        if (request.year != null) updatedKeys += "DATE"
        if (request.trackNumber != null) updatedKeys += "TRACKNUMBER"
        if (request.albumArtist != null) updatedKeys += "ALBUMARTIST"
        if (request.composer != null) updatedKeys += "COMPOSER"
        if (request.discNumber != null) updatedKeys += "DISCNUMBER"
        if (request.comment != null) updatedKeys += "COMMENT"
        if (request.bpm != null) updatedKeys += "BPM"
        if (request.publisher != null) updatedKeys += "PUBLISHER"
        if (request.copyright != null) updatedKeys += "COPYRIGHT"

        val finalComments = comments.filter { it.first.uppercase() !in updatedKeys }.toMutableList()
        request.title?.takeIf { it.isNotBlank() }?.let { finalComments += "TITLE" to it }
        request.artist?.takeIf { it.isNotBlank() }?.let { finalComments += "ARTIST" to it }
        request.album?.takeIf { it.isNotBlank() }?.let { finalComments += "ALBUM" to it }
        request.genre?.takeIf { it.isNotBlank() }?.let { finalComments += "GENRE" to it }
        request.year?.takeIf { it > 0 }?.let { finalComments += "DATE" to it.toString() }
        request.trackNumber?.takeIf { it > 0 }?.let { finalComments += "TRACKNUMBER" to it.toString() }
        request.albumArtist?.takeIf { it.isNotBlank() }?.let { finalComments += "ALBUMARTIST" to it }
        request.composer?.takeIf { it.isNotBlank() }?.let { finalComments += "COMPOSER" to it }
        request.discNumber?.takeIf { it > 0 }?.let { finalComments += "DISCNUMBER" to it.toString() }
        request.comment?.takeIf { it.isNotBlank() }?.let { finalComments += "COMMENT" to it }
        request.bpm?.takeIf { it > 0 }?.let { finalComments += "BPM" to it.toString() }
        request.publisher?.takeIf { it.isNotBlank() }?.let { finalComments += "PUBLISHER" to it }
        request.copyright?.takeIf { it.isNotBlank() }?.let { finalComments += "COPYRIGHT" to it }

        val out = ByteArrayOutputStream()
        val vendorBytes = vendor.toByteArray(StandardCharsets.UTF_8)
        out.write(encodeLeInt(vendorBytes.size))
        out.write(vendorBytes)
        out.write(encodeLeInt(finalComments.size))
        for ((k, v) in finalComments) {
            val line = "$k=$v".toByteArray(StandardCharsets.UTF_8)
            out.write(encodeLeInt(line.size))
            out.write(line)
        }
        return out.toByteArray()
    }

    private fun buildFlacPicturePayload(jpegBytes: ByteArray): ByteArray {
        val mimeBytes = "image/jpeg".toByteArray(StandardCharsets.US_ASCII)
        val out = ByteArrayOutputStream(32 + mimeBytes.size + jpegBytes.size)
        out.write(encodeBeInt(3)) // Front cover
        out.write(encodeBeInt(mimeBytes.size))
        out.write(mimeBytes)
        out.write(encodeBeInt(0)) // empty description
        out.write(encodeBeInt(0)) // width
        out.write(encodeBeInt(0)) // height
        out.write(encodeBeInt(24)) // depth
        out.write(encodeBeInt(0)) // indexed colors
        out.write(encodeBeInt(jpegBytes.size))
        out.write(jpegBytes)
        return out.toByteArray()
    }

    private fun readRange(channel: FileChannel, pos: Long, len: Int): ByteArray? {
        if (pos < 0L || len <= 0) return null
        val buf = ByteBuffer.allocate(len)
        var read = 0
        while (read < len) {
            val n = channel.read(buf, pos + read)
            if (n <= 0) return null
            read += n
        }
        return buf.array()
    }

    private fun encodeBeInt(v: Int): ByteArray = byteArrayOf(
        ((v ushr 24) and 0xFF).toByte(),
        ((v ushr 16) and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
        (v and 0xFF).toByte()
    )

    private fun encodeLeInt(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
        ((v ushr 16) and 0xFF).toByte(),
        ((v ushr 24) and 0xFF).toByte()
    )
}
