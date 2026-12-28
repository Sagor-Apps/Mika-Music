package dev.sagor.mika.media

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import dev.sagor.mika.data.db.SongEntity
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.computeTrackKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object MediaScanner {

    data class AudioFilterConfig(
        val excludedFolders: Set<String> = emptySet(),
        val includedFolderUris: Set<String> = emptySet(),
        val minDurationMs: Long = 1000L,
        val minSizeBytes: Long = 0L,
        val obeyNoMedia: Boolean = true,
        val extensionBlacklist: Set<String> = emptySet()
    )

    data class DeviceFolderSummary(
        val path: String,
        val name: String,
        val trackCount: Int
    )

    val supportedExtensions = setOf(
        "mp3", "mp2", "mp1", "m4a", "aac", "adts", "flac", "wav", "ogg", "oga", "opus",
        "spx", "wma", "alac", "amr", "3gp", "3ga", "mka", "aiff", "aif", "aifc",
        "ape", "dsf", "dff", "m4b", "m4p", "mp4", "mid", "midi",
        "webm", "ac3", "eac3", "dts", "caf", "wv", "tta", "mpc", "ofr", "tak", "mlp", "thd", "ra", "rm"
    )

    fun requiredAudioPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    fun requiredVideoPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    fun requiredMediaPermissions(): List<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun hasAudioPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            requiredAudioPermission()
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasVideoPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            requiredVideoPermission()
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun scanDeviceAudio(
        context: Context,
        existingById: Map<Long, SongEntity>,
        filterConfig: AudioFilterConfig = AudioFilterConfig()
    ): List<SongEntity> = withContext(Dispatchers.IO) {
        if (!hasAudioPermission(context)) return@withContext emptyList()

        val results = mutableListOf<SongEntity>()
        val seenUris = HashSet<String>()

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.ARTIST_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            @Suppress("DEPRECATION")
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.MediaColumns.IS_TRASHED)
            }
        }.toTypedArray()

        val genreFallbackMap = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            buildAudioGenreMap(context)
        } else emptyMap()

        val minDuration = maxOf(1000L, filterConfig.minDurationMs)
        val selection = "${MediaStore.Audio.Media.DURATION} >= $minDuration"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val lrcCacheByFolder = HashMap<String, Set<String>>()
        val existingFolders = HashMap<String, Boolean>()
        val noMediaFolderCache = HashMap<String, Boolean>()
        val normalizedBlacklist = filterConfig.extensionBlacklist
            .map { it.trim().trimStart('.').lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        fun isInsideNoMediaFolder(folderPath: String): Boolean {
            if (!filterConfig.obeyNoMedia || folderPath.isBlank()) return false
            return noMediaFolderCache.getOrPut(folderPath) {
                var dir: File? = File(folderPath)
                var depth = 0
                var blocked = false
                while (dir != null && depth < 4) {
                    if (File(dir, ".nomedia").exists()) {
                        blocked = true
                        break
                    }
                    dir = dir.parentFile
                    depth++
                }
                blocked
            }
        }

        context.contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val artistIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val dateModCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            @Suppress("DEPRECATION")
            val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1
            val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
            } else -1
            val isTrashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
            } else -1

            while (cursor.moveToNext()) {
                if (isTrashedCol >= 0 && cursor.getInt(isTrashedCol) == 1) continue
                val id = cursor.getLong(idCol)
                val displayName = cursor.getString(displayNameCol) ?: ""
                val filePath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                val relPath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "" else ""
                if (isTrashedPathOrName(filePath, displayName, relPath)) continue

                val ext = (filePath.substringAfterLast('.', "")
                    .ifBlank { displayName.substringAfterLast('.', "") })
                    .lowercase()

                if (ext.isNotEmpty() && ext in normalizedBlacklist) continue
                if (ext.isNotEmpty() && ext !in supportedExtensions) {
                    val mime = cursor.getString(mimeCol) ?: ""
                    if (!mime.startsWith("audio/") && mime != "application/ogg") continue
                }

                // Skip deleted files on filesystem if path is directly readable
                if (filePath.isNotBlank()) {
                    val f = File(filePath)
                    val parentPath = f.parent ?: ""
                    val parentExists = existingFolders.getOrPut(parentPath) { f.parentFile?.exists() == true }
                    if (parentExists && !f.exists()) continue
                }

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id
                ).toString()
                if (!seenUris.add(contentUri)) continue

                val sizeBytes = cursor.getLong(sizeCol)
                if (filterConfig.minSizeBytes > 0L && sizeBytes in 1 until filterConfig.minSizeBytes) {
                    continue
                }

                val folderPath = when {
                    filePath.isNotBlank() -> File(filePath).parent ?: "/Music"
                    relPath.isNotBlank() -> "/" + relPath.trimEnd('/')
                    else -> "/Music"
                }
                if (folderPath in filterConfig.excludedFolders) continue
                if (isInsideNoMediaFolder(folderPath)) continue
                val folderName = folderPath.trimEnd('/').substringAfterLast('/').ifBlank { "Internal Storage" }

                val rawTitle = cursor.getString(titleCol)?.trim().orEmpty()
                val title = rawTitle.ifBlank {
                    displayName.substringBeforeLast('.').ifBlank { "Unknown Track" }
                }
                val artist = cursor.getString(artistCol)?.trim()
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                val album = cursor.getString(albumCol)?.trim()
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Album"

                val existing = existingById[id]
                val dateModSec = cursor.getLong(dateModCol)
                val resolvedTrackKey = computeTrackKey(filePath = filePath, contentUri = contentUri, id = id)
                val isUnchanged = existing != null &&
                    existing.dateModifiedSec == dateModSec &&
                    existing.sizeBytes == sizeBytes &&
                    (existing.trackKey.isBlank() || existing.trackKey == resolvedTrackKey)

                val hasSidecarLrc = if (filePath.isNotBlank()) {
                    val audioFile = File(filePath)
                    val parentDir = audioFile.parentFile
                    val lrcBases = if (parentDir != null) {
                        lrcCacheByFolder.getOrPut(parentDir.absolutePath) {
                            parentDir.list { _, name -> name.endsWith(".lrc", ignoreCase = true) }
                                ?.map { it.substringBeforeLast('.').lowercase() }
                                ?.toSet()
                                ?: emptySet()
                        }
                    } else emptySet()
                    audioFile.nameWithoutExtension.lowercase() in lrcBases
                } else false
                val hasLyrics = hasSidecarLrc || (existing?.hasLyrics == true)

                val genreRaw = if (genreCol >= 0) cursor.getString(genreCol) else genreFallbackMap[id]
                val cursorGenre = normalizeGenre(genreRaw)
                val genre = if (cursorGenre.isNotBlank()) cursorGenre else if (isUnchanged) existing?.genre.orEmpty() else ""
                val cursorTrack = cursor.getInt(trackCol)
                val cursorYear = cursor.getInt(yearCol)

                results.add(
                    SongEntity(
                        id = id,
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = cursor.getLong(albumIdCol),
                        artistId = cursor.getLong(artistIdCol),
                        durationMs = cursor.getLong(durationCol),
                        contentUri = contentUri,
                        filePath = filePath,
                        folderPath = folderPath,
                        folderName = folderName,
                        mimeType = cursor.getString(mimeCol) ?: "audio/*",
                        sizeBytes = sizeBytes,
                        dateAddedSec = cursor.getLong(dateAddedCol),
                        dateModifiedSec = dateModSec,
                        trackNumber = if (cursorTrack > 0) cursorTrack else if (isUnchanged) existing?.trackNumber ?: 0 else 0,
                        year = if (cursorYear > 0) cursorYear else if (isUnchanged) existing?.year ?: 0 else 0,
                        genre = genre,
                        playCount = existing?.playCount ?: 0,
                        lastPlayedAt = existing?.lastPlayedAt ?: 0L,
                        isFavorite = existing?.isFavorite ?: false,
                        hasLyrics = hasLyrics,
                        isTrashed = existing?.isTrashed ?: false,
                        trashedAt = existing?.trashedAt ?: 0L,
                        isHidden = existing?.isHidden ?: false,
                        mood = existing?.mood ?: "",
                        rating = existing?.rating ?: 0,
                        lastPlaybackPositionMs = existing?.lastPlaybackPositionMs ?: 0L,
                        trackKey = resolvedTrackKey,
                        albumArtist = if (isUnchanged) existing?.albumArtist.orEmpty() else "",
                        bitrate = if (isUnchanged) existing?.bitrate ?: 0 else 0,
                        hasArtwork = if (isUnchanged) existing?.hasArtwork ?: false else false,
                        artworkExtracted = if (isUnchanged) existing?.artworkExtracted ?: false else false,
                        extractedAt = if (isUnchanged) existing?.extractedAt ?: 0L else 0L,
                        artworkFailCount = if (isUnchanged) existing?.artworkFailCount ?: 0 else 0,
                        customAccentArgb = existing?.customAccentArgb ?: 0L
                    )
                )
            }
        }

        results
    }

    suspend fun scanOsTrashedAudioIds(context: Context): Set<Long>? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !hasAudioPermission(context)) {
            return@withContext null
        }
        runCatching {
            val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            val queryArgs = Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
            }
            val ids = HashSet<Long>()
            context.contentResolver.query(
                collection,
                arrayOf(MediaStore.Audio.Media._ID),
                queryArgs,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                if (idCol >= 0) {
                    while (cursor.moveToNext()) {
                        ids.add(cursor.getLong(idCol))
                    }
                }
            }
            ids
        }.getOrNull()
    }

    fun stripTrashedAudioPrefix(name: String): String {
        val trimmed = name.trim()
        val androidTrashedRegex = Regex("^\\.trashed-\\d+-", RegexOption.IGNORE_CASE)
        if (androidTrashedRegex.containsMatchIn(trimmed)) {
            return trimmed.replaceFirst(androidTrashedRegex, "").trim()
        }
        val dotTrashRegex = Regex("^\\.trash[-_]\\d*-?", RegexOption.IGNORE_CASE)
        if (dotTrashRegex.containsMatchIn(trimmed)) {
            return trimmed.replaceFirst(dotTrashRegex, "").trim()
        }
        return trimmed.removePrefix(".")
    }

    suspend fun scanAllDeviceTrashedAudio(context: Context): List<Song> = withContext(Dispatchers.IO) {
        val merged = LinkedHashMap<String, Song>()
        val seenMediaIds = HashSet<Long>()
        val seenCanonicalPaths = HashSet<String>()
        val seenSignatures = HashSet<String>()

        fun canonicalPathKey(path: String): String {
            if (path.isBlank()) return ""
            val norm = path.replace('\\', '/')
                .replace(Regex("/+"), "/")
                .replace(Regex("^/sdcard(/|$)", RegexOption.IGNORE_CASE), "/storage/emulated/0$1")
                .trimEnd('/')
            val parent = norm.substringBeforeLast('/', "")
            val fileName = norm.substringAfterLast('/')
            val cleanName = stripTrashedAudioPrefix(fileName)
            val cleanParent = parent.replace(Regex("/\\.trash(?:ed)?$", RegexOption.IGNORE_CASE), "")
            return "$cleanParent/$cleanName".lowercase()
        }

        fun sigOf(title: String, sizeBytes: Long): String {
            val clean = stripTrashedAudioPrefix(title).substringBeforeLast('.').lowercase().trim()
            return "$clean|$sizeBytes"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasAudioPermission(context)) {
            val volumes = runCatching { MediaStore.getExternalVolumeNames(context) }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: setOf(MediaStore.VOLUME_EXTERNAL)
            val queryArgs = Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
                putString(
                    android.content.ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                    "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
                )
            }
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.ARTIST_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.Media.DATE_MODIFIED,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.DISPLAY_NAME,
                @Suppress("DEPRECATION") MediaStore.Audio.Media.DATA
            )
            for (vol in volumes) {
                val collection = MediaStore.Audio.Media.getContentUri(vol)
                runCatching {
                    context.contentResolver.query(collection, projection, queryArgs, null)?.use { cursor ->
                        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                        val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                        val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                        val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                        val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                        val artistIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST_ID)
                        val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                        val addedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                        val modCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                        val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                        val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                        val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                        @Suppress("DEPRECATION")
                        val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)

                        while (cursor.moveToNext()) {
                            val id = cursor.getLong(idCol)
                            if (id > 0L && !seenMediaIds.add(id)) continue
                            val uriStr = ContentUris.withAppendedId(collection, id).toString()
                            if (uriStr in merged) continue
                            val displayName = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                            val filePath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                            val cPath = canonicalPathKey(filePath)
                            if (cPath.isNotBlank() && cPath in seenCanonicalPaths) continue
                            val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) ?: "" else ""
                            val cleanTitle = stripTrashedAudioPrefix(rawTitle.ifBlank { displayName })
                                .substringBeforeLast('.').ifBlank { "Trashed Track" }
                            val artist = (if (artistCol >= 0) cursor.getString(artistCol) else null)
                                ?.trim()?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                            val album = (if (albumCol >= 0) cursor.getString(albumCol) else null)
                                ?.trim()?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Device Trash"
                            val sz = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                            val dur = if (durCol >= 0) cursor.getLong(durCol) else 0L
                            val modSec = if (modCol >= 0) cursor.getLong(modCol) else (System.currentTimeMillis() / 1000L)
                            val addedSec = if (addedCol >= 0) cursor.getLong(addedCol) else modSec
                            val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "audio/*" else "audio/*"
                            val albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else -1L
                            val artistId = if (artistIdCol >= 0) cursor.getLong(artistIdCol) else -1L

                            val sig = sigOf(cleanTitle, sz)
                            val nameSig = sigOf(displayName, sz)
                            if (sz > 0L && (sig in seenSignatures || (displayName.isNotBlank() && nameSig in seenSignatures))) continue
                            if (sz > 0L) {
                                seenSignatures.add(sig)
                                if (displayName.isNotBlank()) seenSignatures.add(nameSig)
                            }
                            if (cPath.isNotBlank()) seenCanonicalPaths.add(cPath)

                            val song = Song(
                                id = id,
                                title = cleanTitle,
                                artist = artist,
                                album = album,
                                albumId = albumId,
                                artistId = artistId,
                                durationMs = dur,
                                contentUri = uriStr,
                                filePath = filePath,
                                folderPath = if (filePath.isNotBlank()) File(filePath).parent ?: "/.Trash" else "/.Trash",
                                folderName = "Device Trash",
                                mimeType = mime,
                                sizeBytes = sz,
                                dateAddedSec = addedSec,
                                dateModifiedSec = modSec,
                                isTrashed = true,
                                trashedAt = modSec * 1000L,
                                trackKey = computeTrackKey(filePath, uriStr, id)
                            )
                            merged[uriStr] = song
                        }
                    }
                }
            }
        }

        // Source 2: Readable storage `.Trash`, `Trash`, `.trashed*` audio files
        val trashedRoots = LinkedHashSet<File>()
        runCatching {
            @Suppress("DEPRECATION")
            val extRoot = Environment.getExternalStorageDirectory()
            if (extRoot != null) {
                trashedRoots.add(File(extRoot, ".Trash"))
                trashedRoots.add(File(extRoot, "Trash"))
                listOf("Music", "Download", "Downloads", "Audio", "Recordings", "Ringtones", "Podcasts").forEach { sub ->
                    trashedRoots.add(File(File(extRoot, sub), ".Trash"))
                    trashedRoots.add(File(File(extRoot, sub), "Trash"))
                    trashedRoots.add(File(extRoot, sub))
                }
            }
        }
        val visitedDirs = HashSet<String>()
        val existingPaths = merged.values.map { it.filePath }.filter { it.isNotBlank() }.toHashSet()
        fun scanDir(dir: File, inTrashDir: Boolean, depth: Int) {
            if (depth > 3 || !dir.exists() || !dir.isDirectory || !dir.canRead()) return
            val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            if (!visitedDirs.add(canonical)) return
            val nowTrash = inTrashDir || dir.name.equals(".Trash", true) || dir.name.equals("Trash", true)
            dir.listFiles()?.forEach { child ->
                if (child.isDirectory) {
                    if (nowTrash || child.name.equals(".Trash", true) || child.name.equals("Trash", true)) {
                        scanDir(child, inTrashDir = true, depth = depth + 1)
                    }
                } else if (child.isFile && child.canRead() && child.length() > 0L) {
                    val name = child.name
                    val isTrashedName = name.startsWith(".trashed", true) || name.startsWith(".trash", true)
                    if (!nowTrash && !isTrashedName) return@forEach
                    if (child.absolutePath in existingPaths) return@forEach
                    val cPath = canonicalPathKey(child.absolutePath)
                    if (cPath.isNotBlank() && cPath in seenCanonicalPaths) return@forEach
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext !in supportedExtensions || ext == "mp4" || ext == "webm") return@forEach
                    val fileUri = Uri.fromFile(child).toString()
                    if (fileUri in merged) return@forEach
                    val cleanTitle = stripTrashedAudioPrefix(name).substringBeforeLast('.').ifBlank { "Trashed Track" }
                    val sz = child.length()
                    val sig = sigOf(cleanTitle, sz)
                    if (sz > 0L && sig in seenSignatures) return@forEach
                    seenSignatures.add(sig)
                    if (cPath.isNotBlank()) seenCanonicalPaths.add(cPath)
                    val stableId = -kotlin.math.abs(fileUri.hashCode().toLong()).coerceAtLeast(10_000L)
                    var durMs = 0L
                    var artist = "Unknown Artist"
                    var album = dir.name.ifBlank { "Trash" }
                    val retriever = MediaMetadataRetriever()
                    runCatching {
                        retriever.setDataSource(child.absolutePath)
                        durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                            ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: artist
                        album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                            ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: album
                    }
                    runCatching { retriever.release() }
                    val modMs = child.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                    merged[fileUri] = Song(
                        id = stableId,
                        title = cleanTitle,
                        artist = artist,
                        album = album,
                        albumId = stableId,
                        artistId = stableId,
                        durationMs = durMs,
                        contentUri = fileUri,
                        filePath = child.absolutePath,
                        folderPath = dir.absolutePath,
                        folderName = dir.name.ifBlank { ".Trash" },
                        mimeType = "audio/*",
                        sizeBytes = sz,
                        dateAddedSec = modMs / 1000L,
                        dateModifiedSec = modMs / 1000L,
                        isTrashed = true,
                        trashedAt = modMs,
                        trackKey = computeTrackKey(child.absolutePath, fileUri, stableId)
                    )
                }
            }
        }
        trashedRoots.forEach { root ->
            val startInTrash = root.name.equals(".Trash", true) || root.name.equals("Trash", true)
            scanDir(root, inTrashDir = startInTrash, depth = 0)
        }

        merged.values.sortedByDescending { it.trashedAt }
    }

    fun restoreExternalTrashedAudio(context: Context, song: Song): Boolean {
        val path = song.filePath
        if (path.isBlank()) return false
        val src = File(path)
        if (!src.exists()) return false
        val cleanName = stripTrashedAudioPrefix(src.name).ifBlank { src.name }
        val parent = src.parentFile
        val targetDir = if (parent != null && (parent.name.equals(".Trash", true) || parent.name.equals("Trash", true))) {
            parent.parentFile ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
        } else {
            parent
        } ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
        if (!targetDir.exists()) targetDir.mkdirs()
        var dest = File(targetDir, cleanName)
        var counter = 1
        while (dest.exists() && counter < 200) {
            val base = cleanName.substringBeforeLast('.')
            val ext = cleanName.substringAfterLast('.', "")
            dest = if (ext.isNotEmpty()) File(targetDir, "$base ($counter).$ext") else File(targetDir, "$cleanName ($counter)")
            counter++
        }
        if (src == dest) return false
        var ok = runCatching { src.renameTo(dest) }.getOrDefault(false)
        if (!ok) {
            ok = runCatching {
                FileInputStream(src).use { inp ->
                    FileOutputStream(dest).use { out -> inp.copyTo(out, 32 * 1024) }
                }
                if (dest.exists() && dest.length() > 0L) src.delete() else false
            }.getOrDefault(false)
        }
        if (ok) {
            runCatching {
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(src.absolutePath, dest.absolutePath),
                    arrayOf(song.mimeType.ifBlank { "audio/*" }),
                    null
                )
            }
        }
        return ok
    }

    fun deleteExternalTrashedAudio(context: Context, song: Song): Boolean {
        var deleted = false
        if (song.contentUri.startsWith("content://")) {
            deleted = runCatching {
                context.contentResolver.delete(Uri.parse(song.contentUri), null, null) > 0
            }.getOrDefault(false)
        }
        if (song.filePath.isNotBlank()) {
            val f = File(song.filePath)
            if (f.exists() && f.delete()) {
                deleted = true
                runCatching {
                    MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), null, null)
                }
            }
        }
        return deleted
    }

    private fun isTrashedPathOrName(filePath: String, displayName: String, relPath: String = ""): Boolean {
        val cleanName = displayName.trim()
        if (cleanName.startsWith(".trashed", ignoreCase = true) || cleanName.startsWith(".trash", ignoreCase = true)) {
            return true
        }
        val fileName = if (filePath.isNotBlank()) File(filePath).name else ""
        if (fileName.startsWith(".trashed", ignoreCase = true) || fileName.startsWith(".trash", ignoreCase = true)) {
            return true
        }
        val lowerPath = filePath.replace('\\', '/').lowercase()
        if (lowerPath.contains("/.trashed") || lowerPath.contains("/.trash") || lowerPath.contains("/trash/")) {
            return true
        }
        val lowerRel = relPath.replace('\\', '/').lowercase()
        if (lowerRel.contains(".trashed") || lowerRel.contains(".trash") || lowerRel.contains("/trash/")) {
            return true
        }
        return false
    }

    private fun normalizeGenre(raw: String?): String {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isBlank() || cleaned == "<unknown>" || cleaned == "null") return ""
        return cleaned
    }

    private fun buildAudioGenreMap(context: Context): Map<Long, String> {
        val map = HashMap<Long, String>()
        runCatching {
            val genresUri = MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI
            context.contentResolver.query(
                genresUri,
                arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
                null,
                null,
                null
            )?.use { gc ->
                val idIdx = gc.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
                val nameIdx = gc.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
                while (gc.moveToNext()) {
                    val genreId = gc.getLong(idIdx)
                    val genreName = normalizeGenre(gc.getString(nameIdx))
                    if (genreName.isEmpty()) continue
                    val membersUri = MediaStore.Audio.Genres.Members.getContentUri("external", genreId)
                    context.contentResolver.query(
                        membersUri,
                        arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
                        null,
                        null,
                        null
                    )?.use { mc ->
                        val audioCol = mc.getColumnIndexOrThrow(MediaStore.Audio.Genres.Members.AUDIO_ID)
                        while (mc.moveToNext()) {
                            val audioId = mc.getLong(audioCol)
                            map.putIfAbsent(audioId, genreName)
                        }
                    }
                }
            }
        }
        return map
    }

    suspend fun listDeviceAudioFolders(context: Context): List<DeviceFolderSummary> =
        withContext(Dispatchers.IO) {
            if (!hasAudioPermission(context)) return@withContext emptyList()
            val counts = HashMap<String, Int>()
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
            val projection = buildList {
                add(MediaStore.Audio.Media.DISPLAY_NAME)
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Audio.Media.RELATIVE_PATH)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    add(MediaStore.MediaColumns.IS_TRASHED)
                }
            }.toTypedArray()

            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.DURATION} > 1000",
                null,
                null
            )?.use { cursor ->
                val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
                } else -1
                while (cursor.moveToNext()) {
                    if (trashedCol >= 0 && cursor.getInt(trashedCol) == 1) continue
                    val disp = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val relPath = if (relCol >= 0) cursor.getString(relCol) ?: "" else ""
                    if (isTrashedPathOrName(filePath, disp, relPath)) continue
                    val folderPath = when {
                        filePath.isNotBlank() -> File(filePath).parent ?: "/Music"
                        relPath.isNotBlank() -> "/" + relPath.trimEnd('/')
                        else -> "/Music"
                    }
                    counts[folderPath] = (counts[folderPath] ?: 0) + 1
                }
            }
            counts.entries
                .map { (path, count) ->
                    DeviceFolderSummary(
                        path = path,
                        name = path.trimEnd('/').substringAfterLast('/').ifBlank { "Internal Storage" },
                        trackCount = count
                    )
                }
                .sortedBy { it.name.lowercase() }
        }

    suspend fun importAudioUri(context: Context, uri: Uri): SongEntity? = withContext(Dispatchers.IO) {
        val retriever = android.media.MediaMetadataRetriever()
        return@withContext runCatching {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
                ?: "Imported Audio"
            val artist = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
            val album = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() } ?: "Imported Files"
            val durationMs = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val mime = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                ?: "audio/*"
            val genre = normalizeGenre(
                retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_GENRE)
            )
            val stableId = -kotlin.math.abs(uri.toString().hashCode().toLong()).coerceAtLeast(1L)
            SongEntity(
                id = stableId,
                title = title,
                artist = artist,
                album = album,
                albumId = stableId,
                artistId = stableId,
                durationMs = durationMs,
                contentUri = uri.toString(),
                filePath = "",
                folderPath = "/Imported",
                folderName = "Imported",
                mimeType = mime,
                sizeBytes = 0L,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                dateModifiedSec = System.currentTimeMillis() / 1000L,
                genre = genre,
                hasLyrics = false,
                trackKey = computeTrackKey("", uri.toString(), stableId)
            )
        }.also {
            runCatching { retriever.release() }
        }.getOrNull()
    }

    suspend fun scanSafIncludedFolders(
        context: Context,
        includedFolderUris: Set<String>,
        existingById: Map<Long, SongEntity>,
        filterConfig: AudioFilterConfig
    ): List<SongEntity> = withContext(Dispatchers.IO) {
        if (includedFolderUris.isEmpty()) return@withContext emptyList()
        val results = mutableListOf<SongEntity>()
        val seenDocUris = HashSet<String>()

        val normalizedBlacklist = filterConfig.extensionBlacklist
            .map { it.trim().trimStart('.').lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        fun walkTree(
            treeUri: Uri,
            documentId: String,
            folderDisplayPath: String,
            depth: Int
        ) {
            if (depth > 5) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            val dirs = mutableListOf<Pair<String, String>>()
            val files = mutableListOf<Triple<String, String, String>>()
            val sizes = mutableMapOf<String, Long>()
            val mods = mutableMapOf<String, Long>()
            var hasNoMedia = false

            runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext()) {
                        val childDocId = cursor.getString(idIdx) ?: continue
                        val displayName = cursor.getString(nameIdx) ?: "Audio"
                        val mime = cursor.getString(mimeIdx) ?: ""

                        if (displayName.equals(".nomedia", ignoreCase = true)) {
                            hasNoMedia = true
                            if (filterConfig.obeyNoMedia) return@use
                            continue
                        }

                        if (displayName.startsWith(".")) continue
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (!displayName.equals("Trash", ignoreCase = true)) {
                                dirs.add(childDocId to displayName)
                            }
                        } else {
                            if (isTrashedPathOrName(folderDisplayPath, displayName)) continue
                            files.add(Triple(childDocId, displayName, mime))
                            sizes[childDocId] = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                            mods[childDocId] = if (modIdx >= 0) cursor.getLong(modIdx) / 1000L else System.currentTimeMillis() / 1000L
                        }
                    }
                }
            }

            if (filterConfig.obeyNoMedia && hasNoMedia) return

            for ((childDocId, displayName) in dirs) {
                walkTree(treeUri, childDocId, "$folderDisplayPath/$displayName", depth + 1)
            }

            for ((childDocId, displayName, mime) in files) {
                val ext = displayName.substringAfterLast('.', "").lowercase()
                if (ext.isNotEmpty() && ext in normalizedBlacklist) continue
                val isAudio = mime.startsWith("audio/") || mime == "application/ogg" || ext in supportedExtensions
                if (!isAudio) continue

                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
                val docUriStr = docUri.toString()
                if (!seenDocUris.add(docUriStr)) continue

                val sizeBytes = sizes[childDocId] ?: 0L
                if (filterConfig.minSizeBytes > 0L && sizeBytes in 1 until filterConfig.minSizeBytes) continue
                if (folderDisplayPath in filterConfig.excludedFolders) continue

                val stableId = -kotlin.math.abs(docUriStr.hashCode().toLong()).coerceAtLeast(100L)
                val existing = existingById[stableId]
                val lastModSec = mods[childDocId] ?: (System.currentTimeMillis() / 1000L)

                if (existing != null &&
                    existing.dateModifiedSec == lastModSec &&
                    existing.sizeBytes == sizeBytes &&
                    existing.durationMs >= filterConfig.minDurationMs
                ) {
                    val ensuredKey = existing.trackKey.ifBlank { computeTrackKey("", docUriStr, stableId) }
                    results.add(if (existing.trackKey == ensuredKey) existing else existing.copy(trackKey = ensuredKey))
                    continue
                }

                val retriever = android.media.MediaMetadataRetriever()
                val parsed = runCatching {
                    retriever.setDataSource(context, docUri)
                    val durationMs = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    if (durationMs < filterConfig.minDurationMs) return@runCatching null
                    val title = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE)
                        ?.takeIf { it.isNotBlank() } ?: displayName.substringBeforeLast('.').ifBlank { displayName }
                    val artist = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                    val album = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: folderDisplayPath.substringAfterLast('/')
                    val genre = normalizeGenre(retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_GENRE))
                    val folderName = folderDisplayPath.substringAfterLast('/').ifBlank { "Added Folder" }

                    SongEntity(
                        id = stableId,
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = -kotlin.math.abs(album.lowercase().hashCode().toLong()).coerceAtLeast(100L),
                        artistId = -kotlin.math.abs(artist.lowercase().hashCode().toLong()).coerceAtLeast(100L),
                        durationMs = durationMs,
                        contentUri = docUriStr,
                        filePath = "",
                        folderPath = folderDisplayPath,
                        folderName = folderName,
                        mimeType = mime.ifBlank { "audio/*" },
                        sizeBytes = sizeBytes,
                        dateAddedSec = lastModSec,
                        dateModifiedSec = lastModSec,
                        genre = genre,
                        playCount = existing?.playCount ?: 0,
                        lastPlayedAt = existing?.lastPlayedAt ?: 0L,
                        isFavorite = existing?.isFavorite ?: false,
                        hasLyrics = existing?.hasLyrics ?: false,
                        isTrashed = existing?.isTrashed ?: false,
                        trashedAt = existing?.trashedAt ?: 0L,
                        isHidden = existing?.isHidden ?: false,
                        mood = existing?.mood ?: "",
                        rating = existing?.rating ?: 0,
                        lastPlaybackPositionMs = existing?.lastPlaybackPositionMs ?: 0L,
                        trackKey = computeTrackKey("", docUriStr, stableId),
                        customAccentArgb = existing?.customAccentArgb ?: 0L
                    )
                }.also { runCatching { retriever.release() } }.getOrNull()

                if (parsed != null) results.add(parsed)
            }
        }

        includedFolderUris.forEach { uriStr ->
            runCatching {
                val treeUri = Uri.parse(uriStr)
                val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val rootName = treeDocId.substringAfter(':', treeDocId).substringAfterLast('/').ifBlank { "Custom" }
                walkTree(treeUri, treeDocId, "/Added Folders/$rootName", depth = 0)
            }
        }
        results
    }
}
