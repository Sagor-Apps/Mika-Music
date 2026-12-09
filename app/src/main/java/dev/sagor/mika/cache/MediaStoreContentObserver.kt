package dev.sagor.mika.cache

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MediaStoreContentObserver(
    private val context: Context,
    private val debounceMs: Long = 1500L,
    private val onAudioMediaChanged: suspend () -> Unit,
    private val onVideoMediaChanged: suspend () -> Unit = {}
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var audioDebounceJob: Job? = null
    private var videoDebounceJob: Job? = null

    @Volatile
    private var registered = false

    private val mainHandler = Handler(Looper.getMainLooper())

    private val audioObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            onChange(selfChange, null)
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            audioDebounceJob?.cancel()
            audioDebounceJob = scope.launch {
                delay(debounceMs)
                try {
                    onAudioMediaChanged()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                }
            }
        }
    }

    private val videoObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            onChange(selfChange, null)
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            videoDebounceJob?.cancel()
            videoDebounceJob = scope.launch {
                delay(debounceMs)
                try {
                    onVideoMediaChanged()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun register() {
        if (registered) return
        val resolver = context.applicationContext.contentResolver
        runCatching {
            resolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                audioObserver
            )
            resolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                videoObserver
            )
            registered = true
        }
    }

    fun unregister() {
        if (!registered) return
        val resolver = context.applicationContext.contentResolver
        runCatching {
            resolver.unregisterContentObserver(audioObserver)
        }
        runCatching {
            resolver.unregisterContentObserver(videoObserver)
        }
        registered = false
        audioDebounceJob?.cancel()
        videoDebounceJob?.cancel()
        scope.cancel()
    }
}
