package dev.sagor.mika.media

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin streaming Matroska (MKV / WebM) EBML Tags writer.
 * Writes standard `Tags` -> `Tag` -> `SimpleTag` elements (`TITLE`, `ARTIST`, `ALBUM`,
 * `GENRE`, `DATE_RELEASED`, `PART_NUMBER`) readable by VLC, MX Player, mpv, and FFmpeg.
 *
 * Strategy for maximum file safety:
 * - Never alters Cluster / audio / video frame bytes.
 * - Marks any previous top-level `Tags` element (`0x1254C367`) inside the Segment as `Void` (`0xEC`).
 * - Appends the new `Tags` element at the end of the Segment (updating Segment size header
 *   only when Segment has a known fixed size and fits in the existing VINT width).
 */
object MkvTagWriter {

    private const val ID_SEGMENT = 0x18538067L
    private const val ID_TAGS = 0x1254C367L
    private const val ID_TAG = 0x7373L
    private const val ID_TARGETS = 0x63C0L
    private const val ID_TARGET_TYPE_VALUE = 0x68CAL
    private const val ID_SIMPLE_TAG = 0x67C8L
    private const val ID_TAG_NAME = 0x45A3L
    private const val ID_TAG_STRING = 0x4487L
    private const val ID_VOID = 0xECL

    private data class EbmlElem(
        val id: Long,
        val headerStart: Long,
        val idLen: Int,
        val sizePos: Long,
        val sizeLen: Int,
        val dataStart: Long,
        val size: Long,
        val isUnknownSize: Boolean
    ) {
        val totalSize: Long get() = if (isUnknownSize) -1L else (dataStart - headerStart) + size
        val end: Long get() = if (isUnknownSize) -1L else dataStart + size
    }

    fun writeTags(
        srcFile: File,
        destFile: File,
        request: AudioTagWriter.TagWriteRequest
    ): Boolean {
        if (!srcFile.isFile || srcFile.length() < 32L) return false
        return try {
            FileInputStream(srcFile).use { fis ->
                writeTagsFromChannel(fis.channel, destFile, request)
            }
        } catch (_: Throwable) {
            runCatching { destFile.delete() }
            false
        }
    }

