package dev.sagor.mika.cache

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Centralized, persistent, versioned, thread-safe disk cache rooted directly inside `CacheStorage.baseDir(context)`.
 *
 * Design guarantees:
 * - Stored in app-specific external files storage (`getExternalFilesDir(null)`, with `filesDir` fallback),
 *   so Android's "Clear cache" action never wipes extracted artifacts unexpectedly.
 * - Never wipes the entire cache on startup; only migrates/invalidates an individual category if its schema version bumps.
 * - Enforces atomic temp-file writes, TTL expiration checks, per-key Mutex coalescing (single-flight),
 *   and throttled background LRU eviction to keep disk usage bounded cleanly.
 * - Never manages or deletes user-authored assets (`custom_artwork`, `lyrics`, `app_icon`, `fonts`, backups).
 */
object MikaPersistentCache {

    enum class CacheCategory(
        val folderName: String,
        val schemaVersion: Int,
        val defaultMaxBytes: Long,
        val defaultTtlMs: Long
    ) {
        ARTWORK(
            folderName = "artwork",
            schemaVersion = 1,
            defaultMaxBytes = 96L * 1024L * 1024L,
            defaultTtlMs = 30L * 86_400_000L
        ),
        COIL_DISK(
            folderName = "coil_disk",
            schemaVersion = 1,
            defaultMaxBytes = 64L * 1024L * 1024L,
            defaultTtlMs = 0L
        ),
        VIDEO_THUMBS(
            folderName = "video_thumbs",
            schemaVersion = 2,
            defaultMaxBytes = 48L * 1024L * 1024L,
            defaultTtlMs = 30L * 86_400_000L
        ),
        WAVEFORMS(
            folderName = "waveforms",
            schemaVersion = 2,
            defaultMaxBytes = 12L * 1024L * 1024L,
            defaultTtlMs = 0L
        ),
        METADATA(
            folderName = "metadata",
            schemaVersion = 1,
            defaultMaxBytes = 8L * 1024L * 1024L,
            defaultTtlMs = 14L * 86_400_000L
        ),
        LYRICS(
            folderName = "lyrics",
            schemaVersion = 1,
            defaultMaxBytes = 8L * 1024L * 1024L,
            defaultTtlMs = 14L * 86_400_000L
        )
    }

    data class CacheStats(
        val hits: Long,
        val misses: Long,
        val writes: Long,
        val evictions: Long
    )

    private const val LEGACY_ROOT_DIR_NAME = "mika_cache"
    private const val VERSION_MARKER_FILE = ".schema_ver"
    private const val ENVELOPE_MAGIC = 0x4D4B4331 // "MKC1"
    private const val TOUCH_THROTTLE_MS = 60_000L
    private const val MAINTENANCE_COOLDOWN_MS = 20_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val keyMutexes = ConcurrentHashMap<String, Mutex>()
    private val versionChecked = ConcurrentHashMap<String, Boolean>()
    private val customMaxBytes = ConcurrentHashMap<CacheCategory, Long>()
    private val customTtlMs = ConcurrentHashMap<CacheCategory, Long>()
    private val lastMaintenanceMs = ConcurrentHashMap<CacheCategory, Long>()
    private val maintenanceLocks = ConcurrentHashMap<CacheCategory, Any>()
    private val directFileIndex = ConcurrentHashMap<CacheCategory, MutableSet<String>>()
    private val indexLock = Any()

    private val hits = AtomicLong(0L)
    private val misses = AtomicLong(0L)
    private val writes = AtomicLong(0L)
    private val evictions = AtomicLong(0L)

    @Volatile
    private var legacyRootCleaned = false

    @Volatile
    internal var clockMs: () -> Long = { System.currentTimeMillis() }

    fun rootDir(context: Context): File {
        val base = CacheStorage.baseDir(context)
        if (!base.exists()) base.mkdirs()
        if (!legacyRootCleaned) {
            legacyRootCleaned = true
            val legacy = File(base, LEGACY_ROOT_DIR_NAME)
            if (legacy.exists()) {
                runCatching { legacy.deleteRecursively() }
            }
        }
        return base
    }

