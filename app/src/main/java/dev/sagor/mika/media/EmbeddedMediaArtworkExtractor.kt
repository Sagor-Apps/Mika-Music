package dev.sagor.mika.media

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin embedded cover artwork extractor supporting:
 * 1) Android MediaMetadataRetriever.embeddedPicture
 * 2) MP4 / M4A / M4V / MOV / 3GP ISOBMFF `covr` atom (`moov -> udta/meta -> ilst -> covr -> data`)
 * 3) Matroska / MKV / WebM EBML `Attachments`
 * 4) ID3v2 (`v2.2 PIC`, `v2.3/v2.4 APIC` with unsynchronisation, extended header, footer)
 * 5) FLAC `PICTURE` metadata block (type 6)
 * 6) Ogg / Opus Vorbis Comment base64 `METADATA_BLOCK_PICTURE` (with multi-page reassembly)
 * 7) WAV / AIFF `ID3 ` / `id3 ` RIFF/FORM chunks
 */
object EmbeddedMediaArtworkExtractor {

    private const val MAX_ARTWORK_BYTES = 16 * 1024 * 1024
    private const val MAX_CONTAINER_HOPS = 512

    fun extractEmbeddedArtworkBytes(
        context: Context,
        contentUri: String,
        filePath: String = ""
    ): ByteArray? {
        val uri = contentUri.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val localFile = resolveReadableFile(uri, filePath)

        extractViaRetriever(context, uri, localFile)?.let { bytes ->
            val trimmed = trimIfValidImage(bytes)
            if (trimmed != null) return trimmed
        }

        return extractFromContainerOnly(context, contentUri, filePath)
    }