    private fun writeTagsFromChannel(
        channel: FileChannel,
        destFile: File,
        request: AudioTagWriter.TagWriteRequest
    ): Boolean {
        val fileSize = channel.size()
        val ebmlSig = readBytes(channel, 0L, 4) ?: return false
        if (ebmlSig[0] != 0x1A.toByte() || ebmlSig[1] != 0x45.toByte() ||
            ebmlSig[2] != 0xDF.toByte() || ebmlSig[3] != 0xA3.toByte()
        ) return false

        // Find Segment element
        var pos = 0L
        var hops = 0
        var segment: EbmlElem? = null
        while (pos < fileSize && hops++ < 16) {
            val elem = readEbmlElem(channel, pos, fileSize) ?: return false
            if (elem.id == ID_SEGMENT) {
                segment = elem
                break
            }
            if (elem.isUnknownSize || elem.end <= pos) return false
            pos = elem.end
        }
        val seg = segment ?: return false
        val segEnd = if (seg.isUnknownSize) fileSize else seg.end.coerceAtMost(fileSize)

        // Collect existing SimpleTag pairs and locate existing top-level Tags elements to void
        val existingTagPairs = LinkedHashMap<String, String>()
        val existingTagsSpans = mutableListOf<EbmlElem>()
        var scanPos = seg.dataStart
        var segHops = 0
        while (scanPos < segEnd && segHops++ < 4096) {
            val elem = readEbmlElem(channel, scanPos, segEnd) ?: break
            if (elem.id == ID_TAGS && !elem.isUnknownSize && elem.totalSize > 0L) {
                existingTagsSpans += elem
                if (elem.size in 1L..(1024L * 1024L)) {
                    readBytes(channel, elem.dataStart, elem.size.toInt())?.let { tagBytes ->
                        parseExistingSimpleTags(tagBytes, existingTagPairs)
                    }
                }
            }
            if (elem.isUnknownSize || elem.end <= scanPos) break
            scanPos = elem.end
        }

        // Merge request values into tag map
        val mergedTags = LinkedHashMap<String, String>()
        for ((k, v) in existingTagPairs) {
            mergedTags[k] = v
        }
        fun applyField(key: String, newValue: String?) {
            if (newValue == null) return
            mergedTags.keys.filter { it.equals(key, ignoreCase = true) }.toList().forEach { mergedTags.remove(it) }
            if (newValue.isNotBlank()) mergedTags[key] = newValue.trim()
        }
        applyField("TITLE", request.title)
        applyField("ARTIST", request.artist)
        applyField("ALBUM", request.album)
        applyField("GENRE", request.genre)
        if (request.year != null) {
            mergedTags.keys.filter { it.equals("DATE_RELEASED", true) || it.equals("DATE", true) }
                .toList().forEach { mergedTags.remove(it) }
            if (request.year > 0) mergedTags["DATE_RELEASED"] = request.year.toString()
        }
        if (request.trackNumber != null) {
            mergedTags.keys.filter { it.equals("PART_NUMBER", true) }
                .toList().forEach { mergedTags.remove(it) }
            if (request.trackNumber > 0) mergedTags["PART_NUMBER"] = request.trackNumber.toString()
        }
        applyField("ALBUM_ARTIST", request.albumArtist)
        applyField("COMPOSER", request.composer)
        if (request.discNumber != null) {
            mergedTags.keys.filter { it.equals("DISC_NUMBER", true) }.toList().forEach { mergedTags.remove(it) }
            if (request.discNumber > 0) mergedTags["DISC_NUMBER"] = request.discNumber.toString()
        }
        applyField("COMMENT", request.comment)
        if (request.bpm != null) {
            mergedTags.keys.filter { it.equals("BPM", true) }.toList().forEach { mergedTags.remove(it) }
            if (request.bpm > 0) mergedTags["BPM"] = request.bpm.toString()
        }
        applyField("PUBLISHER", request.publisher)
        applyField("COPYRIGHT", request.copyright)

        val newTagsElement = if (mergedTags.isNotEmpty()) buildTagsElement(mergedTags) else ByteArray(0)

        // Ensure new Segment size fits in existing size field VINT width if known-size Segment
        val newSegPayloadSize = if (seg.isUnknownSize) {
            -1L
        } else {
            (segEnd - seg.dataStart) + newTagsElement.size.toLong()
        }
        val encodedNewSegSize: ByteArray? = if (!seg.isUnknownSize) {
            encodeFixedWidthVint(newSegPayloadSize, seg.sizeLen) ?: return false
        } else {
            null
        }

        val voidRanges = existingTagsSpans.sortedBy { it.headerStart }
        destFile.parentFile?.let { if (!it.exists()) it.mkdirs() }

        FileOutputStream(destFile).use { out ->
            var cursor = 0L
            // Copy prefix up to Segment size field (if patching)
            if (encodedNewSegSize != null) {
                copyRange(channel, 0L, seg.sizePos, out)
                out.write(encodedNewSegSize)
                cursor = seg.dataStart
            } else {
                copyRange(channel, 0L, seg.dataStart, out)
                cursor = seg.dataStart
            }

            // Copy Segment body up to segEnd, replacing old Tags elements with exact-size Void elements
            for (oldTags in voidRanges) {
                if (oldTags.headerStart < cursor || oldTags.end > segEnd) continue
                if (oldTags.headerStart > cursor) {
                    copyRange(channel, cursor, oldTags.headerStart - cursor, out)
                }
                val totalLen = oldTags.totalSize
                val voidHeader = buildExactVoidHeader(totalLen) ?: return false
                out.write(voidHeader)
                val zeroRemaining = totalLen - voidHeader.size
                if (zeroRemaining > 0L) {
                    writeZeros(out, zeroRemaining)
                }
                cursor = oldTags.end
            }

            if (segEnd > cursor) {
                copyRange(channel, cursor, segEnd - cursor, out)
            }

            // Append new Tags element at the end of Segment
            if (newTagsElement.isNotEmpty()) {
                out.write(newTagsElement)
            }

            // Copy any trailing bytes after known-size Segment (normally 0)
            if (segEnd < fileSize) {
                copyRange(channel, segEnd, fileSize - segEnd, out)
            }
            out.flush()
            runCatching { out.fd.sync() }
        }
        return destFile.isFile && destFile.length() > 0L
    }

    private fun buildTagsElement(tags: Map<String, String>): ByteArray {
        val simpleTagsOut = ByteArrayOutputStream()
        for ((name, value) in tags) {
            val simplePayload = ByteArrayOutputStream()
            simplePayload.write(buildStringElement(ID_TAG_NAME, name))
            simplePayload.write(buildStringElement(ID_TAG_STRING, value))
            simpleTagsOut.write(wrapElement(ID_SIMPLE_TAG, simplePayload.toByteArray()))
        }
        val targetsPayload = buildUIntElement(ID_TARGET_TYPE_VALUE, 50) // Movie/Episode/Track default
        val tagPayload = ByteArrayOutputStream()
        tagPayload.write(wrapElement(ID_TARGETS, targetsPayload))
        tagPayload.write(simpleTagsOut.toByteArray())
        val tagElement = wrapElement(ID_TAG, tagPayload.toByteArray())
        return wrapElement(ID_TAGS, tagElement)
    }