    fun categoryDir(context: Context, category: CacheCategory): File {
        val dir = File(rootDir(context), category.folderName)
        ensureCategorySchema(dir, category)
        return dir
    }

    private fun ensureCategorySchema(dir: File, category: CacheCategory) {
        val dirPath = dir.absolutePath
        if (versionChecked[dirPath] == true && dir.exists()) return
        synchronized(this) {
            if (!dir.exists()) {
                dir.mkdirs()
            }
            val marker = File(dir, VERSION_MARKER_FILE)
            val storedVersion = runCatching {
                if (marker.exists()) marker.readText().trim().toIntOrNull() else null
            }.getOrNull()
            if (storedVersion != null && storedVersion != category.schemaVersion) {
                // Schema bumped for this category only — purge stale files cleanly without touching other categories.
                dir.listFiles()?.forEach { child ->
                    if (child.name != VERSION_MARKER_FILE) {
                        child.deleteRecursively()
                    }
                }
                directFileIndex.remove(category)
            }
            if (storedVersion != category.schemaVersion || !marker.exists()) {
                runCatching { marker.writeText(category.schemaVersion.toString()) }
            }
            versionChecked[dirPath] = true
        }
    }

    fun getCategoryMaxSizeBytes(category: CacheCategory): Long =
        customMaxBytes[category] ?: category.defaultMaxBytes

    fun setCategoryMaxSizeBytes(category: CacheCategory, maxBytes: Long) {
        if (maxBytes <= 0L) customMaxBytes.remove(category) else customMaxBytes[category] = maxBytes
    }

    fun getCategoryTtlMs(category: CacheCategory): Long =
        customTtlMs[category] ?: category.defaultTtlMs

    fun setCategoryTtlMs(category: CacheCategory, ttlMs: Long) {
        if (ttlMs < 0L) customTtlMs.remove(category) else customTtlMs[category] = ttlMs
    }

    fun getStats(): CacheStats = CacheStats(
        hits = hits.get(),
        misses = misses.get(),
        writes = writes.get(),
        evictions = evictions.get()
    )

    internal fun resetStatsForTests() {
        hits.set(0L)
        misses.set(0L)
        writes.set(0L)
        evictions.set(0L)
        versionChecked.clear()
        lastMaintenanceMs.clear()
        directFileIndex.clear()
    }

    fun mutexFor(category: CacheCategory, key: String): Mutex {
        if (keyMutexes.size > 1024) {
            keyMutexes.keys.take(256).forEach { candidate ->
                val m = keyMutexes[candidate]
                if (m != null && !m.isLocked) keyMutexes.remove(candidate, m)
            }
        }
        return keyMutexes.getOrPut("${category.folderName}:$key") { Mutex() }
    }

    suspend fun <T> withKeyLock(category: CacheCategory, key: String, block: suspend () -> T): T {
        return mutexFor(category, key).withLock { block() }
    }

    /**
     * Looks up a structured enveloped entry, verifying schema version and TTL expiration.
     */
    suspend fun getBytes(
        context: Context,
        category: CacheCategory,
        key: String
    ): ByteArray? = withContext(Dispatchers.IO) {
        getBytesSync(context, category, key)
    }

    fun getBytesSync(
        context: Context,
        category: CacheCategory,
        key: String
    ): ByteArray? {
        val file = envelopeFile(context, category, key)
        if (!file.exists() || !file.isFile) {
            misses.incrementAndGet()
            return null
        }
        if (file.length() < 20L) {
            runCatching { file.delete() }
            misses.incrementAndGet()
            return null
        }
        val ttl = getCategoryTtlMs(category)
        val now = clockMs()
        val raw = runCatching { file.readBytes() }.getOrNull() ?: run {
            misses.incrementAndGet()
            return null
        }
        val parsed = unwrapEnvelope(raw, category.schemaVersion, ttl, now)
        if (parsed == null) {
            runCatching { file.delete() }
            misses.incrementAndGet()
            return null
        }
        touchIfStale(file, now)
        hits.incrementAndGet()
        return parsed
    }

