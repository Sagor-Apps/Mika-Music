package dev.sagor.mika.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.compose.ui.graphics.toArgb
import dev.sagor.mika.MainActivity
import dev.sagor.mika.MikaApplication
import com.example.R
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.RepeatMode
import dev.sagor.mika.model.Song
import dev.sagor.mika.model.WidgetArtworkEffect
import dev.sagor.mika.model.WidgetBackgroundStyle
import dev.sagor.mika.model.WidgetConfig
import dev.sagor.mika.model.WidgetTapAction
import dev.sagor.mika.model.WidgetThemeMode
import dev.sagor.mika.model.isVideoTrack
import dev.sagor.mika.util.MikaLogManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class WidgetLayoutPreset(@param:LayoutRes val layoutRes: Int) {
    CLASSIC(R.layout.widget_mika_player),
    COMPACT(R.layout.widget_mika_compact),
    SQUARE(R.layout.widget_mika_2x2),
    EXPANDED(R.layout.widget_mika_expanded)
}

open class MikaMusicWidgetProvider : AppWidgetProvider() {

    open val preset: WidgetLayoutPreset = WidgetLayoutPreset.CLASSIC

    companion object {
        const val ACTION_PLAY_PAUSE = "dev.sagor.mika.WIDGET_PLAY_PAUSE"
        const val ACTION_NEXT = "dev.sagor.mika.WIDGET_NEXT"
        const val ACTION_PREV = "dev.sagor.mika.WIDGET_PREV"
        const val ACTION_STOP = "dev.sagor.mika.WIDGET_STOP"
        const val ACTION_FAVORITE = "dev.sagor.mika.WIDGET_FAVORITE"
        const val ACTION_REPEAT = "dev.sagor.mika.WIDGET_REPEAT"
        const val ACTION_SHUFFLE = "dev.sagor.mika.WIDGET_SHUFFLE"

        private val widgetExceptionHandler = CoroutineExceptionHandler { _, throwable ->
            MikaLogManager.log("Widget", "Unhandled widget coroutine failure", throwable)
        }

        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + widgetExceptionHandler)

        fun requestWidgetUpdate(context: Context) {
            widgetScope.launch {
                runCatching {
                    updateAllWidgetsInternal(context.applicationContext)
                }.onFailure { throwable ->
                    MikaLogManager.log("Widget", "Failed to update widgets", throwable)
                }
            }
        }

