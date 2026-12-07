package com.smartfileorganizer.data.trash

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import com.smartfileorganizer.data.organizer.FileOrganizerRepository
import com.smartfileorganizer.data.scanner.FileScannerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Metadata record representing a file stored inside the 30-day Recycle Bin (`.SmartOrganizerTrash`).
 */
data class TrashedFileEntry(
    val trashedId: String,
    val trashedFilePath: String,
    val originalPath: String,
    val fileName: String,
    val sizeBytes: Long,
    val categoryId: String,
    val trashedTimestamp: Long
) {
    /**
     * Number of days remaining before this item is automatically purged (30-day retention).
     */
    fun daysRemaining(nowMillis: Long = System.currentTimeMillis()): Int {
        val elapsedMillis = (nowMillis - trashedTimestamp).coerceAtLeast(0L)
        val elapsedDays = TimeUnit.MILLISECONDS.toDays(elapsedMillis).toInt()
        return (TrashRepository.RETENTION_DAYS - elapsedDays).coerceAtLeast(0)
    }
}

/**
 * Result of a Recycle Bin operation (Move to Trash, Restore, or Permanent Delete).
 */
data class TrashOperationResult(
    val isSuccess: Boolean,
    val affectedCount: Int = 0,
    val totalBytes: Long = 0L,
    val message: String = ""
)

/**
 * Repository managing the 30-Day Recycle Bin located at
 * `File(Environment.getExternalStorageDirectory(), ".SmartOrganizerTrash")`
 * with a persistent JSON index (`trash_index.json`).
 */