    /**
     * Atomically writes a structured enveloped entry with schema version & creation timestamp.
     */
    suspend fun putBytes(
        context: Context,
        category: CacheCategory,
        key: String,
        payload: ByteArray
    ): Boolean = withContext(Dispatchers.IO) {
        putBytesSync(context, category, key, payload)
    }

    fun putBytesSync(
        context: Context,
        category: CacheCategory,
        key: String,
        payload: ByteArray
    ): Boolean {
        val dir = categoryDir(context, category)
        val target = envelopeFile(context, category, key)
        val now = clockMs()
        val wrapped = wrapEnvelope(category.schemaVersion, now, payload)
        val ok = writeBytesAtomic(dir, target, wrapped, now)
        if (ok) {
            writes.incrementAndGet()
            scheduleMaintenance(context, category)
        }
        return ok
    }

    /**
     * Single-flight cache lookup or compute: prevents concurrent duplicate work for the same key.
     */
    suspend fun getOrPutBytes(
        context: Context,
        category: CacheCategory,
        key: String,
        producer: suspend () -> ByteArray?
    ): ByteArray? {
        getBytes(context, category, key)?.let { return it }
        return withKeyLock(category, key) {
            getBytes(context, category, key)?.let { return@withKeyLock it }
            val generated = producer() ?: return@withKeyLock null
            putBytes(context, category, key, generated)
            generated
        }
    }

    /**
     * Direct file API for media decoders (JPEG artwork, video thumbs) that benefit from File paths.
     */
    fun getDirectFile(
        context: Context,
        category: CacheCategory,
        fileName: String
    ): File = File(categoryDir(context, category), sanitizeFileName(fileName))

