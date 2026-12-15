package dev.sagor.mika.util

import java.io.ByteArrayOutputStream

/**
 * Formats and decodes media file paths / URIs for human-readable UI display.
 * Safely decodes percent-encoded sequences (%3A, %2F, %20, etc.) without mangling
 * literal '+' characters or throwing on stray '%' sequences, and translates common
 * Android SAF / file:// URIs into clean storage paths.
 */
object MediaPathFormatter {

    fun decodePercentEncoding(input: String, maxPasses: Int = 3): String {
        if (input.isEmpty() || '%' !in input) return input
        var current = input
        repeat(maxPasses) {
            val next = decodeSinglePass(current)
            if (next == current) return current
            current = next
            if ('%' !in current) return current
        }
        return current
    }

    private fun decodeSinglePass(input: String): String {
        val len = input.length
        val out = StringBuilder(len)
        val byteBuffer = ByteArrayOutputStream()
        var i = 0
        while (i < len) {
            val ch = input[i]
            if (ch == '%' && i + 2 < len) {
                val hi = Character.digit(input[i + 1], 16)
                val lo = Character.digit(input[i + 2], 16)
                if (hi >= 0 && lo >= 0) {
                    byteBuffer.write((hi shl 4) or lo)
                    i += 3
                    continue
                }
            }
            if (byteBuffer.size() > 0) {
                out.append(byteBuffer.toString(Charsets.UTF_8.name()))
                byteBuffer.reset()
            }
            out.append(ch)
            i++
        }
        if (byteBuffer.size() > 0) {
            out.append(byteBuffer.toString(Charsets.UTF_8.name()))
        }
        return out.toString()
    }

    fun decodeMediaPath(
        rawPath: String?,
        folderName: String? = null,
        fileNameFallback: String? = null
    ): String {
        val trimmed = rawPath?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            val folder = decodePercentEncoding(folderName?.trim().orEmpty())
            val title = decodePercentEncoding(fileNameFallback?.trim().orEmpty())
            return when {
                folder.isNotEmpty() && title.isNotEmpty() -> "$folder/$title"
                title.isNotEmpty() -> title
                else -> folder
            }
        }

        val decoded = decodePercentEncoding(trimmed)

        if (decoded.startsWith("file://", ignoreCase = true)) {
            return decoded.removePrefix("file://").ifBlank { decoded }
        }

        if (decoded.startsWith("content://", ignoreCase = true)) {
            val rawMarker = "/document/raw:"
            val rawIdx = decoded.indexOf(rawMarker)
            if (rawIdx >= 0) {
                val extracted = decoded.substring(rawIdx + rawMarker.length)
                if (extracted.isNotBlank()) return extracted
            }

            val docMarker = "/document/"
            val docIdx = decoded.indexOf(docMarker)
            if (docIdx >= 0) {
                val docId = decoded.substring(docIdx + docMarker.length)
                return mapStorageVolumeDocId(docId)
            }

            val treeMarker = "/tree/"
            val treeIdx = decoded.indexOf(treeMarker)
            if (treeIdx >= 0) {
                val treeId = decoded.substring(treeIdx + treeMarker.length)
                return mapStorageVolumeDocId(treeId)
            }
        }

        return mapStorageVolumeDocId(decoded)
    }

    private fun mapStorageVolumeDocId(value: String): String {
        val clean = value.trim()
        return when {
            clean.startsWith("primary:", ignoreCase = true) -> {
                val rel = clean.substringAfter(':').trimStart('/')
                if (rel.isEmpty()) "/storage/emulated/0" else "/storage/emulated/0/$rel"
            }
            clean.startsWith("home:", ignoreCase = true) -> {
                val rel = clean.substringAfter(':').trimStart('/')
                if (rel.isEmpty()) "/storage/emulated/0/Documents" else "/storage/emulated/0/Documents/$rel"
            }
            !clean.startsWith("content://", ignoreCase = true) &&
                !clean.startsWith("/") &&
                Regex("^[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}:.*").matches(clean) -> {
                val vol = clean.substringBefore(':')
                val rel = clean.substringAfter(':').trimStart('/')
                if (rel.isEmpty()) "/storage/$vol" else "/storage/$vol/$rel"
            }
            else -> clean
        }
    }

    fun formatFolderDisplay(rawFolder: String?, decodedPath: String): String {
        val folder = decodePercentEncoding(rawFolder?.trim().orEmpty())
        if (folder.isNotBlank()) return folder
        if (decodedPath.startsWith("/")) {
            val parent = decodedPath.substringBeforeLast('/', "")
            val leaf = parent.substringAfterLast('/', "")
            if (leaf.isNotBlank()) return leaf
        }
        return ""
    }
}
