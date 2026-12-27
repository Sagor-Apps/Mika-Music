package dev.sagor.mika

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import dev.sagor.mika.model.PlayMode
import dev.sagor.mika.model.PlaybackUiState
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.resolvedPlayMode
import dev.sagor.mika.ui.components.MikaAutoHideHeaderState
import dev.sagor.mika.ui.components.MikaScrollPositionStore
import org.junit.Assert.assertEquals
import org.junit.Test

class MikaPart1BatchFixesUnitTest {

    @Test
    fun resolvedPlayMode_syncsShuffleEvenWhenRepeatIsOff() {
        val shuffleOnly = PlaybackUiState(
            repeatMode = RepeatMode.OFF,
            shuffleEnabled = true,
            remainingTrackRepeats = 0
        )
        assertEquals(PlayMode.REPEAT_ALL_SHUFFLE, shuffleOnly.resolvedPlayMode())

        val repeatAllShuffle = shuffleOnly.copy(repeatMode = RepeatMode.ALL)
        assertEquals(PlayMode.REPEAT_ALL_SHUFFLE, repeatAllShuffle.resolvedPlayMode())

        val repeatAllOnly = shuffleOnly.copy(repeatMode = RepeatMode.ALL, shuffleEnabled = false)
        assertEquals(PlayMode.REPEAT_ALL_QUEUE, repeatAllOnly.resolvedPlayMode())

        val repeatOneWins = shuffleOnly.copy(repeatMode = RepeatMode.ONE, shuffleEnabled = true)
        assertEquals(PlayMode.REPEAT_CURRENT_TRACK, repeatOneWins.resolvedPlayMode())

        val stopOnLast = shuffleOnly.copy(repeatMode = RepeatMode.OFF, shuffleEnabled = false)
        assertEquals(PlayMode.STOP_ON_LAST_TRACK, stopOnLast.resolvedPlayMode())
    }

    @Test
    fun scrollPositionStore_savesRestoresAndResets() {
        val key = "test_albums_grid"
        MikaScrollPositionStore.reset(key)
        assertEquals(0 to 0, MikaScrollPositionStore.get(key))

        MikaScrollPositionStore.save(key, 12, 184)
        assertEquals(12 to 184, MikaScrollPositionStore.get(key))

        MikaScrollPositionStore.save(key, -3, -20)
        assertEquals(0 to 0, MikaScrollPositionStore.get(key))
    }

    @Test
    fun autoHideHeaderState_tracksCollapseAndRevealViaPreAndPostScroll() {
        val state = MikaAutoHideHeaderState()
        state.heightPx = 120f
        state.offsetPx = 0f

        // Scroll down collapses header
        val preDown = state.nestedScrollConnection.onPreScroll(
            available = Offset(0f, -80f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(-80f, state.offsetPx, 0.01f)
        assertEquals(-80f, preDown.y, 0.01f)

        // PostScroll reveals header when child scrolls up
        state.nestedScrollConnection.onPostScroll(
            consumed = Offset(0f, 50f),
            available = Offset.Zero,
            source = NestedScrollSource.UserInput
        )
        assertEquals(-30f, state.offsetPx, 0.01f)

        // Full reveal clamps to 0
        state.nestedScrollConnection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, 100f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(0f, state.offsetPx, 0.01f)
        assertEquals(1f, state.visibleFraction, 0.01f)
    }
}
