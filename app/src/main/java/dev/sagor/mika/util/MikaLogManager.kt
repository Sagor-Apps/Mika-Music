package dev.sagor.mika.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import com.example.BuildConfig
import dev.sagor.mika.model.AppSettings
import dev.sagor.mika.model.LibraryStats
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedDeque

object MikaLogManager {

    private const val MAX_ENTRIES = 300
    private const val CRASH_FILE_NAME = "last_crash.txt"
    private val entries = ConcurrentLinkedDeque<String>()
    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun log(tag: String, message: String, throwable: Throwable? = null) {
        val stamp = synchronized(timeFormat) { timeFormat.format(Date()) }
        val suffix = throwable?.let { " | ${it.javaClass.simpleName}: ${it.message}" }.orEmpty()
        entries.addLast("[$stamp] [$tag] $message$suffix")
        while (entries.size > MAX_ENTRIES) {
            entries.pollFirst()
        }
    }

    fun persistCrashTrace(context: Context, threadName: String, throwable: Throwable) {
        runCatching {
            val stamp = synchronized(timeFormat) { timeFormat.format(Date()) }
            val stack = android.util.Log.getStackTraceString(throwable)
            val dir = File(context.cacheDir, "logs").apply { mkdirs() }
            val file = File(dir, CRASH_FILE_NAME)
            val body = buildString {
                appendLine("Timestamp: $stamp")
                appendLine("Thread   : $threadName")
                appendLine("Error    : ${throwable.javaClass.name}: ${throwable.message}")
                appendLine()
                appendLine(stack)
                if (entries.isNotEmpty()) {
                    appendLine("=== Last Breadcrumbs ===")
                    entries.toList().takeLast(30).forEach { appendLine(it) }
                }
            }
            file.writeText(body)
        }
    }

    fun readLastCrashTrace(context: Context): String? = runCatching {
        val file = File(File(context.cacheDir, "logs"), CRASH_FILE_NAME)
        if (file.exists() && file.length() > 0L) file.readText() else null
    }.getOrNull()

    fun recentCount(): Int = entries.size

    fun buildDiagnosticReport(
        context: Context,
        stats: LibraryStats? = null,
        settings: AppSettings? = null
    ): String {
        val sb = StringBuilder()
        sb.appendLine("=== Mika Player Diagnostic Log ===")
        sb.appendLine("App Version : ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        sb.appendLine("Package     : ${BuildConfig.APPLICATION_ID}")
        sb.appendLine("Device      : ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
        sb.appendLine("Exported At : ${synchronized(timeFormat) { timeFormat.format(Date()) }}")
        if (stats != null) {
            sb.appendLine("Library     : ${stats.totalSongs} tracks · ${stats.albumsCount} albums · ${stats.artistsCount} artists · ${stats.playlistsCount} playlists · ${stats.trashedCount} trashed · ${stats.hiddenCount} hidden")
        }
        if (settings != null) {
            sb.appendLine("Preferences : theme=${settings.themeMode}, tabStyle=${settings.libraryTabStyle}, highlight=${settings.playingTrackHighlightStyle}, autoScanStartup=${settings.autoScanOnStartup}, trackSwipe=${settings.trackSwipeEnabled}")
        }
        readLastCrashTrace(context)?.let { crashTrace ->
            sb.appendLine()
            sb.appendLine("=== Previous Crash Trace ===")
            sb.appendLine(crashTrace.trimEnd())
        }
        sb.appendLine()
        sb.appendLine("=== Runtime Breadcrumbs (${entries.size}) ===")
        if (entries.isEmpty()) {
            sb.appendLine("(No breadcrumbs recorded in current session)")
        } else {
            entries.forEach { sb.appendLine(it) }
        }
        return sb.toString()
    }

    fun shareLogs(
        context: Context,
        stats: LibraryStats? = null,
        settings: AppSettings? = null
    ): Result<File> = runCatching {
        log("About", "User exported diagnostic log report")
        val report = buildDiagnosticReport(context, stats, settings)
        val dir = File(context.cacheDir, "logs").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "mika_logs_$stamp.txt")
        file.writeText(report)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Mika Player ${BuildConfig.VERSION_NAME} Logs")
            putExtra(Intent.EXTRA_TEXT, "Attached Mika Player diagnostic log.")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Mika Player Logs").apply {
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
        file
    }

    fun copyLogsToClipboard(
        context: Context,
        stats: LibraryStats? = null,
        settings: AppSettings? = null
    ): Boolean = runCatching {
        val report = buildDiagnosticReport(context, stats, settings)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Mika Player Logs", report))
        true
    }.getOrDefault(false)
}
