package dev.sagor.mika.youtube.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Minimal client for the official YouTube Data API v3 (read-only, API key based).
 *
 * - Uses plain [HttpURLConnection], so no new dependency is needed.
 * - Every failure is surfaced as an [IOException] with a short, user-friendly message,
 *   which the cache layer already knows how to display.
 * - Quota costs (per call): search = 100 units, videos / channels / playlists / playlistItems = 1 unit.
 */
class YouTubeApiClient(private val apiKey: String) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun get(endpoint: String, params: Map<String, String>): JsonObject =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) {
                throw IOException("YouTube API key is missing in this build.")
            }

            val query = buildString {
                params.forEach { (name, value) ->
                    append(URLEncoder.encode(name, "UTF-8"))
                    append('=')
                    append(URLEncoder.encode(value, "UTF-8"))
                    append('&')
                }
                append("key=")
                append(URLEncoder.encode(apiKey, "UTF-8"))
            }

            val connection = (URL("$BASE_URL/$endpoint?$query").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
            }

            try {
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    throw IOException(describeError(code, body))
                }
                runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
                    ?: throw IOException("Unexpected response from YouTube.")
            } finally {
                connection.disconnect()
            }
        }

    private fun describeError(code: Int, body: String): String {
        val error = (runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject)?.obj("error")
        val reason = error?.arr("errors")?.firstOrNull()
            ?.let { it as? JsonObject }
            ?.str("reason")
        val message = error?.str("message")
        return when {
            reason == "quotaExceeded" || reason == "dailyLimitExceeded" || reason == "rateLimitExceeded" ->
                "YouTube daily quota reached. Saved content is still available; try again later."
            reason == "keyInvalid" || message?.contains("API key not valid", ignoreCase = true) == true ->
                "The YouTube API key in this build is not valid."
            reason == "accessNotConfigured" || reason == "forbidden" ->
                message ?: "YouTube API access was denied."
            code == 404 -> "YouTube could not find that item."
            else -> message ?: "YouTube request failed ($code)."
        }
    }

    private companion object {
        const val BASE_URL = "https://www.googleapis.com/youtube/v3"
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 20_000
    }
}