    /**
     * Extracts artwork strictly via pure-Kotlin container parsers (no MediaMetadataRetriever).
     * Used as fallback even when MediaMetadataRetriever fails or returns non-decodable bytes.
     */
    fun extractFromContainerOnly(
        context: Context,
        contentUri: String,
        filePath: String = ""
    ): ByteArray? {
        val uri = contentUri.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val localFile = resolveReadableFile(uri, filePath)

        if (localFile != null) {
            runCatching {
                RandomAccessFile(localFile, "r").use { raf ->
                    extractFromChannel(raf.channel)
                }
            }.getOrNull()?.let { bytes ->
                val trimmed = trimIfValidImage(bytes)
                if (trimmed != null) return trimmed
            }
        }

        if (uri != null && !uri.scheme.equals("file", ignoreCase = true)) {
            runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    FileInputStream(pfd.fileDescriptor).use { fis ->
                        extractFromChannel(fis.channel)
                    }
                }
            }.getOrNull()?.let { bytes ->
                val trimmed = trimIfValidImage(bytes)
                if (trimmed != null) return trimmed
            }
        }

        return null
    }

    fun extractFromFile(file: File): ByteArray? {
        if (!file.isFile || !file.canRead()) return null
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                extractFromChannel(raf.channel)
            }
        }.getOrNull()?.let { trimIfValidImage(it) }
    }

    internal fun extractFromChannel(channel: FileChannel): ByteArray? {
        val fileSize = channel.size()
        if (fileSize < 12L) return null

        val header = readBytes(channel, 0L, minOf(16L, fileSize).toInt()) ?: return null
        return when {
            isId3v2Header(header) -> extractFromId3v2(channel, 0L, fileSize)
            isFlacHeader(header) -> extractFromFlac(channel, fileSize)
            isOggHeader(header) -> extractFromOgg(channel, fileSize)
            isRiffWaveHeader(header) -> extractFromRiff(channel, fileSize, littleEndian = true)
            isAiffHeader(header) -> extractFromRiff(channel, fileSize, littleEndian = false)
            isEbmlHeader(header) -> extractFromMkv(channel, fileSize)
            looksLikeMp4(header) -> extractFromMp4(channel, fileSize)
            else -> {
                extractFromMp4(channel, fileSize)
                    ?: extractFromId3v2(channel, 0L, fileSize)
            }
        }
    }

    private fun extractViaRetriever(
        context: Context,
        uri: Uri?,
        localFile: File?
    ): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            val opened = when {
                localFile != null -> runCatching {
                    retriever.setDataSource(localFile.absolutePath)
                    true
                }.getOrDefault(false)
                uri != null -> runCatching {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        retriever.setDataSource(pfd.fileDescriptor)
                        true
                    } ?: false
                }.getOrDefault(false) || runCatching {
                    retriever.setDataSource(context, uri)
                    true
                }.getOrDefault(false)
                else -> false
            }
            if (!opened) null else runCatching { retriever.embeddedPicture }.getOrNull()
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun resolveReadableFile(uri: Uri?, filePath: String): File? {
        if (filePath.isNotBlank()) {
            val f = File(filePath)
            if (f.isFile && f.canRead()) return f
        }
        if (uri != null && uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path
            if (!path.isNullOrBlank()) {
                val f = File(path)
                if (f.isFile && f.canRead()) return f
            }
        }
        return null
    }

    // -------------------------------------------------------------------------
    // Format Detection
    // -------------------------------------------------------------------------

    private fun isId3v2Header(h: ByteArray): Boolean =
        h.size >= 10 && h[0] == 'I'.code.toByte() && h[1] == 'D'.code.toByte() && h[2] == '3'.code.toByte()

    private fun isFlacHeader(h: ByteArray): Boolean =
        h.size >= 4 && h[0] == 'f'.code.toByte() && h[1] == 'L'.code.toByte() &&
            h[2] == 'a'.code.toByte() && h[3] == 'C'.code.toByte()

    private fun isOggHeader(h: ByteArray): Boolean =
        h.size >= 4 && h[0] == 'O'.code.toByte() && h[1] == 'g'.code.toByte() &&
            h[2] == 'g'.code.toByte() && h[3] == 'S'.code.toByte()

    private fun isRiffWaveHeader(h: ByteArray): Boolean =
        h.size >= 12 && h[0] == 'R'.code.toByte() && h[1] == 'I'.code.toByte() &&
            h[2] == 'F'.code.toByte() && h[3] == 'F'.code.toByte() &&
            h[8] == 'W'.code.toByte() && h[9] == 'A'.code.toByte() &&
            h[10] == 'V'.code.toByte() && h[11] == 'E'.code.toByte()

    private fun isAiffHeader(h: ByteArray): Boolean =
        h.size >= 12 && h[0] == 'F'.code.toByte() && h[1] == 'O'.code.toByte() &&
            h[2] == 'R'.code.toByte() && h[3] == 'M'.code.toByte() &&
            h[8] == 'A'.code.toByte() && h[9] == 'I'.code.toByte() &&
            h[10] == 'F'.code.toByte() && (h[11] == 'F'.code.toByte() || h[11] == 'C'.code.toByte())

    private fun isEbmlHeader(h: ByteArray): Boolean =
        h.size >= 4 && h[0] == 0x1A.toByte() && h[1] == 0x45.toByte() &&
            h[2] == 0xDF.toByte() && h[3] == 0xA3.toByte()

    private fun looksLikeMp4(h: ByteArray): Boolean {
        if (h.size < 8) return false
        val type = String(h, 4, 4, StandardCharsets.ISO_8859_1)
        return type == "ftyp" || type == "moov" || type == "mdat" || type == "free" || type == "wide" || type == "skip"
    }

    // -------------------------------------------------------------------------
    // MP4 / M4A / MOV ISOBMFF `covr` parser (moov at start OR end, multi data boxes)
    // -------------------------------------------------------------------------

    private data class Mp4Atom(
        val type: String,
        val start: Long,
        val dataStart: Long,
        val end: Long
    )

    private fun extractFromMp4(channel: FileChannel, fileSize: Long): ByteArray? {
        val moov = findAtom(channel, 0L, fileSize, "moov") ?: return null
        val udta = findAtom(channel, moov.dataStart, moov.end, "udta")
        val meta = if (udta != null) {
            findAtom(channel, udta.dataStart, udta.end, "meta")
        } else {
            findAtom(channel, moov.dataStart, moov.end, "meta")
        } ?: return null

        // `meta` is a FullBox with 4-byte version+flags
        val metaPayloadStart = (meta.dataStart + 4L).coerceAtMost(meta.end)
        val ilst = findAtom(channel, metaPayloadStart, meta.end, "ilst")
            ?: findAtom(channel, meta.dataStart, meta.end, "ilst")
            ?: return null

        val covr = findAtom(channel, ilst.dataStart, ilst.end, "covr") ?: return null

        var pos = covr.dataStart
        var fallbackCandidate: ByteArray? = null
        var hops = 0
        while (pos + 8L <= covr.end && hops++ < MAX_CONTAINER_HOPS) {
            val atom = readAtomHeader(channel, pos, covr.end) ?: break
            if (atom.type == "data") {
                val payloadLen = atom.end - atom.dataStart
                if (payloadLen > 8L && payloadLen <= MAX_ARTWORK_BYTES + 16L) {
                    val dataHeader = readBytes(channel, atom.dataStart, 8) ?: break
                    val typeIndicator = readBigEndianInt(dataHeader, 0) and 0x00FFFFFF
                    val imgLen = (payloadLen - 8L).toInt()
                    val imgBytes = readBytes(channel, atom.dataStart + 8L, imgLen)
                    if (imgBytes != null && imgBytes.isNotEmpty()) {
                        // Prefer JPEG (13) or PNG (14)
                        if (typeIndicator == 13 || typeIndicator == 14) {
                            return imgBytes
                        }
                        if (fallbackCandidate == null) {
                            fallbackCandidate = imgBytes
                        }
                    }
                }
            }
            if (atom.end <= pos) break
            pos = atom.end
        }
        return fallbackCandidate
    }

    private fun findAtom(channel: FileChannel, start: Long, end: Long, targetType: String): Mp4Atom? {
        var pos = start
        var hops = 0
        while (pos + 8L <= end && hops++ < MAX_CONTAINER_HOPS) {
            val atom = readAtomHeader(channel, pos, end) ?: return null
            if (atom.type == targetType) return atom
            if (atom.end <= pos) return null
            pos = atom.end
        }
        return null
    }

    private fun readAtomHeader(channel: FileChannel, pos: Long, limit: Long): Mp4Atom? {
        val hdr = readBytes(channel, pos, 8) ?: return null
        val size32 = readBigEndianUInt(hdr, 0)
        val type = String(hdr, 4, 4, StandardCharsets.ISO_8859_1)
        val headerLen: Long
        val totalSize: Long
        when (size32) {
            1L -> {
                val ext = readBytes(channel, pos + 8L, 8) ?: return null
                headerLen = 16L
                totalSize = readBigEndianLong(ext, 0)
            }
            0L -> {
                headerLen = 8L
                totalSize = limit - pos
            }
            else -> {
                headerLen = 8L
                totalSize = size32
            }
        }
        if (totalSize < headerLen || pos + totalSize > limit) return null
        return Mp4Atom(
            type = type,
            start = pos,
            dataStart = pos + headerLen,
            end = pos + totalSize
        )
    }

    // -------------------------------------------------------------------------
    // ID3v2 parser (v2.2 PIC, v2.3/v2.4 APIC, unsynchronisation, ext header, footer)
    // -------------------------------------------------------------------------

    private fun extractFromId3v2(channel: FileChannel, startOffset: Long, limit: Long): ByteArray? {
        val hdr = readBytes(channel, startOffset, 10) ?: return null
        if (!isId3v2Header(hdr)) return null
        val major = hdr[3].toInt() and 0xFF
        val flags = hdr[5].toInt() and 0xFF
        val tagSize = decodeSynchsafeInt(hdr, 6)
        if (tagSize <= 0 || tagSize > MAX_ARTWORK_BYTES * 2) return null
        val footerSize = if (major == 4 && (flags and 0x10) != 0) 10 else 0
        if (startOffset + 10L + tagSize > limit) return null

        val rawTag = readBytes(channel, startOffset + 10L, tagSize) ?: return null
        val tagUnsync = (flags and 0x80) != 0
        val tagData = if (tagUnsync && major in 2..3) removeUnsynchronisation(rawTag) else rawTag

        var pos = 0
        if (major in 3..4 && (flags and 0x40) != 0 && pos + 4 <= tagData.size) {
            val extSize = if (major == 4) {
                decodeSynchsafeInt(tagData, pos)
            } else {
                readBigEndianInt(tagData, pos) + 4
            }
            if (extSize > 0) pos += extSize
        }

        var frontCover: ByteArray? = null
        var fallbackCover: ByteArray? = null
        val endLimit = tagData.size - footerSize.coerceAtMost(0)

        if (major == 2) {
            while (pos + 6 <= endLimit) {
                if (tagData[pos] == 0.toByte()) break
                val id = String(tagData, pos, 3, StandardCharsets.US_ASCII)
                val size = ((tagData[pos + 3].toInt() and 0xFF) shl 16) or
                    ((tagData[pos + 4].toInt() and 0xFF) shl 8) or
                    (tagData[pos + 5].toInt() and 0xFF)
                pos += 6
                if (size <= 0 || pos + size > endLimit) break
                if (id == "PIC") {
                    val frameBytes = tagData.copyOfRange(pos, pos + size)
                    val parsed = parseId3v22Pic(frameBytes)
                    if (parsed != null) {
                        val (picType, img) = parsed
                        if (picType == 3) return img
                        if (fallbackCover == null) fallbackCover = img
                    }
                }
                pos += size
            }
        } else if (major in 3..4) {
            while (pos + 10 <= endLimit) {
                if (tagData[pos] == 0.toByte()) break
                val id = String(tagData, pos, 4, StandardCharsets.US_ASCII)
                if (!id.all { it in 'A'..'Z' || it in '0'..'9' }) break
                val frameSize = if (major == 4) {
                    decodeSynchsafeInt(tagData, pos + 4)
                } else {
                    readBigEndianInt(tagData, pos + 4)
                }
                val frameFlagsLow = tagData[pos + 9].toInt() and 0xFF
                pos += 10
                if (frameSize <= 0 || pos + frameSize > endLimit) break
                if (id == "APIC") {
                    var frameData = tagData.copyOfRange(pos, pos + frameSize)
                    var dataOffset = 0
                    val hasDataLenIndicator = major == 4 && (frameFlagsLow and 0x01) != 0
                    val frameUnsync = major == 4 && (frameFlagsLow and 0x02) != 0
                    if (hasDataLenIndicator && frameData.size >= 4) dataOffset = 4
                    if (dataOffset > 0) frameData = frameData.copyOfRange(dataOffset, frameData.size)
                    if (frameUnsync || (major == 4 && tagUnsync)) {
                        frameData = removeUnsynchronisation(frameData)
                    }
                    val parsed = parseId3v2Apic(frameData)
                    if (parsed != null) {
                        val (picType, img) = parsed
                        if (picType == 3) {
                            frontCover = img
                            break
                        }
                        if (fallbackCover == null) fallbackCover = img
                    }
                }
                pos += frameSize
            }
        }
        return frontCover ?: fallbackCover
    }

    private fun parseId3v22Pic(data: ByteArray): Pair<Int, ByteArray>? {
        if (data.size < 6) return null
        val encoding = data[0].toInt() and 0xFF
        // Bytes 1..3: image format (e.g. "JPG", "PNG")
        val picType = data[4].toInt() and 0xFF
        var pos = 5
        pos = skipNullTerminatedString(data, pos, encoding)
        if (pos >= data.size) return null
        return picType to data.copyOfRange(pos, data.size)
    }

    private fun parseId3v2Apic(data: ByteArray): Pair<Int, ByteArray>? {
        if (data.size < 4) return null
        val encoding = data[0].toInt() and 0xFF
        var pos = 1
        // MIME type is always ISO-8859-1 null-terminated
        val mimeEnd = data.indexOfByte(0, pos)
        if (mimeEnd < 0 || mimeEnd + 1 >= data.size) return null
        pos = mimeEnd + 1
        val picType = data[pos].toInt() and 0xFF
        pos++
        pos = skipNullTerminatedString(data, pos, encoding)
        if (pos >= data.size) return null
        return picType to data.copyOfRange(pos, data.size)
    }

    private fun skipNullTerminatedString(data: ByteArray, start: Int, encoding: Int): Int {
        var pos = start
        if (encoding == 1 || encoding == 2) {
            while (pos + 1 < data.size) {
                if (data[pos] == 0.toByte() && data[pos + 1] == 0.toByte()) {
                    return pos + 2
                }
                pos += 2
            }
            return data.size
        } else {
            while (pos < data.size) {
                if (data[pos] == 0.toByte()) return pos + 1
                pos++
            }
            return data.size
        }
    }

    private fun removeUnsynchronisation(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(input.size)
        var i = 0
        while (i < input.size) {
            val b = input[i]
            out.write(b.toInt() and 0xFF)
            if (b == 0xFF.toByte() && i + 1 < input.size && input[i + 1] == 0x00.toByte()) {
                i += 2
            } else {
                i++
            }
        }
        return out.toByteArray()
    }

    // -------------------------------------------------------------------------
    // FLAC `PICTURE` block (type 6) parser
    // -------------------------------------------------------------------------

    private fun extractFromFlac(channel: FileChannel, fileSize: Long): ByteArray? {
        var pos = 4L
        var fallback: ByteArray? = null
        var hops = 0
        while (pos + 4L <= fileSize && hops++ < 128) {
            val hdr = readBytes(channel, pos, 4) ?: break
            val isLast = (hdr[0].toInt() and 0x80) != 0
            val blockType = hdr[0].toInt() and 0x7F
            val length = ((hdr[1].toInt() and 0xFF) shl 16) or
                ((hdr[2].toInt() and 0xFF) shl 8) or
                (hdr[3].toInt() and 0xFF)
            pos += 4L
            if (length < 0 || pos + length > fileSize) break
            if (blockType == 6 && length in 32..MAX_ARTWORK_BYTES) {
                val blockBytes = readBytes(channel, pos, length)
                val parsed = blockBytes?.let { parseFlacPictureBlock(it) }
                if (parsed != null) {
                    if (parsed.first == 3) return parsed.second
                    if (fallback == null) fallback = parsed.second
                }
            }
            pos += length
            if (isLast) break
        }
        return fallback
    }

    internal fun parseFlacPictureBlock(data: ByteArray): Pair<Int, ByteArray>? {
        if (data.size < 32) return null
        var pos = 0
        val picType = readBigEndianInt(data, pos); pos += 4
        val mimeLen = readBigEndianInt(data, pos); pos += 4
        if (mimeLen < 0 || pos + mimeLen + 4 > data.size) return null
        pos += mimeLen
        val descLen = readBigEndianInt(data, pos); pos += 4
        if (descLen < 0 || pos + descLen + 20 > data.size) return null
        pos += descLen
        // width, height, depth, indexedColors (16 bytes)
        pos += 16
        val dataLen = readBigEndianInt(data, pos); pos += 4
        if (dataLen <= 0 || dataLen > MAX_ARTWORK_BYTES || pos + dataLen > data.size) return null
        return picType to data.copyOfRange(pos, pos + dataLen)
    }

    // -------------------------------------------------------------------------
    // Ogg / Opus Vorbis Comment base64 `METADATA_BLOCK_PICTURE` parser
    // -------------------------------------------------------------------------

    private fun extractFromOgg(channel: FileChannel, fileSize: Long): ByteArray? {
        var pos = 0L
        var pages = 0
        val commentPacket = ByteArrayOutputStream()
        var collectingComment = false
        var headerPacketsSeen = 0

        while (pos + 27L <= fileSize && pages++ < 64) {
            val hdr = readBytes(channel, pos, 27) ?: break
            if (!isOggHeader(hdr)) break
            val headerType = hdr[5].toInt() and 0xFF
            val isContinued = (headerType and 0x01) != 0
            val numSegments = hdr[26].toInt() and 0xFF
            if (pos + 27L + numSegments > fileSize) break
            val segTable = readBytes(channel, pos + 27L, numSegments) ?: break
            val bodyStart = pos + 27L + numSegments
            var bodyOffset = 0
            var pageBodySize = 0
            for (s in segTable) pageBodySize += s.toInt() and 0xFF
            if (bodyStart + pageBodySize > fileSize) break

            val pageBody = readBytes(channel, bodyStart, pageBodySize) ?: break
            var packetStart = 0
            var i = 0
            while (i < numSegments) {
                val segLen = segTable[i].toInt() and 0xFF
                bodyOffset += segLen
                val endsPacket = segLen < 255
                if (endsPacket) {
                    val chunk = pageBody.copyOfRange(packetStart, bodyOffset)
                    if (headerPacketsSeen == 0 && !isContinued) {
                        headerPacketsSeen = 1
                    } else if (headerPacketsSeen == 1) {
                        commentPacket.write(chunk)
                        val fullPacket = commentPacket.toByteArray()
                        extractPictureFromVorbisCommentPacket(fullPacket)?.let { return it }
                        return null
                    }
                    collectingComment = false
                    packetStart = bodyOffset
                } else if (i == numSegments - 1) {
                    val chunk = pageBody.copyOfRange(packetStart, bodyOffset)
                    if (headerPacketsSeen == 1 || collectingComment) {
                        commentPacket.write(chunk)
                        collectingComment = true
                        if (commentPacket.size() > MAX_ARTWORK_BYTES * 2) return null
                    }
                }
                i++
            }
            pos = bodyStart + pageBodySize
        }

        if (commentPacket.size() > 0) {
            return extractPictureFromVorbisCommentPacket(commentPacket.toByteArray())
        }
        return null
    }

    private fun extractPictureFromVorbisCommentPacket(packet: ByteArray): ByteArray? {
        val commentOffset = when {
            packet.size >= 8 && String(packet, 0, 8, StandardCharsets.US_ASCII) == "OpusTags" -> 8
            packet.size >= 7 && packet[0] == 3.toByte() &&
                String(packet, 1, 6, StandardCharsets.US_ASCII) == "vorbis" -> 7
            else -> return null
        }
        if (commentOffset + 4 > packet.size) return null
        val buf = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN)
        buf.position(commentOffset)
        val vendorLen = buf.int
        if (vendorLen < 0 || buf.position() + vendorLen + 4 > packet.size) return null
        buf.position(buf.position() + vendorLen)
        val commentCount = buf.int
        if (commentCount <= 0 || commentCount > 2048) return null

        var fallback: ByteArray? = null
        val prefix = "METADATA_BLOCK_PICTURE="
        for (idx in 0 until commentCount) {
            if (buf.remaining() < 4) break
            val len = buf.int
            if (len < 0 || len > buf.remaining()) break
            val bytes = ByteArray(len)
            buf.get(bytes)
            val text = String(bytes, StandardCharsets.UTF_8)
            if (text.startsWith(prefix, ignoreCase = true)) {
                val b64 = text.substring(prefix.length).trim()
                val decoded = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: continue
                val parsed = parseFlacPictureBlock(decoded) ?: continue
                if (parsed.first == 3) return parsed.second
                if (fallback == null) fallback = parsed.second
            }
        }
        return fallback
    }

    // -------------------------------------------------------------------------
    // WAV (RIFF) / AIFF (FORM) `ID3 ` / `id3 ` chunk parser
    // -------------------------------------------------------------------------

    private fun extractFromRiff(channel: FileChannel, fileSize: Long, littleEndian: Boolean): ByteArray? {
        var pos = 12L
        var hops = 0
        while (pos + 8L <= fileSize && hops++ < 256) {
            val hdr = readBytes(channel, pos, 8) ?: break
            val id = String(hdr, 0, 4, StandardCharsets.ISO_8859_1)
            val size = if (littleEndian) readLittleEndianUInt(hdr, 4) else readBigEndianUInt(hdr, 4)
            val dataStart = pos + 8L
            if (size < 0 || dataStart + size > fileSize) break
            if (id.equals("id3 ", ignoreCase = true)) {
                extractFromId3v2(channel, dataStart, dataStart + size)?.let { return it }
            }
            pos = dataStart + size + (size and 1L)
        }
        return null
    }

    // -------------------------------------------------------------------------
    // Matroska / MKV / WebM EBML Attachments parser
    // -------------------------------------------------------------------------

    private fun extractFromMkv(channel: FileChannel, fileSize: Long): ByteArray? {
        var pos = 0L
        var topHops = 0
        while (pos < fileSize && topHops++ < 16) {
            val elem = readEbmlHeader(channel, pos, fileSize) ?: return null
            if (elem.id == 0x18538067L) { // Segment
                val segEnd = if (elem.size < 0L) fileSize else (elem.dataStart + elem.size).coerceAtMost(fileSize)
                return scanMkvSegmentForAttachment(channel, elem.dataStart, segEnd)
            }
            if (elem.size < 0L) return null
            pos = elem.dataStart + elem.size
        }
        return null
    }

    private fun scanMkvSegmentForAttachment(channel: FileChannel, start: Long, end: Long): ByteArray? {
        var pos = start
        var hops = 0
        while (pos < end && hops++ < 64) {
            val elem = readEbmlHeader(channel, pos, end) ?: return null
            when (elem.id) {
                0x1941A469L -> { // Attachments
                    val attEnd = if (elem.size < 0L) end else (elem.dataStart + elem.size).coerceAtMost(end)
                    parseMkvAttachments(channel, elem.dataStart, attEnd)?.let { return it }
                }
                0x114D9B74L -> { // SeekHead
                    val shEnd = if (elem.size < 0L) end else (elem.dataStart + elem.size).coerceAtMost(end)
                    findAttachmentsOffsetInSeekHead(channel, elem.dataStart, shEnd)?.let { relOffset ->
                        val absOffset = start + relOffset
                        if (absOffset in start until end) {
                            val attElem = readEbmlHeader(channel, absOffset, end)
                            if (attElem != null && attElem.id == 0x1941A469L) {
                                val attEnd = if (attElem.size < 0L) end else (attElem.dataStart + attElem.size).coerceAtMost(end)
                                parseMkvAttachments(channel, attElem.dataStart, attEnd)?.let { return it }
                            }
                        }
                    }
                }
            }
            if (elem.size < 0L) return null
            pos = elem.dataStart + elem.size
        }
        return null
    }

    private fun findAttachmentsOffsetInSeekHead(channel: FileChannel, start: Long, end: Long): Long? {
        var pos = start
        var hops = 0
        while (pos < end && hops++ < 64) {
            val elem = readEbmlHeader(channel, pos, end) ?: return null
            if (elem.id == 0x4DBBL && elem.size > 0L) {
                val seekEnd = (elem.dataStart + elem.size).coerceAtMost(end)
                var sPos = elem.dataStart
                var foundAttachmentsId = false
                var seekPosValue: Long? = null
                while (sPos < seekEnd) {
                    val sub = readEbmlHeader(channel, sPos, seekEnd) ?: break
                    if (sub.id == 0x53ABL && sub.size in 1..8) {
                        val idBytes = readBytes(channel, sub.dataStart, sub.size.toInt())
                        if (idBytes != null && bytesToLong(idBytes) == 0x1941A469L) {
                            foundAttachmentsId = true
                        }
                    } else if (sub.id == 0x53ACL && sub.size in 1..8) {
                        val posBytes = readBytes(channel, sub.dataStart, sub.size.toInt())
                        if (posBytes != null) seekPosValue = bytesToLong(posBytes)
                    }
                    if (sub.size < 0L) break
                    sPos = sub.dataStart + sub.size
                }
                if (foundAttachmentsId && seekPosValue != null) return seekPosValue
            }
            if (elem.size < 0L) return null
            pos = elem.dataStart + elem.size
        }
        return null
    }

    private fun parseMkvAttachments(channel: FileChannel, start: Long, end: Long): ByteArray? {
        var pos = start
        var hops = 0
        while (pos < end && hops++ < 64) {
            val elem = readEbmlHeader(channel, pos, end) ?: return null
            if (elem.id == 0x61A7L && elem.size > 0L) {
                val fEnd = (elem.dataStart + elem.size).coerceAtMost(end)
                var fPos = elem.dataStart
                var mime = ""
                var name = ""
                var dataOffset = -1L
                var dataLen = 0L
                while (fPos < fEnd) {
                    val sub = readEbmlHeader(channel, fPos, fEnd) ?: break
                    when (sub.id) {
                        0x466EL -> if (sub.size in 1..512) {
                            readBytes(channel, sub.dataStart, sub.size.toInt())?.let {
                                name = String(it, StandardCharsets.UTF_8)
                            }
                        }
                        0x4660L -> if (sub.size in 1..128) {
                            readBytes(channel, sub.dataStart, sub.size.toInt())?.let {
                                mime = String(it, StandardCharsets.UTF_8)
                            }
                        }
                        0x465CL -> {
                            dataOffset = sub.dataStart
                            dataLen = sub.size
                        }
                    }
                    if (sub.size < 0L) break
                    fPos = sub.dataStart + sub.size
                }
                val looksLikeImage = mime.startsWith("image/", ignoreCase = true) ||
                    name.endsWith(".jpg", ignoreCase = true) ||
                    name.endsWith(".jpeg", ignoreCase = true) ||
                    name.endsWith(".png", ignoreCase = true) ||
                    name.endsWith(".webp", ignoreCase = true)
                if (looksLikeImage && dataOffset >= 0L && dataLen in 1L..MAX_ARTWORK_BYTES.toLong()) {
                    readBytes(channel, dataOffset, dataLen.toInt())?.let { return it }
                }
            }
            if (elem.size < 0L) return null
            pos = elem.dataStart + elem.size
        }
        return null
    }

    private data class EbmlElem(val id: Long, val dataStart: Long, val size: Long)

    private fun readEbmlHeader(channel: FileChannel, pos: Long, limit: Long): EbmlElem? {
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
        return EbmlElem(id = id, dataStart = sizePos + sizeLen, size = if (allOnes) -1L else size)
    }

    private fun vintLength(firstByte: Int): Int {
        for (len in 1..8) {
            if ((firstByte and (0x80 ushr (len - 1))) != 0) return len
        }
        return 0
    }

    // -------------------------------------------------------------------------
    // Image validation & helpers
    // -------------------------------------------------------------------------

    private fun trimIfValidImage(bytes: ByteArray): ByteArray? {
        if (bytes.size < 8) return null
        val candidate = if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()) {
            // Trim trailing zero padding after JPEG EOI (0xFF 0xD9)
            var eoiEnd = -1
            for (i in bytes.size - 2 downTo 2) {
                if (bytes[i] == 0xFF.toByte() && bytes[i + 1] == 0xD9.toByte()) {
                    eoiEnd = i + 2
                    break
                }
            }
            if (eoiEnd in 8 until bytes.size) bytes.copyOf(eoiEnd) else bytes
        } else {
            bytes
        }
        return if (isDecodableImage(candidate)) candidate else null
    }

    fun isDecodableImage(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val isJpeg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isWebp = bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        if (!isJpeg && !isPng && !isWebp) return false
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            opts.outWidth > 0 && opts.outHeight > 0
        }.getOrDefault(false)
    }

    private fun readBytes(channel: FileChannel, pos: Long, len: Int): ByteArray? {
        if (pos < 0L || len <= 0) return null
        return runCatching {
            val buf = ByteBuffer.allocate(len)
            var readTotal = 0
            while (readTotal < len) {
                val n = channel.read(buf, pos + readTotal)
                if (n <= 0) break
                readTotal += n
            }
            if (readTotal < len) null else buf.array()
        }.getOrNull()
    }

    private fun ByteArray.indexOfByte(target: Byte, start: Int): Int {
        for (i in start until size) {
            if (this[i] == target) return i
        }
        return -1
    }

    private fun bytesToLong(bytes: ByteArray): Long {
        var v = 0L
        for (b in bytes) v = (v shl 8) or (b.toLong() and 0xFFL)
        return v
    }

    private fun decodeSynchsafeInt(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0x7F) shl 21) or
            ((data[offset + 1].toInt() and 0x7F) shl 14) or
            ((data[offset + 2].toInt() and 0x7F) shl 7) or
            (data[offset + 3].toInt() and 0x7F)

    private fun readBigEndianInt(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)

    private fun readBigEndianUInt(data: ByteArray, offset: Int): Long =
        readBigEndianInt(data, offset).toLong() and 0xFFFFFFFFL

    private fun readLittleEndianUInt(data: ByteArray, offset: Int): Long =
        (data[offset].toLong() and 0xFFL) or
            ((data[offset + 1].toLong() and 0xFFL) shl 8) or
            ((data[offset + 2].toLong() and 0xFFL) shl 16) or
            ((data[offset + 3].toLong() and 0xFFL) shl 24)

    private fun readBigEndianLong(data: ByteArray, offset: Int): Long =
        ((data[offset].toLong() and 0xFFL) shl 56) or
            ((data[offset + 1].toLong() and 0xFFL) shl 48) or
            ((data[offset + 2].toLong() and 0xFFL) shl 40) or
            ((data[offset + 3].toLong() and 0xFFL) shl 32) or
            ((data[offset + 4].toLong() and 0xFFL) shl 24) or
            ((data[offset + 5].toLong() and 0xFFL) shl 16) or
            ((data[offset + 6].toLong() and 0xFFL) shl 8) or
            (data[offset + 7].toLong() and 0xFFL)
}
