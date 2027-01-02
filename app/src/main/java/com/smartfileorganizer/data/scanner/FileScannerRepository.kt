package com.smartfileorganizer.data.scanner

import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Repository responsible for scanning external storage on [Dispatchers.IO],
 * classifying files into predefined categories, and providing file management helpers.
 */
class FileScannerRepository {

    companion object {
        const val CATEGORY_IMAGES = "images"
        const val CATEGORY_VIDEOS = "videos"
        const val CATEGORY_AUDIO = "audio"
        const val CATEGORY_DOCUMENTS = "documents"
        const val CATEGORY_APKS = "apks"
        const val CATEGORY_ARCHIVES = "archives"

        val ALL_CATEGORIES = listOf(
            CATEGORY_IMAGES,
            CATEGORY_VIDEOS,
            CATEGORY_AUDIO,
            CATEGORY_DOCUMENTS,
            CATEGORY_APKS,
            CATEGORY_ARCHIVES
        )

        private val IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "heic", "gif", "bmp"
        )
        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "mov", "avi", "webm", "3gp"
        )
        private val AUDIO_EXTENSIONS = setOf(
            "mp3", "wav", "flac", "m4a", "aac", "ogg"
        )
        private val DOCUMENT_EXTENSIONS = setOf(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "txt", "csv", "json", "md", "epub", "mobi"
        )
        private val APK_EXTENSIONS = setOf(
            "apk", "apks", "xapk"
        )
        private val ARCHIVE_EXTENSIONS = setOf(
            "zip", "rar", "7z", "tar", "gz"
        )

        /**
         * Determines the category ID for a given file extension (case-insensitive),
         * or returns null if the extension does not match any tracked category.
         */
        fun resolveCategoryId(extension: String): String? {
            val normalized = extension.lowercase(Locale.ROOT).trim()
            if (normalized.isEmpty()) return null
            return when (normalized) {
                in IMAGE_EXTENSIONS -> CATEGORY_IMAGES
                in VIDEO_EXTENSIONS -> CATEGORY_VIDEOS
                in AUDIO_EXTENSIONS -> CATEGORY_AUDIO
                in DOCUMENT_EXTENSIONS -> CATEGORY_DOCUMENTS
                in APK_EXTENSIONS -> CATEGORY_APKS
                in ARCHIVE_EXTENSIONS -> CATEGORY_ARCHIVES
                else -> null
            }
        }

        /**
         * Formats a file size in bytes into a clean human-readable string (B, KB, MB, GB).
         */
        fun formatFileSize(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val kb = 1024.0
            val mb = kb * 1024.0
            val gb = mb * 1024.0

            return when {
                bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
                bytes >= mb -> String.format(Locale.US, "%.2f MB", bytes / mb)
                bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
                else -> "$bytes B"
            }
        }

        private val DATE_FORMATTER: ThreadLocal<SimpleDateFormat> = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat {
                return SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.US)
            }
        }

        /**
         * Formats a unix epoch timestamp (in milliseconds) into a clean readable date string.
         */
        fun formatLastModifiedDate(timestampMillis: Long): String {
            if (timestampMillis <= 0L) return "Unknown date"
            return try {
                DATE_FORMATTER.get()?.format(Date(timestampMillis)) ?: "Unknown date"
            } catch (e: Exception) {
                "Unknown date"
            }
        }
    }

    /**
     * Scans [Environment.getExternalStorageDirectory] recursively on [Dispatchers.IO],
     * skipping hidden files/folders (starting with `.`) and restricted system directories
     * (`Android/data` and `Android/obb`).
     */
    suspend fun scanExternalStorage(): Map<String, List<ScannedFile>> = withContext(Dispatchers.IO) {
        val groupedResult = ALL_CATEGORIES.associateWith { mutableListOf<ScannedFile>() }

        val rootDir = try {
            Environment.getExternalStorageDirectory()
        } catch (e: Exception) {
            null
        }

        if (rootDir == null || !rootDir.exists() || !rootDir.canRead()) {
            return@withContext groupedResult.mapValues { it.value.toList() }
        }

        val rootPath = rootDir.absolutePath
        val restrictedDataPath = "$rootPath/Android/data"
        val restrictedObbPath = "$rootPath/Android/obb"

        val directoryQueue = ArrayDeque<File>()
        directoryQueue.add(rootDir)

        while (directoryQueue.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val currentDir = directoryQueue.removeFirst()
            val children = try {
                currentDir.listFiles()
            } catch (e: SecurityException) {
                null
            } ?: continue

            for (i in children.indices) {
                if ((i and 63) == 0) {
                    currentCoroutineContext().ensureActive()
                }
                val child = children[i]
                val name = child.name
                // Skip hidden files and folders starting with '.'
                if (name.startsWith(".")) continue

                val childPath = child.absolutePath
                // Skip restricted system directories (Android/data and Android/obb)
                if (
                    childPath.equals(restrictedDataPath, ignoreCase = true) ||
                    childPath.equals(restrictedObbPath, ignoreCase = true) ||
                    childPath.startsWith("$restrictedDataPath/", ignoreCase = true) ||
                    childPath.startsWith("$restrictedObbPath/", ignoreCase = true)
                ) {
                    continue
                }

                if (child.isDirectory) {
                    directoryQueue.addLast(child)
                } else if (child.isFile) {
                    val ext = child.extension.lowercase(Locale.ROOT)
                    val categoryId = resolveCategoryId(ext)
                    if (categoryId != null) {
                        val scannedFile = ScannedFile(
                            id = childPath,
                            name = name,
                            path = childPath,
                            sizeBytes = child.length(),
                            lastModified = child.lastModified(),
                            extension = ext,
                            categoryId = categoryId
                        )
                        groupedResult[categoryId]?.add(scannedFile)
                    }
                }
            }
        }

        // Sort each category's files by lastModified descending (newest first)
        groupedResult.mapValues { (_, list) ->
            list.sortedByDescending { it.lastModified }
        }
    }

    /**
     * Permanently deletes a file from storage on [Dispatchers.IO].
     * Returns true if the file was deleted or no longer exists.
     */
    suspend fun deleteFile(filePath: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val target = File(filePath)
            if (!target.exists()) {
                true
            } else {
                target.delete()
            }
        } catch (e: Exception) {
            false
        }
    }
}
