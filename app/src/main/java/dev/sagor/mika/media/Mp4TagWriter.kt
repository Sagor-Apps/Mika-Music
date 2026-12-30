package dev.sagor.mika.media

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin streaming MP4 / M4A / M4V / MOV tag & cover writer.
 * Supports:
 * - `moov` at end of file (streams untouched prefix directly, appends updated `moov`)
 * - `moov` before `mdat` (absorbs delta via adjacent `free`/`skip` atom when possible,
 *   otherwise patches `stco`/`co64` chunk offsets inside `moov`)
 * - Rejects fragmented MP4 (`moof` present)
 * - Preserves all non-updated atoms (`©lyr`, `aART`, `cpil`, `trak`, etc.)
 */
object Mp4TagWriter {

    private data class AtomInfo(
        val type: String,
        val start: Long,
        val dataStart: Long,
        val end: Long,
        val isExtended: Boolean
    ) {
        val totalSize: Long get() = end - start
    }

    fun writeTags(
        srcFile: File,
        destFile: File,
        request: AudioTagWriter.TagWriteRequest,
        safeInPlaceOnly: Boolean = false
    ): Boolean {
        if (!srcFile.isFile || srcFile.length() < 16L) return false
        return FileInputStream(srcFile).use { fis ->
            val channel = fis.channel
            writeTagsFromChannel(channel, destFile, request, safeInPlaceOnly)
        }
    }

    fun writeTagsFromChannel(
        channel: FileChannel,
        destFile: File,
        request: AudioTagWriter.TagWriteRequest,
        safeInPlaceOnly: Boolean = false
    ): Boolean {
        val fileSize = channel.size()
        val topAtoms = listChildAtoms(channel, 0L, fileSize) ?: return false
        if (topAtoms.any { it.type == "moof" }) return false

        val moov = topAtoms.firstOrNull { it.type == "moov" } ?: return false
        if (moov.totalSize > 32L * 1024L * 1024L) return false

        val moovIndex = topAtoms.indexOf(moov)
        val hasMdatAfterMoov = topAtoms.drop(moovIndex + 1).any { it.type == "mdat" }
        val moovBytes = readRange(channel, moov.start, moov.totalSize.toInt()) ?: return false

        val updatedMoovRaw = rebuildMoov(moovBytes, request) ?: return false
        val sizeDelta = updatedMoovRaw.size.toLong() - moov.totalSize

        if (!hasMdatAfterMoov) {
            if (safeInPlaceOnly && sizeDelta > 0L) return false
            return writeStreamingFile(channel, destFile) { out ->
                copyRange(channel, 0L, moov.start, out)
                out.write(updatedMoovRaw)
                if (moov.end < fileSize) {
                    copyRange(channel, moov.end, fileSize - moov.end, out)
                }
            }
        }

        // Case: `moov` appears before `mdat`
        val nextAtom = topAtoms.getOrNull(moovIndex + 1)
        val canAbsorbInFree = nextAtom != null && (nextAtom.type == "free" || nextAtom.type == "skip") &&
            (sizeDelta <= 0L || nextAtom.totalSize - 8L >= sizeDelta)

        if (canAbsorbInFree) {
            val newFreeTotal = nextAtom.totalSize - sizeDelta
            if (newFreeTotal == 0L || newFreeTotal >= 8L) {
                return writeStreamingFile(channel, destFile) { out ->
                    copyRange(channel, 0L, moov.start, out)
                    out.write(updatedMoovRaw)
                    if (newFreeTotal >= 8L) {
                        out.write(buildFreeAtom(newFreeTotal.toInt()))
                    }
                    if (nextAtom.end < fileSize) {
                        copyRange(channel, nextAtom.end, fileSize - nextAtom.end, out)
                    }
                }
            }
        }

        if (sizeDelta == 0L) {
            return writeStreamingFile(channel, destFile) { out ->
                copyRange(channel, 0L, moov.start, out)
                out.write(updatedMoovRaw)
                if (moov.end < fileSize) {
                    copyRange(channel, moov.end, fileSize - moov.end, out)
                }
            }
        }

        // Cannot fit in-place; if safeInPlaceOnly requested (e.g. videos), refuse offset shift
        if (safeInPlaceOnly) return false

        val patchedMoov = patchChunkOffsets(updatedMoovRaw, moov.end, sizeDelta) ?: return false
        return writeStreamingFile(channel, destFile) { out ->
            copyRange(channel, 0L, moov.start, out)
            out.write(patchedMoov)
            if (moov.end < fileSize) {
                copyRange(channel, moov.end, fileSize - moov.end, out)
            }
        }
    }

