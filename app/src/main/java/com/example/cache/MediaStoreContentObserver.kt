package com.example.cache

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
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
    private val onMediaChanged: suspend () -> Unit
) : ContentObserver(Handler(Looper.getMainLooper())) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var debounceJob: Job? = null
    @Volatile
    private var registered = false

    fun register() {
        if (registered) return
        val resolver = context.applicationContext.contentResolver
        runCatching {
            resolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                this
            )
            resolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                this
            )
            registered = true
        }
    }

    fun unregister() {
        if (!registered) return
        runCatching {
            context.applicationContext.contentResolver.unregisterContentObserver(this)
        }
        registered = false
        debounceJob?.cancel()
        scope.cancel()
    }

    override fun onChange(selfChange: Boolean) {
        onChange(selfChange, null)
    }

    override fun onChange(selfChange: Boolean, uri: Uri?) {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(debounceMs)
            runCatching { onMediaChanged() }
        }
    }
}
