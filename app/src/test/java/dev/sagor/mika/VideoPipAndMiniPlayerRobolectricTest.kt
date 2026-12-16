package dev.sagor.mika

import android.content.Context
import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.test.core.app.ApplicationProvider
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.MiniPlayerConfig
import dev.sagor.mika.model.PlaybackProgressState
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.Playlist
import dev.sagor.mika.model.ResumedVideoBanner
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.SoundControlSettings
import dev.sagor.mika.model.VideoItem
import dev.sagor.mika.model.VideoPlaybackUiState
import dev.sagor.mika.model.VideoPositionState
import dev.sagor.mika.model.VideoTrackOption
import dev.sagor.mika.playback.VideoPlaybackController
import dev.sagor.mika.ui.components.MiniPlayer
import dev.sagor.mika.ui.icons.MikaIcons
import dev.sagor.mika.ui.screens.FullVideoPlayerScreen
import dev.sagor.mika.ui.screens.PlaylistsScreen
import dev.sagor.mika.ui.theme.MikaTheme
import dev.sagor.mika.youtube.data.ActiveYouTubeSession
import dev.sagor.mika.youtube.data.FakeYouTubeRepository
import dev.sagor.mika.youtube.data.YouTubeSessionController
import dev.sagor.mika.youtube.data.storage.YouTubeSettingsStore
import dev.sagor.mika.youtube.data.storage.YouTubeStoragePaths
import dev.sagor.mika.youtube.model.Video as YouTubeVideo
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VideoPipAndMiniPlayerRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun pipAspectRatioClampsAndRationalMatchesBounds() {
        assertEquals(0.42f, clampPipAspectRatio(0.1f), 0.001f)
        assertEquals(2.39f, clampPipAspectRatio(4.5f), 0.001f)
        assertEquals(16f / 9f, clampPipAspectRatio(Float.NaN), 0.001f)

        val portraitRational = computePipRational(9f / 16f)
        assertTrue(portraitRational.toFloat() in 0.42f..2.39f)
        assertEquals(9f / 16f, portraitRational.toFloat(), 0.002f)

        assertEquals(
            listOf(PipActionKind.PREVIOUS, PipActionKind.PLAY_PAUSE, PipActionKind.NEXT),
            selectPipActionKinds(hasVideo = true, maxActions = 3)
        )
        assertEquals(
            listOf(PipActionKind.PLAY_PAUSE),
            selectPipActionKinds(hasVideo = true, maxActions = 1)
        )
        assertEquals(emptyList<PipActionKind>(), selectPipActionKinds(hasVideo = false, maxActions = 3))
    }

    @Test
    fun unifiedMiniSourceResolutionAndMediaMapping() {
        assertEquals(
            ActiveMiniMediaSource.NONE,
            resolveUnifiedMiniSource(
                preferredSource = ActiveMiniMediaSource.AUDIO_OR_SHARED,
                hasAudioOrShared = false,
                isAudioPlaying = false,
                hasLocalVideo = false,
                isLocalVideoPlaying = false,
                hasYouTube = false,
                isYouTubePlaying = false
            )
        )
        assertEquals(
            ActiveMiniMediaSource.LOCAL_VIDEO,
            resolveUnifiedMiniSource(
                preferredSource = ActiveMiniMediaSource.AUDIO_OR_SHARED,
                hasAudioOrShared = true,
                isAudioPlaying = false,
                hasLocalVideo = true,
                isLocalVideoPlaying = true,
                hasYouTube = false,
                isYouTubePlaying = false
            )
        )
        assertEquals(
            ActiveMiniMediaSource.YOUTUBE,
            resolveUnifiedMiniSource(
                preferredSource = ActiveMiniMediaSource.LOCAL_VIDEO,
                hasAudioOrShared = true,
                isAudioPlaying = false,
                hasLocalVideo = false,
                isLocalVideoPlaying = false,
                hasYouTube = true,
                isYouTubePlaying = true
            )
        )

        val localVideo = VideoItem(
            id = "v_42",
            contentUri = "content://media/external/video/media/42",
            title = "Midnight Drive",
            durationMs = 95_000L,
            width = 1920,
            height = 1080,
            sizeBytes = 5_000_000L,
            mimeType = "video/mp4",
            folderName = "Clips",
            dateAddedSec = 100L,
            isFavorite = true
        )
        val mappedLocal = localVideo.toUnifiedMiniSong()
        assertEquals("Midnight Drive", mappedLocal.title)
        assertEquals("Clips", mappedLocal.artist)
        assertEquals("video/mp4", mappedLocal.mimeType)
        assertTrue(mappedLocal.isFavorite)

        val ytVideo = YouTubeVideo(
            id = "yt_abc",
            title = "Synthwave Live Set",
            channelId = "ch_1",
            channelName = "Neon Radio",
            channelAvatarUrl = "",
            thumbnailUrl = "https://example.com/thumb.jpg",
            durationText = "03:45",
            durationSec = 225,
            viewCountText = "12K",
            timeAgoText = "1d",
            description = ""
        )
        val mappedYt = ActiveYouTubeSession(
            video = ytVideo,
            isPlaying = true,
            positionMs = 15_000L,
            durationMs = 225_000L,
            isLiked = true
        ).toUnifiedMiniSong()
        assertEquals("Synthwave Live Set", mappedYt.title)
        assertEquals("Neon Radio", mappedYt.artist)
        assertEquals(225_000L, mappedYt.durationMs)
        assertTrue(mappedYt.isFavorite)
    }

    @Test
    fun unifiedMiniPlayerRendersLocalVideoAndYouTubeAndHandlesActions() {
        val ytVideo = YouTubeVideo(
            id = "yt_mini_1",
            title = "YouTube Track Title",
            channelId = "ch_yt",
            channelName = "YT Creator",
            channelAvatarUrl = "",
            thumbnailUrl = "https://example.com/yt.jpg",
            durationText = "04:10",
            durationSec = 250,
            viewCountText = "100K",
            timeAgoText = "2d",
            description = ""
        )
        val ytSession = ActiveYouTubeSession(
            video = ytVideo,
            isPlaying = true,
            positionMs = 30_000L,
            durationMs = 250_000L,
            isLiked = false
        )

        var toggledPlayPause = false
        var openedPlayer = false
        var skippedNext = false
        var toggledFavorite = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                Box(modifier = Modifier.size(400.dp, 220.dp)) {
                    MiniPlayer(
                        playbackState = PlaybackUiState(
                            currentSong = ytSession.toUnifiedMiniSong(),
                            queue = listOf(ytSession.toUnifiedMiniSong()),
                            currentIndex = 0,
                            isPlaying = true
                        ),
                        progressFlow = MutableStateFlow(
                            PlaybackProgressState(positionMs = 30_000L, durationMs = 250_000L)
                        ),
                        artworkAccentPair = null,
                        customThumbnailUrl = ytVideo.thumbnailUrl,
                        isFavoriteOverride = false,
                        onOpenFullPlayer = { openedPlayer = true },
                        onDragExpansionDelta = {},
                        onDragExpansionEnd = {},
                        onTogglePlayPause = { toggledPlayPause = true },
                        onSkipNext = { skippedNext = true },
                        onSkipPrevious = {},
                        onToggleFavorite = { toggledFavorite = true },
                        miniPlayerConfig = MiniPlayerConfig(showFavorite = true)
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mini_player").assertIsDisplayed().performTouchInput {
            click(Offset(width * 0.25f, centerY))
        }
        composeTestRule.onNodeWithTag("mini_player_play_pause").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("mini_player_next").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("mini_player_favorite").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("YouTube Track Title").assertIsDisplayed()

        assertTrue(openedPlayer)
        assertTrue(toggledPlayPause)
        assertTrue(skippedNext)
        assertTrue(toggledFavorite)
    }

    @Test
    fun youTubeSessionControllerManagesQueuePlaybackAndDismiss() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = FakeYouTubeRepository(YouTubeSettingsStore(YouTubeStoragePaths(context)))
        val controller = YouTubeSessionController(repo)

        val v1 = YouTubeVideo("id1", "First Mix", "c1", "Channel A", "", "", "02:30", 150, "1K", "Today", "")
        val v2 = YouTubeVideo("id2", "Second Mix", "c2", "Channel B", "", "", "03:00", 180, "2K", "Today", "")

        controller.activateVideo(
            video = v1,
            relatedVideos = listOf(v2),
            resumePositionMs = 5_000L,
            isLiked = false,
            autoPlay = false
        )
        assertNotNull(controller.session.value)
        assertEquals("id1", controller.session.value?.video?.id)
        assertEquals(5_000L, controller.session.value?.positionMs)
        assertFalse(controller.session.value?.isPlaying == true)

        controller.togglePlayPause()
        assertTrue(controller.session.value?.isPlaying == true)

        controller.seekTo(20_000L)
        assertEquals(20_000L, controller.session.value?.positionMs)

        controller.skipNext()
        assertEquals("id2", controller.session.value?.video?.id)

        controller.skipPrevious()
        assertEquals("id1", controller.session.value?.video?.id)

        controller.updateLike("id1", true)
        assertTrue(controller.session.value?.isLiked == true)

        controller.dismiss()
        assertNull(controller.session.value)
    }

    @Test
    fun videoPlaybackControllerSharesSoundAndSeparatesTemporarySpeed() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = VideoPlaybackController(context)

        controller.applyUnifiedSoundAndSpeed(
            soundControl = SoundControlSettings(pitchSemitones = 0f, linkPitchToSpeed = false, playerVolumePct = 85f),
            speedOverride = 1.25f,
            skipSilenceOverride = true
        )
        assertEquals(1.25f, controller.state.value.playbackSpeed, 0.001f)

        // Long-press 2x sets temporary speed; releasing restores persistent 1.25x speed
        controller.setPlaybackSpeed(2.0f, isTemporary = true)
        assertEquals(2.0f, controller.state.value.playbackSpeed, 0.001f)

        controller.releaseTemporarySpeed()
        assertEquals(1.25f, controller.state.value.playbackSpeed, 0.001f)

        controller.release()
    }

    @Test
    fun fullVideoPlayerDockShowsThreeQuickActionsFlankingTimeAndSoundOverlay() {
        val video = VideoItem("v1", "content://video/1", "Dock Test", 120_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 1L)
        var pipClicked = false
        var loopClicked = false

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                FullVideoPlayerScreen(
                    videoState = VideoPlaybackUiState(
                        currentVideo = video,
                        queue = listOf(video),
                        currentIndex = 0,
                        isPlaying = false,
                        isFullScreenOpen = true
                    ),
                    positionStateFlow = MutableStateFlow(
                        VideoPositionState(positionMs = 30_000L, durationMs = 120_000L)
                    ),
                    videoAspectRatio = 16f / 9f,
                    onMinimize = {},
                    onAttachSurface = {},
                    onDetachSurface = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSeekRelative = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSetSpeed = {},
                    onCycleResizeMode = {},
                    onToggleLock = {},
                    onToggleLoop = { loopClicked = true },
                    onEnterPip = { pipClicked = true },
                    soundControlContent = { onClose ->
                        Text("Embedded Sound Control", modifier = Modifier.size(120.dp))
                    }
                )
            }
        }

        composeTestRule.waitForIdle()

        // 3 dock quick-action buttons on right side directly above progress bar (PiP moved exclusively to overflow menu)
        val quickActionsBounds = composeTestRule.onNodeWithTag("video_dock_quick_actions")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInWindow
        val seekbarBounds = composeTestRule.onNodeWithTag("video_full_seekbar")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInWindow
        assertTrue(quickActionsBounds.bottom <= seekbarBounds.top + 8f)

        composeTestRule.onNodeWithTag("video_dock_rotate_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_dock_sound_control_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_dock_loop_button").assertIsDisplayed().performClick()
        assertTrue(loopClicked)
        composeTestRule.onNodeWithTag("video_dock_pip_button").assertDoesNotExist()

        // PiP remains available in the three-dot overflow menu
        composeTestRule.onNodeWithTag("video_more_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_more_menu").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_pip_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(pipClicked)
        composeTestRule.waitForIdle()

        // Elapsed & total/remaining time buttons flank left and right of seekbar
        val elapsedBounds = composeTestRule.onNodeWithTag("video_time_elapsed")
            .assertIsDisplayed()
            .assertTextContains("0:30")
            .fetchSemanticsNode()
            .boundsInWindow
        val totalNode = composeTestRule.onNodeWithTag("video_time_total")
        val totalBounds = totalNode
            .assertIsDisplayed()
            .assertTextContains("2:00")
            .fetchSemanticsNode()
            .boundsInWindow
        assertTrue(elapsedBounds.right <= seekbarBounds.left + 8f)
        assertTrue(totalBounds.left >= seekbarBounds.right - 8f)

        // Tapping total time toggles remaining duration (-1:30)
        totalNode.performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_time_total").assertTextContains("-1:30")

        // Sound Control opens directly from dock button
        composeTestRule.onNodeWithTag("video_dock_sound_control_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_sound_control_overlay").assertIsDisplayed()
    }

    @Test
    fun youtubeIconAndUpgradedPlaylistsScreenRenderCleanly() {
        assertTrue(MikaIcons.Youtube.name.isNotBlank())
        assertTrue(MikaIcons.YoutubeBold.name.isNotBlank())

        val song = Song(
            id = 10L,
            title = "Track A",
            artist = "Artist A",
            album = "Album A",
            albumId = 1L,
            artistId = 1L,
            durationMs = 180_000L,
            contentUri = "content://audio/10",
            filePath = "",
            folderPath = "/Music",
            folderName = "Music",
            mimeType = "audio/mpeg",
            sizeBytes = 1024L,
            dateAddedSec = 10L,
            dateModifiedSec = 10L
        )
        val playlist = Playlist(id = 7L, name = "Night Drive", songs = listOf(song), createdAt = 1L, lastPlayedAt = 1L)
        var openedPlaylistId: Long? = null

        composeTestRule.setContent {
            MikaTheme(settings = AppSettings()) {
                PlaylistsScreen(
                    playlists = listOf(playlist),
                    favoritesCount = 2,
                    lyricsCount = 1,
                    mostPlayedCount = 3,
                    recentlyPlayedCount = 1,
                    onCreatePlaylist = {},
                    onRenamePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onOpenPlaylist = { openedPlaylistId = it },
                    onOpenCollection = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playlists_overview_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("playlists_screen")
            .performScrollToNode(hasTestTag("playlists_tabs_row"))
        composeTestRule.onNodeWithTag("playlists_tabs_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("playlists_tab_all").assertIsDisplayed()
        composeTestRule.onNodeWithTag("playlists_tab_normal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("playlists_tab_smart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("playlist_play_7").assertDoesNotExist()
        composeTestRule.onNodeWithTag("playlists_screen")
            .performScrollToNode(hasTestTag("playlist_card_7"))
        composeTestRule.onNodeWithTag("playlist_card_7").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(7L, openedPlaylistId)
    }

    @Test
    fun controllerHandoverDoesNotDetachNewerOutput() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = VideoPlaybackController(context)
        val textureView = TextureView(context)
        val surfaceView = SurfaceView(context)

        controller.attachTextureView(textureView)
        // Handover to SurfaceView BEFORE old TextureView disposes
        controller.attachSurfaceView(surfaceView)
        controller.detachTextureView(textureView)
        // Detaching old view must not throw or break subsequent detach of new view
        controller.detachSurfaceView(surfaceView)
        controller.release()
    }

    @Test
    fun videoSizeAspectRatioHandlesParAndUnappliedRotation() {
        assertNull(VideoPlaybackController.computeVideoAspectRatio(0, 1080))
        assertNull(VideoPlaybackController.computeVideoAspectRatio(1920, 0))
        assertEquals(16f / 9f, VideoPlaybackController.computeVideoAspectRatio(1920, 1080)!!, 0.001f)
        // 1920x1080 video with 90deg unapplied rotation becomes portrait 9:16
        assertEquals(9f / 16f, VideoPlaybackController.computeVideoAspectRatio(1920, 1080, 1f, 90)!!, 0.001f)
        assertEquals(9f / 16f, VideoPlaybackController.computeVideoAspectRatio(1920, 1080, 1f, 270)!!, 0.001f)
        // Non-square pixel aspect ratio (4:3 pixels in 720x480)
        assertEquals((720f * 1.2f) / 480f, VideoPlaybackController.computeVideoAspectRatio(720, 480, 1.2f, 0)!!, 0.001f)
    }

    @Test
    fun videoResumeLogicRespectsThresholdsAndPreference() {
        // <= 5s resets to 0
        assertEquals(0L, VideoPlaybackController.computeVideoPositionToPersist(4_500L, 120_000L))
        // Mid playback persists
        assertEquals(42_000L, VideoPlaybackController.computeVideoPositionToPersist(42_000L, 120_000L))
        // >= 95% resets to 0
        assertEquals(0L, VideoPlaybackController.computeVideoPositionToPersist(115_000L, 120_000L))

        // Restore respects threshold & preference
        assertEquals(42_000L, VideoPlaybackController.resolveEffectiveVideoResumePosition(42_000L, 120_000L, true))
        assertEquals(0L, VideoPlaybackController.resolveEffectiveVideoResumePosition(3_000L, 120_000L, true))
        assertEquals(0L, VideoPlaybackController.resolveEffectiveVideoResumePosition(116_000L, 120_000L, true))
        assertEquals(0L, VideoPlaybackController.resolveEffectiveVideoResumePosition(42_000L, 120_000L, false))
    }

    @Test
    fun subtitleMimeInferenceHandlesCommonFormats() {
        assertEquals(MimeTypes.APPLICATION_SUBRIP, VideoPlaybackController.inferSubtitleMimeType("movie.srt"))
        assertEquals(MimeTypes.TEXT_VTT, VideoPlaybackController.inferSubtitleMimeType("clip.VTT"))
        assertEquals(MimeTypes.TEXT_SSA, VideoPlaybackController.inferSubtitleMimeType("anime.ass"))
        assertEquals(MimeTypes.TEXT_SSA, VideoPlaybackController.inferSubtitleMimeType("show.ssa"))
        assertEquals(MimeTypes.APPLICATION_TTML, VideoPlaybackController.inferSubtitleMimeType("doc.ttml"))
    }

    @Test
    fun fullVideoPlayerShowsErrorOverlaySubtitleCuesResumePillAndTrackSheets() {
        val v1 = VideoItem("v1", "content://video/1", "First", 120_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 1L)
        val v2 = VideoItem("v2", "content://video/2", "Second", 120_000L, 1920, 1080, 1000L, "video/mp4", "Movies", 2L)
        val cuesFlow = MutableStateFlow(listOf(Cue.Builder().setText("Hello subtitles").build()))
        val errorState = MutableStateFlow<String?>("Decoder failed")
        var nextTapped = false
        var closedTapped = false

        composeTestRule.setContent {
            val activeError by errorState.collectAsState()
            MikaTheme(settings = AppSettings()) {
                FullVideoPlayerScreen(
                    videoState = VideoPlaybackUiState(
                        currentVideo = v1,
                        queue = listOf(v1, v2),
                        currentIndex = 0,
                        isPlaying = false,
                        isFullScreenOpen = true
                    ),
                    videoAspectRatio = 16f / 9f,
                    playbackError = activeError,
                    audioTracks = listOf(VideoTrackOption(0, 0, "English • Stereo", "English", 2, true)),
                    subtitleTracks = listOf(VideoTrackOption(1, 0, "English CC", "English", 0, true)),
                    subtitleCuesFlow = cuesFlow,
                    resumedBanner = ResumedVideoBanner(v1.contentUri, 65_000L, 1L),
                    onMinimize = {},
                    onAttachSurface = {},
                    onDetachSurface = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSeekRelative = {},
                    onSkipNext = { nextTapped = true },
                    onSkipPrevious = {},
                    onSetSpeed = {},
                    onCycleResizeMode = {},
                    onToggleLock = {},
                    onClearError = { errorState.value = null },
                    onCloseFromError = { closedTapped = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_error_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_error_next_button").assertIsDisplayed().performClick()
        assertTrue(nextTapped)

        // When error clears, subtitle cue & resume pill & More menu track options work cleanly
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_subtitle_cue").assertIsDisplayed().assertTextContains("Hello subtitles")
        composeTestRule.onNodeWithTag("video_resumed_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_more_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_audio_tracks_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_audio_tracks_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("English • Stereo").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_more_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_subtitles_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_subtitle_tracks_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_subtitle_off_option").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_load_subtitle_button").assertIsDisplayed()
        assertFalse(closedTapped)
    }

    @Test
    fun videoPlaybackControllerEnforcesSingleSurfaceInvariant() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = VideoPlaybackController(context)
        val firstSurface = SurfaceView(context)
        val secondSurface = SurfaceView(context)

        assertEquals(0, controller.attachedSurfaceCount())

        controller.attachSurfaceView(firstSurface)
        assertEquals(1, controller.attachedSurfaceCount())

        // Attaching a second surface detaches the first and keeps count strictly at 1
        controller.attachSurfaceView(secondSurface)
        assertEquals(1, controller.attachedSurfaceCount())

        // Detaching the stale first surface must NOT drop the active second surface
        controller.detachSurfaceView(firstSurface)
        assertEquals(1, controller.attachedSurfaceCount())

        // Explicit clear (e.g. pause / PiP / close) drops count back to 0
        controller.clearCurrentSurface("test_clear")
        assertEquals(0, controller.attachedSurfaceCount())

        controller.release()
    }
}