    // -------------------------------------------------------------------------
    // `moov` rebuild (preserving all untouched atoms)
    // -------------------------------------------------------------------------

    private fun rebuildMoov(moovBytes: ByteArray, request: AudioTagWriter.TagWriteRequest): ByteArray? {
        val (hdrSize, _) = parseAtomHeaderInBytes(moovBytes, 0, moovBytes.size) ?: return null
        val children = listAtomsInBytes(moovBytes, hdrSize, moovBytes.size) ?: return null

        val out = ByteArrayOutputStream(moovBytes.size + 4096)
        var udtaWritten = false
        for (child in children) {
            if (child.type == "udta") {
                val udtaBytes = moovBytes.copyOfRange(child.start.toInt(), child.end.toInt())
                val newUdta = rebuildUdta(udtaBytes, request) ?: return null
                out.write(newUdta)
                udtaWritten = true
            } else {
                out.write(moovBytes, child.start.toInt(), child.totalSize.toInt())
            }
        }
        if (!udtaWritten) {
            val newIlst = rebuildIlst(null, request)
            val newMeta = wrapMeta(emptyList(), newIlst)
            val newUdta = wrapAtom("udta", newMeta)
            out.write(newUdta)
        }
        return wrapAtom("moov", out.toByteArray())
    }

    private fun rebuildUdta(udtaBytes: ByteArray, request: AudioTagWriter.TagWriteRequest): ByteArray? {
        val (hdrSize, _) = parseAtomHeaderInBytes(udtaBytes, 0, udtaBytes.size) ?: return null
        val children = listAtomsInBytes(udtaBytes, hdrSize, udtaBytes.size) ?: return null

        val out = ByteArrayOutputStream(udtaBytes.size + 4096)
        var metaWritten = false
        for (child in children) {
            if (child.type == "meta") {
                val metaBytes = udtaBytes.copyOfRange(child.start.toInt(), child.end.toInt())
                val newMeta = rebuildMeta(metaBytes, request) ?: return null
                out.write(newMeta)
                metaWritten = true
            } else {
                out.write(udtaBytes, child.start.toInt(), child.totalSize.toInt())
            }
        }
        if (!metaWritten) {
            val newIlst = rebuildIlst(null, request)
            out.write(wrapMeta(emptyList(), newIlst))
        }
        return wrapAtom("udta", out.toByteArray())
    }

    private fun rebuildMeta(metaBytes: ByteArray, request: AudioTagWriter.TagWriteRequest): ByteArray? {
        val (hdrSize, _) = parseAtomHeaderInBytes(metaBytes, 0, metaBytes.size) ?: return null
        val fullBoxStart = (hdrSize + 4).coerceAtMost(metaBytes.size)
        val children = listAtomsInBytes(metaBytes, fullBoxStart, metaBytes.size) ?: return null

        val kept = mutableListOf<ByteArray>()
        var ilstBytes: ByteArray? = null
        var hasHdlr = false
        for (child in children) {
            when (child.type) {
                "ilst" -> ilstBytes = metaBytes.copyOfRange(child.start.toInt(), child.end.toInt())
                "hdlr" -> {
                    hasHdlr = true
                    kept += metaBytes.copyOfRange(child.start.toInt(), child.end.toInt())
                }
                else -> kept += metaBytes.copyOfRange(child.start.toInt(), child.end.toInt())
            }
        }
        if (!hasHdlr) {
            kept.add(0, buildMdirHdlrAtom())
        }
        val newIlst = rebuildIlst(ilstBytes, request)
        return wrapMeta(kept, newIlst)
    }

