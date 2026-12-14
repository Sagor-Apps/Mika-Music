package dev.sagor.mika.ui.navigation

import kotlinx.serialization.Serializable

sealed interface MikaRoute {
    @Serializable data object Home : MikaRoute
    @Serializable data object Folders : MikaRoute
    @Serializable data object Library : MikaRoute
    @Serializable data class Search(val initialTab: String? = null) : MikaRoute
    @Serializable data object YouTube : MikaRoute
    @Serializable data class YouTubeChannel(val channelId: String) : MikaRoute
    @Serializable data class YouTubePlaylistDetail(val playlistId: String) : MikaRoute
    @Serializable data class YouTubeWatch(val videoId: String) : MikaRoute
    @Serializable data object YouTubeSettings : MikaRoute
    @Serializable data object YouTubeCacheStorage : MikaRoute
    @Serializable data class Settings(val category: String? = null, val highlightKey: String? = null) : MikaRoute
    @Serializable data object Statistics : MikaRoute
    @Serializable data object ListeningAnalytics : MikaRoute
    @Serializable data object Trash : MikaRoute
    @Serializable data object Hidden : MikaRoute
    @Serializable data object About : MikaRoute
    @Serializable data object Backup : MikaRoute
    @Serializable data object Genres : MikaRoute
    @Serializable data object Lyrics : MikaRoute
    @Serializable data object Videos : MikaRoute
    @Serializable data object Playlists : MikaRoute
    @Serializable data object SoundControl : MikaRoute
    @Serializable data object WidgetSettings : MikaRoute
    @Serializable data object MiniPlayerSettings : MikaRoute
    @Serializable data object PlayerSettings : MikaRoute
    @Serializable data object CacheViewer : MikaRoute
    @Serializable data class GenreDetail(val genreName: String) : MikaRoute
    @Serializable data class Collection(val collectionType: String) : MikaRoute
    @Serializable data class PlaylistDetail(val playlistId: Long) : MikaRoute
    @Serializable data class SmartPlaylistDetail(val smartPlaylistId: String) : MikaRoute
    @Serializable data class AlbumDetail(val albumId: Long) : MikaRoute
    @Serializable data class ArtistDetail(val artistId: Long) : MikaRoute
}
