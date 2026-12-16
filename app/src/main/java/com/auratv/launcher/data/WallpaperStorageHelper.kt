package com.auratv.launcher.data

import android.content.Context
import com.auratv.launcher.model.LocalWallpaperItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object WallpaperStorageHelper {
    private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")

    fun wallpapersDirectory(context: Context): File? = runCatching {
        context.getExternalFilesDir("wallpapers")?.apply { mkdirs() }
    }.getOrNull()

    fun wallpapersHintPath(context: Context): String =
        wallpapersDirectory(context)?.absolutePath
            ?: "/sdcard/Android/data/${context.packageName}/files/wallpapers"

    suspend fun scanLocalWallpapers(context: Context): List<LocalWallpaperItem> = withContext(Dispatchers.IO) {
        val dirs = buildList {
            wallpapersDirectory(context)?.let { add(it) }
            add(File("/sdcard/AuraTV/wallpapers"))
        }
        val found = LinkedHashMap<String, LocalWallpaperItem>()
        for (dir in dirs) {
            val files = runCatching { dir.listFiles() }.getOrNull().orEmpty()
            files.sortedBy { it.name.lowercase() }.forEach { file ->
                if (file.isFile && file.canRead() && file.extension.lowercase() in IMAGE_EXTENSIONS) {
                    val cleanName = file.nameWithoutExtension
                        .replace('_', ' ')
                        .replace('-', ' ')
                        .trim()
                        .ifBlank { file.name }
                    found.putIfAbsent(
                        file.absolutePath,
                        LocalWallpaperItem(name = cleanName, path = file.absolutePath),
                    )
                }
            }
        }
        found.values.toList()
    }
}

object BackupStorageHelper {
    private const val BACKUP_FILENAME = "aura_tv_backup.json"

    fun primaryBackupFile(context: Context): File {
        val externalDir = runCatching {
            context.getExternalFilesDir("backups")?.apply { mkdirs() }
        }.getOrNull()
        return if (externalDir != null) {
            File(externalDir, BACKUP_FILENAME)
        } else {
            File(context.filesDir, BACKUP_FILENAME)
        }
    }

    fun legacyBackupFile(context: Context): File = File(context.filesDir, BACKUP_FILENAME)

    fun backupDisplayPath(context: Context): String = primaryBackupFile(context).absolutePath

    fun writeBackup(context: Context, jsonText: String): File {
        val target = primaryBackupFile(context)
        target.parentFile?.mkdirs()
        target.writeText(jsonText)
        return target
    }

    fun readBackupOrNull(context: Context): String? {
        val primary = primaryBackupFile(context)
        if (primary.exists() && primary.canRead()) {
            return runCatching { primary.readText() }.getOrNull()
        }
        val legacy = legacyBackupFile(context)
        if (legacy.exists() && legacy.canRead()) {
            return runCatching { legacy.readText() }.getOrNull()
        }
        return null
    }
}