    private fun rebuildIlst(ilstBytes: ByteArray?, request: AudioTagWriter.TagWriteRequest): ByteArray {
        val replaceTypes = mutableSetOf<String>()
        if (request.title != null) replaceTypes += "\u00A9nam"
        if (request.artist != null) replaceTypes += "\u00A9ART"
        if (request.album != null) replaceTypes += "\u00A9alb"
        if (request.genre != null) replaceTypes += "\u00A9gen"
        if (request.year != null) replaceTypes += "\u00A9day"
        if (request.trackNumber != null) replaceTypes += "trkn"
        if (request.albumArtist != null) replaceTypes += "aART"
        if (request.composer != null) replaceTypes += "\u00A9wrt"
        if (request.discNumber != null) replaceTypes += "disk"
        if (request.comment != null) replaceTypes += "\u00A9cmt"
        if (request.bpm != null) replaceTypes += "tmpo"
        if (request.copyright != null) replaceTypes += "cprt"
        if (request.removeArtwork || request.artworkJpegBytes != null) replaceTypes += "covr"

        val out = ByteArrayOutputStream()
        if (ilstBytes != null) {
            val (hdrSize, _) = parseAtomHeaderInBytes(ilstBytes, 0, ilstBytes.size) ?: (8 to ilstBytes.size)
            val children = listAtomsInBytes(ilstBytes, hdrSize, ilstBytes.size).orEmpty()
            for (child in children) {
                if (child.type !in replaceTypes) {
                    out.write(ilstBytes, child.start.toInt(), child.totalSize.toInt())
                }
            }
        }

        request.title?.takeIf { it.isNotBlank() }?.let { out.write(buildTextIlstItem("\u00A9nam", it)) }
        request.artist?.takeIf { it.isNotBlank() }?.let { out.write(buildTextIlstItem("\u00A9ART", it)) }
        request.album?.takeIf { it.isNotBlank() }?.let { out.write(buildTextIlstItem("\u00A9alb", it)) }
        request.genre?.takeIf { it.isNotBlank() }?.let { out.write(buildTextIlstItem("\u00A9gen", it)) }
        request.year?.takeIf { it > 0 }?.let { out.write(buildTextIlstItem("\u00A9day", it.toString())) }
        request.trackNumber?.takeIf { it > 0 }?.let { out.write(buildTrknAtom(it, 0)) }
        request.albumArtist?.takeIf { it.isNotBlank() }?.let { out.write(buildTextIlstItem("aART", it)) }
        request.composer?.takeIf { it.isNotBlank() }?.let { out.write(buildTextIlstItem("\u00A9wrt", it)) }
        request.discNumber?.takeIf { it > 0 }?.let { out.write(buildDiskAtom(it, 0)) }
        request.comment?.takeIf { it.isNotBlank() }?.let { out.write(buildTextIlstItem("\u00A9cmt", it)) }
        request.bpm?.takeIf { it > 0 }?.let { out.write(buildTmpoAtom(it)) }
        request.copyright?.takeIf { it.isNotBlank() }?.let { out.write(buildTextIlstItem("cprt", it)) }
        request.artworkJpegBytes?.takeIf { it.isNotEmpty() }?.let { jpeg ->
            out.write(buildCovrAtom(jpeg))
        }

        return wrapAtom("ilst", out.toByteArray())
    }

    private fun buildDiskAtom(discNumber: Int, totalDiscs: Int): ByteArray {
        val dataPayload = ByteArrayOutputStream()
        dataPayload.write(encodeBeInt(0))
        dataPayload.write(ByteArray(4))
        dataPayload.write(byteArrayOf(0, 0))
        dataPayload.write(byteArrayOf(((discNumber ushr 8) and 0xFF).toByte(), (discNumber and 0xFF).toByte()))
        dataPayload.write(byteArrayOf(((totalDiscs ushr 8) and 0xFF).toByte(), (totalDiscs and 0xFF).toByte()))
        return wrapAtom("disk", wrapAtom("data", dataPayload.toByteArray()))
    }

