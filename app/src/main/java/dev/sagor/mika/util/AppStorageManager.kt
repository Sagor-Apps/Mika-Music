package dev.sagor.mika.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import java.io.File

/**
 * Manages the app's unified storage-root folder at `/storage/emulated/0/Mika Player/`
 * using `MANAGE_EXTERNAL_STORAGE` (All Files Access) on Android 11+.
 */
object AppStorageManager {
    const val APP_ROOT_FOLDER_NAME = "Mika Player"
    const val APP_ROOT_DISPLAY_PATH = "/storage/emulated/0/Mika Player/"
    const val DEFAULT_BACKUP_LOCATION_LABEL = "Internal Storage/Mika Player/Backups"

    const val SUBFOLDER_BACKUPS = "Backups"
    const val SUBFOLDER_EXPORTS = "Exports"
    const val SUBFOLDER_ARTWORKS = "Artworks"
    const val SUBFOLDER_DOWNLOADS = "Downloads"
    const val SUBFOLDER_LYRICS = "Lyrics"
    const val SUBFOLDER_BACKGROUNDS = "Backgrounds"

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun createManageAllFilesIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appSpecific = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            if (appSpecific.resolveActivity(context.packageManager) != null) {
                return appSpecific
            }
            return Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        }
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    fun requestAllFilesAccess(activity: Activity) {
        runCatching {
            activity.startActivity(createManageAllFilesIntent(activity))
        }.onFailure {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    activity.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            }
        }
    }

    fun appRootFolder(): File =
        File(Environment.getExternalStorageDirectory(), APP_ROOT_FOLDER_NAME)

    fun ensureAppRootFolder(): File? {
        if (!hasAllFilesAccess()) return null
        return runCatching {
            val root = appRootFolder()
            if (!root.exists()) {
                root.mkdirs()
            }
            if (root.exists() && root.isDirectory) root else null
        }.getOrNull()
    }

    fun ensureSubfolder(subfolderName: String): File? {
        val root = ensureAppRootFolder() ?: return null
        return runCatching {
            val dir = File(root, subfolderName)
            if (!dir.exists()) {
                dir.mkdirs()
            }
            if (dir.exists() && dir.isDirectory) dir else null
        }.getOrNull()
    }

    fun ensureDefaultSubfolders(): File? {
        val root = ensureAppRootFolder() ?: return null
        listOf(
            SUBFOLDER_BACKUPS,
            SUBFOLDER_EXPORTS,
            SUBFOLDER_ARTWORKS,
            SUBFOLDER_DOWNLOADS,
            SUBFOLDER_LYRICS,
            SUBFOLDER_BACKGROUNDS
        ).forEach { name ->
            runCatching {
                val sub = File(root, name)
                if (!sub.exists()) sub.mkdirs()
            }
        }
        return root
    }
}
