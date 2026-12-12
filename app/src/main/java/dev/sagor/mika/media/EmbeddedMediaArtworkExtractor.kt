package dev.sagor.mika.media

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets

/**
 * Extracts original embedded cover artwork bytes from media files (audio & video),
 * preferring embedded container artwork over frame thumbnails:
 * 1) Android MediaMetadataRetriever.embeddedPicture (via local file path, ParcelFileDescriptor, or content Uri)
 * 2) Pure-Kotlin MP4 / M4V / MOV / 3GP ISOBMFF `covr` atom (`moov -> udta/meta -> ilst -> covr -> data`)
 * 3) Pure-Kotlin Matroska / MKV / WebM EBML `Attachments` (`AttachedFile` -> `FileData`, seeking via `SeekHead` when present)
 */
object EmbeddedMediaArtworkExtractor {

    private const val MAX_ARTWORK_BYTES = 16 * 1024 * 1024 // 16 MB safety limit
    private const val MAX_CONTAINER_HOPS = 512

    fun extractEmbeddedArtworkBytes(
        context: Context,
        contentUri: String,
        filePath: String = ""
    ): ByteArray? {
        val uri = contentUri.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val localFile = resolveReadableFile(uri, filePath)

        // 1) MediaMetadataRetriever.embeddedPicture (file path -> PFD -> Uri)
        extractViaRetriever(context, uri, localFile)?.let { bytes ->
            if (isDecodableImage(bytes)) return bytes
        }

        // 2) Direct container parsing (MP4 `covr` / MKV `Attachments`) on local FileChannel
        if (localFile != null) {
            runCatching {
                RandomAccessFile(localFile, "r").use { raf ->
                    extractFromChannel(raf.channel)
                }
            }.getOrNull()?.let { bytes ->
                if (isDecodableImage(bytes)) return bytes
            }
        }

        // 3) Direct container parsing via ContentResolver ParcelFileDescriptor (works for MediaStore & SAF URIs)
        if (uri != null && !uri.scheme.equals("file", ignoreCase = true)) {
            runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    FileInputStream(pfd.fileDescriptor).use { fis ->
                        extractFromChannel(fis.channel)
                    }
                }
            }.getOrNull()?.let { bytes ->
                if (isDecodableImage(bytes)) return bytes
            }
        }

        return null
    }

    internal fun extractFromFile(file: File): ByteArray? {
        if (!file.isFile || !file.canRead() || file.length() <= 8L) return null
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                extractFromChannel(raf.channel)?.takeIf(::isDecodableImage)
            }
        }.getOrNull()
    }

    private fun resolveReadableFile(uri: Uri?, filePath: String): File? {
        if (filePath.isNotBlank()) {
            val f = File(filePath)
            if (f.isFile && f.canRead() && f.length() > 8L) return f
        }
        if (uri != null && uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path
            if (!path.isNullOrBlank()) {
                val f = File(path)
                if (f.isFile && f.canRead() && f.length() > 8L) return f
            }
        }
        return null
    }

    private fun extractViaRetriever(
        context: Context,
        uri: Uri?,
        localFile: File?
    ): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            var opened = false
            if (localFile != null) {
                opened = runCatching { retriever.setDataSource(localFile.absolutePath) }.isSuccess
            }
            if (!opened && uri != null && !uri.scheme.equals("file", ignoreCase = true)) {
                var pfd: ParcelFileDescriptor? = null
                try {
                    pfd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
                    if (pfd != null) {
                        opened = runCatching { retriever.setDataSource(pfd.fileDescriptor) }.isSuccess
                    }
                } finally {
                    runCatching { pfd?.close() }
                }
            }
            if (!opened && uri != null) {
                opened = runCatching { retriever.setDataSource(context, uri) }.isSuccess
            }
            if (opened) retriever.embeddedPicture else null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    internal fun extractFromChannel(channel: FileChannel): ByteArray? {
        val size = runCatching { channel.size() }.getOrElse { return null }
        if (size < 16L) return null
        channel.position(0L)
        val header = readBytes(channel, 0L, 12) ?: return null

        // Check EBML magic (MKV / WebM): 0x1A 0x45 0xDF 0xA3
        if (header.size >= 4 &&
            (header[0].toInt() and 0xFF) == 0x1A &&
            (header[1].toInt() and 0xFF) == 0x45 &&
            (header[2].toInt() and 0xFF) == 0xDF &&
            (header[3].toInt() and 0xFF) == 0xA3
        ) {
            return extractMkvAttachedCover(channel, size)
        }

        // Check ISOBMFF top-level box header (ftyp, moov, wide, free, skip, mdat)
        val topType = String(header, 4, 4, StandardCharsets.US_ASCII)
        if (topType in setOf("ftyp", "moov", "wide", "free", "skip", "mdat", "pnot", "uuid")) {
            return extractMp4CoverArt(channel, size)
        }
        return null
    }

    // =========================================================================
    // MP4 / M4V / MOV / 3GP ISOBMFF `covr` atom parser
    // =========================================================================

    private data class Mp4Box(
        val type: String,
        val headerEnd: Long,
        val boxEnd: Long
    )

    private fun readMp4Box(channel: FileChannel, pos: Long, containerEnd: Long): Mp4Box? {
        if (pos + 8L > containerEnd) return null
        val hdr = readBytes(channel, pos, 8) ?: return null
        val size32 = ((hdr[0].toLong() and 0xFFL) shl 24) or
            ((hdr[1].toLong() and 0xFFL) shl 16) or
            ((hdr[2].toLong() and 0xFFL) shl 8) or
            (hdr[3].toLong() and 0xFFL)
        val type = String(hdr, 4, 4, StandardCharsets.ISO_8859_1)
        val headerSize: Long
        val totalSize: Long
        when (size32) {
            1L -> {
                if (pos + 16L > containerEnd) return null
                val ext = readBytes(channel, pos + 8L, 8) ?: return null
                headerSize = 16L
                totalSize = ((ext[0].toLong() and 0xFFL) shl 56) or
                    ((ext[1].toLong() and 0xFFL) shl 48) or
                    ((ext[2].toLong() and 0xFFL) shl 40) or
                    ((ext[3].toLong() and 0xFFL) shl 32) or
                    ((ext[4].toLong() and 0xFFL) shl 24) or
                    ((ext[5].toLong() and 0xFFL) shl 16) or
                    ((ext[6].toLong() and 0xFFL) shl 8) or
                    (ext[7].toLong() and 0xFFL)
            }
            0L -> {
                headerSize = 8L
                totalSize = containerEnd - pos
            }
            else -> {
                headerSize = 8L
                totalSize = size32
            }
        }
        if (totalSize < headerSize) return null
        val boxEnd = (pos + totalSize).coerceAtMost(containerEnd)
        return Mp4Box(type = type, headerEnd = pos + headerSize, boxEnd = boxEnd)
    }

    private fun findMp4Child(
        channel: FileChannel,
        start: Long,
        end: Long,
        targetType: String
    ): Mp4Box? {
        var pos = start
        var hops = 0
        while (pos + 8L <= end && hops < MAX_CONTAINER_HOPS) {
            hops++
            val box = readMp4Box(channel, pos, end) ?: break
            if (box.type == targetType) return box
            if (box.boxEnd <= pos) break
            pos = box.boxEnd
        }
        return null
    }

    private fun extractMp4CoverArt(channel: FileChannel, fileSize: Long): ByteArray? {
        val moov = findMp4Child(channel, 0L, fileSize, "moov") ?: return null

        // Standard: moov -> udta -> meta -> ilst -> covr
        val udta = findMp4Child(channel, moov.headerEnd, moov.boxEnd, "udta")
        val metaCandidates = buildList {
            if (udta != null) {
                findMp4Child(channel, udta.headerEnd, udta.boxEnd, "meta")?.let(::add)
            }
            findMp4Child(channel, moov.headerEnd, moov.boxEnd, "meta")?.let(::add)
        }

        for (meta in metaCandidates) {
            // Try FullBox header (+4 bytes) first, then direct children (+0) for non-standard muxers
            val ilst = findMp4Child(channel, meta.headerEnd + 4L, meta.boxEnd, "ilst")
                ?: findMp4Child(channel, meta.headerEnd, meta.boxEnd, "ilst")
                ?: continue
            val covr = findMp4Child(channel, ilst.headerEnd, ilst.boxEnd, "covr") ?: continue

            var pos = covr.headerEnd
            var hops = 0
            while (pos + 8L <= covr.boxEnd && hops < 32) {
                hops++
                val dataBox = readMp4Box(channel, pos, covr.boxEnd) ?: break
                if (dataBox.type == "data") {
                    val payloadStart = dataBox.headerEnd + 8L // 4B type indicator + 4B locale
                    val payloadLen = dataBox.boxEnd - payloadStart
                    if (payloadLen in 16L..MAX_ARTWORK_BYTES.toLong()) {
                        val bytes = readBytes(channel, payloadStart, payloadLen.toInt())
                        if (bytes != null && isDecodableImage(bytes)) {
                            return bytes
                        }
                    }
                }
                if (dataBox.boxEnd <= pos) break
                pos = dataBox.boxEnd
            }
        }
        return null
    }

    // =========================================================================
    // Matroska / MKV / WebM EBML `Attachments` parser
    // =========================================================================

    private const val EBML_HEADER_ID = 0x1A45DFA3L
    private const val MKV_SEGMENT_ID = 0x18538067L
    private const val MKV_SEEK_HEAD_ID = 0x114D9B74L
    private const val MKV_SEEK_ID = 0x4DBBL
    private const val MKV_SEEK_ID_TAG = 0x53ABL
    private const val MKV_SEEK_POSITION_TAG = 0x53ACL
    private const val MKV_CLUSTER_ID = 0x1F43B675L
    private const val MKV_ATTACHMENTS_ID = 0x1941A469L
    private const val MKV_ATTACHED_FILE_ID = 0x61A7L
    private const val MKV_FILE_NAME_ID = 0x466EL
    private const val MKV_FILE_MEDIA_TYPE_ID = 0x4660L
    private const val MKV_FILE_DATA_ID = 0x465CL

    private data class EbmlElement(
        val id: Long,
        val dataStart: Long,
        val dataSize: Long, // -1L for unknown size
        val elementEnd: Long // -1L if unknown size
    )

    private fun readVintId(channel: FileChannel, pos: Long, limit: Long): Pair<Long, Int>? {
        if (pos >= limit) return null
        val first = readBytes(channel, pos, 1) ?: return null
        val b0 = first[0].toInt() and 0xFF
        if (b0 == 0) return null
        var mask = 0x80
        var len = 1
        while (len <= 4 && (b0 and mask) == 0) {
            mask = mask shr 1
            len++
        }
        if (len > 4 || pos + len > limit) return null
        val all = if (len == 1) first else readBytes(channel, pos, len) ?: return null
        var id = 0L
        for (i in 0 until len) {
            id = (id shl 8) or (all[i].toLong() and 0xFFL)
        }
        return id to len
    }

    private fun readVintSize(channel: FileChannel, pos: Long, limit: Long): Pair<Long, Int>? {
        if (pos >= limit) return null
        val first = readBytes(channel, pos, 1) ?: return null
        val b0 = first[0].toInt() and 0xFF
        if (b0 == 0) return null
        var mask = 0x80
        var len = 1
        while (len <= 8 && (b0 and mask) == 0) {
            mask = mask shr 1
            len++
        }
        if (len > 8 || pos + len > limit) return null
        val all = if (len == 1) first else readBytes(channel, pos, len) ?: return null
        val valueMask = (0xFFL ushr len)
        var size = (all[0].toLong() and valueMask)
        var allOnes = (size == valueMask)
        for (i in 1 until len) {
            val byteVal = all[i].toLong() and 0xFFL
            if (byteVal != 0xFFL) allOnes = false
            size = (size shl 8) or byteVal
        }
        return (if (allOnes) -1L else size) to len
    }

    private fun readEbmlElement(channel: FileChannel, pos: Long, limit: Long): EbmlElement? {
        val (id, idLen) = readVintId(channel, pos, limit) ?: return null
        val (size, sizeLen) = readVintSize(channel, pos + idLen, limit) ?: return null
        val dataStart = pos + idLen + sizeLen
        if (dataStart > limit) return null
        val elementEnd = if (size < 0L) -1L else (dataStart + size).coerceAtMost(limit)
        return EbmlElement(id = id, dataStart = dataStart, dataSize = size, elementEnd = elementEnd)
    }

    private fun extractMkvAttachedCover(channel: FileChannel, fileSize: Long): ByteArray? {
        var pos = 0L
        var segment: EbmlElement? = null
        var hops = 0
        while (pos < fileSize && hops < 16) {
            hops++
            val el = readEbmlElement(channel, pos, fileSize) ?: break
            if (el.id == MKV_SEGMENT_ID) {
                segment = el
                break
            }
            if (el.elementEnd <= pos) break
            pos = el.elementEnd
        }
        val seg = segment ?: return null
        val segStart = seg.dataStart
        val segEnd = if (seg.elementEnd > 0L) seg.elementEnd else fileSize

        var cursor = segStart
        var attachmentsSeekPos: Long? = null
        var segHops = 0
        while (cursor < segEnd && segHops < MAX_CONTAINER_HOPS) {
            segHops++
            val child = readEbmlElement(channel, cursor, segEnd) ?: break
            when (child.id) {
                MKV_ATTACHMENTS_ID -> {
                    val attEnd = if (child.elementEnd > 0L) child.elementEnd else segEnd
                    parseMkvAttachments(channel, child.dataStart, attEnd)?.let { return it }
                    return null
                }
                MKV_SEEK_HEAD_ID -> {
                    val shEnd = if (child.elementEnd > 0L) child.elementEnd else segEnd
                    val seekOffset = findAttachmentsOffsetInSeekHead(channel, child.dataStart, shEnd)
                    if (seekOffset != null && seekOffset >= 0L) {
                        attachmentsSeekPos = segStart + seekOffset
                    }
                }
                MKV_CLUSTER_ID -> {
                    // Clusters hold video/audio frames; jump to SeekHead's Attachments offset if known
                    if (attachmentsSeekPos != null && attachmentsSeekPos in segStart until segEnd) {
                        val attEl = readEbmlElement(channel, attachmentsSeekPos, segEnd)
                        if (attEl != null && attEl.id == MKV_ATTACHMENTS_ID) {
                            val attEnd = if (attEl.elementEnd > 0L) attEl.elementEnd else segEnd
                            parseMkvAttachments(channel, attEl.dataStart, attEnd)?.let { return it }
                        }
                        return null
                    }
                    if (child.elementEnd <= cursor) break
                }
            }
            if (child.elementEnd <= cursor) break
            cursor = child.elementEnd
        }

        if (attachmentsSeekPos != null && attachmentsSeekPos in segStart until segEnd) {
            val attEl = readEbmlElement(channel, attachmentsSeekPos, segEnd)
            if (attEl != null && attEl.id == MKV_ATTACHMENTS_ID) {
                val attEnd = if (attEl.elementEnd > 0L) attEl.elementEnd else segEnd
                return parseMkvAttachments(channel, attEl.dataStart, attEnd)
            }
        }
        return null
    }

    private fun findAttachmentsOffsetInSeekHead(
        channel: FileChannel,
        start: Long,
        end: Long
    ): Long? {
        var pos = start
        var hops = 0
        while (pos < end && hops < 64) {
            hops++
            val seekEl = readEbmlElement(channel, pos, end) ?: break
            if (seekEl.id == MKV_SEEK_ID && seekEl.elementEnd > pos) {
                var subPos = seekEl.dataStart
                var matchedId = false
                var foundOffset: Long? = null
                var subHops = 0
                while (subPos < seekEl.elementEnd && subHops < 8) {
                    subHops++
                    val sub = readEbmlElement(channel, subPos, seekEl.elementEnd) ?: break
                    if (sub.id == MKV_SEEK_ID_TAG && sub.dataSize in 1L..8L) {
                        val bytes = readBytes(channel, sub.dataStart, sub.dataSize.toInt())
                        if (bytes != null) {
                            var v = 0L
                            bytes.forEach { b -> v = (v shl 8) or (b.toLong() and 0xFFL) }
                            if (v == MKV_ATTACHMENTS_ID) matchedId = true
                        }
                    } else if (sub.id == MKV_SEEK_POSITION_TAG && sub.dataSize in 1L..8L) {
                        val bytes = readBytes(channel, sub.dataStart, sub.dataSize.toInt())
                        if (bytes != null) {
                            var v = 0L
                            bytes.forEach { b -> v = (v shl 8) or (b.toLong() and 0xFFL) }
                            foundOffset = v
                        }
                    }
                    if (sub.elementEnd <= subPos) break
                    subPos = sub.elementEnd
                }
                if (matchedId && foundOffset != null) return foundOffset
            }
            if (seekEl.elementEnd <= pos) break
            pos = seekEl.elementEnd
        }
        return null
    }

    private data class MkvAttachmentCandidate(
        val score: Int,
        val bytes: ByteArray
    )

    private fun parseMkvAttachments(
        channel: FileChannel,
        start: Long,
        end: Long
    ): ByteArray? {
        val candidates = mutableListOf<MkvAttachmentCandidate>()
        var pos = start
        var hops = 0
        while (pos < end && hops < 64) {
            hops++
            val fileEl = readEbmlElement(channel, pos, end) ?: break
            if (fileEl.id == MKV_ATTACHED_FILE_ID && fileEl.elementEnd > pos) {
                var subPos = fileEl.dataStart
                var fileName = ""
                var mimeType = ""
                var fileData: ByteArray? = null
                var subHops = 0
                while (subPos < fileEl.elementEnd && subHops < 24) {
                    subHops++
                    val sub = readEbmlElement(channel, subPos, fileEl.elementEnd) ?: break
                    when (sub.id) {
                        MKV_FILE_NAME_ID -> if (sub.dataSize in 1L..512L) {
                            readBytes(channel, sub.dataStart, sub.dataSize.toInt())?.let {
                                fileName = String(it, StandardCharsets.UTF_8).trim('\u0000', ' ')
                            }
                        }
                        MKV_FILE_MEDIA_TYPE_ID -> if (sub.dataSize in 1L..128L) {
                            readBytes(channel, sub.dataStart, sub.dataSize.toInt())?.let {
                                mimeType = String(it, StandardCharsets.UTF_8).trim('\u0000', ' ')
                            }
                        }
                        MKV_FILE_DATA_ID -> if (sub.dataSize in 16L..MAX_ARTWORK_BYTES.toLong()) {
                            fileData = readBytes(channel, sub.dataStart, sub.dataSize.toInt())
                        }
                    }
                    if (sub.elementEnd <= subPos) break
                    subPos = sub.elementEnd
                }

                val data = fileData
                if (data != null && looksLikeImageAttachment(fileName, mimeType) && isDecodableImage(data)) {
                    val lowerName = fileName.lowercase()
                    val score = when {
                        lowerName.startsWith("cover.") || lowerName == "cover" -> 200
                        lowerName.contains("cover_land") -> 180
                        lowerName.contains("cover") -> 160
                        lowerName.contains("poster") || lowerName.contains("front") -> 140
                        lowerName.contains("thumb") -> 120
                        mimeType.startsWith("image/", ignoreCase = true) -> 80
                        else -> 40
                    }
                    candidates += MkvAttachmentCandidate(score = score, bytes = data)
                }
            }
            if (fileEl.elementEnd <= pos) break
            pos = fileEl.elementEnd
        }
        return candidates.maxByOrNull { it.score }?.bytes
    }

    private fun looksLikeImageAttachment(fileName: String, mimeType: String): Boolean {
        if (mimeType.startsWith("image/", ignoreCase = true)) return true
        if (mimeType.isNotBlank() && !mimeType.contains("octet-stream", ignoreCase = true)) {
            return false
        }
        val lower = fileName.lowercase()
        return lower.endsWith(".jpg") ||
            lower.endsWith(".jpeg") ||
            lower.endsWith(".png") ||
            lower.endsWith(".webp") ||
            lower.endsWith(".bmp")
    }

    private fun isDecodableImage(bytes: ByteArray): Boolean {
        if (bytes.size < 16) return false
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }
        return opts.outWidth > 0 && opts.outHeight > 0
    }

    private fun readBytes(channel: FileChannel, position: Long, length: Int): ByteArray? {
        if (length <= 0 || position < 0L) return null
        return runCatching {
            val buf = ByteBuffer.allocate(length)
            var offset = position
            while (buf.hasRemaining()) {
                val read = channel.read(buf, offset)
                if (read <= 0) break
                offset += read
            }
            if (buf.position() == length) buf.array() else null
        }.getOrNull()
    }
}