    private fun buildTmpoAtom(bpm: Int): ByteArray {
        val safeBpm = bpm.coerceIn(0, 65535)
        val dataPayload = ByteArrayOutputStream()
        dataPayload.write(encodeBeInt(21)) // signed integer BE
        dataPayload.write(ByteArray(4))
        dataPayload.write(byteArrayOf(((safeBpm ushr 8) and 0xFF).toByte(), (safeBpm and 0xFF).toByte()))
        return wrapAtom("tmpo", wrapAtom("data", dataPayload.toByteArray()))
    }

    private fun wrapMeta(otherChildren: List<ByteArray>, ilstAtom: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(ByteArray(4)) // version=0, flags=0
        otherChildren.forEach { out.write(it) }
        out.write(ilstAtom)
        return wrapAtom("meta", out.toByteArray())
    }

    private fun buildMdirHdlrAtom(): ByteArray {
        val payload = ByteArrayOutputStream()
        payload.write(ByteArray(4)) // version + flags
        payload.write(ByteArray(4)) // pre_defined
        payload.write("mdir".toByteArray(StandardCharsets.ISO_8859_1))
        payload.write("appl".toByteArray(StandardCharsets.ISO_8859_1))
        payload.write(ByteArray(8)) // reserved
        payload.write(0) // empty name
        return wrapAtom("hdlr", payload.toByteArray())
    }

    private fun buildTextIlstItem(type: String, text: String): ByteArray {
        val dataPayload = ByteArrayOutputStream()
        dataPayload.write(encodeBeInt(1)) // UTF-8
        dataPayload.write(ByteArray(4)) // locale
        dataPayload.write(text.toByteArray(StandardCharsets.UTF_8))
        return wrapAtom(type, wrapAtom("data", dataPayload.toByteArray()))
    }

    private fun buildTrknAtom(trackNumber: Int, totalTracks: Int): ByteArray {
        val dataPayload = ByteArrayOutputStream()
        dataPayload.write(encodeBeInt(0)) // implicit
        dataPayload.write(ByteArray(4)) // locale
        dataPayload.write(ByteArray(2)) // padding
        dataPayload.write((trackNumber shr 8) and 0xFF)
        dataPayload.write(trackNumber and 0xFF)
        dataPayload.write((totalTracks shr 8) and 0xFF)
        dataPayload.write(totalTracks and 0xFF)
        dataPayload.write(ByteArray(2)) // padding
        return wrapAtom("trkn", wrapAtom("data", dataPayload.toByteArray()))
    }

    private fun buildCovrAtom(jpegBytes: ByteArray): ByteArray {
        val dataPayload = ByteArrayOutputStream(jpegBytes.size + 8)
        dataPayload.write(encodeBeInt(13)) // JPEG
        dataPayload.write(ByteArray(4)) // locale
        dataPayload.write(jpegBytes)
        return wrapAtom("covr", wrapAtom("data", dataPayload.toByteArray()))
    }

    private fun buildFreeAtom(totalSize: Int): ByteArray {
        val safeSize = totalSize.coerceAtLeast(8)
        val arr = ByteArray(safeSize)
        val sizeBytes = encodeBeInt(safeSize)
        System.arraycopy(sizeBytes, 0, arr, 0, 4)
        arr[4] = 'f'.code.toByte()
        arr[5] = 'r'.code.toByte()
        arr[6] = 'e'.code.toByte()
        arr[7] = 'e'.code.toByte()
        return arr
    }

    // -------------------------------------------------------------------------
    // `stco` / `co64` offset patching when `moov` grows/shrinks before `mdat`
    // -------------------------------------------------------------------------

    private val CONTAINER_TYPES = setOf("moov", "trak", "mdia", "minf", "stbl", "dinf", "edts", "udta")

    private fun patchChunkOffsets(moovBytes: ByteArray, oldMoovEnd: Long, delta: Long): ByteArray? {
        val copy = moovBytes.copyOf()
        val (hdrSize, _) = parseAtomHeaderInBytes(copy, 0, copy.size) ?: return null
        val ok = patchContainerRecursive(copy, hdrSize, copy.size, oldMoovEnd, delta)
        return if (ok) copy else null
    }

