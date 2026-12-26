package dev.sagor.mika.data.radio

import dev.sagor.mika.model.RadioSearchMode
import dev.sagor.mika.model.RadioStation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

class RadioBrowserApi(
    private val hosts: List<String> = DEFAULT_HOSTS
) {
    private data class CacheEntry(
        val stations: List<RadioStation>,
        val savedAtMs: Long
    )

    @Volatile
    private var preferredHostIndex: Int = 0
    private val responseCache = ConcurrentHashMap<String, CacheEntry>()

    companion object {
        val DEFAULT_HOSTS = listOf(
            "https://de1.api.radio-browser.info",
            "https://nl1.api.radio-browser.info",
            "https://at1.api.radio-browser.info"
        )
        private const val USER_AGENT = "MikaPlayer/1.0 (Android)"
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val READ_TIMEOUT_MS = 7_000
        private const val DEFAULT_LIMIT = 40
        private const val CACHE_TTL_MS = 5 * 60_000L
        private const val MAX_CACHE_ENTRIES = 32

        private val UNSUPPORTED_PLAYLIST_SUFFIXES = listOf(".pls", ".asx", ".wax", ".wpl", ".ram")

        private fun isUnsupportedPlaylistUrl(url: String): Boolean {
            val clean = url.substringBefore('?').substringBefore('#').lowercase()
            return UNSUPPORTED_PLAYLIST_SUFFIXES.any { clean.endsWith(it) }
        }

        fun parseStationsJson(
            json: String,
            expectedCountryCode: String? = null
        ): List<RadioStation> {
            val trimmed = json.trim()
            if (trimmed.isEmpty() || !trimmed.startsWith("[")) return emptyList()
            val array = runCatching { JSONArray(trimmed) }.getOrNull() ?: return emptyList()
            val normalizedExpected = expectedCountryCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
            val result = ArrayList<RadioStation>(array.length())
            val seenUrls = HashSet<String>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.has("lastcheckok") && obj.optInt("lastcheckok", 1) == 0) continue
                val stationCountryCode = obj.optString("countrycode").trim()
                if (normalizedExpected != null &&
                    stationCountryCode.isNotEmpty() &&
                    !stationCountryCode.equals(normalizedExpected, ignoreCase = true)
                ) continue
                val uuid = obj.optString("stationuuid").trim()
                val name = obj.optString("name").trim()
                val resolvedUrl = obj.optString("url_resolved").trim()
                val rawUrl = obj.optString("url").trim()
                val streamUrl = when {
                    resolvedUrl.isNotBlank() && !isUnsupportedPlaylistUrl(resolvedUrl) -> resolvedUrl
                    rawUrl.isNotBlank() && !isUnsupportedPlaylistUrl(rawUrl) -> rawUrl
                    else -> ""
                }
                if (uuid.isEmpty() || name.isEmpty() || streamUrl.isEmpty()) continue
                if (!streamUrl.startsWith("http://", ignoreCase = true) &&
                    !streamUrl.startsWith("https://", ignoreCase = true)
                ) continue
                if (!seenUrls.add(streamUrl.lowercase())) continue
                result.add(
                    RadioStation(
                        stationUuid = uuid,
                        name = name,
                        streamUrl = streamUrl,
                        country = obj.optString("country").trim(),
                        countryCode = stationCountryCode,
                        tags = obj.optString("tags").trim(),
                        faviconUrl = obj.optString("favicon").trim(),
                        bitrate = obj.optInt("bitrate", 0).coerceAtLeast(0),
                        codec = obj.optString("codec").trim(),
                        homepage = obj.optString("homepage").trim(),
                        votes = obj.optInt("votes", 0).coerceAtLeast(0)
                    )
                )
            }
            return result
        }
    }

    suspend fun fetchTopStations(
        limit: Int = DEFAULT_LIMIT,
        forceRefresh: Boolean = false
    ): Result<List<RadioStation>> =
        fetchPath(
            path = "/json/stations/topclick?limit=$limit&hidebroken=true&order=clickcount&reverse=true",
            forceRefresh = forceRefresh
        )

    suspend fun fetchByCountryCode(
        countryCode: String,
        limit: Int = DEFAULT_LIMIT,
        forceRefresh: Boolean = false
    ): Result<List<RadioStation>> {
        val code = countryCode.trim().uppercase()
        return fetchPath(
            path = "/json/stations/bycountrycodeexact/${encodeSegment(code)}?limit=$limit&hidebroken=true&order=clickcount&reverse=true",
            expectedCountryCode = code,
            forceRefresh = forceRefresh
        )
    }

    suspend fun fetchByCountry(
        country: String,
        limit: Int = DEFAULT_LIMIT,
        forceRefresh: Boolean = false
    ): Result<List<RadioStation>> {
        val encoded = encodeSegment(country.trim())
        val exact = fetchPath(
            path = "/json/stations/bycountryexact/$encoded?limit=$limit&hidebroken=true&order=clickcount&reverse=true",
            forceRefresh = forceRefresh
        )
        if (exact.isSuccess && exact.getOrNull().orEmpty().isNotEmpty()) return exact
        return fetchPath(
            path = "/json/stations/bycountry/$encoded?limit=$limit&hidebroken=true&order=clickcount&reverse=true",
            forceRefresh = forceRefresh
        )
    }

    suspend fun fetchByTag(
        tag: String,
        limit: Int = DEFAULT_LIMIT,
        forceRefresh: Boolean = false
    ): Result<List<RadioStation>> {
        val encoded = encodeSegment(tag.trim().lowercase())
        return fetchPath(
            path = "/json/stations/bytag/$encoded?limit=$limit&hidebroken=true&order=clickcount&reverse=true",
            forceRefresh = forceRefresh
        )
    }

    suspend fun searchStations(
        query: String,
        mode: RadioSearchMode,
        limit: Int = DEFAULT_LIMIT
    ): Result<List<RadioStation>> {
        val clean = query.trim()
        if (clean.isEmpty()) return Result.success(emptyList())
        val encoded = encodeQuery(clean)
        val path = when (mode) {
            RadioSearchMode.NAME ->
                "/json/stations/search?name=$encoded&limit=$limit&hidebroken=true&order=clickcount&reverse=true"
            RadioSearchMode.COUNTRY ->
                "/json/stations/bycountryexact/${encodeSegment(clean)}?limit=$limit&hidebroken=true&order=clickcount&reverse=true"
            RadioSearchMode.TAG ->
                "/json/stations/bytag/${encodeSegment(clean.lowercase())}?limit=$limit&hidebroken=true&order=clickcount&reverse=true"
            RadioSearchMode.ALL ->
                "/json/stations/search?name=$encoded&limit=$limit&hidebroken=true&order=clickcount&reverse=true"
        }
        val primary = fetchPath(path)
        if (mode == RadioSearchMode.COUNTRY && primary.isSuccess && primary.getOrNull().orEmpty().isEmpty()) {
            return fetchPath("/json/stations/bycountry/${encodeSegment(clean)}?limit=$limit&hidebroken=true&order=clickcount&reverse=true")
        }
        if (mode != RadioSearchMode.ALL) return primary
        val primaryList = primary.getOrNull().orEmpty()
        if (primaryList.size >= 8) return primary
        val (byTag, byCountry) = coroutineScope {
            val tagDeferred = async {
                fetchPath("/json/stations/bytag/${encodeSegment(clean.lowercase())}?limit=20&hidebroken=true&order=clickcount&reverse=true")
                    .getOrNull().orEmpty()
            }
            val countryDeferred = async {
                fetchPath("/json/stations/bycountry/${encodeSegment(clean)}?limit=20&hidebroken=true&order=clickcount&reverse=true")
                    .getOrNull().orEmpty()
            }
            tagDeferred.await() to countryDeferred.await()
        }
        val merged = LinkedHashMap<String, RadioStation>()
        (primaryList + byTag + byCountry).forEach { station ->
            merged.putIfAbsent(station.stationUuid, station)
        }
        return if (merged.isEmpty() && primary.isFailure) primary else Result.success(merged.values.toList())
    }

    private fun orderedHostIndices(): List<Int> {
        if (hosts.isEmpty()) return emptyList()
        val start = preferredHostIndex.coerceIn(0, hosts.lastIndex)
        return List(hosts.size) { offset -> (start + offset) % hosts.size }
    }

    private fun getCachedStations(key: String): List<RadioStation>? {
        val entry = responseCache[key] ?: return null
        if (System.currentTimeMillis() - entry.savedAtMs > CACHE_TTL_MS) {
            responseCache.remove(key)
            return null
        }
        return entry.stations
    }

    private fun putCachedStations(key: String, stations: List<RadioStation>) {
        if (responseCache.size >= MAX_CACHE_ENTRIES) {
            val oldest = responseCache.entries.minByOrNull { it.value.savedAtMs }?.key
            if (oldest != null) responseCache.remove(oldest)
        }
        responseCache[key] = CacheEntry(stations, System.currentTimeMillis())
    }

    private suspend fun fetchPath(
        path: String,
        expectedCountryCode: String? = null,
        forceRefresh: Boolean = false
    ): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val cacheKey = "${expectedCountryCode.orEmpty()}|$path"
        if (!forceRefresh) {
            getCachedStations(cacheKey)?.let { return@withContext Result.success(it) }
        }
        var lastError: Throwable? = null
        for (hostIdx in orderedHostIndices()) {
            val host = hosts[hostIdx]
            val result = runCatching {
                val url = URL("$host$path")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    useCaches = !forceRefresh
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Connection", "keep-alive")
                }
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        error("Radio API HTTP $code")
                    }
                    BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8), 16 * 1024).use { reader ->
                        parseStationsJson(reader.readText(), expectedCountryCode = expectedCountryCode)
                    }
                } finally {
                    conn.disconnect()
                }
            }
            if (result.isSuccess) {
                preferredHostIndex = hostIdx
                result.getOrNull()?.let { putCachedStations(cacheKey, it) }
                return@withContext result
            }
            lastError = result.exceptionOrNull()
        }
        Result.failure(lastError ?: IllegalStateException("Unable to reach Radio Browser API"))
    }

    private fun encodeQuery(value: String): String =
        URLEncoder.encode(value, "UTF-8")

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