    private fun parseExistingSimpleTags(tagsPayload: ByteArray, out: MutableMap<String, String>) {
        var pos = 0
        val end = tagsPayload.size
        while (pos < end) {
            val elem = readEbmlElemFromBytes(tagsPayload, pos, end) ?: break
            if (elem.id == ID_TAG && !elem.isUnknownSize && elem.end <= end) {
                var tPos = elem.dataStart.toInt()
                val tEnd = elem.end.toInt()
                while (tPos < tEnd) {
                    val sub = readEbmlElemFromBytes(tagsPayload, tPos, tEnd) ?: break
                    if (sub.id == ID_SIMPLE_TAG && !sub.isUnknownSize && sub.end <= tEnd) {
                        var sPos = sub.dataStart.toInt()
                        val sEnd = sub.end.toInt()
                        var tagName: String? = null
                        var tagValue: String? = null
                        while (sPos < sEnd) {
                            val field = readEbmlElemFromBytes(tagsPayload, sPos, sEnd) ?: break
                            if (!field.isUnknownSize && field.end <= sEnd && field.size in 0L..8192L) {
                                when (field.id) {
                                    ID_TAG_NAME -> tagName = String(
                                        tagsPayload,
                                        field.dataStart.toInt(),
                                        field.size.toInt(),
                                        StandardCharsets.UTF_8
                                    )
                                    ID_TAG_STRING -> tagValue = String(
                                        tagsPayload,
                                        field.dataStart.toInt(),
                                        field.size.toInt(),
                                        StandardCharsets.UTF_8
                                    )
                                }
                            }
                            if (field.isUnknownSize || field.end <= sPos) break
                            sPos = field.end.toInt()
                        }
                        if (!tagName.isNullOrBlank() && tagValue != null) {
                            out[tagName] = tagValue
                        }
                    }
                    if (sub.isUnknownSize || sub.end <= tPos) break
                    tPos = sub.end.toInt()
                }
            }
            if (elem.isUnknownSize || elem.end <= pos) break
            pos = elem.end.toInt()
        }
    }

    private fun buildStringElement(id: Long, text: String): ByteArray =
        wrapElement(id, text.toByteArray(StandardCharsets.UTF_8))

    private fun buildUIntElement(id: Long, value: Int): ByteArray =
        wrapElement(id, byteArrayOf((value and 0xFF).toByte()))

    private fun wrapElement(id: Long, payload: ByteArray): ByteArray {
        val idBytes = encodeId(id)
        val sizeBytes = encodeVint(payload.size.toLong())
        val out = ByteArrayOutputStream(idBytes.size + sizeBytes.size + payload.size)
        out.write(idBytes)
        out.write(sizeBytes)
        out.write(payload)
        return out.toByteArray()
    }

    private fun buildExactVoidHeader(totalElementSize: Long): ByteArray? {
        if (totalElementSize < 2L) return null
        // Void ID is 0xEC (1 byte). Try minimal size VINT widths from 1..8
        for (len in 1..8) {
            val payloadSize = totalElementSize - 1L - len.toLong()
            if (payloadSize < 0L) continue
            val sizeVint = encodeFixedWidthVint(payloadSize, len)
            if (sizeVint != null) {
                return byteArrayOf(ID_VOID.toByte()) + sizeVint
            }
        }
        return null
    }

    private fun encodeId(id: Long): ByteArray {
        val bytes = mutableListOf<Byte>()
        var v = id
        while (v > 0L) {
            bytes.add(0, (v and 0xFFL).toByte())
            v = v ushr 8
        }
        return bytes.toByteArray()
    }

    private fun encodeVint(value: Long): ByteArray {
        for (len in 1..8) {
            val max = (1L shl (7 * len)) - 2L // reserve all-1s for unknown size
            if (value <= max) {
                return encodeFixedWidthVint(value, len)!!
            }
        }
        return encodeFixedWidthVint(value, 8) ?: ByteArray(8)
    }

    private fun encodeFixedWidthVint(value: Long, width: Int): ByteArray? {
        if (width !in 1..8 || value < 0L) return null
        val maxVal = (1L shl (7 * width)) - 2L
        if (value > maxVal) return null
        val out = ByteArray(width)
        var v = value
        for (i in width - 1 downTo 0) {
            out[i] = (v and 0xFFL).toByte()
            v = v ushr 8
        }
        val marker = 0x80 ushr (width - 1)
        out[0] = ((out[0].toInt() and 0xFF) or marker).toByte()
        return out
    }