    private fun patchContainerRecursive(
        data: ByteArray,
        start: Int,
        end: Int,
        oldMoovEnd: Long,
        delta: Long
    ): Boolean {
        val atoms = listAtomsInBytes(data, start, end) ?: return false
        for (atom in atoms) {
            val s = atom.start.toInt()
            val d = atom.dataStart.toInt()
            val e = atom.end.toInt()
            when (atom.type) {
                "stco" -> {
                    if (d + 8 > e) return false
                    val entryCount = readBeInt(data, d + 4)
                    if (entryCount < 0 || d + 8L + entryCount * 4L > e) return false
                    for (i in 0 until entryCount) {
                        val offPos = d + 8 + i * 4
                        val oldOffset = readBeInt(data, offPos).toLong() and 0xFFFFFFFFL
                        if (oldOffset >= oldMoovEnd) {
                            val newOffset = oldOffset + delta
                            if (newOffset < 0L || newOffset > 0xFFFFFFFFL) return false
                            writeBeInt(data, offPos, newOffset.toInt())
                        }
                    }
                }
                "co64" -> {
                    if (d + 8 > e) return false
                    val entryCount = readBeInt(data, d + 4)
                    if (entryCount < 0 || d + 8L + entryCount * 8L > e) return false
                    for (i in 0 until entryCount) {
                        val offPos = d + 8 + i * 8
                        val oldOffset = readBeLong(data, offPos)
                        if (oldOffset >= oldMoovEnd) {
                            val newOffset = oldOffset + delta
                            if (newOffset < 0L) return false
                            writeBeLong(data, offPos, newOffset)
                        }
                    }
                }
                in CONTAINER_TYPES -> {
                    if (!patchContainerRecursive(data, d, e, oldMoovEnd, delta)) return false
                }
                "meta" -> {
                    if (s + 12 <= e) {
                        // skip FullBox version/flags (4 bytes)
                        patchContainerRecursive(data, d + 4, e, oldMoovEnd, delta)
                    }
                }
            }
        }
        return true
    }

    // -------------------------------------------------------------------------
    // Streaming I/O and binary helpers
    // -------------------------------------------------------------------------

    private fun writeStreamingFile(
        channel: FileChannel,
        destFile: File,
        writer: (FileOutputStream) -> Unit
    ): Boolean {
        destFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
        return try {
            FileOutputStream(destFile).use { out ->
                writer(out)
                out.flush()
                runCatching { out.fd.sync() }
            }
            destFile.isFile && destFile.length() > 0L
        } catch (_: Throwable) {
            runCatching { destFile.delete() }
            false
        }
    }

    private fun listChildAtoms(channel: FileChannel, start: Long, end: Long): List<AtomInfo>? {
        val list = mutableListOf<AtomInfo>()
        var pos = start
        var hops = 0
        while (pos + 8L <= end && hops++ < 512) {
            val hdr = readRange(channel, pos, 8) ?: return null
            val size32 = readBeInt(hdr, 0).toLong() and 0xFFFFFFFFL
            val type = String(hdr, 4, 4, StandardCharsets.ISO_8859_1)
            val isExt: Boolean
            val headerLen: Long
            val totalSize: Long
            when (size32) {
                1L -> {
                    val ext = readRange(channel, pos + 8L, 8) ?: return null
                    isExt = true
                    headerLen = 16L
                    totalSize = readBeLong(ext, 0)
                }
                0L -> {
                    isExt = false
                    headerLen = 8L
                    totalSize = end - pos
                }
                else -> {
                    isExt = false
                    headerLen = 8L
                    totalSize = size32
                }
            }
            if (totalSize < headerLen || pos + totalSize > end) return null
            list += AtomInfo(type, pos, pos + headerLen, pos + totalSize, isExt)
            pos += totalSize
        }
        return list
    }

