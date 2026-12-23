package dev.sagor.mika.media

import android.content.Context
import android.net.Uri
import android.util.LruCache
import dev.sagor.mika.cache.CacheStorage
import dev.sagor.mika.cache.MikaPersistentCache
import dev.sagor.mika.cache.MikaPersistentCache.CacheCategory
import dev.sagor.mika.model.LyricLine
import dev.sagor.mika.model.LyricWord
import dev.sagor.mika.model.LyricsData
import dev.sagor.mika.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Locale

object LyricsParser {

    private val lrcLineRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?](.*)""")
    private val lineTimestampTagRegex = Regex("""\[\d{1,3}:\d{2}(?:[.:]\d{1,3})?]""")
    private val enhancedWordTagRegex = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
    private val lyricsTagKeys = setOf(
        "LYRICS",
        "UNSYNCEDLYRICS",
        "UNSYNCED LYRICS",
        "SYNCEDLYRICS",
        "SYNCED LYRICS",
        "LYRIC"
    )

    private const val CACHE_KEY_PREFIX = "lyr_v3_"

    private data class CachedLyricsResult(val data: LyricsData?)
    private val lyricsMemoryCache = LruCache<String, CachedLyricsResult>(64)

    fun resolveCustomLyricsFile(context: Context, songId: Long): File {
        return File(CacheStorage.customLyricsDir(context), "$songId.lrc")
    }

    private fun resolveExistingCustomLyricsFile(context: Context, songId: Long): File? {
        val unified = resolveCustomLyricsFile(context, songId)
        if (unified.exists() && unified.canRead()) return unified
        val appContext = context.applicationContext ?: context
        listOf("custom_lyrics", "lyrics").forEach { legacyDir ->
            val candidate = File(File(appContext.filesDir, legacyDir), "$songId.lrc")
            if (candidate.exists() && candidate.canRead()) return candidate
        }
        return null
    }

    fun hasSidecarLrc(filePath: String): Boolean {
        if (filePath.isBlank()) return false
        return resolveLrcFile(filePath)?.exists() == true
    }

    fun resolveLrcFile(audioFilePath: String): File? {
        if (audioFilePath.isBlank()) return null
        val audioFile = File(audioFilePath)
        val baseName = audioFile.nameWithoutExtension
        val parent = audioFile.parentFile ?: return null
        val candidateDirs = listOfNotNull(
            parent,
            File(parent, "Lyrics").takeIf { it.isDirectory },
            File(parent, "lyrics").takeIf { it.isDirectory }
        )
        for (dir in candidateDirs) {
            for (ext in listOf("lrc", "LRC", "txt", "TXT")) {
                val exact = File(dir, "$baseName.$ext")
                if (exact.exists() && exact.canRead()) return exact
            }
            val matched = dir.listFiles()?.firstOrNull { file ->
                file.isFile &&
                    file.canRead() &&
                    (file.extension.equals("lrc", ignoreCase = true) ||
                        file.extension.equals("txt", ignoreCase = true)) &&
                    file.nameWithoutExtension.equals(baseName, ignoreCase = true)
            }
            if (matched != null) return matched
        }
        return null
    }

    private fun readSafSiblingLrc(context: Context, song: Song): String? {
        val songUri = runCatching { Uri.parse(song.contentUri) }.getOrNull() ?: return null
        val docId = runCatching {
            if (android.provider.DocumentsContract.isDocumentUri(context, songUri)) {
                android.provider.DocumentsContract.getDocumentId(songUri)
            } else null
        }.getOrNull() ?: return null
        if (!song.contentUri.contains("/tree/")) return null
        val treePart = song.contentUri.substringBefore("/document/")
        val treeUri = runCatching { Uri.parse(treePart) }.getOrNull() ?: return null
        val parentDocId = docId.substringBeforeLast('/', "")
        val baseName = song.title.trim()
        val fileBase = song.filePath.substringAfterLast('/').substringBeforeLast('.').ifBlank { baseName }
        val childrenUri = runCatching {
            android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                parentDocId.ifBlank { android.provider.DocumentsContract.getTreeDocumentId(treeUri) }
            )
        }.getOrNull() ?: return null

        return runCatching {
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (idCol < 0 || nameCol < 0) continue
                    val name = cursor.getString(nameCol) ?: continue
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                    val stem = name.substringBeforeLast('.')
                    if (ext in setOf("lrc", "txt") &&
                        (stem.equals(fileBase, ignoreCase = true) || stem.equals(baseName, ignoreCase = true))
                    ) {
                        val lrcUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(
                            treeUri,
                            cursor.getString(idCol)
                        )
                        val bytes = context.contentResolver.openInputStream(lrcUri)?.use { it.readBytes() }
                        if (bytes != null && bytes.isNotEmpty()) {
                            return@runCatching decodeSmartTextBytes(bytes)
                        }
                    }
                }
                null
            }
        }.getOrNull()
    }

    private val syncStripedLocks = Array(16) { Any() }

    suspend fun loadLyrics(context: Context, song: Song): LyricsData? = withContext(Dispatchers.IO) {
        val customResult = loadCustomLyrics(context, song)
        if (customResult != null) return@withContext customResult

        val cacheKey = "$CACHE_KEY_PREFIX${song.id}_${song.dateModifiedSec}_${song.tagRevision}"
        lyricsMemoryCache.get(cacheKey)?.let { return@withContext it.data }

        MikaPersistentCache.withKeyLock(CacheCategory.LYRICS, cacheKey) {
            loadLyricsSync(context, song)
        }
    }

    suspend fun loadRawLyricsText(context: Context, song: Song): String = withContext(Dispatchers.IO) {
        val customFile = resolveExistingCustomLyricsFile(context, song.id)
        if (customFile != null) {
            val customContent = runCatching { decodeSmartTextBytes(customFile.readBytes()) }.getOrNull()
            if (!customContent.isNullOrBlank()) return@withContext customContent
        }
        val lrcFile = resolveLrcFile(song.filePath)
        if (lrcFile != null) {
            val sidecar = runCatching { decodeSmartTextBytes(lrcFile.readBytes()) }.getOrNull()
            if (!sidecar.isNullOrBlank()) return@withContext sidecar
        }
        val safLrc = readSafSiblingLrc(context, song)
        if (!safLrc.isNullOrBlank()) return@withContext safLrc
        val embedded = extractEmbeddedLyrics(context, song)
        if (!embedded.isNullOrBlank()) return@withContext embedded
        val parsed = loadLyrics(context, song) ?: return@withContext ""
        parsed.lines.joinToString("\n") { line ->
            if (parsed.isSynced) "${formatLrcTimestamp(line.timestampMs)}${line.text}" else line.text
        }
    }

    private fun loadCustomLyrics(context: Context, song: Song): LyricsData? {
        val customFile = resolveExistingCustomLyricsFile(context, song.id)
        if (customFile != null) {
            val customKey = "custom_${song.id}_${customFile.lastModified()}"
            lyricsMemoryCache.get(customKey)?.let { return it.data }
            val customContent = runCatching { decodeSmartTextBytes(customFile.readBytes()) }.getOrNull()
            if (!customContent.isNullOrBlank()) {
                val parsed = parseRawText(customContent, "Saved Lyrics")
                if (parsed.lines.isNotEmpty()) {
                    lyricsMemoryCache.put(customKey, CachedLyricsResult(parsed))
                    return parsed
                }
            }
        }
        return null
    }

    fun loadLyricsSync(context: Context, song: Song): LyricsData? {
        // 0. Check user-edited or imported custom lyrics stored persistently in filesDir/lyrics
        loadCustomLyrics(context, song)?.let { return it }

        val cacheKey = "$CACHE_KEY_PREFIX${song.id}_${song.dateModifiedSec}_${song.tagRevision}"
        lyricsMemoryCache.get(cacheKey)?.let { return it.data }

        val lock = syncStripedLocks[(cacheKey.hashCode() and 0x7FFFFFFF) % syncStripedLocks.size]
        synchronized(lock) {
            lyricsMemoryCache.get(cacheKey)?.let { return it.data }

            val diskCached = MikaPersistentCache.getBytesSync(context, CacheCategory.LYRICS, cacheKey)
            if (diskCached != null) {
                val decoded = decodeLyricsEnvelope(diskCached)
                if (decoded != null) {
                    lyricsMemoryCache.put(cacheKey, decoded)
                    return decoded.data
                }
            }

            // 1. Check local .lrc / .txt sidecar file (same folder or Lyrics subfolder)
            val lrcFile = resolveLrcFile(song.filePath)
            if (lrcFile != null) {
                val content = runCatching { decodeSmartTextBytes(lrcFile.readBytes()) }.getOrNull()
                if (!content.isNullOrBlank()) {
                    val parsed = parseRawText(content, "Local LRC")
                    if (parsed.lines.isNotEmpty()) {
                        MikaPersistentCache.putBytesSync(context, CacheCategory.LYRICS, cacheKey, encodeLyricsEnvelope(parsed))
                        lyricsMemoryCache.put(cacheKey, CachedLyricsResult(parsed))
                        return parsed
                    }
                }
            }

            // 2. Check SAF document sibling sidecar if track lives inside an SAF tree
            val safLrc = readSafSiblingLrc(context, song)
            if (!safLrc.isNullOrBlank()) {
                val parsed = parseRawText(safLrc, "Local LRC")
                if (parsed.lines.isNotEmpty()) {
                    MikaPersistentCache.putBytesSync(context, CacheCategory.LYRICS, cacheKey, encodeLyricsEnvelope(parsed))
                    lyricsMemoryCache.put(cacheKey, CachedLyricsResult(parsed))
                    return parsed
                }
            }

            // 3. Check embedded tags via File (fast) or ContentResolver URI fallback (Scoped Storage)
            val embedded = extractEmbeddedLyrics(context, song)
            if (!embedded.isNullOrBlank()) {
                val parsed = parseRawText(embedded, "Embedded Tags")
                if (parsed.lines.isNotEmpty()) {
                    MikaPersistentCache.putBytesSync(context, CacheCategory.LYRICS, cacheKey, encodeLyricsEnvelope(parsed))
                    lyricsMemoryCache.put(cacheKey, CachedLyricsResult(parsed))
                    return parsed
                }
            }

            // Cache negative miss for unchanged track revision so repeat plays don't re-parse containers
            MikaPersistentCache.putBytesSync(context, CacheCategory.LYRICS, cacheKey, encodeLyricsEnvelope(null))
            lyricsMemoryCache.put(cacheKey, CachedLyricsResult(null))
            return null
        }
    }

    private fun encodeLyricsEnvelope(data: LyricsData?): ByteArray {
        val baos = ByteArrayOutputStream()
        DataOutputStream(baos).use { dos ->
            if (data == null) {
                dos.writeBoolean(false)
            } else {
                dos.writeBoolean(true)
                dos.writeBoolean(data.isSynced)
                dos.writeUTF(data.sourceLabel)
                dos.writeInt(data.lines.size)
                for (line in data.lines) {
                    dos.writeLong(line.timestampMs)
                    val utf = line.text.toByteArray(StandardCharsets.UTF_8)
                    dos.writeInt(utf.size)
                    dos.write(utf)
                    dos.writeInt(line.words.size)
                    for (word in line.words) {
                        dos.writeLong(word.timestampMs)
                        dos.writeLong(word.endTimestampMs)
                        val wordUtf = word.text.toByteArray(StandardCharsets.UTF_8)
                        dos.writeInt(wordUtf.size)
                        dos.write(wordUtf)
                    }
                }
            }
        }
        return baos.toByteArray()
    }

    private fun decodeLyricsEnvelope(bytes: ByteArray): CachedLyricsResult? {
        return runCatching {
            DataInputStream(ByteArrayInputStream(bytes)).use { dis ->
                val hasData = dis.readBoolean()
                if (!hasData) return@runCatching CachedLyricsResult(null)
                val synced = dis.readBoolean()
                val source = dis.readUTF()
                val count = dis.readInt().coerceIn(0, 20_000)
                val lines = ArrayList<LyricLine>(count)
                repeat(count) {
                    val ts = dis.readLong()
                    val len = dis.readInt()
                    if (len < 0 || len > 65_536) return@runCatching null
                    val buf = ByteArray(len)
                    dis.readFully(buf)
                    val wordCount = dis.readInt().coerceIn(0, 500)
                    val words = if (wordCount > 0) ArrayList<LyricWord>(wordCount) else emptyList()
                    if (wordCount > 0) {
                        val mutableWords = words as ArrayList<LyricWord>
                        repeat(wordCount) {
                            val wStart = dis.readLong()
                            val wEnd = dis.readLong()
                            val wLen = dis.readInt()
                            if (wLen < 0 || wLen > 4_096) return@runCatching null
                            val wBuf = ByteArray(wLen)
                            dis.readFully(wBuf)
                            mutableWords.add(
                                LyricWord(
                                    timestampMs = wStart,
                                    text = String(wBuf, StandardCharsets.UTF_8),
                                    endTimestampMs = wEnd
                                )
                            )
                        }
                    }
                    lines.add(LyricLine(ts, String(buf, StandardCharsets.UTF_8), words))
                }
                CachedLyricsResult(LyricsData(isSynced = synced, lines = lines, sourceLabel = source))
            }
        }.getOrNull()
    }

    private fun evictMemoryLyricsForSong(songId: Long) {
        val prefixes = listOf("custom_${songId}_", "$CACHE_KEY_PREFIX${songId}_", "lyr_${songId}_")
        val keys = lyricsMemoryCache.snapshot().keys
        for (k in keys) {
            if (prefixes.any { k.startsWith(it) }) {
                lyricsMemoryCache.remove(k)
            }
        }
    }

    suspend fun saveCustomLyrics(context: Context, songId: Long, rawText: String): LyricsData? = withContext(Dispatchers.IO) {
        val clean = rawText.trim()
        val target = resolveCustomLyricsFile(context, songId)
        evictMemoryLyricsForSong(songId)
        if (clean.isEmpty()) {
            if (target.exists()) target.delete()
            return@withContext null
        }
        target.writeText(clean, StandardCharsets.UTF_8)
        parseRawText(clean, "Saved Lyrics")
    }

    suspend fun deleteCustomLyrics(context: Context, songId: Long): Boolean = withContext(Dispatchers.IO) {
        evictMemoryLyricsForSong(songId)
        val target = resolveCustomLyricsFile(context, songId)
        var deleted = if (target.exists()) target.delete() else false
        val appContext = context.applicationContext ?: context
        listOf("custom_lyrics", "lyrics").forEach { legacyDir ->
            val legacyFile = File(File(appContext.filesDir, legacyDir), "$songId.lrc")
            if (legacyFile.exists() && legacyFile.delete()) deleted = true
        }
        deleted
    }

    suspend fun loadFromUri(context: Context, uri: Uri): Pair<String, LyricsData>? = withContext(Dispatchers.IO) {
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                if (bytes.isEmpty()) null else decodeSmartTextBytes(bytes)
            }
        }.getOrNull()
        if (text.isNullOrBlank()) null else text to parseRawText(text, "Imported LRC")
    }

    fun parseRawText(raw: String, sourceLabel: String): LyricsData {
        val synced = mutableListOf<LyricLine>()
        val plainLines = raw.replace("\r\n", "\n").replace('\r', '\n').lines()

        for (line in plainLines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val matches = lrcLineRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val rawBody = trimmed.replace(lineTimestampTagRegex, "").trim()
                if (rawBody.isNotEmpty()) {
                    for (m in matches) {
                        val min = m.groupValues[1].toLongOrNull() ?: 0L
                        val sec = m.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = m.groupValues[3]
                        val totalMs = timestampToMs(min, sec, fracStr)
                        val (cleanText, parsedWords) = parseEnhancedWords(rawBody, totalMs)
                        if (cleanText.isNotEmpty()) {
                            synced.add(LyricLine(totalMs, cleanText, parsedWords))
                        }
                    }
                }
            }
        }

        if (synced.isNotEmpty()) {
            val sorted = synced.sortedBy { it.timestampMs }
            val finalized = sorted.mapIndexed { index, line ->
                if (line.words.isEmpty()) {
                    line
                } else {
                    val nextLineStart = sorted.getOrNull(index + 1)?.timestampMs
                        ?: (line.words.last().timestampMs + 2_200L)
                    val closedWords = line.words.mapIndexed { wIdx, w ->
                        val nextW = line.words.getOrNull(wIdx + 1)?.timestampMs
                        val endMs = when {
                            w.endTimestampMs > w.timestampMs -> w.endTimestampMs
                            nextW != null && nextW > w.timestampMs -> nextW
                            nextLineStart > w.timestampMs -> nextLineStart
                            else -> w.timestampMs + 350L
                        }
                        w.copy(endTimestampMs = endMs)
                    }
                    line.copy(words = closedWords)
                }
            }
            return LyricsData(
                isSynced = true,
                lines = finalized,
                sourceLabel = sourceLabel
            )
        }

        val cleanedPlain = plainLines
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { index, text -> LyricLine(index * 1000L, text) }

        return LyricsData(
            isSynced = false,
            lines = cleanedPlain,
            sourceLabel = sourceLabel
        )
    }

    private fun timestampToMs(min: Long, sec: Long, fracStr: String): Long {
        val ms = when (fracStr.length) {
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            3 -> fracStr.toLongOrNull() ?: 0L
            else -> 0L
        }
        return min * 60_000L + sec * 1000L + ms
    }

    private fun parseEnhancedWords(rawBody: String, lineStartMs: Long): Pair<String, List<LyricWord>> {
        val tagMatches = enhancedWordTagRegex.findAll(rawBody).toList()
        if (tagMatches.isEmpty()) {
            return rawBody.trim() to emptyList()
        }
        val words = mutableListOf<LyricWord>()
        val cleanBuilder = StringBuilder()

        val firstStart = tagMatches.first().range.first
        if (firstStart > 0) {
            val leadChunk = rawBody.substring(0, firstStart).trim()
            if (leadChunk.isNotEmpty()) {
                val leadTokens = leadChunk.split(Regex("\\s+")).filter { it.isNotEmpty() }
                val firstTagMs = timestampToMs(
                    tagMatches.first().groupValues[1].toLongOrNull() ?: 0L,
                    tagMatches.first().groupValues[2].toLongOrNull() ?: 0L,
                    tagMatches.first().groupValues[3]
                )
                val span = (firstTagMs - lineStartMs).coerceAtLeast(180L * leadTokens.size)
                val step = span / leadTokens.size.coerceAtLeast(1)
                leadTokens.forEachIndexed { i, tok ->
                    val wStart = lineStartMs + i * step
                    words.add(LyricWord(timestampMs = wStart, text = tok, endTimestampMs = wStart + step))
                    if (cleanBuilder.isNotEmpty()) cleanBuilder.append(' ')
                    cleanBuilder.append(tok)
                }
            }
        }

        for (idx in tagMatches.indices) {
            val m = tagMatches[idx]
            val wordStartMs = timestampToMs(
                m.groupValues[1].toLongOrNull() ?: 0L,
                m.groupValues[2].toLongOrNull() ?: 0L,
                m.groupValues[3]
            )
            val segStart = m.range.last + 1
            val segEnd = tagMatches.getOrNull(idx + 1)?.range?.first ?: rawBody.length
            val segment = rawBody.substring(segStart, segEnd).trim()
            if (segment.isEmpty()) continue
            val nextTagMs = tagMatches.getOrNull(idx + 1)?.let { nm ->
                timestampToMs(
                    nm.groupValues[1].toLongOrNull() ?: 0L,
                    nm.groupValues[2].toLongOrNull() ?: 0L,
                    nm.groupValues[3]
                )
            } ?: 0L
            val tokens = segment.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.size == 1) {
                words.add(
                    LyricWord(
                        timestampMs = wordStartMs,
                        text = tokens[0],
                        endTimestampMs = if (nextTagMs > wordStartMs) nextTagMs else 0L
                    )
                )
                if (cleanBuilder.isNotEmpty()) cleanBuilder.append(' ')
                cleanBuilder.append(tokens[0])
            } else {
                val totalChars = tokens.sumOf { it.length.coerceAtLeast(1) }.coerceAtLeast(1)
                val span = if (nextTagMs > wordStartMs) nextTagMs - wordStartMs else tokens.size * 320L
                var cursor = wordStartMs
                tokens.forEachIndexed { tIdx, tok ->
                    val frac = tok.length.coerceAtLeast(1).toFloat() / totalChars.toFloat()
                    val dur = if (tIdx == tokens.lastIndex) {
                        (wordStartMs + span - cursor).coerceAtLeast(120L)
                    } else {
                        (span * frac).toLong().coerceAtLeast(100L)
                    }
                    words.add(LyricWord(timestampMs = cursor, text = tok, endTimestampMs = cursor + dur))
                    cursor += dur
                    if (cleanBuilder.isNotEmpty()) cleanBuilder.append(' ')
                    cleanBuilder.append(tok)
                }
            }
        }
        return cleanBuilder.toString().trim() to words
    }

    /**
     * Resolves word-level karaoke timings for a lyric line.
     * Uses exact enhanced LRC `<mm:ss.xx>` timestamps when available, or smoothly distributes
     * timing proportionally by character weight across the line window for standard LRC files.
     */
    fun resolveWordTimingsForLine(
        line: LyricLine,
        nextLineTimestampMs: Long?
    ): List<LyricWord> {
        if (line.words.isNotEmpty()) return line.words
        val tokens = line.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        val rawWindow = if (nextLineTimestampMs != null && nextLineTimestampMs > line.timestampMs) {
            (nextLineTimestampMs - line.timestampMs).coerceIn(600L, 12_000L)
        } else {
            (tokens.size * 420L).coerceIn(1_400L, 7_000L)
        }
        val activeWindow = (rawWindow * 0.92f).toLong().coerceAtLeast(450L)
        val weights = tokens.map { token ->
            val base = token.length.coerceAtLeast(1).toFloat()
            val punctBonus = if (token.lastOrNull() in setOf(',', ';', '.', '!', '?')) 1.4f else 0f
            base + punctBonus
        }
        val totalWeight = weights.sum().coerceAtLeast(1f)
        val result = ArrayList<LyricWord>(tokens.size)
        var cursor = line.timestampMs
        tokens.forEachIndexed { idx, token ->
            val dur = if (idx == tokens.lastIndex) {
                (line.timestampMs + activeWindow - cursor).coerceAtLeast(110L)
            } else {
                (activeWindow * (weights[idx] / totalWeight)).toLong().coerceAtLeast(90L)
            }
            val end = cursor + dur
            result.add(LyricWord(timestampMs = cursor, text = token, endTimestampMs = end))
            cursor = end
        }
        return result
    }

    fun formatLrcTimestamp(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val mins = clamped / 60_000L
        val secs = (clamped % 60_000L) / 1000L
        val centis = (clamped % 1000L) / 10L
        return String.format(Locale.US, "[%02d:%02d.%02d]", mins, secs, centis)
    }

    fun shiftLrcTimestamps(rawText: String, deltaMs: Long): String {
        if (deltaMs == 0L) return rawText
        val tagRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
        return rawText.replace("\r\n", "\n").replace('\r', '\n').lines().joinToString("\n") { line ->
            tagRegex.replace(line) { match ->
                val min = match.groupValues[1].toLongOrNull() ?: 0L
                val sec = match.groupValues[2].toLongOrNull() ?: 0L
                val frac = match.groupValues[3]
                val ms = when (frac.length) {
                    1 -> (frac.toLongOrNull() ?: 0L) * 100L
                    2 -> (frac.toLongOrNull() ?: 0L) * 10L
                    3 -> frac.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val shifted = (min * 60_000L + sec * 1000L + ms + deltaMs).coerceAtLeast(0L)
                formatLrcTimestamp(shifted)
            }
        }
    }

    fun stripLrcTimestamps(rawText: String): String {
        val tagRegex = Regex("""\[\d{1,3}:\d{2}(?:[.:]\d{1,3})?]\s*""")
        val wordTagRegex = Regex("""<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>\s*""")
        return rawText.replace("\r\n", "\n").replace('\r', '\n')
            .lines()
            .joinToString("\n") { line ->
                line.replace(tagRegex, "").replace(wordTagRegex, "").trimEnd()
            }
    }

    fun stampLineTimestamp(rawText: String, lineIndex: Int, timestampMs: Long): String {
        val lines = rawText.replace("\r\n", "\n").replace('\r', '\n').lines().toMutableList()
        if (lineIndex !in lines.indices) return rawText
        val tagRegex = Regex("""^\s*(\[\d{1,3}:\d{2}(?:[.:]\d{1,3})?]\s*)+""")
        val stripped = lines[lineIndex].replace(tagRegex, "").trimStart()
        lines[lineIndex] = "${formatLrcTimestamp(timestampMs)}$stripped"
        return lines.joinToString("\n")
    }

    internal fun extractEmbeddedLyricsFromFile(file: File): String? {
        if (!file.exists() || !file.canRead() || file.length() < 16) return null
        return runCatching {
            FileInputStream(file).use { fis ->
                extractEmbeddedLyricsFromStream(BufferedInputStream(fis, 32 * 1024), file.extension.lowercase())
            }
        }.getOrNull()
    }

    private fun extractEmbeddedLyrics(context: Context, song: Song): String? {
        if (song.filePath.isNotBlank()) {
            val file = File(song.filePath)
            if (file.exists() && file.canRead() && file.length() >= 16) {
                extractEmbeddedLyricsFromFile(file)?.let { return it }
            }
        }
        val uri = runCatching { Uri.parse(song.contentUri) }.getOrNull() ?: return null
        val ext = song.filePath.substringAfterLast('.', "").ifBlank {
            mimeToExtension(song.mimeType)
        }.lowercase()
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                extractEmbeddedLyricsFromStream(BufferedInputStream(stream, 32 * 1024), ext)
            }
        }.getOrNull()
    }

    private fun mimeToExtension(mime: String): String = when {
        mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
        mime.contains("flac") -> "flac"
        mime.contains("mp4") || mime.contains("m4a") || mime.contains("aac") -> "m4a"
        mime.contains("ogg") -> "ogg"
        mime.contains("opus") -> "opus"
        else -> ""
    }

    internal fun extractEmbeddedLyricsFromStream(input: BufferedInputStream, hintExt: String): String? {
        input.mark(16)
        val probe = ByteArray(12)
        val n = readUpTo(input, probe)
        input.reset()
        if (n < 4) return null

        val magic3 = String(probe, 0, minOf(3, n), StandardCharsets.US_ASCII)
        val magic4 = String(probe, 0, minOf(4, n), StandardCharsets.US_ASCII)
        val boxType = if (n >= 8) String(probe, 4, 4, StandardCharsets.US_ASCII) else ""

        return when {
            magic3 == "ID3" -> readId3v2Lyrics(input)
            magic4 == "fLaC" -> readFlacLyrics(input)
            magic4 == "OggS" -> readOggVorbisOrOpusLyrics(input)
            boxType == "ftyp" || hintExt in setOf("m4a", "mp4", "m4b", "aac", "alac") -> readMp4Lyrics(input)
            hintExt == "flac" -> readFlacLyrics(input)
            hintExt == "ogg" || hintExt == "opus" -> readOggVorbisOrOpusLyrics(input)
            else -> readId3v2Lyrics(input)
        }
    }

    // -------------------------------------------------------------------------
    // ID3v2 (v2.2 / v2.3 / v2.4) — handles syncsafe & non-syncsafe v2.4 quirks,
    // skips APIC art cleanly, and prefers synced lyrics over plain lyrics
    // -------------------------------------------------------------------------
    private fun readId3v2Lyrics(input: InputStream): String? = runCatching {
        val header = readExact(input, 10) ?: return@runCatching null
        if (header[0] != 'I'.code.toByte() ||
            header[1] != 'D'.code.toByte() ||
            header[2] != '3'.code.toByte()
        ) return@runCatching null

        val majorVersion = header[3].toInt() and 0xFF
        val headerFlags = header[5].toInt() and 0xFF
        val globalUnsync = (headerFlags and 0x80) != 0
        val hasExtendedHeader = (headerFlags and 0x40) != 0

        val tagSize = syncSafeInt(header[6], header[7], header[8], header[9])
        if (tagSize <= 0 || tagSize > 64 * 1024 * 1024) return@runCatching null

        // For v2.4 tags <= 2MB, buffer tag bytes so we can seamlessly retry with big-endian frame sizes
        // if a non-compliant tagger wrote raw big-endian sizes on APIC/USLT inside an ID3v2.4 header.
        if (majorVersion == 4 && tagSize <= 2 * 1024 * 1024) {
            val tagBytes = readExact(input, tagSize) ?: return@runCatching null
            val firstPass = scanId3v2Tag(
                tagStream = ByteArrayInputStream(tagBytes),
                tagSize = tagSize,
                majorVersion = majorVersion,
                globalUnsync = globalUnsync,
                hasExtendedHeader = hasExtendedHeader,
                useSyncSafeV4 = true
            )
            if (!firstPass.isNullOrBlank()) return@runCatching firstPass
            return@runCatching scanId3v2Tag(
                tagStream = ByteArrayInputStream(tagBytes),
                tagSize = tagSize,
                majorVersion = majorVersion,
                globalUnsync = globalUnsync,
                hasExtendedHeader = hasExtendedHeader,
                useSyncSafeV4 = false
            )
        }

        scanId3v2Tag(
            tagStream = input,
            tagSize = tagSize,
            majorVersion = majorVersion,
            globalUnsync = globalUnsync,
            hasExtendedHeader = hasExtendedHeader,
            useSyncSafeV4 = (majorVersion == 4)
        )
    }.getOrNull()

    private fun scanId3v2Tag(
        tagStream: InputStream,
        tagSize: Int,
        majorVersion: Int,
        globalUnsync: Boolean,
        hasExtendedHeader: Boolean,
        useSyncSafeV4: Boolean
    ): String? {
        var remaining = tagSize
        if (hasExtendedHeader && remaining >= 4) {
            val extLenBytes = readExact(tagStream, 4) ?: return null
            remaining -= 4
            val extSize = if (majorVersion >= 4 && useSyncSafeV4) {
                (syncSafeInt(extLenBytes[0], extLenBytes[1], extLenBytes[2], extLenBytes[3]) - 4).coerceAtLeast(0)
            } else {
                bigEndianInt(extLenBytes[0], extLenBytes[1], extLenBytes[2], extLenBytes[3]).coerceAtLeast(0)
            }
            if (extSize > remaining || !skipFully(tagStream, extSize.toLong())) return null
            remaining -= extSize
        }

        val frameHeaderSize = if (majorVersion == 2) 6 else 10
        var bestSyncedUslt: String? = null
        var bestPlainUslt: String? = null
        var bestSylt: String? = null
        var bestTxxx: String? = null

        while (remaining >= frameHeaderSize) {
            val fh = readExact(tagStream, frameHeaderSize) ?: break
            remaining -= frameHeaderSize
            if (fh[0] == 0.toByte()) break

            val frameId: String
            val frameSize: Int
            var frameFlags = 0
            if (majorVersion == 2) {
                if (!isAsciiFrameByte(fh[0]) || !isAsciiFrameByte(fh[1]) || !isAsciiFrameByte(fh[2])) break
                frameId = String(fh, 0, 3, StandardCharsets.US_ASCII)
                frameSize = ((fh[3].toInt() and 0xFF) shl 16) or
                    ((fh[4].toInt() and 0xFF) shl 8) or
                    (fh[5].toInt() and 0xFF)
            } else {
                if (!isAsciiFrameByte(fh[0]) || !isAsciiFrameByte(fh[1]) ||
                    !isAsciiFrameByte(fh[2]) || !isAsciiFrameByte(fh[3])
                ) break
                frameId = String(fh, 0, 4, StandardCharsets.US_ASCII)
                val syncVal = syncSafeInt(fh[4], fh[5], fh[6], fh[7])
                val bigVal = bigEndianInt(fh[4], fh[5], fh[6], fh[7])
                frameSize = when {
                    majorVersion != 4 -> bigVal
                    useSyncSafeV4 -> syncVal
                    else -> bigVal
                }
                frameFlags = ((fh[8].toInt() and 0xFF) shl 8) or (fh[9].toInt() and 0xFF)
            }

            if (frameSize <= 0 || frameSize > remaining) break

            val isLyricsFrame = frameId == "USLT" || frameId == "ULT" ||
                frameId == "SYLT" || frameId == "SLT" ||
                frameId == "TXXX" || frameId == "TXX"

            val isCompressedOrEncrypted = when (majorVersion) {
                3 -> (frameFlags and 0x00C0) != 0
                4 -> (frameFlags and 0x000C) != 0
                else -> false
            }

            if (!isLyricsFrame || isCompressedOrEncrypted || frameSize > 2 * 1024 * 1024) {
                if (!skipFully(tagStream, frameSize.toLong())) break
                remaining -= frameSize
                continue
            }

            val rawPayload = readExact(tagStream, frameSize) ?: break
            remaining -= frameSize

            val frameUnsync = globalUnsync || (majorVersion >= 4 && (frameFlags and 0x0002) != 0)
            var payload = if (frameUnsync) removeId3Unsync(rawPayload) else rawPayload

            // Strip v2.4 Data Length Indicator (4 bytes) if flag bit 0x0001 is set
            if (majorVersion >= 4 && (frameFlags and 0x0001) != 0 && payload.size > 4) {
                payload = payload.copyOfRange(4, payload.size)
            }

            when (frameId) {
                "USLT", "ULT" -> {
                    val decoded = decodeUsltPayload(payload)
                    if (!decoded.isNullOrBlank()) {
                        if (looksLikeSyncedLrc(decoded)) {
                            if (bestSyncedUslt == null) bestSyncedUslt = decoded
                        } else if (bestPlainUslt == null || decoded.length > bestPlainUslt.length) {
                            bestPlainUslt = decoded
                        }
                    }
                }
                "SYLT", "SLT" -> {
                    val decoded = decodeSyltPayload(payload)
                    if (!decoded.isNullOrBlank() && (bestSylt == null || decoded.length > bestSylt.length)) {
                        bestSylt = decoded
                    }
                }
                "TXXX", "TXX" -> {
                    val decoded = decodeTxxxLyricsPayload(payload)
                    if (!decoded.isNullOrBlank() && (bestTxxx == null || looksLikeSyncedLrc(decoded))) {
                        bestTxxx = decoded
                    }
                }
            }
        }

        return bestSyncedUslt ?: bestSylt ?: bestPlainUslt ?: bestTxxx
    }

    private fun isAsciiFrameByte(b: Byte): Boolean {
        val c = b.toInt() and 0xFF
        return c in 'A'.code..'Z'.code || c in '0'.code..'9'.code
    }

    private fun looksLikeSyncedLrc(text: String): Boolean =
        lrcLineRegex.containsMatchIn(text)

    private fun decodeUsltPayload(payload: ByteArray): String? {
        if (payload.size <= 4) return null
        val encoding = payload[0].toInt() and 0xFF
        val charset = id3Charset(encoding)
        // 1 byte encoding + 3 bytes language
        val pos = skipTerminatedString(payload, 4, encoding)
        if (pos >= payload.size) return null
        return decodeId3Text(payload, pos, payload.size, encoding, charset)
            .trim('\u0000', '\uFEFF', ' ', '\n', '\r')
            .takeIf { it.isNotBlank() }
    }

    private fun decodeTxxxLyricsPayload(payload: ByteArray): String? {
        if (payload.size <= 2) return null
        val encoding = payload[0].toInt() and 0xFF
        val charset = id3Charset(encoding)
        val descEnd = findStringTerminator(payload, 1, encoding)
        val desc = decodeId3Text(payload, 1, descEnd, encoding, charset)
            .trim('\u0000', '\uFEFF', ' ')
            .uppercase(Locale.US)
        if (desc !in lyricsTagKeys && !desc.startsWith("LYRICS")) return null
        val valStart = skipTerminatedString(payload, 1, encoding)
        if (valStart >= payload.size) return null
        return decodeId3Text(payload, valStart, payload.size, encoding, charset)
            .trim('\u0000', '\uFEFF', ' ', '\n', '\r')
            .takeIf { it.isNotBlank() }
    }

    private fun decodeSyltPayload(payload: ByteArray): String? {
        if (payload.size <= 6) return null
        val encoding = payload[0].toInt() and 0xFF
        val timestampFormat = payload[4].toInt() and 0xFF
        if (timestampFormat != 1 && timestampFormat != 2) return null // 1 = MPEG frames, 2 = ms
        val charset = id3Charset(encoding)
        var pos = skipTerminatedString(payload, 6, encoding)
        val sb = StringBuilder()
        while (pos < payload.size) {
            val textEnd = findStringTerminator(payload, pos, encoding)
            val lineText = decodeId3Text(payload, pos, textEnd, encoding, charset)
                .replace('\r', ' ')
                .replace('\n', ' ')
                .trim('\u0000', '\uFEFF', ' ')
            pos = skipTerminatedString(payload, pos, encoding)
            if (pos + 4 > payload.size) break
            val rawStamp = bigEndianUInt32(payload, pos).coerceAtLeast(0L)
            val ms = if (timestampFormat == 1) rawStamp * 26L else rawStamp
            pos += 4
            if (lineText.isNotEmpty()) {
                val mins = ms / 60_000L
                val secs = (ms % 60_000L) / 1000L
                val centis = (ms % 1000L) / 10L
                sb.append(String.format(Locale.US, "[%02d:%02d.%02d]%s\n", mins, secs, centis, lineText))
            }
        }
        return sb.toString().trim().takeIf { it.isNotBlank() }
    }

    // -------------------------------------------------------------------------
    // MP4 / M4A / AAC (`moov -> udta -> meta -> ilst -> ©lyr` or `----`)
    // -------------------------------------------------------------------------
    private fun readMp4Lyrics(input: InputStream): String? = runCatching {
        while (true) {
            val atomHeader = readExact(input, 8) ?: break
            var size = bigEndianUInt32(atomHeader, 0)
            val type = String(atomHeader, 4, 4, StandardCharsets.US_ASCII)
            var headerLen = 8L
            if (size == 1L) {
                val ext = readExact(input, 8) ?: break
                size = bigEndianInt64(ext, 0)
                headerLen = 16L
            } else if (size == 0L) {
                if (type == "moov") {
                    val moovBytes = readRemainingUpTo(input, 16 * 1024 * 1024)
                    return@runCatching if (moovBytes.isNotEmpty()) {
                        findMp4LyricsInContainer(moovBytes, 0, moovBytes.size)
                    } else null
                }
                break
            }
            val payloadSize = size - headerLen
            if (payloadSize < 0L) break

            if (type == "moov") {
                if (payloadSize > 16 * 1024 * 1024L) return@runCatching null
                val moovBytes = readExact(input, payloadSize.toInt()) ?: return@runCatching null
                return@runCatching findMp4LyricsInContainer(moovBytes, 0, moovBytes.size)
            } else {
                if (!skipFully(input, payloadSize)) break
            }
        }
        null
    }.getOrNull()

    private fun findMp4LyricsInContainer(data: ByteArray, start: Int, end: Int): String? {
        var pos = start
        while (pos + 8 <= end) {
            val rawSize = bigEndianUInt32(data, pos)
            val type = String(data, pos + 4, 4, StandardCharsets.ISO_8859_1)
            var headerLen = 8
            var boxSize = if (rawSize == 0L) (end - pos).toLong() else rawSize
            if (rawSize == 1L && pos + 16 <= end) {
                boxSize = bigEndianInt64(data, pos + 8)
                headerLen = 16
            }
            if (boxSize < headerLen || pos + boxSize > end) break
            val childStart = pos + headerLen
            val childEnd = (pos + boxSize).toInt()

            when (type) {
                "udta", "ilst", "trak", "mdia" -> {
                    findMp4LyricsInContainer(data, childStart, childEnd)?.let { return it }
                }
                "meta" -> {
                    // MP4 'meta' FullBox normally has 4 bytes version/flags before sub-atoms,
                    // though some writers omit them and start directly with 'hdlr' / 'ilst'.
                    val looksLikeHeaderlessMeta = childStart + 8 <= childEnd &&
                        String(data, childStart + 4, 4, StandardCharsets.ISO_8859_1) in setOf("hdlr", "ilst", "udta")
                    val subStart = if (looksLikeHeaderlessMeta) childStart else childStart + 4
                    if (subStart < childEnd) {
                        findMp4LyricsInContainer(data, subStart, childEnd)?.let { return it }
                    }
                }
                "\u00A9lyr" -> {
                    extractMp4DataAtomText(data, childStart, childEnd)?.let { return it }
                }
                "----" -> {
                    extractMp4FreeformLyrics(data, childStart, childEnd)?.let { return it }
                }
            }
            pos = childEnd
        }
        return null
    }

    private fun extractMp4DataAtomText(data: ByteArray, start: Int, end: Int): String? {
        var pos = start
        while (pos + 8 <= end) {
            val size = bigEndianUInt32(data, pos).toInt()
            val type = String(data, pos + 4, 4, StandardCharsets.US_ASCII)
            if (size < 8 || pos + size > end) break
            if (type == "data" && size > 16) {
                val text = decodeMp4DataPayload(data, pos, pos + size)
                if (text.isNotBlank()) return text
            }
            pos += size
        }
        return null
    }

    private fun extractMp4FreeformLyrics(data: ByteArray, start: Int, end: Int): String? {
        var pos = start
        var fieldName = ""
        var valueText: String? = null
        while (pos + 8 <= end) {
            val size = bigEndianUInt32(data, pos).toInt()
            val type = String(data, pos + 4, 4, StandardCharsets.US_ASCII)
            if (size < 8 || pos + size > end) break
            if (type == "name" && size > 12) {
                fieldName = decodeSmartTextBytes(data, pos + 12, pos + size)
                    .trim('\u0000', ' ')
                    .uppercase(Locale.US)
            } else if (type == "data" && size > 16) {
                valueText = decodeMp4DataPayload(data, pos, pos + size)
            }
            pos += size
        }
        return if (fieldName in lyricsTagKeys && !valueText.isNullOrBlank()) valueText else null
    }

    private fun decodeMp4DataPayload(data: ByteArray, atomStart: Int, atomEnd: Int): String {
        val dataType = bigEndianInt(data[atomStart + 8], data[atomStart + 9], data[atomStart + 10], data[atomStart + 11]) and 0x00FFFFFF
        val payloadStart = atomStart + 16
        if (payloadStart >= atomEnd) return ""
        val decoded = when (dataType) {
            2 -> String(data, payloadStart, atomEnd - payloadStart, StandardCharsets.UTF_16BE)
            else -> decodeSmartTextBytes(data, payloadStart, atomEnd)
        }
        return decoded.trim('\u0000', '\uFEFF', ' ')
    }

    // -------------------------------------------------------------------------
    // FLAC VorbisComment (`fLaC`)
    // -------------------------------------------------------------------------
    private fun readFlacLyrics(input: InputStream): String? = runCatching {
        val magic = readExact(input, 4) ?: return@runCatching null
        if (String(magic, StandardCharsets.US_ASCII) != "fLaC") return@runCatching null
        var isLast = false
        while (!isLast) {
            val blockHeader = readExact(input, 4) ?: break
            isLast = (blockHeader[0].toInt() and 0x80) != 0
            val blockType = blockHeader[0].toInt() and 0x7F
            val blockLen = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                ((blockHeader[2].toInt() and 0xFF) shl 8) or
                (blockHeader[3].toInt() and 0xFF)
            if (blockType == 4 && blockLen in 8..(4 * 1024 * 1024)) {
                val block = readExact(input, blockLen) ?: break
                parseVorbisComments(block, 0)?.let { return@runCatching it }
            } else {
                if (!skipFully(input, blockLen.toLong())) break
            }
        }
        null
    }.getOrNull()

    // -------------------------------------------------------------------------
    // OGG Vorbis & Opus (`OggS`)
    // -------------------------------------------------------------------------
    private fun readOggVorbisOrOpusLyrics(input: InputStream): String? = runCatching {
        val packetBuffer = ByteArrayOutputStream()
        var pagesRead = 0
        while (pagesRead < 1024 && packetBuffer.size() < 4 * 1024 * 1024) {
            val header = readExact(input, 27) ?: break
            if (header[0] != 'O'.code.toByte() ||
                header[1] != 'g'.code.toByte() ||
                header[2] != 'g'.code.toByte() ||
                header[3] != 'S'.code.toByte()
            ) break
            val segments = header[26].toInt() and 0xFF
            val segTable = readExact(input, segments) ?: break
            var pageBodySize = 0
            for (b in segTable) {
                pageBodySize += (b.toInt() and 0xFF)
            }
            if (pageBodySize > 0) {
                val body = readExact(input, pageBodySize) ?: break
                packetBuffer.write(body)
            }
            pagesRead++
        }
        val bytes = packetBuffer.toByteArray()
        if (bytes.isEmpty()) return@runCatching null

        val vorbisOffset = indexOfAscii(bytes, "\u0003vorbis")
        if (vorbisOffset >= 0) {
            return@runCatching parseVorbisComments(bytes, vorbisOffset + 7)
        }
        val opusOffset = indexOfAscii(bytes, "OpusTags")
        if (opusOffset >= 0) {
            return@runCatching parseVorbisComments(bytes, opusOffset + 8)
        }
        null
    }.getOrNull()

    private fun parseVorbisComments(block: ByteArray, startOffset: Int): String? {
        var offset = startOffset
        fun readLEInt(): Int {
            if (offset + 4 > block.size) throw EOFException()
            val v = (block[offset].toInt() and 0xFF) or
                ((block[offset + 1].toInt() and 0xFF) shl 8) or
                ((block[offset + 2].toInt() and 0xFF) shl 16) or
                ((block[offset + 3].toInt() and 0xFF) shl 24)
            offset += 4
            return v
        }
        if (offset + 4 > block.size) return null
        val vendorLen = readLEInt()
        if (vendorLen < 0 || offset + vendorLen + 4 > block.size) return null
        offset += vendorLen
        val commentCount = readLEInt().coerceIn(0, 1024)
        var bestSynced: String? = null
        var bestPlain: String? = null
        repeat(commentCount) {
            if (offset + 4 > block.size) return bestSynced ?: bestPlain
            val len = readLEInt()
            if (len <= 0 || offset + len > block.size) return bestSynced ?: bestPlain
            // Check tag key prefix before allocating huge picture strings
            val probeLen = minOf(len, 40)
            var eqPos = -1
            for (i in 0 until probeLen) {
                if (block[offset + i] == '='.code.toByte()) {
                    eqPos = i
                    break
                }
            }
            if (eqPos > 0) {
                val key = String(block, offset, eqPos, StandardCharsets.US_ASCII)
                    .trim()
                    .uppercase(Locale.US)
                if (key in lyricsTagKeys) {
                    val value = decodeSmartTextBytes(block, offset + eqPos + 1, offset + len)
                        .trim('\u0000', '\uFEFF', ' ', '\n', '\r')
                    if (value.isNotBlank()) {
                        if (looksLikeSyncedLrc(value)) {
                            if (bestSynced == null) bestSynced = value
                        } else if (bestPlain == null || value.length > bestPlain.length) {
                            bestPlain = value
                        }
                    }
                }
            }
            offset += len
        }
        return bestSynced ?: bestPlain
    }

    // -------------------------------------------------------------------------
    // Encoding & Binary Helpers
    // -------------------------------------------------------------------------
    internal fun decodeSmartTextBytes(bytes: ByteArray, start: Int = 0, end: Int = bytes.size): String {
        val safeStart = start.coerceIn(0, bytes.size)
        val safeEnd = end.coerceIn(safeStart, bytes.size)
        val len = safeEnd - safeStart
        if (len <= 0) return ""

        if (len >= 3 &&
            (bytes[safeStart].toInt() and 0xFF) == 0xEF &&
            (bytes[safeStart + 1].toInt() and 0xFF) == 0xBB &&
            (bytes[safeStart + 2].toInt() and 0xFF) == 0xBF
        ) {
            return String(bytes, safeStart + 3, len - 3, StandardCharsets.UTF_8)
        }
        if (len >= 2) {
            val b0 = bytes[safeStart].toInt() and 0xFF
            val b1 = bytes[safeStart + 1].toInt() and 0xFF
            if (b0 == 0xFF && b1 == 0xFE) {
                return String(bytes, safeStart + 2, len - 2, StandardCharsets.UTF_16LE)
            }
            if (b0 == 0xFE && b1 == 0xFF) {
                return String(bytes, safeStart + 2, len - 2, StandardCharsets.UTF_16BE)
            }
        }
        if (len >= 4 && len % 2 == 0) {
            var evenZeros = 0
            var oddZeros = 0
            val samplePairs = minOf(len / 2, 32)
            for (i in 0 until samplePairs) {
                if (bytes[safeStart + i * 2] == 0.toByte()) evenZeros++
                if (bytes[safeStart + i * 2 + 1] == 0.toByte()) oddZeros++
            }
            if (oddZeros >= samplePairs / 2 && evenZeros == 0) {
                return String(bytes, safeStart, len, StandardCharsets.UTF_16LE)
            }
            if (evenZeros >= samplePairs / 2 && oddZeros == 0) {
                return String(bytes, safeStart, len, StandardCharsets.UTF_16BE)
            }
        }

        val strictUtf8 = runCatching {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes, safeStart, len))
                .toString()
        }.getOrNull()
        if (strictUtf8 != null) return strictUtf8

        return String(bytes, safeStart, len, StandardCharsets.ISO_8859_1)
    }

    private fun id3Charset(encoding: Int): Charset = when (encoding) {
        1 -> StandardCharsets.UTF_16
        2 -> StandardCharsets.UTF_16BE
        3 -> StandardCharsets.UTF_8
        else -> StandardCharsets.ISO_8859_1
    }

    private fun decodeId3Text(
        data: ByteArray,
        start: Int,
        end: Int,
        encoding: Int,
        defaultCharset: Charset
    ): String {
        if (start >= end) return ""
        return when (encoding) {
            1 -> {
                if (end - start >= 2) {
                    val b0 = data[start].toInt() and 0xFF
                    val b1 = data[start + 1].toInt() and 0xFF
                    when {
                        b0 == 0xFF && b1 == 0xFE -> String(data, start + 2, end - start - 2, StandardCharsets.UTF_16LE)
                        b0 == 0xFE && b1 == 0xFF -> String(data, start + 2, end - start - 2, StandardCharsets.UTF_16BE)
                        else -> {
                            // Inspect heuristic for UTF-16LE vs UTF-16BE when BOM is omitted
                            var evenZeros = 0
                            var oddZeros = 0
                            val pairs = minOf((end - start) / 2, 16)
                            for (i in 0 until pairs) {
                                if (data[start + i * 2] == 0.toByte()) evenZeros++
                                if (data[start + i * 2 + 1] == 0.toByte()) oddZeros++
                            }
                            if (evenZeros > oddZeros) {
                                String(data, start, end - start, StandardCharsets.UTF_16BE)
                            } else {
                                String(data, start, end - start, StandardCharsets.UTF_16LE)
                            }
                        }
                    }
                } else {
                    String(data, start, end - start, StandardCharsets.UTF_16LE)
                }
            }
            2 -> String(data, start, end - start, StandardCharsets.UTF_16BE)
            3 -> decodeSmartTextBytes(data, start, end)
            0 -> decodeSmartTextBytes(data, start, end) // Handles ISO-8859-1 and mislabeled UTF-8
            else -> String(data, start, end - start, defaultCharset)
        }
    }

    private fun findStringTerminator(data: ByteArray, start: Int, encoding: Int): Int {
        var pos = start
        if (encoding == 1 || encoding == 2) {
            while (pos + 1 < data.size) {
                if (data[pos] == 0.toByte() && data[pos + 1] == 0.toByte()) return pos
                pos += 2
            }
        } else {
            while (pos < data.size) {
                if (data[pos] == 0.toByte()) return pos
                pos += 1
            }
        }
        return data.size
    }

    private fun skipTerminatedString(data: ByteArray, start: Int, encoding: Int): Int {
        val term = findStringTerminator(data, start, encoding)
        return if (term >= data.size) data.size
        else if (encoding == 1 || encoding == 2) (term + 2).coerceAtMost(data.size)
        else (term + 1).coerceAtMost(data.size)
    }

    private fun removeId3Unsync(bytes: ByteArray): ByteArray {
        val out = ByteArray(bytes.size)
        var outLen = 0
        var i = 0
        while (i < bytes.size) {
            val b = bytes[i]
            out[outLen++] = b
            if (b == 0xFF.toByte() && i + 1 < bytes.size && bytes[i + 1] == 0x00.toByte()) {
                i += 2
            } else {
                i += 1
            }
        }
        return if (outLen == bytes.size) out else out.copyOf(outLen)
    }

    private fun indexOfAscii(haystack: ByteArray, needle: String): Int {
        val target = needle.toByteArray(StandardCharsets.ISO_8859_1)
        if (target.isEmpty() || haystack.size < target.size) return -1
        outer@ for (i in 0..(haystack.size - target.size)) {
            for (j in target.indices) {
                if (haystack[i + j] != target[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun syncSafeInt(b0: Byte, b1: Byte, b2: Byte, b3: Byte): Int =
        ((b0.toInt() and 0x7F) shl 21) or
            ((b1.toInt() and 0x7F) shl 14) or
            ((b2.toInt() and 0x7F) shl 7) or
            (b3.toInt() and 0x7F)

    private fun bigEndianInt(b0: Byte, b1: Byte, b2: Byte, b3: Byte): Int =
        ((b0.toInt() and 0xFF) shl 24) or
            ((b1.toInt() and 0xFF) shl 16) or
            ((b2.toInt() and 0xFF) shl 8) or
            (b3.toInt() and 0xFF)

    private fun bigEndianUInt32(data: ByteArray, offset: Int): Long =
        ((data[offset].toLong() and 0xFFL) shl 24) or
            ((data[offset + 1].toLong() and 0xFFL) shl 16) or
            ((data[offset + 2].toLong() and 0xFFL) shl 8) or
            (data[offset + 3].toLong() and 0xFFL)

    private fun bigEndianInt64(data: ByteArray, offset: Int): Long {
        var res = 0L
        for (i in 0 until 8) {
            res = (res shl 8) or (data[offset + i].toLong() and 0xFFL)
        }
        return res
    }

    private fun readUpTo(input: InputStream, dest: ByteArray): Int {
        var total = 0
        while (total < dest.size) {
            val r = input.read(dest, total, dest.size - total)
            if (r <= 0) break
            total += r
        }
        return total
    }

    private fun readExact(input: InputStream, count: Int): ByteArray? {
        if (count < 0) return null
        val buf = ByteArray(count)
        var total = 0
        while (total < count) {
            val r = input.read(buf, total, count - total)
            if (r < 0) return null
            total += r
        }
        return buf
    }

    private fun readRemainingUpTo(input: InputStream, maxBytes: Int): ByteArray {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var remaining = maxBytes
        while (remaining > 0) {
            val toRead = minOf(buf.size, remaining)
            val r = input.read(buf, 0, toRead)
            if (r <= 0) break
            baos.write(buf, 0, r)
            remaining -= r
        }
        return baos.toByteArray()
    }

    private fun skipFully(input: InputStream, count: Long): Boolean {
        var rem = count
        while (rem > 0L) {
            val skipped = input.skip(rem)
            if (skipped > 0L) {
                rem -= skipped
            } else {
                val b = input.read()
                if (b < 0) return false
                rem -= 1L
            }
        }
        return true
    }
}