    private fun readEbmlElem(channel: FileChannel, pos: Long, limit: Long): EbmlElem? {
        if (pos >= limit) return null
        val first = readBytes(channel, pos, 1)?.get(0)?.toInt()?.and(0xFF) ?: return null
        val idLen = vintLength(first)
        if (idLen == 0 || pos + idLen > limit) return null
        val idBytes = readBytes(channel, pos, idLen) ?: return null
        val id = bytesToLong(idBytes)

        val sizePos = pos + idLen
        if (sizePos >= limit) return null
        val sizeFirst = readBytes(channel, sizePos, 1)?.get(0)?.toInt()?.and(0xFF) ?: return null
        val sizeLen = vintLength(sizeFirst)
        if (sizeLen == 0 || sizePos + sizeLen > limit) return null
        val sizeBytes = readBytes(channel, sizePos, sizeLen) ?: return null
        val mask = 0xFF ushr sizeLen
        var size = (sizeBytes[0].toInt() and mask).toLong()
        var allOnes = (sizeBytes[0].toInt() and mask) == mask
        for (i in 1 until sizeLen) {
            val v = sizeBytes[i].toInt() and 0xFF
            size = (size shl 8) or v.toLong()
            if (v != 0xFF) allOnes = false
        }
        return EbmlElem(
            id = id,
            headerStart = pos,
            idLen = idLen,
            sizePos = sizePos,
            sizeLen = sizeLen,
            dataStart = sizePos + sizeLen,
            size = if (allOnes) -1L else size,
            isUnknownSize = allOnes
        )
    }

    private fun readEbmlElemFromBytes(data: ByteArray, pos: Int, limit: Int): EbmlElem? {
        if (pos >= limit) return null
        val first = data[pos].toInt() and 0xFF
        val idLen = vintLength(first)
        if (idLen == 0 || pos + idLen > limit) return null
        var id = 0L
        for (i in 0 until idLen) id = (id shl 8) or (data[pos + i].toLong() and 0xFFL)

        val sizePos = pos + idLen
        if (sizePos >= limit) return null
        val sizeFirst = data[sizePos].toInt() and 0xFF
        val sizeLen = vintLength(sizeFirst)
        if (sizeLen == 0 || sizePos + sizeLen > limit) return null
        val mask = 0xFF ushr sizeLen
        var size = (data[sizePos].toInt() and mask).toLong()
        var allOnes = (data[sizePos].toInt() and mask) == mask
        for (i in 1 until sizeLen) {
            val v = data[sizePos + i].toInt() and 0xFF
            size = (size shl 8) or v.toLong()
            if (v != 0xFF) allOnes = false
        }
        return EbmlElem(
            id = id,
            headerStart = pos.toLong(),
            idLen = idLen,
            sizePos = sizePos.toLong(),
            sizeLen = sizeLen,
            dataStart = (sizePos + sizeLen).toLong(),
            size = if (allOnes) -1L else size,
            isUnknownSize = allOnes
        )
    }

    private fun vintLength(firstByte: Int): Int {
        for (len in 1..8) {
            if ((firstByte and (0x80 ushr (len - 1))) != 0) return len
        }
        return 0
    }

    private fun bytesToLong(bytes: ByteArray): Long {
        var v = 0L
        for (b in bytes) v = (v shl 8) or (b.toLong() and 0xFFL)
        return v
    }

    private fun readBytes(channel: FileChannel, pos: Long, len: Int): ByteArray? {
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

    private fun copyRange(channel: FileChannel, start: Long, length: Long, out: FileOutputStream) {
        if (length <= 0L) return
        val buf = ByteBuffer.allocate(64 * 1024)
        var remaining = length
        var pos = start
        while (remaining > 0L) {
            buf.clear()
            buf.limit(minOf(buf.capacity().toLong(), remaining).toInt())
            val n = channel.read(buf, pos)
            if (n <= 0) break
            out.write(buf.array(), 0, n)
            pos += n
            remaining -= n
        }
    }

    private fun writeZeros(out: FileOutputStream, length: Long) {
        val buf = ByteArray(minOf(64 * 1024L, length).toInt())
        var remaining = length
        while (remaining > 0L) {
            val chunk = minOf(buf.size.toLong(), remaining).toInt()
            out.write(buf, 0, chunk)
            remaining -= chunk
        }
    }
}