    fun getValidDirectFile(
        context: Context,
        category: CacheCategory,
        fileName: String
    ): File? {
        val file = getDirectFile(context, category, fileName)
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            return null
        }
        val ttl = getCategoryTtlMs(category)
        val now = clockMs()
        if (ttl > 0L && now - file.lastModified() > ttl) {
            runCatching { file.delete() }
            misses.incrementAndGet()
            return null
        }
        touchIfStale(file, now)
        hits.incrementAndGet()
        return file
    }

    fun writeDirectFileAtomic(
        context: Context,
        category: CacheCategory,
        fileName: String,
        writer: (FileOutputStream) -> Unit
    ): File? {
        val dir = categoryDir(context, category)
        val dest = getDirectFile(context, category, fileName)
        val tmp = File(dir, ".${dest.name}.${UUID.randomUUID().toString().take(8)}.tmp")
        return try {
            FileOutputStream(tmp).use { fos ->
                writer(fos)
                fos.fd.sync()
            }
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            val now = clockMs()
            runCatching { dest.setLastModified(now) }
            directFileIndex[category]?.add(dest.name)
            writes.incrementAndGet()
            scheduleMaintenance(context, category)
            dest
        } catch (_: Throwable) {
            runCatching { tmp.delete() }
            null
        }
    }

    private fun ensureDirectFileIndex(context: Context, category: CacheCategory): MutableSet<String> {
        directFileIndex[category]?.let { return it }
        return synchronized(indexLock) {
            directFileIndex[category]?.let { return@synchronized it }
            val dir = categoryDir(context, category)
            val set = ConcurrentHashMap.newKeySet<String>()
            dir.list()?.forEach { name ->
                if (name != VERSION_MARKER_FILE && !name.endsWith(".tmp") && !name.startsWith(".")) {
                    set.add(name)
                }
            }
            directFileIndex[category] = set
            set
        }
    }

    fun invalidateKey(context: Context, category: CacheCategory, key: String): Boolean {
        val envelope = envelopeFile(context, category, key)
        val direct = getDirectFile(context, category, key)
        var removed = false
        if (envelope.exists()) removed = envelope.delete() || removed
        if (direct.exists()) {
            removed = direct.delete() || removed
            directFileIndex[category]?.remove(direct.name)
        }
        return removed
    }

    fun invalidatePrefix(
        context: Context,
        category: CacheCategory,
        filePrefix: String,
        excludeFileName: String? = null
    ): Int {
        val dir = File(rootDir(context), category.folderName)
        if (!dir.exists()) return 0
        val index = ensureDirectFileIndex(context, category)
        val safeExclude = excludeFileName?.let { sanitizeFileName(it) }
        val candidates = index.filter { name ->
            name.startsWith(filePrefix) && name != safeExclude
        }
        if (candidates.isEmpty()) return 0
        var count = 0
        for (name in candidates) {
            val f = File(dir, name)
            if (!f.exists() || (f.isFile && f.delete())) {
                index.remove(name)
                count++
            }
        }
        return count
    }

    fun clearCategory(context: Context, category: CacheCategory): Long {
        directFileIndex.remove(category)
        val dir = File(rootDir(context), category.folderName)
        if (!dir.exists()) return 0L
        return clearDirectoryContents(dir, preserveMarker = true)
    }

    private fun clearDirectoryContents(dir: File, preserveMarker: Boolean): Long {
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            if (preserveMarker && child.name == VERSION_MARKER_FILE) return@forEach
            if (child.isDirectory) {
                freed += clearDirectoryContents(child, preserveMarker = false)
                child.delete()
            } else {
                freed += child.length()
                child.delete()
            }
        }
        return freed
    }

    fun clearAll(context: Context): Long {
        var freed = 0L
        CacheCategory.entries.forEach { cat ->
            // COIL_DISK is managed by Coil's live ImageLoader (cleared via diskCache.clear())
            if (cat != CacheCategory.COIL_DISK) {
                freed += clearCategory(context, cat)
            }
        }
        return freed
    }

    fun calculateCategorySizeBytes(context: Context, category: CacheCategory): Long {
        val dir = File(rootDir(context), category.folderName)
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (!f.isFile || f.name == VERSION_MARKER_FILE || f.name.endsWith(".tmp")) return@forEach
            if (category == CacheCategory.COIL_DISK &&
                (f.name == "journal" || f.name == "journal.tmp" || f.name == "journal.bkp")
            ) {
                return@forEach
            }
            total += f.length()
        }
        return total
    }

    fun calculateTotalSizeBytes(context: Context): Long {
        var total = 0L
        CacheCategory.entries.forEach { cat ->
            total += calculateCategorySizeBytes(context, cat)
        }
        return total
    }

    fun scheduleMaintenance(context: Context, category: CacheCategory) {
        val now = clockMs()
        val prev = lastMaintenanceMs[category] ?: 0L
        if (now - prev < MAINTENANCE_COOLDOWN_MS) return
        lastMaintenanceMs[category] = now
        val appContext = context.applicationContext
        scope.launch {
            enforceCategoryMaintenance(appContext, category)
        }
    }

    suspend fun runStartupMaintenance(context: Context) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        CacheCategory.entries.forEach { cat ->
            if (cat != CacheCategory.COIL_DISK) {
                enforceCategoryMaintenance(appContext, cat)
            }
        }
    }

    fun enforceCategoryMaintenance(context: Context, category: CacheCategory): Long {
        if (category == CacheCategory.COIL_DISK) return 0L
        val lock = maintenanceLocks.getOrPut(category) { Any() }
        synchronized(lock) {
            val dir = categoryDir(context, category)
            val now = clockMs()
            val ttl = getCategoryTtlMs(category)
            val maxBytes = getCategoryMaxSizeBytes(category)
            var freedBytes = 0L

            val survivors = ArrayList<File>()
            dir.listFiles()?.forEach { file ->
                val name = file.name
                if (name == VERSION_MARKER_FILE) return@forEach
                if (name.endsWith(".tmp") || (name.startsWith(".") && name.contains(".tmp"))) {
                    if (now - file.lastModified() > 60_000L) {
                        freedBytes += file.length()
                        file.delete()
                    }
                    return@forEach
                }
                if (!file.isFile) return@forEach
                if (ttl > 0L && (now - file.lastModified()) > ttl) {
                    freedBytes += file.length()
                    if (file.delete()) {
                        directFileIndex[category]?.remove(name)
                        evictions.incrementAndGet()
                    }
                    return@forEach
                }
                survivors.add(file)
            }

            var currentSize = survivors.sumOf { it.length() }
            if (currentSize > maxBytes) {
                val targetBytes = (maxBytes * 85L) / 100L
                // LRU eviction: oldest modified/accessed first
                survivors.sortBy { it.lastModified() }
                for (file in survivors) {
                    if (currentSize <= targetBytes) break
                    val len = file.length()
                    if (file.delete()) {
                        directFileIndex[category]?.remove(file.name)
                        currentSize -= len
                        freedBytes += len
                        evictions.incrementAndGet()
                    }
                }
            }
            return freedBytes
        }
    }

    private fun touchIfStale(file: File, now: Long) {
        if (now - file.lastModified() > TOUCH_THROTTLE_MS) {
            runCatching { file.setLastModified(now) }
        }
    }

    private fun envelopeFile(context: Context, category: CacheCategory, key: String): File {
        val safeKey = sanitizeKeyHash(key)
        return File(categoryDir(context, category), "$safeKey.mkc")
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    private fun sanitizeKeyHash(key: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(32)
        for (i in 0 until 16) {
            val b = digest[i].toInt() and 0xFF
            sb.append(HEX_CHARS[b ushr 4])
            sb.append(HEX_CHARS[b and 0x0F])
        }
        return sb.toString()
    }

    private fun wrapEnvelope(version: Int, timestampMs: Long, payload: ByteArray): ByteArray {
        val baos = ByteArrayOutputStream(20 + payload.size)
        DataOutputStream(baos).use { dos ->
            dos.writeInt(ENVELOPE_MAGIC)
            dos.writeInt(version)
            dos.writeLong(timestampMs)
            dos.writeInt(payload.size)
            dos.write(payload)
        }
        return baos.toByteArray()
    }

    private fun unwrapEnvelope(
        raw: ByteArray,
        expectedVersion: Int,
        ttlMs: Long,
        nowMs: Long
    ): ByteArray? {
        return runCatching {
            DataInputStream(ByteArrayInputStream(raw)).use { dis ->
                val magic = dis.readInt()
                if (magic != ENVELOPE_MAGIC) return@runCatching null
                val ver = dis.readInt()
                if (ver != expectedVersion) return@runCatching null
                val createdAtMs = dis.readLong()
                if (ttlMs > 0L && (nowMs - createdAtMs) > ttlMs) return@runCatching null
                val len = dis.readInt()
                if (len < 0 || len > raw.size - 20) return@runCatching null
                val out = ByteArray(len)
                dis.readFully(out)
                out
            }
        }.getOrNull()
    }

    private fun writeBytesAtomic(dir: File, target: File, bytes: ByteArray, timestampMs: Long): Boolean {
        val tmp = File(dir, ".${target.name}.${UUID.randomUUID().toString().take(8)}.tmp")
        return try {
            FileOutputStream(tmp).use { fos ->
                fos.write(bytes)
                fos.flush()
                fos.fd.sync()
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            runCatching { target.setLastModified(timestampMs) }
            true
        } catch (_: Throwable) {
            runCatching { tmp.delete() }
            false
        }
    }

    private val HEX_CHARS = "0123456789abcdef".toCharArray()
}
