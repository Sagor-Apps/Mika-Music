package dev.sagor.mika.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dev.sagor.mika.MainActivity
import dev.sagor.mika.model.AppIconPreset
import java.io.File
import java.io.FileOutputStream

object AppIconManager {

    private const val CUSTOM_ICON_FILE = "custom_app_icon.png"

    private val presetAliases: Map<AppIconPreset, String> = mapOf(
        AppIconPreset.BOY to "dev.sagor.mika.MainLauncherBoy",
        AppIconPreset.GIRL to "dev.sagor.mika.MainLauncherGirl",
        AppIconPreset.BLACK to "dev.sagor.mika.MainLauncherBlack",
        AppIconPreset.BLUE to "dev.sagor.mika.MainLauncherBlue",
        AppIconPreset.MI to "dev.sagor.mika.MainLauncherMi",
        AppIconPreset.HEADPHONE_M to "dev.sagor.mika.MainLauncherHeadphone"
    )

    fun customIconFile(context: Context): File = File(context.filesDir, CUSTOM_ICON_FILE)

    fun applyLauncherPreset(context: Context, preset: AppIconPreset): Boolean {
        val targetPreset = if (preset == AppIconPreset.CUSTOM) AppIconPreset.BOY else preset
        val targetAlias = presetAliases[targetPreset] ?: return false
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            val targetComp = ComponentName(pkg, targetAlias)
            if (pm.getComponentEnabledSetting(targetComp) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    targetComp,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            presetAliases.forEach { (_, className) ->
                if (className != targetAlias) {
                    val comp = ComponentName(pkg, className)
                    if (pm.getComponentEnabledSetting(comp) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                        pm.setComponentEnabledSetting(
                            comp,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    fun saveAndPinCustomIcon(context: Context, imageUri: Uri): Result<String> = runCatching {
        val bytes = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
            ?: error("Unable to open image")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("Unsupported image format")
        var sample = 1
        while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) {
            sample *= 2
        }
        val raw = BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: error("Unsupported image format")

        val side = minOf(raw.width, raw.height).coerceAtLeast(1)
        val x = ((raw.width - side) / 2).coerceAtLeast(0)
        val y = ((raw.height - side) / 2).coerceAtLeast(0)
        val square = Bitmap.createBitmap(raw, x, y, side, side)
        val scaled = Bitmap.createScaledBitmap(square, 256, 256, true)

        val out = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val path = Path().apply {
            addRoundRect(RectF(0f, 0f, 256f, 256f), 58f, 58f, Path.Direction.CW)
        }
        canvas.clipPath(path)
        canvas.drawBitmap(scaled, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

        val dest = customIconFile(context)
        FileOutputStream(dest).use { fos ->
            out.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        if (square !== raw && !square.isRecycled) square.recycle()
        if (scaled !== square && !scaled.isRecycled) scaled.recycle()
        if (!raw.isRecycled) raw.recycle()

        if (ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val shortcut = ShortcutInfoCompat.Builder(context, "mika_custom_icon_${System.currentTimeMillis()}")
                .setShortLabel("Mika Player")
                .setLongLabel("Open Mika Player")
                .setIcon(IconCompat.createWithBitmap(out))
                .setIntent(launchIntent)
                .build()
            ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
        }
        dest.absolutePath
    }
}