        private suspend fun updateAllWidgetsInternal(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val classicIds = runCatching {
                manager.getAppWidgetIds(ComponentName(context, MikaMusicWidgetProvider::class.java))
            }.getOrDefault(intArrayOf())
            val compactIds = runCatching {
                manager.getAppWidgetIds(ComponentName(context, MikaCompactWidgetProvider::class.java))
            }.getOrDefault(intArrayOf())
            val squareIds = runCatching {
                manager.getAppWidgetIds(ComponentName(context, MikaSquareWidgetProvider::class.java))
            }.getOrDefault(intArrayOf())
            val expandedIds = runCatching {
                manager.getAppWidgetIds(ComponentName(context, MikaExpandedWidgetProvider::class.java))
            }.getOrDefault(intArrayOf())
            if (classicIds.isEmpty() && compactIds.isEmpty() && squareIds.isEmpty() && expandedIds.isEmpty()) return

            val app = context.applicationContext as? MikaApplication ?: return
            val settings = runCatching { app.settingsDataStore.settingsFlow.first() }
                .getOrDefault(AppSettings())
            val playback = app.playbackController.playbackState.value
            val song = playback.currentSong
            val config = settings.widgetConfig

            val rawArt = song?.let {
                val cachedFile = if (it.isVideoTrack()) {
                    dev.sagor.mika.media.VideoScanner.getValidCachedThumbnailFile(context, it.contentUri)
                } else {
                    val trackKey = it.resolvedTrackKey()
                    dev.sagor.mika.cache.PerTrackArtworkCache.thumbArtworkFileIfExists(context, trackKey)
                        ?: dev.sagor.mika.cache.PerTrackArtworkCache.fullArtworkFileIfExists(context, trackKey)
                }
                val fromCache = cachedFile?.let { file ->
                    dev.sagor.mika.cache.PerTrackArtworkCache.decodeSampledBitmapFromFile(file, 192)
                }
                val resolved = fromCache ?: runCatching {
                    ArtworkManager.getOrExtractBitmap(context, it, maxDimension = 192)
                }.getOrNull()
                resolved?.takeIf { bmp -> !bmp.isRecycled && bmp.width > 0 && bmp.height > 0 }
            }
            val colorBundle = song?.let {
                runCatching { ArtworkManager.extractArtworkColorBundle(context, it) }.getOrNull()
            }

            fun updateGroup(ids: IntArray, preset: WidgetLayoutPreset, defaultW: Int, defaultH: Int) {
                ids.forEach { appWidgetId ->
                    runCatching {
                        val options = manager.getAppWidgetOptions(appWidgetId)
                        val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, defaultW)
                            .coerceAtLeast(if (preset == WidgetLayoutPreset.SQUARE) 72 else 110)
                        val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, defaultH)
                            .coerceAtLeast(if (preset == WidgetLayoutPreset.SQUARE) 72 else 52)
                        val views = buildRemoteViews(
                            context = context,
                            preset = preset,
                            config = config,
                            song = song,
                            isPlaying = playback.isPlaying,
                            shuffleEnabled = playback.shuffleEnabled,
                            repeatMode = playback.repeatMode,
                            rawArt = rawArt,
                            artStartArgb = colorBundle?.deepPair?.first?.toArgb(),
                            artEndArgb = colorBundle?.deepPair?.second?.toArgb(),
                            accentArgb = colorBundle?.brightPair?.first?.toArgb(),
                            minWidthDp = minWidthDp,
                            minHeightDp = minHeightDp
                        )
                        manager.updateAppWidget(appWidgetId, views)
                    }.onFailure { throwable ->
                        MikaLogManager.log("Widget", "Failed updating widget $appWidgetId ($preset)", throwable)
                    }
                }
            }

            updateGroup(classicIds, WidgetLayoutPreset.CLASSIC, 250, 90)
            updateGroup(compactIds, WidgetLayoutPreset.COMPACT, 160, 58)
            updateGroup(squareIds, WidgetLayoutPreset.SQUARE, 84, 84)
            updateGroup(expandedIds, WidgetLayoutPreset.EXPANDED, 280, 150)
        }

        internal fun buildRemoteViews(
            context: Context,
            preset: WidgetLayoutPreset,
            config: WidgetConfig,
            song: Song?,
            isPlaying: Boolean,
            shuffleEnabled: Boolean = false,
            repeatMode: RepeatMode = RepeatMode.OFF,
            rawArt: Bitmap?,
            artStartArgb: Int?,
            artEndArgb: Int?,
            accentArgb: Int? = null,
            minWidthDp: Int = 250,
            minHeightDp: Int = 90
        ): RemoteViews {
            val isCompactWidget = preset == WidgetLayoutPreset.COMPACT
            val isSquareWidget = preset == WidgetLayoutPreset.SQUARE
            val isExpandedWidget = preset == WidgetLayoutPreset.EXPANDED
            val isCompactWidth = isCompactWidget || isSquareWidget || minWidthDp < 210
            val isUltraCompact = !isCompactWidget && !isSquareWidget && minWidthDp < 165
            val isShortHeight = isCompactWidget || (!isSquareWidget && minHeightDp < 78)
            val views = RemoteViews(context.packageName, preset.layoutRes)
            val isSystemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val isDark = when (config.theme) {
                WidgetThemeMode.DARK -> true
                WidgetThemeMode.LIGHT -> false
                WidgetThemeMode.SYSTEM -> isSystemDark
            }

            val baseStart = when {
                config.colorsFromArtwork && artStartArgb != null -> artStartArgb
                isDark -> Color.rgb(18, 22, 34)
                else -> Color.rgb(241, 245, 249)
            }
            val baseEnd = when {
                config.colorsFromArtwork && artEndArgb != null -> artEndArgb
                isDark -> Color.rgb(34, 42, 64)
                else -> Color.rgb(220, 230, 242)
            }

            val safeRawArt = rawArt?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
            val bgWidthPx = (minWidthDp * 1.25f).roundToInt().coerceIn(136, 256)
            val bgHeightPx = (minHeightDp * 1.25f).roundToInt().coerceIn(84, 156)
            val bgBitmap = renderBackgroundBitmap(
                config = config,
                isDark = isDark,
                startColor = baseStart,
                endColor = baseEnd,
                rawArt = safeRawArt,
                targetWidthPx = bgWidthPx,
                targetHeightPx = bgHeightPx
            )
            views.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

            val fgColor = if (isDark || (config.colorsFromArtwork && artStartArgb != null)) {
                Color.WHITE
            } else {
                Color.rgb(20, 26, 36)
            }
            val subFgColor = Color.argb(
                205,
                Color.red(fgColor),
                Color.green(fgColor),
                Color.blue(fgColor)
            )

            views.setTextColor(R.id.widget_title, fgColor)
            views.setTextColor(R.id.widget_subtitle, subFgColor)

            if (config.showArtwork && !isUltraCompact) {
                views.setViewVisibility(R.id.widget_artwork, View.VISIBLE)
                val artScale = (config.artworkSizePct / 100f).coerceIn(0.6f, 1.3f)
                val basePx = when {
                    isExpandedWidget -> 124f
                    isSquareWidget -> minOf(minWidthDp, minHeightDp).let { dim ->
                        if (dim < 100) 76f else 92f
                    }
                    isCompactWidget -> 92f
                    isShortHeight -> 88f
                    else -> 112f
                }
                val artBitmapPx = (basePx * artScale).roundToInt().coerceIn(72, 160)
                val artBmp = renderRoundedArtworkBitmap(config, safeRawArt, baseEnd, artBitmapPx)
                views.setImageViewBitmap(R.id.widget_artwork, artBmp)
            } else {
                views.setViewVisibility(R.id.widget_artwork, View.GONE)
            }

            val title = song?.title ?: context.getString(R.string.app_name)
            val subtitle = when {
                song == null -> "Tap to open library"
                song.artist.equals(song.album, ignoreCase = true) -> song.artist
                else -> "${song.artist} · ${song.album}"
            }

            views.setViewVisibility(R.id.widget_title, if (config.showTitle) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_title, title)
            val showSub = when {
                !config.showSubtitle -> false
                isSquareWidget -> minHeightDp >= 132
                isExpandedWidget || isCompactWidget -> true
                else -> !isShortHeight && !isUltraCompact
            }
            views.setViewVisibility(R.id.widget_subtitle, if (showSub) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_subtitle, subtitle)

            val contentScale = ((config.contentSizePct / 100f) * (if (isCompactWidth) 0.90f else 1f)).coerceIn(0.75f, 1.25f)
            views.setTextViewTextSize(
                R.id.widget_title,
                android.util.TypedValue.COMPLEX_UNIT_SP,
                (when {
                    isExpandedWidget -> 16f
                    isSquareWidget -> if (minHeightDp < 108) 10.5f else 11.5f
                    else -> 15f
                }) * contentScale
            )
            views.setTextViewTextSize(
                R.id.widget_subtitle,
                android.util.TypedValue.COMPLEX_UNIT_SP,
                (when {
                    isExpandedWidget -> 13f
                    isSquareWidget -> 9.2f
                    else -> 12f
                }) * contentScale
            )

            val accentColor = accentArgb ?: if (isDark) Color.rgb(96, 165, 250) else Color.rgb(37, 99, 235)
            val mutedFg = Color.argb(175, Color.red(fgColor), Color.green(fgColor), Color.blue(fgColor))

            views.setImageViewResource(
                R.id.widget_btn_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )
            views.setInt(
                R.id.widget_btn_play_pause,
                "setBackgroundResource",
                if (config.pillButtons) R.drawable.widget_pill_btn_bg else 0
            )
            views.setInt(R.id.widget_btn_play_pause, "setColorFilter", fgColor)
            views.setInt(R.id.widget_btn_next, "setColorFilter", fgColor)
            views.setOnClickPendingIntent(R.id.widget_btn_play_pause, broadcastIntent(context, ACTION_PLAY_PAUSE, 104))
            views.setOnClickPendingIntent(R.id.widget_btn_next, broadcastIntent(context, ACTION_NEXT, 105))

            when {
                isCompactWidget -> {
                    views.setViewVisibility(R.id.widget_btn_play_pause, if (config.showPlayPause) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.widget_btn_next, if (config.showNext) View.VISIBLE else View.GONE)
                }
                isSquareWidget -> {
                    // Square 2x2 widget always displays strictly 3 centered transport buttons: Prev, Play/Pause, Next
                    views.setViewVisibility(R.id.widget_btn_prev, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_btn_play_pause, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_btn_next, View.VISIBLE)
                    views.setInt(R.id.widget_btn_prev, "setColorFilter", fgColor)
                    views.setOnClickPendingIntent(R.id.widget_btn_prev, broadcastIntent(context, ACTION_PREV, 103))
                }
                else -> {
                    views.setViewVisibility(R.id.widget_btn_favorite, if (config.showFavourite && (!isCompactWidth || isExpandedWidget)) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.widget_btn_shuffle, if (config.showShuffle && (!isCompactWidth || isExpandedWidget)) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.widget_btn_prev, if (config.showPrevious) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.widget_btn_play_pause, if (config.showPlayPause) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.widget_btn_next, if (config.showNext) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.widget_btn_repeat, if (config.showRepeat && (!isCompactWidth || isExpandedWidget)) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.widget_btn_stop, if (config.showStop && (!isUltraCompact || isExpandedWidget)) View.VISIBLE else View.GONE)

                    views.setImageViewResource(
                        R.id.widget_btn_favorite,
                        if (song?.isFavorite == true) R.drawable.ic_notif_heart_filled else R.drawable.ic_notif_heart_outline
                    )
                    views.setImageViewResource(
                        R.id.widget_btn_repeat,
                        if (repeatMode == RepeatMode.ONE) R.drawable.ic_widget_repeat_one else R.drawable.ic_widget_repeat
                    )

                    views.setInt(
                        R.id.widget_btn_favorite,
                        "setColorFilter",
                        if (song?.isFavorite == true) accentColor else mutedFg
                    )
                    views.setInt(
                        R.id.widget_btn_shuffle,
                        "setColorFilter",
                        if (shuffleEnabled) accentColor else mutedFg
                    )
                    views.setInt(R.id.widget_btn_prev, "setColorFilter", fgColor)
                    views.setInt(
                        R.id.widget_btn_repeat,
                        "setColorFilter",
                        if (repeatMode != RepeatMode.OFF) accentColor else mutedFg
                    )
                    views.setInt(R.id.widget_btn_stop, "setColorFilter", mutedFg)

                    views.setOnClickPendingIntent(R.id.widget_btn_favorite, broadcastIntent(context, ACTION_FAVORITE, 101))
                    views.setOnClickPendingIntent(R.id.widget_btn_shuffle, broadcastIntent(context, ACTION_SHUFFLE, 102))
                    views.setOnClickPendingIntent(R.id.widget_btn_prev, broadcastIntent(context, ACTION_PREV, 103))
                    views.setOnClickPendingIntent(R.id.widget_btn_repeat, broadcastIntent(context, ACTION_REPEAT, 106))
                    views.setOnClickPendingIntent(R.id.widget_btn_stop, broadcastIntent(context, ACTION_STOP, 107))
                }
            }

            applyTapAction(context, views, R.id.widget_root, config.widgetTapAction, 201)
            applyTapAction(context, views, R.id.widget_artwork, config.artworkTapAction, 202)
            return views
        }

        private fun applyTapAction(
            context: Context,
            views: RemoteViews,
            viewId: Int,
            action: WidgetTapAction,
            requestCode: Int
        ) {
            val pi = when (action) {
                WidgetTapAction.OPEN_APP -> {
                    val intent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    PendingIntent.getActivity(
                        context,
                        requestCode,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                }
                WidgetTapAction.PLAY_PAUSE -> broadcastIntent(context, ACTION_PLAY_PAUSE, requestCode)
                WidgetTapAction.NOTHING -> null
            }
            if (pi != null) {
                views.setOnClickPendingIntent(viewId, pi)
            }
        }

        private fun broadcastIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, MikaMusicWidgetProvider::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun renderBackgroundBitmap(
            config: WidgetConfig,
            isDark: Boolean,
            startColor: Int,
            endColor: Int,
            rawArt: Bitmap?,
            targetWidthPx: Int = 460,
            targetHeightPx: Int = 160
        ): Bitmap {
            val width = targetWidthPx
            val height = targetHeightPx
            val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val alpha = (config.backgroundOpacity.coerceIn(0f, 1f) * 255).toInt()
            val radius = (config.cornerRadiusDp.toFloat() * 1.4f).coerceAtLeast(0f)
            val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())

            val path = android.graphics.Path().apply {
                addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(path)

            when (config.backgroundStyle) {
                WidgetBackgroundStyle.SOLID -> {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = startColor
                        this.alpha = alpha
                    }
                    canvas.drawRect(rect, p)
                }
                WidgetBackgroundStyle.GRADIENT -> {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            0f, 0f, width.toFloat(), height.toFloat(),
                            startColor, endColor, Shader.TileMode.CLAMP
                        )
                        this.alpha = alpha
                    }
                    canvas.drawRect(rect, p)
                }
                WidgetBackgroundStyle.BLURRED_ART -> {
                    val safeArt = rawArt?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
                    if (safeArt != null) {
                        val blurredDrawn = runCatching {
                            val tiny = Bitmap.createScaledBitmap(safeArt, 24, 14, true)
                            val blurred = Bitmap.createScaledBitmap(tiny, width, height, true)
                            if (tiny !== blurred && tiny !== safeArt && !tiny.isRecycled) {
                                tiny.recycle()
                            }
                            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                this.alpha = alpha
                                colorFilter = PorterDuffColorFilter(
                                    if (isDark) Color.argb(120, 10, 12, 18) else Color.argb(90, 255, 255, 255),
                                    PorterDuff.Mode.SRC_ATOP
                                )
                            }
                            canvas.drawBitmap(blurred, 0f, 0f, p)
                            if (blurred !== safeArt && !blurred.isRecycled) {
                                blurred.recycle()
                            }
                            true
                        }.getOrDefault(false)
                        if (!blurredDrawn) {
                            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), startColor, endColor, Shader.TileMode.CLAMP)
                                this.alpha = alpha
                            }
                            canvas.drawRect(rect, p)
                        }
                    } else {
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), startColor, endColor, Shader.TileMode.CLAMP)
                            this.alpha = alpha
                        }
                        canvas.drawRect(rect, p)
                    }
                }
            }
            // Subtle top specular sheen for depth
            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, height * 0.45f,
                    Color.argb((alpha * 0.12f).toInt(), 255, 255, 255),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, sheenPaint)

            if (config.showBorder) {
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.6f
                    color = if (isDark) Color.argb(85, 255, 255, 255) else Color.argb(65, 15, 23, 42)
                }
                val inset = borderPaint.strokeWidth / 2f
                canvas.drawRoundRect(
                    RectF(inset, inset, width - inset, height - inset),
                    (radius - inset).coerceAtLeast(0f),
                    (radius - inset).coerceAtLeast(0f),
                    borderPaint
                )
            }
            canvas.restore()
            return out
        }

        private fun renderRoundedArtworkBitmap(
            config: WidgetConfig,
            rawArt: Bitmap?,
            accentColor: Int,
            targetSizePx: Int = 128
        ): Bitmap {
            val size = targetSizePx.coerceIn(48, 160)
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val pad = if (config.artworkEffect != WidgetArtworkEffect.NONE) (size * 0.06f).coerceIn(4f, 8f) else 0f
            val rect = RectF(pad, pad, size - pad, size - pad)
            val radius = rect.width() * (config.artworkRoundingPct.coerceIn(0, 50) / 100f)

            if (config.artworkEffect == WidgetArtworkEffect.GLOW) {
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    alpha = 140
                    setShadowLayer(10f, 0f, 0f, accentColor)
                }
                canvas.drawRoundRect(rect, radius, radius, glowPaint)
            } else if (config.artworkEffect == WidgetArtworkEffect.SHADOW) {
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(110, 0, 0, 0)
                    setShadowLayer(8f, 0f, 4f, Color.argb(150, 0, 0, 0))
                }
                canvas.drawRoundRect(rect, radius, radius, shadowPaint)
            }

            val clipPath = android.graphics.Path().apply {
                addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)
            val safeArt = rawArt?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
            if (safeArt != null) {
                canvas.drawBitmap(safeArt, null, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            } else {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, size.toFloat(), size.toFloat(),
                        accentColor, Color.rgb(24, 30, 48), Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, bgPaint)
                val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(200, 255, 255, 255)
                    textSize = (size * 0.38f).coerceIn(22f, 52f)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("♪", size / 2f, size / 2f + notePaint.textSize * 0.34f, notePaint)
            }
            canvas.restore()
            if (config.showBorder) {
                val artBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.0f
                    color = Color.argb(95, 255, 255, 255)
                }
                canvas.drawRoundRect(rect, radius, radius, artBorder)
            }
            return out
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        requestWidgetUpdate(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        requestWidgetUpdate(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        runCatching {
            super.onReceive(context, intent)
            val app = context.applicationContext as? MikaApplication ?: return
            val controller = app.playbackController
            when (intent.action) {
                ACTION_PLAY_PAUSE -> controller.togglePlayPause()
                ACTION_NEXT -> controller.skipNext()
                ACTION_PREV -> controller.skipPrevious()
                ACTION_STOP -> controller.stopPlaybackAndClear()
                ACTION_REPEAT -> controller.cycleRepeatMode()
                ACTION_SHUFFLE -> controller.toggleShuffle()
                ACTION_FAVORITE -> {
                    val song = controller.playbackState.value.currentSong ?: return
                    val nextFav = !song.isFavorite
                    controller.updateSongFavoriteInQueue(song.id, nextFav)
                    widgetScope.launch {
                        app.repository.setFavorite(song.id, nextFav)
                        updateAllWidgetsInternal(context.applicationContext)
                    }
                }
            }
            if (intent.action in setOf(
                    ACTION_PLAY_PAUSE, ACTION_NEXT, ACTION_PREV, ACTION_STOP,
                    ACTION_REPEAT, ACTION_SHUFFLE
                )
            ) {
                requestWidgetUpdate(context)
            }
        }.onFailure { throwable ->
            MikaLogManager.log("Widget", "onReceive failed for ${intent.action}", throwable)
        }
    }
}

class MikaCompactWidgetProvider : MikaMusicWidgetProvider() {
    override val preset: WidgetLayoutPreset = WidgetLayoutPreset.COMPACT
}

class MikaSquareWidgetProvider : MikaMusicWidgetProvider() {
    override val preset: WidgetLayoutPreset = WidgetLayoutPreset.SQUARE
}

class MikaExpandedWidgetProvider : MikaMusicWidgetProvider() {
    override val preset: WidgetLayoutPreset = WidgetLayoutPreset.EXPANDED
}