    private fun listAtomsInBytes(data: ByteArray, start: Int, end: Int): List<AtomInfo>? {
        val list = mutableListOf<AtomInfo>()
        var pos = start
        var hops = 0
        while (pos + 8 <= end && hops++ < 512) {
            val (hdrSize, totalSize) = parseAtomHeaderInBytes(data, pos, end) ?: return null
            val type = String(data, pos + 4, 4, StandardCharsets.ISO_8859_1)
            list += AtomInfo(
                type = type,
                start = pos.toLong(),
                dataStart = (pos + hdrSize).toLong(),
                end = (pos + totalSize).toLong(),
                isExtended = hdrSize == 16
            )
            pos += totalSize
        }
        return list
    }

    private fun parseAtomHeaderInBytes(data: ByteArray, pos: Int, end: Int): Pair<Int, Int>? {
        if (pos + 8 > end) return null
        val size32 = readBeInt(data, pos).toLong() and 0xFFFFFFFFL
        val hdrSize: Int
        val totalSize: Long
        when (size32) {
            1L -> {
                if (pos + 16 > end) return null
                hdrSize = 16
                totalSize = readBeLong(data, pos + 8)
            }
            0L -> {
                hdrSize = 8
                totalSize = (end - pos).toLong()
            }
            else -> {
                hdrSize = 8
                totalSize = size32
            }
        }
        if (totalSize < hdrSize || pos + totalSize > end) return null
        return hdrSize to totalSize.toInt()
    }

    private fun wrapAtom(type: String, payload: ByteArray): ByteArray {
        val out = ByteArray(8 + payload.size)
        writeBeInt(out, 0, out.size)
        val typeBytes = type.toByteArray(StandardCharsets.ISO_8859_1)
        System.arraycopy(typeBytes, 0, out, 4, 4)
        System.arraycopy(payload, 0, out, 8, payload.size)
        return out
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

    private fun encodeBeInt(v: Int): ByteArray = byteArrayOf(
        ((v ushr 24) and 0xFF).toByte(),
        ((v ushr 16) and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
        (v and 0xFF).toByte()
    )

    private fun writeBeInt(dst: ByteArray, off: Int, v: Int) {
        dst[off] = ((v ushr 24) and 0xFF).toByte()
        dst[off + 1] = ((v ushr 16) and 0xFF).toByte()
        dst[off + 2] = ((v ushr 8) and 0xFF).toByte()
        dst[off + 3] = (v and 0xFF).toByte()
    }

    private fun writeBeLong(dst: ByteArray, off: Int, v: Long) {
        dst[off] = ((v ushr 56) and 0xFF).toByte()
        dst[off + 1] = ((v ushr 48) and 0xFF).toByte()
        dst[off + 2] = ((v ushr 40) and 0xFF).toByte()
        dst[off + 3] = ((v ushr 32) and 0xFF).toByte()
        dst[off + 4] = ((v ushr 24) and 0xFF).toByte()
        dst[off + 5] = ((v ushr 16) and 0xFF).toByte()
        dst[off + 6] = ((v ushr 8) and 0xFF).toByte()
        dst[off + 7] = (v and 0xFF).toByte()
    }

    private fun readBeInt(src: ByteArray, off: Int): Int =
        ((src[off].toInt() and 0xFF) shl 24) or
            ((src[off + 1].toInt() and 0xFF) shl 16) or
            ((src[off + 2].toInt() and 0xFF) shl 8) or
            (src[off + 3].toInt() and 0xFF)

    private fun readBeLong(src: ByteArray, off: Int): Long =
        ((src[off].toLong() and 0xFFL) shl 56) or
            ((src[off + 1].toLong() and 0xFFL) shl 48) or
            ((src[off + 2].toLong() and 0xFFL) shl 40) or
            ((src[off + 3].toLong() and 0xFFL) shl 32) or
            ((src[off + 4].toLong() and 0xFFL) shl 24) or
            ((src[off + 5].toLong() and 0xFFL) shl 16) or
            ((src[off + 6].toLong() and 0xFFL) shl 8) or
            (src[off + 7].toLong() and 0xFFL)
}