class TrashRepository(
    private val customRootDir: File? = null
) {

    companion object {
        const val TRASH_FOLDER_NAME = ".SmartOrganizerTrash"
        const val TRASH_INDEX_FILE_NAME = "trash_index.json"
        const val RETENTION_DAYS = 30
        val RETENTION_MILLIS: Long = TimeUnit.DAYS.toMillis(RETENTION_DAYS.toLong())
    }

    private val mutex = Mutex()

    private fun resolveTrashDirectory(): File {
        val baseDir = customRootDir ?: runCatching {
            Environment.getExternalStorageDirectory()
        }.getOrNull() ?: File("/storage/emulated/0")
        return File(baseDir, TRASH_FOLDER_NAME)
    }

    private fun resolveIndexFile(): File {
        return File(resolveTrashDirectory(), TRASH_INDEX_FILE_NAME)
    }

    /**
     * Loads all active [TrashedFileEntry] items from `.SmartOrganizerTrash/trash_index.json`,
     * automatically purging any items older than 30 days or missing on disk.
     */
    suspend fun loadTrashedFiles(
        nowMillis: Long = System.currentTimeMillis()
    ): List<TrashedFileEntry> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val trashDir = resolveTrashDirectory()
            if (!trashDir.exists()) return@withLock emptyList()

            val currentEntries = readIndexInternal()
            val validEntries = mutableListOf<TrashedFileEntry>()
            var changed = false

            for (entry in currentEntries) {
                val trashedFile = File(entry.trashedFilePath)
                val ageMillis = nowMillis - entry.trashedTimestamp
                if (!trashedFile.exists()) {
                    changed = true
                    continue
                }
                if (ageMillis >= RETENTION_MILLIS) {
                    trashedFile.delete()
                    changed = true
                    continue
                }
                validEntries.add(entry)
            }

            if (changed) {
                writeIndexInternal(validEntries)
            }

            validEntries.sortedByDescending { it.trashedTimestamp }
        }
    }

    /**
     * Moves one or more files in [sourcePaths] into `.SmartOrganizerTrash` and records their original
     * locations in `trash_index.json`.
     */
    suspend fun moveFilesToTrash(
        context: Context?,
        sourcePaths: List<String>
    ): TrashOperationResult = withContext(Dispatchers.IO) {
        if (sourcePaths.isEmpty()) {
            return@withContext TrashOperationResult(
                isSuccess = false,
                message = "No files selected."
            )
        }

        mutex.withLock {
            val trashDir = resolveTrashDirectory()
            if (!trashDir.exists() && !trashDir.mkdirs()) {
                return@withLock TrashOperationResult(
                    isSuccess = false,
                    message = "Could not initialize Recycle Bin folder."
                )
            }
            // Ensure media scanners ignore the hidden trash folder
            runCatching { File(trashDir, ".nomedia").createNewFile() }

            val existingEntries = readIndexInternal().toMutableList()
            var trashedCount = 0
            var trashedBytes = 0L
            val removedSourcePaths = mutableListOf<String>()

            for (path in sourcePaths) {
                val srcFile = File(path)
                if (!srcFile.exists() || !srcFile.isFile) continue

                val id = UUID.randomUUID().toString().take(8)
                val storedFileName = "${id}_${srcFile.name}"
                val uniqueTrashName = FileOrganizerRepository.resolveUniqueFileName(trashDir, storedFileName)
                val destTrashFile = File(trashDir, uniqueTrashName)
                val size = srcFile.length()
                val ext = srcFile.extension.lowercase()
                val categoryId = FileScannerRepository.resolveCategoryId(ext) ?: "documents"

                val moved = moveFileSafely(srcFile, destTrashFile, size)
                if (moved) {
                    trashedCount++
                    trashedBytes += size
                    removedSourcePaths.add(srcFile.absolutePath)
                    existingEntries.add(
                        TrashedFileEntry(
                            trashedId = id,
                            trashedFilePath = destTrashFile.absolutePath,
                            originalPath = srcFile.absolutePath,
                            fileName = srcFile.name,
                            sizeBytes = size,
                            categoryId = categoryId,
                            trashedTimestamp = System.currentTimeMillis()
                        )
                    )
                }
            }

            writeIndexInternal(existingEntries)
            scanMediaPaths(context, removedSourcePaths)

            if (trashedCount > 0) {
                TrashOperationResult(
                    isSuccess = true,
                    affectedCount = trashedCount,
                    totalBytes = trashedBytes,
                    message = "Moved $trashedCount ${if (trashedCount == 1) "file" else "files"} to Recycle Bin."
                )
            } else {
                TrashOperationResult(
                    isSuccess = false,
                    message = "Could not move selected files to Recycle Bin."
                )
            }
        }
    }

    /**
     * Restores the trashed files matching [trashedIds] back to their original folder paths
     * (using conflict-free naming if another file with the same name now exists).
     */
    suspend fun restoreFromTrash(
        context: Context?,
        trashedIds: Set<String>
    ): TrashOperationResult = withContext(Dispatchers.IO) {
        if (trashedIds.isEmpty()) {
            return@withContext TrashOperationResult(
                isSuccess = false,
                message = "No items selected to restore."
            )
        }

        mutex.withLock {
            val currentEntries = readIndexInternal()
            val remainingEntries = mutableListOf<TrashedFileEntry>()
            val restoredPaths = mutableListOf<String>()
            var restoredCount = 0
            var restoredBytes = 0L

            for (entry in currentEntries) {
                if (entry.trashedId !in trashedIds) {
                    remainingEntries.add(entry)
                    continue
                }

                val trashedFile = File(entry.trashedFilePath)
                if (!trashedFile.exists()) {
                    continue
                }

                val originalTarget = File(entry.originalPath)
                val targetFolder = originalTarget.parentFile ?: resolveTrashDirectory().parentFile
                if (targetFolder == null) {
                    remainingEntries.add(entry)
                    continue
                }

                if (!targetFolder.exists()) {
                    targetFolder.mkdirs()
                }

                val safeRestoreName = FileOrganizerRepository.resolveUniqueFileName(
                    targetFolder,
                    entry.fileName
                )
                val finalRestoredFile = File(targetFolder, safeRestoreName)

                val moved = moveFileSafely(trashedFile, finalRestoredFile, trashedFile.length())
                if (moved) {
                    restoredCount++
                    restoredBytes += entry.sizeBytes
                    restoredPaths.add(finalRestoredFile.absolutePath)
                } else {
                    remainingEntries.add(entry)
                }
            }

            writeIndexInternal(remainingEntries)
            scanMediaPaths(context, restoredPaths)

            if (restoredCount > 0) {
                TrashOperationResult(
                    isSuccess = true,
                    affectedCount = restoredCount,
                    totalBytes = restoredBytes,
                    message = "Restored $restoredCount ${if (restoredCount == 1) "file" else "files"} to original folders."
                )
            } else {
                TrashOperationResult(
                    isSuccess = false,
                    message = "Could not restore selected files."
                )
            }
        }
    }

    /**
     * Permanently deletes specific trashed items matching [trashedIds] from the Recycle Bin.
     */
    suspend fun deletePermanentlyFromTrash(
        trashedIds: Set<String>
    ): TrashOperationResult = withContext(Dispatchers.IO) {
        if (trashedIds.isEmpty()) {
            return@withContext TrashOperationResult(
                isSuccess = false,
                message = "No items selected."
            )
        }

        mutex.withLock {
            val currentEntries = readIndexInternal()
            val remainingEntries = mutableListOf<TrashedFileEntry>()
            var deletedCount = 0
            var freedBytes = 0L

            for (entry in currentEntries) {
                if (entry.trashedId in trashedIds) {
                    val file = File(entry.trashedFilePath)
                    if (!file.exists() || file.delete()) {
                        deletedCount++
                        freedBytes += entry.sizeBytes
                    } else {
                        remainingEntries.add(entry)
                    }
                } else {
                    remainingEntries.add(entry)
                }
            }

            writeIndexInternal(remainingEntries)

            TrashOperationResult(
                isSuccess = deletedCount > 0,
                affectedCount = deletedCount,
                totalBytes = freedBytes,
                message = "Permanently deleted $deletedCount ${if (deletedCount == 1) "file" else "files"} (${FileScannerRepository.formatFileSize(freedBytes)} freed)."
            )
        }
    }

    /**
     * Empties all files currently stored in the Recycle Bin.
     */
    suspend fun emptyTrash(): TrashOperationResult = withContext(Dispatchers.IO) {
        mutex.withLock {
            val currentEntries = readIndexInternal()
            var deletedCount = 0
            var freedBytes = 0L

            for (entry in currentEntries) {
                val file = File(entry.trashedFilePath)
                if (!file.exists() || file.delete()) {
                    deletedCount++
                    freedBytes += entry.sizeBytes
                }
            }

            writeIndexInternal(emptyList())

            TrashOperationResult(
                isSuccess = true,
                affectedCount = deletedCount,
                totalBytes = freedBytes,
                message = "Recycle Bin emptied (${FileScannerRepository.formatFileSize(freedBytes)} freed)."
            )
        }
    }

    private fun readIndexInternal(): List<TrashedFileEntry> {
        val indexFile = resolveIndexFile()
        if (!indexFile.exists() || !indexFile.isFile) return emptyList()

        return try {
            val lines = indexFile.readLines(Charsets.UTF_8)
            val result = mutableListOf<TrashedFileEntry>()
            for (line in lines) {
                val trimmed = line.trim()
                if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) continue
                parseJsonEntry(trimmed)?.let { result.add(it) }
            }
            result
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeIndexInternal(entries: List<TrashedFileEntry>) {
        val trashDir = resolveTrashDirectory()
        if (!trashDir.exists()) {
            trashDir.mkdirs()
        }
        val indexFile = resolveIndexFile()
        try {
            val jsonContent = buildString {
                append("[\n")
                entries.forEachIndexed { idx, entry ->
                    append("  ")
                    append(serializeJsonEntry(entry))
                    if (idx < entries.lastIndex) append(",")
                    append("\n")
                }
                append("]\n")
            }
            indexFile.writeText(jsonContent, Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    private fun serializeJsonEntry(entry: TrashedFileEntry): String {
        return buildString {
            append("{")
            append("\"trashedId\":\"${escapeJson(entry.trashedId)}\",")
            append("\"trashedFilePath\":\"${escapeJson(entry.trashedFilePath)}\",")
            append("\"originalPath\":\"${escapeJson(entry.originalPath)}\",")
            append("\"fileName\":\"${escapeJson(entry.fileName)}\",")
            append("\"sizeBytes\":${entry.sizeBytes},")
            append("\"categoryId\":\"${escapeJson(entry.categoryId)}\",")
            append("\"trashedTimestamp\":${entry.trashedTimestamp}")
            append("}")
        }
    }

    private fun parseJsonEntry(jsonLine: String): TrashedFileEntry? {
        val cleaned = jsonLine.removeSuffix(",").trim()
        val trashedId = extractStringField(cleaned, "trashedId") ?: return null
        val trashedFilePath = extractStringField(cleaned, "trashedFilePath") ?: return null
        val originalPath = extractStringField(cleaned, "originalPath") ?: return null
        val fileName = extractStringField(cleaned, "fileName") ?: return null
        val sizeBytes = extractLongField(cleaned, "sizeBytes") ?: 0L
        val categoryId = extractStringField(cleaned, "categoryId") ?: "documents"
        val trashedTimestamp = extractLongField(cleaned, "trashedTimestamp") ?: 0L

        return TrashedFileEntry(
            trashedId = trashedId,
            trashedFilePath = trashedFilePath,
            originalPath = originalPath,
            fileName = fileName,
            sizeBytes = sizeBytes,
            categoryId = categoryId,
            trashedTimestamp = trashedTimestamp
        )
    }

    private fun escapeJson(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
    }

    private fun extractStringField(json: String, key: String): String? {
        val pattern = Regex("\"$key\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
        val match = pattern.find(json) ?: return null
        return match.groupValues[1]
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
    }

    private fun extractLongField(json: String, key: String): Long? {
        val pattern = Regex("\"$key\"\\s*:\\s*(-?\\d+)")
        val match = pattern.find(json) ?: return null
        return match.groupValues[1].toLongOrNull()
    }

    private fun moveFileSafely(sourceFile: File, destFile: File, expectedSize: Long): Boolean {
        return try {
            if (sourceFile.renameTo(destFile)) {
                return destFile.exists()
            }
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                    output.fd.sync()
                }
            }
            if (destFile.exists() && destFile.length() == expectedSize) {
                if (sourceFile.delete()) {
                    true
                } else {
                    destFile.delete()
                    false
                }
            } else {
                destFile.delete()
                false
            }
        } catch (e: Exception) {
            if (destFile.exists() && sourceFile.exists()) {
                destFile.delete()
            }
            false
        }
    }

    private fun scanMediaPaths(context: Context?, paths: List<String>) {
        if (context != null && paths.isNotEmpty()) {
            runCatching {
                MediaScannerConnection.scanFile(
                    context.applicationContext,
                    paths.toTypedArray(),
                    null,
                    null
                )
            }
        }
    }
}
