package dev.sagor.mika.youtube.data.auth

import dev.sagor.mika.youtube.model.Account
import dev.sagor.mika.youtube.model.Channel
import dev.sagor.mika.youtube.model.Playlist
import dev.sagor.mika.youtube.model.PlaylistItem
import dev.sagor.mika.youtube.model.PlaylistPrivacy
import dev.sagor.mika.youtube.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

/**
 * Authenticated InnerTube JSON client using captured browser session cookies and the
 * `SAPISIDHASH` authorization header required by `www.youtube.com/youtubei/v1/`.
 *
 * Cookies and authorization headers are strictly scoped to authenticated account calls and are
 * never logged or passed to anonymous NewPipeExtractor stream resolution.
 */
class InnerTubeAuthClient(
    private val httpClient: OkHttpClient,
    private val cookieJar: EncryptedCookieJar,
    private val clockSec: () -> Long = { System.currentTimeMillis() / 1000L }
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun isAuthenticated(): Boolean = cookieJar.hasRequiredSessionCookies()

    suspend fun fetchAccountInfo(): Account? = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) return@withContext null
        val menuPayload = postInnerTube("account/account_menu", buildContextBody()) ?: return@withContext null
        parseAccountFromMenu(menuPayload)?.let { return@withContext it }

        val listPayload = postInnerTube("account/accounts_list", buildContextBody()) ?: return@withContext null
        parseAccountFromMenu(listPayload)
    }

    suspend fun fetchHomeFeed(): List<Video> = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) return@withContext emptyList()
        val body = buildContextBody { put("browseId", "FEwhat_to_watch") }
        val response = postInnerTube("browse", body) ?: return@withContext emptyList()
        val videos = mutableListOf<Video>()
        collectVideoRenderers(response, videos, category = "For You", limit = 40)
        videos.distinctBy { it.id }
    }

    suspend fun fetchSubscribedChannels(): List<Channel> = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) return@withContext emptyList()
        val body = buildContextBody { put("browseId", "FEchannels") }
        val response = postInnerTube("browse", body) ?: return@withContext emptyList()
        val channels = mutableListOf<Channel>()
        collectChannelRenderers(response, channels, limit = 100)
        channels.distinctBy { it.id }
    }

    suspend fun fetchUserPlaylists(): List<Playlist> = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) return@withContext emptyList()
        val body = buildContextBody { put("browseId", "FEplaylist_aggregation") }
        val response = postInnerTube("browse", body)
            ?: postInnerTube("browse", buildContextBody { put("browseId", "FElibrary") })
            ?: return@withContext emptyList()
        val playlists = mutableListOf<Playlist>()
        collectPlaylistRenderers(response, playlists, limit = 60)
        playlists.distinctBy { it.id }
    }

    suspend fun fetchPlaylistDetail(playlistId: String): Playlist? = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) return@withContext null
        val browseId = if (playlistId.startsWith("VL")) playlistId else "VL$playlistId"
        val body = buildContextBody { put("browseId", browseId) }
        val response = postInnerTube("browse", body) ?: return@withContext null
        val videos = mutableListOf<Video>()
        collectVideoRenderers(response, videos, category = "Playlist", limit = 200)
        if (videos.isEmpty()) return@withContext null
        val now = System.currentTimeMillis()
        val title = findFirstTextByKey(response, "playlistMetadataRenderer", "title")
            ?: findFirstTextByKey(response, "playlistHeaderRenderer", "title")
            ?: playlistId
        val items = videos.distinctBy { it.id }.mapIndexed { idx, v ->
            PlaylistItem(
                id = "yt_it_${playlistId}_${v.id}",
                video = v,
                position = idx,
                addedAt = now
            )
        }
        Playlist(
            id = playlistId,
            title = title,
            description = findFirstTextByKey(response, "playlistMetadataRenderer", "description").orEmpty(),
            coverUrl = items.firstOrNull()?.video?.thumbnailUrl.orEmpty(),
            videoCount = items.size,
            totalDurationText = "",
            privacy = PlaylistPrivacy.PRIVATE,
            isUserOwned = true,
            createdAt = now,
            updatedAt = now,
            items = items,
            cachedAt = now
        )
    }

    suspend fun createPlaylist(
        title: String,
        description: String,
        privacy: PlaylistPrivacy
    ): String? = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) return@withContext null
        val body = buildContextBody {
            put("title", title.trim().ifBlank { "Untitled Playlist" })
            put("description", description.trim())
            put("privacyStatus", privacy.toInnerTubePrivacy())
        }
        val response = postInnerTube("playlist/create", body) ?: return@withContext null
        response.str("playlistId")?.takeIf { it.isNotBlank() }
    }

    suspend fun renamePlaylist(playlistId: String, newTitle: String): Boolean =
        editPlaylist(
            playlistId = playlistId,
            actions = listOf(
                buildJsonObject {
                    put("action", "ACTION_SET_PLAYLIST_NAME")
                    put("playlistName", newTitle.trim())
                }
            )
        )

    suspend fun updatePlaylistDescription(playlistId: String, description: String): Boolean =
        editPlaylist(
            playlistId = playlistId,
            actions = listOf(
                buildJsonObject {
                    put("action", "ACTION_SET_PLAYLIST_DESCRIPTION")
                    put("playlistDescription", description.trim())
                }
            )
        )

    suspend fun updatePlaylistPrivacy(playlistId: String, privacy: PlaylistPrivacy): Boolean =
        editPlaylist(
            playlistId = playlistId,
            actions = listOf(
                buildJsonObject {
                    put("action", "ACTION_SET_PLAYLIST_PRIVACY")
                    put("playlistPrivacy", privacy.toInnerTubePrivacy())
                }
            )
        )

    suspend fun addVideoToPlaylist(playlistId: String, videoId: String): Boolean =
        editPlaylist(
            playlistId = playlistId,
            actions = listOf(
                buildJsonObject {
                    put("action", "ACTION_ADD_VIDEO")
                    put("addedVideoId", videoId)
                }
            )
        )

    suspend fun removeVideoFromPlaylist(playlistId: String, videoId: String): Boolean =
        editPlaylist(
            playlistId = playlistId,
            actions = listOf(
                buildJsonObject {
                    put("action", "ACTION_REMOVE_VIDEO_BY_VIDEO_ID")
                    put("removedVideoId", videoId)
                }
            )
        )

    suspend fun deletePlaylist(playlistId: String): Boolean = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) return@withContext false
        val body = buildContextBody { put("playlistId", playlistId) }
        postInnerTube("playlist/delete", body) != null
    }

    suspend fun setSubscribed(channelId: String, subscribe: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) return@withContext false
        val endpoint = if (subscribe) "subscription/subscribe" else "subscription/unsubscribe"
        val body = buildContextBody {
            put("channelIds", buildJsonArray { add(JsonPrimitive(channelId)) })
        }
        postInnerTube(endpoint, body) != null
    }

    suspend fun setVideoLiked(videoId: String, like: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) return@withContext false
        val endpoint = if (like) "like/like" else "like/removelike"
        val body = buildContextBody {
            put("target", buildJsonObject { put("videoId", videoId) })
        }
        postInnerTube(endpoint, body) != null
    }

    suspend fun setWatchLater(videoId: String, add: Boolean): Boolean =
        if (add) addVideoToPlaylist("WL", videoId) else removeVideoFromPlaylist("WL", videoId)

    private suspend fun editPlaylist(playlistId: String, actions: List<JsonObject>): Boolean =
        withContext(Dispatchers.IO) {
            if (!isAuthenticated() || actions.isEmpty()) return@withContext false
            val body = buildContextBody {
                put("playlistId", playlistId)
                put("actions", JsonArray(actions))
            }
            postInnerTube("playlist/edit", body) != null
        }

    private fun postInnerTube(endpoint: String, body: JsonObject): JsonObject? {
        val sapisid = cookieJar.getSapisid() ?: return null
        val cookieHeader = cookieJar.getCookieHeader()
        if (cookieHeader.isBlank()) return null

        val timestamp = clockSec()
        val authHeader = computeSapisidHash(sapisid = sapisid, origin = ORIGIN, timestampSec = timestamp)
        val requestBody = body.toString().toRequestBody(JSON_MEDIA_TYPE)

        val request = Request.Builder()
            .url("$INNERTUBE_BASE/$endpoint?prettyPrint=false")
            .post(requestBody)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/")
            .header("User-Agent", WEB_USER_AGENT)
            .header("X-Origin", ORIGIN)
            .header("X-Youtube-Client-Name", "1")
            .header("X-Youtube-Client-Version", CLIENT_VERSION)
            .header("X-Goog-AuthUser", "0")
            .header("Cookie", cookieHeader)
            .header("Authorization", authHeader)
            .build()

        return runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val raw = response.body?.string() ?: return@use null
                val obj = json.parseToJsonElement(raw).jsonObject
                if (obj.containsKey("error")) return@use null
                obj
            }
        }.getOrNull()
    }

    private fun buildContextBody(
        extra: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit = {}
    ): JsonObject = buildJsonObject {
        put("context", buildJsonObject {
            put("client", buildJsonObject {
                put("clientName", "WEB")
                put("clientVersion", CLIENT_VERSION)
                put("hl", "en")
                put("gl", Locale.getDefault().country.ifBlank { "US" })
            })
        })
        extra()
    }

    private fun parseAccountFromMenu(root: JsonObject): Account? {
        val header = findFirstObject(root, "activeAccountHeaderRenderer")
            ?: findFirstObject(root, "accountItem")
            ?: return null
        val name = extractText(header["accountName"])
            ?: extractText(header["accountByline"])
            ?: return null
        val email = extractText(header["email"])
            ?: extractText(header["channelHandle"])
            .orEmpty()
        val avatar = header["accountPhoto"]
            ?.jsonObjectOrNull()
            ?.get("thumbnails")
            ?.jsonArrayOrNull()
            ?.lastOrNull()
            ?.jsonObjectOrNull()
            ?.str("url")
            .orEmpty()
        return Account(
            isSignedIn = true,
            name = name,
            email = email,
            avatarUrl = normalizeThumbUrl(avatar)
        )
    }

    private fun collectVideoRenderers(
        node: JsonElement,
        out: MutableList<Video>,
        category: String,
        limit: Int
    ) {
        if (out.size >= limit) return
        when (node) {
            is JsonObject -> {
                val renderer = node["videoRenderer"]?.jsonObjectOrNull()
                    ?: node["playlistVideoRenderer"]?.jsonObjectOrNull()
                    ?: node["compactVideoRenderer"]?.jsonObjectOrNull()
                if (renderer != null) {
                    parseVideoRenderer(renderer, category)?.let { out.add(it) }
                    if (out.size >= limit) return
                }
                node.values.forEach { collectVideoRenderers(it, out, category, limit) }
            }
            is JsonArray -> node.forEach { collectVideoRenderers(it, out, category, limit) }
            else -> Unit
        }
    }

    private fun parseVideoRenderer(r: JsonObject, category: String): Video? {
        val videoId = r.str("videoId")?.takeIf { it.isNotBlank() } ?: return null
        val title = extractText(r["title"])?.takeIf { it.isNotBlank() } ?: return null
        val channelName = extractText(r["ownerText"])
            ?: extractText(r["longBylineText"])
            ?: extractText(r["shortBylineText"])
            ?: "YouTube"
        val channelId = r["ownerText"]?.jsonObjectOrNull()
            ?.get("runs")?.jsonArrayOrNull()?.firstOrNull()?.jsonObjectOrNull()
            ?.get("navigationEndpoint")?.jsonObjectOrNull()
            ?.get("browseEndpoint")?.jsonObjectOrNull()
            ?.str("browseId")
            .orEmpty()
        val thumb = r["thumbnail"]?.jsonObjectOrNull()
            ?.get("thumbnails")?.jsonArrayOrNull()?.lastOrNull()?.jsonObjectOrNull()
            ?.str("url")
            ?.let(::normalizeThumbUrl)
            .orEmpty()
        val durationText = extractText(r["lengthText"]).orEmpty()
        val views = extractText(r["shortViewCountText"])
            ?: extractText(r["viewCountText"])
            .orEmpty()
        val timeAgo = extractText(r["publishedTimeText"]).orEmpty()
        return Video(
            id = videoId,
            title = title,
            channelId = channelId,
            channelName = channelName,
            channelAvatarUrl = "",
            thumbnailUrl = thumb,
            durationText = durationText.ifBlank { if (isLiveRenderer(r)) "LIVE" else "" },
            durationSec = parseDurationSeconds(durationText),
            viewCountText = views,
            timeAgoText = timeAgo,
            description = extractText(r["descriptionSnippet"]).orEmpty(),
            category = category,
            isLive = isLiveRenderer(r),
            cachedAt = System.currentTimeMillis()
        )
    }

    private fun collectChannelRenderers(
        node: JsonElement,
        out: MutableList<Channel>,
        limit: Int
    ) {
        if (out.size >= limit) return
        when (node) {
            is JsonObject -> {
                val renderer = node["channelRenderer"]?.jsonObjectOrNull()
                    ?: node["gridChannelRenderer"]?.jsonObjectOrNull()
                if (renderer != null) {
                    val id = renderer.str("channelId")?.takeIf { it.isNotBlank() }
                    val name = extractText(renderer["title"])?.takeIf { it.isNotBlank() }
                    if (id != null && name != null) {
                        val thumb = renderer["thumbnail"]?.jsonObjectOrNull()
                            ?.get("thumbnails")?.jsonArrayOrNull()?.lastOrNull()?.jsonObjectOrNull()
                            ?.str("url")
                            ?.let(::normalizeThumbUrl)
                            .orEmpty()
                        out.add(
                            Channel(
                                id = id,
                                name = name,
                                handle = extractText(renderer["subscriberCountText"]).orEmpty(),
                                avatarUrl = thumb,
                                bannerUrl = "",
                                subscriberCountText = extractText(renderer["videoCountText"]).orEmpty(),
                                videoCountText = "",
                                isSubscribed = true,
                                hasNewVideo = false,
                                cachedAt = System.currentTimeMillis()
                            )
                        )
                    }
                    if (out.size >= limit) return
                }
                node.values.forEach { collectChannelRenderers(it, out, limit) }
            }
            is JsonArray -> node.forEach { collectChannelRenderers(it, out, limit) }
            else -> Unit
        }
    }

    private fun collectPlaylistRenderers(
        node: JsonElement,
        out: MutableList<Playlist>,
        limit: Int
    ) {
        if (out.size >= limit) return
        when (node) {
            is JsonObject -> {
                val renderer = node["gridPlaylistRenderer"]?.jsonObjectOrNull()
                    ?: node["playlistRenderer"]?.jsonObjectOrNull()
                if (renderer != null) {
                    val id = renderer.str("playlistId")?.takeIf { it.isNotBlank() }
                    val title = extractText(renderer["title"])?.takeIf { it.isNotBlank() }
                    if (id != null && title != null) {
                        val cover = renderer["thumbnail"]?.jsonObjectOrNull()
                            ?.get("thumbnails")?.jsonArrayOrNull()?.lastOrNull()?.jsonObjectOrNull()
                            ?.str("url")
                            ?.let(::normalizeThumbUrl)
                            .orEmpty()
                        val count = extractText(renderer["videoCountText"])
                            ?.filter { it.isDigit() }
                            ?.toIntOrNull()
                            ?: renderer.str("videoCount")?.toIntOrNull()
                            ?: 0
                        val now = System.currentTimeMillis()
                        out.add(
                            Playlist(
                                id = id,
                                title = title,
                                description = "",
                                coverUrl = cover,
                                videoCount = count,
                                totalDurationText = "",
                                privacy = PlaylistPrivacy.PRIVATE,
                                isUserOwned = true,
                                createdAt = now,
                                updatedAt = now,
                                items = emptyList(),
                                cachedAt = now
                            )
                        )
                    }
                    if (out.size >= limit) return
                }
                node.values.forEach { collectPlaylistRenderers(it, out, limit) }
            }
            is JsonArray -> node.forEach { collectPlaylistRenderers(it, out, limit) }
            else -> Unit
        }
    }

    private fun findFirstObject(node: JsonElement, key: String): JsonObject? {
        when (node) {
            is JsonObject -> {
                node[key]?.jsonObjectOrNull()?.let { return it }
                node.values.forEach { child ->
                    findFirstObject(child, key)?.let { return it }
                }
            }
            is JsonArray -> {
                node.forEach { child ->
                    findFirstObject(child, key)?.let { return it }
                }
            }
            else -> Unit
        }
        return null
    }

    private fun findFirstTextByKey(root: JsonObject, rendererKey: String, field: String): String? {
        val obj = findFirstObject(root, rendererKey) ?: return null
        return extractText(obj[field]) ?: obj.str(field)
    }

    private fun extractText(el: JsonElement?): String? {
        if (el == null) return null
        if (el is JsonPrimitive) return el.contentOrNull
        val obj = el.jsonObjectOrNull() ?: return null
        obj.str("simpleText")?.let { return it }
        val runs = obj["runs"]?.jsonArrayOrNull() ?: return null
        val joined = runs.mapNotNull { it.jsonObjectOrNull()?.str("text") }.joinToString("")
        return joined.takeIf { it.isNotBlank() }
    }

    private fun isLiveRenderer(r: JsonObject): Boolean {
        val badges = r["badges"]?.jsonArrayOrNull() ?: return false
        return badges.any {
            it.jsonObjectOrNull()?.get("metadataBadgeRenderer")?.jsonObjectOrNull()
                ?.str("style")?.contains("LIVE", ignoreCase = true) == true
        }
    }

    private fun normalizeThumbUrl(url: String): String =
        if (url.startsWith("//")) "https:$url" else url

    private fun PlaylistPrivacy.toInnerTubePrivacy(): String = when (this) {
        PlaylistPrivacy.PUBLIC -> "PUBLIC"
        PlaylistPrivacy.UNLISTED -> "UNLISTED"
        PlaylistPrivacy.PRIVATE -> "PRIVATE"
    }

    private fun parseDurationSeconds(text: String): Int {
        val parts = text.trim().split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0
        }
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonElement.jsonObjectOrNull(): JsonObject? = this as? JsonObject
    private fun JsonElement.jsonArrayOrNull(): JsonArray? = this as? JsonArray

    companion object {
        const val ORIGIN = "https://www.youtube.com"
        private const val INNERTUBE_BASE = "https://www.youtube.com/youtubei/v1"
        private const val CLIENT_VERSION = "2.20250205.01.00"
        private const val WEB_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        /**
         * Computes YouTube's required `Authorization: SAPISIDHASH <timestamp>_<sha1>` header.
         * SHA-1 is mandated by YouTube's InnerTube web protocol (not used for password/data storage).
         */
        fun computeSapisidHash(
            sapisid: String,
            origin: String = ORIGIN,
            timestampSec: Long = System.currentTimeMillis() / 1000L
        ): String {
            val input = "$timestampSec $sapisid $origin"
            val digest = MessageDigest.getInstance("SHA-1")
                .digest(input.toByteArray(Charsets.UTF_8))
            val hex = buildString(digest.size * 2) {
                digest.forEach { b ->
                    val v = b.toInt() and 0xFF
                    if (v < 0x10) append('0')
                    append(v.toString(16))
                }
            }
            return "SAPISIDHASH ${timestampSec}_$hex"
        }

        fun generateClientNonce(): String = UUID.randomUUID().toString()
    }
}
