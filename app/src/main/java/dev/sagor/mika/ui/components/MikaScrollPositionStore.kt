package dev.sagor.mika.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory scroll position cache keyed by screen/tab identifier so navigating into
 * detail pages (Album, Artist, Genre, Folder, Playlist) and returning always restores
 * the exact scroll index and pixel offset even when pagers or NavHost entries dispose.
 */
object MikaScrollPositionStore {
    private val positions = ConcurrentHashMap<String, Pair<Int, Int>>()

    fun save(key: String, index: Int, offset: Int) {
        positions[key] = index.coerceAtLeast(0) to offset.coerceAtLeast(0)
    }

    fun get(key: String): Pair<Int, Int> = positions[key] ?: (0 to 0)

    fun reset(key: String) {
        positions[key] = 0 to 0
    }
}

@Composable
fun rememberPersistentLazyListState(key: String): LazyListState {
    val saved = remember(key) { MikaScrollPositionStore.get(key) }
    val state = remember(key) {
        LazyListState(
            firstVisibleItemIndex = saved.first,
            firstVisibleItemScrollOffset = saved.second
        )
    }
    DisposableEffect(key, state) {
        onDispose {
            if (state.layoutInfo.totalItemsCount > 0 ||
                state.firstVisibleItemIndex > 0 ||
                state.firstVisibleItemScrollOffset > 0
            ) {
                MikaScrollPositionStore.save(
                    key,
                    state.firstVisibleItemIndex,
                    state.firstVisibleItemScrollOffset
                )
            }
        }
    }
    return state
}

@Composable
fun rememberPersistentLazyGridState(key: String): LazyGridState {
    val saved = remember(key) { MikaScrollPositionStore.get(key) }
    val state = remember(key) {
        LazyGridState(
            firstVisibleItemIndex = saved.first,
            firstVisibleItemScrollOffset = saved.second
        )
    }
    DisposableEffect(key, state) {
        onDispose {
            if (state.layoutInfo.totalItemsCount > 0 ||
                state.firstVisibleItemIndex > 0 ||
                state.firstVisibleItemScrollOffset > 0
            ) {
                MikaScrollPositionStore.save(
                    key,
                    state.firstVisibleItemIndex,
                    state.firstVisibleItemScrollOffset
                )
            }
        }
    }
    return state
}
