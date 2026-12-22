package com.auratv.launcher.data

import android.content.Context
import android.os.Environment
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
            ?: "${Environment.getExternalStorageDirectory().path}/Android/data/${context.packageName}/files/wallpapers"

    suspend fun scanLocalWallpapers(context: Context): List<LocalWallpaperItem> = withContext(Dispatchers.IO) {
        val dirs = listOfNotNull(wallpapersDirectory(context))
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
    internal const val MAX_BACKUP_BYTES = 2L * 1024L * 1024L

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
        val parent = target.parentFile
        parent?.mkdirs()
        val tmpFile = File(parent ?: context.filesDir, "$BACKUP_FILENAME.tmp")
        try {
            tmpFile.writeText(jsonText, Charsets.UTF_8)
            if (target.exists() && !tmpFile.renameTo(target)) {
                // Fallback when renameTo across existing file fails on some FUSE/FAT mounts
                target.writeText(jsonText, Charsets.UTF_8)
                tmpFile.delete()
            } else if (!target.exists() && !tmpFile.renameTo(target)) {
                target.writeText(jsonText, Charsets.UTF_8)
                tmpFile.delete()
            }
        } finally {
            if (tmpFile.exists()) {
                runCatching { tmpFile.delete() }
            }
        }
        return target
    }

    fun readBackupOrNull(context: Context): String? {
        val primary = primaryBackupFile(context)
        readBoundedText(primary, MAX_BACKUP_BYTES)?.let { return it }
        val legacy = legacyBackupFile(context)
        return readBoundedText(legacy, MAX_BACKUP_BYTES)
    }

    internal fun readBoundedText(file: File, maxBytes: Long): String? {
        if (!file.exists() || !file.isFile || !file.canRead()) return null
        val size = runCatching { file.length() }.getOrDefault(-1L)
        if (size <= 0L || size > maxBytes) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }
}
