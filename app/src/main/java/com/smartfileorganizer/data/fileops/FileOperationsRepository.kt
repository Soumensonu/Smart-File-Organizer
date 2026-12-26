package com.smartfileorganizer.data.fileops

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import com.smartfileorganizer.core.utils.FileActionHelper
import com.smartfileorganizer.data.organizer.FileOrganizerRepository
import com.smartfileorganizer.data.scanner.FileScannerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.NumberFormat
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Outcome returned by file manager operations (Rename, Copy, Move, Compress ZIP, Extract ZIP, Create Folder).
 */
data class FileOperationResult(
    val isSuccess: Boolean,
    val affectedCount: Int = 0,
    val outputPath: String? = null,
    val message: String = ""
)

/**
 * Detailed metadata and attributes of a single file or directory.
 */
data class FilePropertiesInfo(
    val name: String,
    val fullPath: String,
    val parentFolder: String,
    val sizeBytes: Long,
    val formattedSize: String,
    val exactBytesFormatted: String,
    val lastModifiedMillis: Long,
    val formattedModifiedDate: String,
    val mimeType: String,
    val isDirectory: Boolean,
    val itemCount: Int,
    val permissionsSummary: String
)

/**
 * Repository executing power-user File Manager operations safely on [Dispatchers.IO]:
 * - Rename with automatic extension preservation
 * - Copy & Move with conflict-free naming and byte-length verification
 * - Compress to `.zip` (single or multiple files/folders)
 * - Extract `.zip` with Zip-Slip path traversal protection
 * - Create new folders and inspect detailed file properties
 */
class FileOperationsRepository {

    /**
     * Renames a file or folder at [filePath] to [rawNewName] within the same parent directory.
     * - Preserves the original extension if [filePath] is a file and the user omitted an extension.
     * - Rejects blank or invalid names containing path separators.
     */
    suspend fun renameFile(
        context: Context?,
        filePath: String,
        rawNewName: String
    ): FileOperationResult = withContext(Dispatchers.IO) {
        val source = File(filePath)
        if (!source.exists()) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "The file or folder no longer exists."
            )
        }

        val cleanedName = rawNewName.trim()
        if (cleanedName.isEmpty() || cleanedName.contains('/') || cleanedName.contains('\\')) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "Please enter a valid name without slashes."
            )
        }

        val parentDir = source.parentFile ?: return@withContext FileOperationResult(
            isSuccess = false,
            message = "Cannot rename root directory."
        )

        val finalTargetName = if (source.isFile) {
            val originalExt = source.extension
            val hasNewExt = cleanedName.contains('.') && cleanedName.substringAfterLast('.').isNotBlank()
            if (originalExt.isNotEmpty() && !hasNewExt) {
                "$cleanedName.$originalExt"
            } else {
                cleanedName
            }
        } else {
            cleanedName
        }

        if (finalTargetName == source.name) {
            return@withContext FileOperationResult(
                isSuccess = true,
                affectedCount = 1,
                outputPath = source.absolutePath,
                message = "Name unchanged."
            )
        }

        val targetFile = File(parentDir, finalTargetName)
        if (targetFile.exists()) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "A file named \"$finalTargetName\" already exists in this folder."
            )
        }

        return@withContext try {
            val oldPath = source.absolutePath
            val renamed = source.renameTo(targetFile)
            if (renamed && targetFile.exists()) {
                scanPaths(context, listOf(oldPath, targetFile.absolutePath))
                FileOperationResult(
                    isSuccess = true,
                    affectedCount = 1,
                    outputPath = targetFile.absolutePath,
                    message = "Renamed to \"$finalTargetName\"."
                )
            } else {
                FileOperationResult(
                    isSuccess = false,
                    message = "Could not rename \"${source.name}\"."
                )
            }
        } catch (e: Exception) {
            FileOperationResult(
                isSuccess = false,
                message = "Error renaming file: ${e.localizedMessage ?: "Unknown error"}"
            )
        }
    }

    /**
     * Copies one or more files/folders in [sourcePaths] into [targetDirPath] on [Dispatchers.IO]
     * using conflict-free naming so existing files are never overwritten.
     */
    suspend fun copyFilesToDirectory(
        context: Context?,
        sourcePaths: List<String>,
        targetDirPath: String
    ): FileOperationResult = withContext(Dispatchers.IO) {
        val targetDir = File(targetDirPath)
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "Could not access destination folder."
            )
        }

        var copiedCount = 0
        val scannedPaths = mutableListOf<String>()

        for (path in sourcePaths) {
            val source = File(path)
            if (!source.exists()) continue

            val uniqueName = FileOrganizerRepository.resolveUniqueFileName(targetDir, source.name)
            val destination = File(targetDir, uniqueName)

            val ok = if (source.isDirectory) {
                copyDirectoryRecursively(source, destination, scannedPaths)
            } else {
                copySingleFileSafely(source, destination).also { success ->
                    if (success) scannedPaths.add(destination.absolutePath)
                }
            }

            if (ok) {
                copiedCount++
            }
        }

        scanPaths(context, scannedPaths)

        if (copiedCount > 0) {
            FileOperationResult(
                isSuccess = true,
                affectedCount = copiedCount,
                outputPath = targetDir.absolutePath,
                message = "Copied $copiedCount ${if (copiedCount == 1) "item" else "items"} to ${targetDir.name}."
            )
        } else {
            FileOperationResult(
                isSuccess = false,
                message = "Could not copy selected items."
            )
        }
    }

    /**
     * Moves one or more files/folders in [sourcePaths] into [targetDirPath] on [Dispatchers.IO]
     * using conflict-free naming and size verification before removing the source.
     */
    suspend fun moveFilesToDirectory(
        context: Context?,
        sourcePaths: List<String>,
        targetDirPath: String
    ): FileOperationResult = withContext(Dispatchers.IO) {
        val targetDir = File(targetDirPath)
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "Could not access destination folder."
            )
        }

        var movedCount = 0
        val scannedPaths = mutableListOf<String>()

        for (path in sourcePaths) {
            val source = File(path)
            if (!source.exists()) continue

            // Skip moving a folder into itself or its own descendant
            if (source.isDirectory) {
                val srcCanonical = runCatching { source.canonicalPath }.getOrDefault(source.absolutePath)
                val dstCanonical = runCatching { targetDir.canonicalPath }.getOrDefault(targetDir.absolutePath)
                if (dstCanonical == srcCanonical || dstCanonical.startsWith("$srcCanonical/")) {
                    continue
                }
            }

            // If already in the same parent folder, skip
            if (source.parentFile?.absolutePath == targetDir.absolutePath) {
                continue
            }

            val uniqueName = FileOrganizerRepository.resolveUniqueFileName(targetDir, source.name)
            val destination = File(targetDir, uniqueName)
            val oldPath = source.absolutePath

            val ok = moveSingleItemSafely(source, destination, scannedPaths)
            if (ok) {
                movedCount++
                scannedPaths.add(oldPath)
                scannedPaths.add(destination.absolutePath)
            }
        }

        scanPaths(context, scannedPaths)

        if (movedCount > 0) {
            FileOperationResult(
                isSuccess = true,
                affectedCount = movedCount,
                outputPath = targetDir.absolutePath,
                message = "Moved $movedCount ${if (movedCount == 1) "item" else "items"} to ${targetDir.name}."
            )
        } else {
            FileOperationResult(
                isSuccess = false,
                message = "No items were moved."
            )
        }
    }

    /**
     * Compresses one or more files/folders in [sourcePaths] into a `.zip` archive inside [targetDirPath].
     */
    suspend fun compressToZip(
        context: Context?,
        sourcePaths: List<String>,
        targetDirPath: String,
        zipFileName: String
    ): FileOperationResult = withContext(Dispatchers.IO) {
        val existingSources = sourcePaths.map { File(it) }.filter { it.exists() }
        if (existingSources.isEmpty()) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "No valid files selected to compress."
            )
        }

        val targetDir = File(targetDirPath)
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "Could not access destination folder."
            )
        }

        val cleanedBase = zipFileName.trim().ifEmpty { "Archive.zip" }
        val normalizedZipName = if (cleanedBase.lowercase(Locale.ROOT).endsWith(".zip")) {
            cleanedBase
        } else {
            "$cleanedBase.zip"
        }

        val uniqueZipName = FileOrganizerRepository.resolveUniqueFileName(targetDir, normalizedZipName)
        val zipFile = File(targetDir, uniqueZipName)

        return@withContext try {
            var entryCount = 0
            ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                for (src in existingSources) {
                    entryCount += addFileOrDirectoryToZip(zos, src, parentEntryPrefix = "")
                }
            }

            if (zipFile.exists() && zipFile.length() > 0L) {
                scanPaths(context, listOf(zipFile.absolutePath))
                FileOperationResult(
                    isSuccess = true,
                    affectedCount = entryCount,
                    outputPath = zipFile.absolutePath,
                    message = "Created \"$uniqueZipName\" (${FileScannerRepository.formatFileSize(zipFile.length())})."
                )
            } else {
                zipFile.delete()
                FileOperationResult(
                    isSuccess = false,
                    message = "Could not create ZIP archive."
                )
            }
        } catch (e: Exception) {
            if (zipFile.exists()) {
                zipFile.delete()
            }
            FileOperationResult(
                isSuccess = false,
                message = "Compression failed: ${e.localizedMessage ?: "Unknown error"}"
            )
        }
    }

    /**
     * Safely extracts a `.zip` archive at [zipFilePath] into a conflict-free subfolder inside [targetDirPath]
     * with strict Zip-Slip path traversal protection, header validation, and optional progress reporting.
     */
    suspend fun extractZip(
        context: Context?,
        zipFilePath: String,
        targetDirPath: String,
        onProgress: ((extractedFiles: Int, currentEntryName: String) -> Unit)? = null
    ): FileOperationResult = withContext(Dispatchers.IO) {
        val zipFile = File(zipFilePath)
        if (!zipFile.exists() || !zipFile.isFile || !zipFile.canRead()) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "ZIP archive not found or unreadable."
            )
        }

        // Validate ZIP magic signature so corrupted/renamed files don't silently extract 0 entries
        if (!hasValidZipSignature(zipFile)) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "This archive appears corrupted or isn't a valid ZIP file."
            )
        }

        val targetParentDir = File(targetDirPath)
        if (!targetParentDir.exists() && !targetParentDir.mkdirs()) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "Could not access extraction folder."
            )
        }

        val defaultSubfolderName = zipFile.nameWithoutExtension.ifBlank { "Extracted" }
        val uniqueExtractFolderName = FileOrganizerRepository.resolveUniqueFileName(
            targetParentDir,
            defaultSubfolderName
        )
        val extractionRootDir = File(targetParentDir, uniqueExtractFolderName)
        if (!extractionRootDir.exists() && !extractionRootDir.mkdirs()) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "Could not create extraction folder."
            )
        }

        val canonicalDestRoot = extractionRootDir.canonicalPath
        val extractedPaths = mutableListOf<String>()
        var extractedFilesCount = 0
        var sawAnyEntry = false

        return@withContext try {
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                val buffer = ByteArray(64 * 1024)
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    currentCoroutineContext().ensureActive()
                    sawAnyEntry = true
                    val currentEntry = entry
                    val outFile = File(extractionRootDir, currentEntry.name)
                    val canonicalOutPath = outFile.canonicalPath

                    // Zip-Slip security check: destination must stay strictly inside extractionRootDir
                    if (
                        !canonicalOutPath.equals(canonicalDestRoot, ignoreCase = false) &&
                        !canonicalOutPath.startsWith("$canonicalDestRoot${File.separator}")
                    ) {
                        throw SecurityException("Blocked unsafe path in archive: ${currentEntry.name}")
                    }

                    if (currentEntry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        onProgress?.invoke(extractedFilesCount, File(currentEntry.name).name)
                        BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                            var read: Int
                            while (zis.read(buffer).also { read = it } != -1) {
                                currentCoroutineContext().ensureActive()
                                bos.write(buffer, 0, read)
                            }
                            bos.flush()
                        }
                        extractedFilesCount++
                        extractedPaths.add(outFile.absolutePath)
                        onProgress?.invoke(extractedFilesCount, File(currentEntry.name).name)
                    }

                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (!sawAnyEntry) {
                extractionRootDir.deleteRecursively()
                return@withContext FileOperationResult(
                    isSuccess = false,
                    message = "This ZIP archive is empty or couldn't be read."
                )
            }

            scanPaths(context, extractedPaths)

            FileOperationResult(
                isSuccess = true,
                affectedCount = extractedFilesCount,
                outputPath = extractionRootDir.absolutePath,
                message = "Extracted $extractedFilesCount ${if (extractedFilesCount == 1) "file" else "files"} to \"$uniqueExtractFolderName\"."
            )
        } catch (e: CancellationException) {
            extractionRootDir.deleteRecursively()
            throw e
        } catch (e: SecurityException) {
            extractionRootDir.deleteRecursively()
            FileOperationResult(
                isSuccess = false,
                message = "Extraction blocked for safety: archive contains an invalid path."
            )
        } catch (e: ZipException) {
            extractionRootDir.deleteRecursively()
            val lowerMsg = e.localizedMessage?.lowercase(Locale.ROOT).orEmpty()
            val userMsg = if (lowerMsg.contains("encrypt") || lowerMsg.contains("password")) {
                "This ZIP archive is password-protected and can't be extracted here. Try opening it with another app."
            } else {
                "This ZIP archive appears corrupted or unsupported."
            }
            FileOperationResult(
                isSuccess = false,
                message = userMsg
            )
        } catch (e: EOFException) {
            extractionRootDir.deleteRecursively()
            FileOperationResult(
                isSuccess = false,
                message = "This ZIP archive is incomplete or corrupted."
            )
        } catch (e: Exception) {
            extractionRootDir.deleteRecursively()
            FileOperationResult(
                isSuccess = false,
                message = "Could not extract archive: ${e.localizedMessage ?: "Unreadable ZIP"}"
            )
        }
    }

    private fun hasValidZipSignature(file: File): Boolean {
        return runCatching {
            if (file.length() < 4L) return@runCatching false
            val header = ByteArray(4)
            FileInputStream(file).use { fis ->
                if (fis.read(header) < 4) return@runCatching false
            }
            val b0 = header[0].toInt() and 0xFF
            val b1 = header[1].toInt() and 0xFF
            val b2 = header[2].toInt() and 0xFF
            val b3 = header[3].toInt() and 0xFF
            // Local file header (PK\x03\x04), empty archive (PK\x05\x06), or spanned archive (PK\x07\x08)
            b0 == 0x50 && b1 == 0x4B && (
                (b2 == 0x03 && b3 == 0x04) ||
                    (b2 == 0x05 && b3 == 0x06) ||
                    (b2 == 0x07 && b3 == 0x08)
                )
        }.getOrDefault(false)
    }

    /**
     * Creates a new directory named [folderName] inside [parentDirPath].
     */
    suspend fun createFolder(
        parentDirPath: String,
        folderName: String
    ): FileOperationResult = withContext(Dispatchers.IO) {
        val cleaned = folderName.trim()
        if (cleaned.isEmpty() || cleaned.contains('/') || cleaned.contains('\\')) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "Please enter a valid folder name."
            )
        }

        val parentDir = File(parentDirPath)
        if (!parentDir.exists() || !parentDir.isDirectory) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "Parent directory is not accessible."
            )
        }

        val newFolder = File(parentDir, cleaned)
        if (newFolder.exists()) {
            return@withContext FileOperationResult(
                isSuccess = false,
                message = "A folder named \"$cleaned\" already exists."
            )
        }

        return@withContext if (newFolder.mkdirs() || newFolder.exists()) {
            FileOperationResult(
                isSuccess = true,
                affectedCount = 1,
                outputPath = newFolder.absolutePath,
                message = "Created folder \"$cleaned\"."
            )
        } else {
            FileOperationResult(
                isSuccess = false,
                message = "Could not create folder \"$cleaned\"."
            )
        }
    }

    /**
     * Creates a new text/code file inside [parentDirPath] with [fileName] and [initialContent] on [Dispatchers.IO].
     * - Defaults to `.txt` if no extension is provided.
     * - Uses [FileOrganizerRepository.resolveUniqueFileName] so existing files are never overwritten.
     * - Writes [initialContent] in UTF-8 and notifies [MediaScannerConnection].
     */
    suspend fun createFile(
        context: Context?,
        parentDirPath: String,
        fileName: String,
        initialContent: String = ""
    ): File? = withContext(Dispatchers.IO) {
        val cleaned = fileName.trim()
        if (cleaned.isEmpty() || cleaned.contains('/') || cleaned.contains('\\')) {
            return@withContext null
        }

        val parentDir = File(parentDirPath)
        if (!parentDir.exists() && !parentDir.mkdirs()) {
            return@withContext null
        }
        if (!parentDir.isDirectory) {
            return@withContext null
        }

        val hasExtension = cleaned.contains('.') &&
            cleaned.substringBeforeLast('.').isNotBlank() &&
            cleaned.substringAfterLast('.').isNotBlank()

        val normalizedName = if (hasExtension) {
            cleaned
        } else {
            "${cleaned.removeSuffix(".")}.txt"
        }

        val uniqueName = FileOrganizerRepository.resolveUniqueFileName(parentDir, normalizedName)
        if (uniqueName.lowercase(Locale.ROOT).endsWith(".pdf")) {
            return@withContext createPdfFile(
                context = context,
                parentDirPath = parentDirPath,
                fileName = uniqueName,
                content = initialContent
            )
        }

        val targetFile = File(parentDir, uniqueName)

        return@withContext try {
            targetFile.writeText(initialContent, Charsets.UTF_8)
            if (targetFile.exists() && targetFile.isFile) {
                scanPaths(context, listOf(targetFile.absolutePath))
                targetFile
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Generates a real, multi-page A4 (`595 x 842` pt) PDF file using native Android [PdfDocument].
     * Wraps long lines and paragraphs cleanly across pages and notifies [MediaScannerConnection].
     */
    suspend fun createPdfFile(
        context: Context?,
        parentDirPath: String,
        fileName: String,
        content: String
    ): File? = withContext(Dispatchers.IO) {
        val cleaned = fileName.trim()
        if (cleaned.isEmpty() || cleaned.contains('/') || cleaned.contains('\\')) {
            return@withContext null
        }

        val parentDir = File(parentDirPath)
        if (!parentDir.exists() && !parentDir.mkdirs()) {
            return@withContext null
        }
        if (!parentDir.isDirectory) {
            return@withContext null
        }

        val normalizedPdfName = if (cleaned.lowercase(Locale.ROOT).endsWith(".pdf")) {
            cleaned
        } else {
            val base = cleaned.substringBeforeLast('.').ifBlank { "Document" }
            "$base.pdf"
        }

        val uniqueName = FileOrganizerRepository.resolveUniqueFileName(parentDir, normalizedPdfName)
        val targetFile = File(parentDir, uniqueName)

        val pageWidth = 595
        val pageHeight = 842
        val marginH = 44f
        val marginTop = 52f
        val marginBottom = 48f
        val usableWidth = pageWidth - (marginH * 2f)
        val lineHeight = 18f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 26, 40)
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(36, 42, 56)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val pdfDocument = PdfDocument()
        return@withContext try {
            val wrappedLines = wrapTextIntoLines(
                text = content.ifEmpty { " " },
                paint = bodyPaint,
                maxWidth = usableWidth
            )
            var lineIdx = 0
            var pageNumber = 1

            do {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                var y = marginTop
                if (pageNumber == 1) {
                    val heading = uniqueName.substringBeforeLast('.').ifBlank { "Document" }
                    canvas.drawText(heading, marginH, y, titlePaint)
                    y += 26f
                }

                while (lineIdx < wrappedLines.size && y <= (pageHeight - marginBottom)) {
                    canvas.drawText(wrappedLines[lineIdx], marginH, y, bodyPaint)
                    y += lineHeight
                    lineIdx++
                }

                pdfDocument.finishPage(page)
                pageNumber++
            } while (lineIdx < wrappedLines.size)

            FileOutputStream(targetFile).use { fos ->
                pdfDocument.writeTo(fos)
                fos.flush()
            }

            if (targetFile.exists() && targetFile.length() > 0L) {
                scanPaths(context, listOf(targetFile.absolutePath))
                targetFile
            } else {
                targetFile.delete()
                null
            }
        } catch (e: Exception) {
            if (targetFile.exists()) targetFile.delete()
            null
        } finally {
            runCatching { pdfDocument.close() }
        }
    }

    private fun wrapTextIntoLines(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        for (paragraph in normalized.split('\n')) {
            if (paragraph.isBlank()) {
                result.add("")
                continue
            }
            val words = paragraph.split(Regex("\\s+")).filter { it.isNotEmpty() }
            var currentLine = StringBuilder()
            for (word in words) {
                val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    currentLine.clear()
                    currentLine.append(candidate)
                } else {
                    if (currentLine.isNotEmpty()) {
                        result.add(currentLine.toString())
                        currentLine = StringBuilder()
                    }
                    // Handle single words wider than the line
                    if (paint.measureText(word) <= maxWidth) {
                        currentLine.append(word)
                    } else {
                        var chunk = StringBuilder()
                        for (ch in word) {
                            val nextChunk = chunk.toString() + ch
                            if (paint.measureText(nextChunk) > maxWidth && chunk.isNotEmpty()) {
                                result.add(chunk.toString())
                                chunk = StringBuilder(ch.toString())
                            } else {
                                chunk.append(ch)
                            }
                        }
                        currentLine = chunk
                    }
                }
            }
            if (currentLine.isNotEmpty()) {
                result.add(currentLine.toString())
            }
        }
        return if (result.isEmpty()) listOf("") else result
    }

    /**
     * Reads the UTF-8 text content of a file at [filePath] on [Dispatchers.IO].
     * Returns `null` if the file does not exist or cannot be read.
     */
    suspend fun readTextFile(filePath: String): String? = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists() || !file.isFile || !file.canRead()) {
            return@withContext null
        }
        return@withContext try {
            file.readText(Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Writes [content] in UTF-8 to the file at [filePath] on [Dispatchers.IO] and updates [MediaScannerConnection].
     */
    suspend fun saveTextFile(
        context: Context?,
        filePath: String,
        content: String
    ): Boolean = withContext(Dispatchers.IO) {
        val file = File(filePath)
        return@withContext try {
            file.parentFile?.let { parent ->
                if (!parent.exists()) parent.mkdirs()
            }
            file.writeText(content, Charsets.UTF_8)
            scanPaths(context, listOf(file.absolutePath))
            true
        } catch (e: Exception) {
            false
        }
    }

    companion object {
        val EDITABLE_TEXT_EXTENSIONS = setOf(
            "txt", "md", "doc", "csv", "json", "xml", "html", "htm", "log",
            "kt", "kts", "java", "py", "js", "ts", "css", "yaml", "yml",
            "ini", "cfg", "conf", "properties", "sh", "sql", "gradle"
        )

        val PDF_EXTENSIONS = setOf("pdf")
        val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v")
        val AUDIO_EXTENSIONS = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac", "opus", "wma")
        val ZIP_EXTENSIONS = setOf("zip")

        val QUICK_CREATE_EXTENSIONS = listOf(".txt", ".pdf", ".doc", ".md", ".csv", ".json", ".html")

        /**
         * Returns `true` if [fileNameOrPath] has a text or source-code file extension supported by the built-in editor.
         */
        fun isEditableTextFile(fileNameOrPath: String): Boolean {
            val ext = fileNameOrPath
                .substringAfterLast('.', missingDelimiterValue = "")
                .lowercase(Locale.ROOT)
                .trim()
            return ext in EDITABLE_TEXT_EXTENSIONS
        }

        /**
         * Returns `true` if [fileNameOrPath] is a PDF document supported by the built-in [PdfRenderer] viewer.
         */
        fun isPdfFile(fileNameOrPath: String): Boolean {
            val ext = fileNameOrPath
                .substringAfterLast('.', missingDelimiterValue = "")
                .lowercase(Locale.ROOT)
                .trim()
            return ext in PDF_EXTENSIONS
        }

        /**
         * Returns `true` if [fileNameOrPath] is a video supported by the built-in native video player.
         */
        fun isVideoFile(fileNameOrPath: String): Boolean {
            val ext = fileNameOrPath
                .substringAfterLast('.', missingDelimiterValue = "")
                .lowercase(Locale.ROOT)
                .trim()
            return ext in VIDEO_EXTENSIONS
        }

        /**
         * Returns `true` if [fileNameOrPath] is an audio track supported by the built-in native audio player.
         */
        fun isAudioFile(fileNameOrPath: String): Boolean {
            val ext = fileNameOrPath
                .substringAfterLast('.', missingDelimiterValue = "")
                .lowercase(Locale.ROOT)
                .trim()
            return ext in AUDIO_EXTENSIONS
        }

        /**
         * Returns `true` if [fileNameOrPath] is a `.zip` archive supported by the built-in extractor.
         */
        fun isZipFile(fileNameOrPath: String): Boolean {
            val ext = fileNameOrPath
                .substringAfterLast('.', missingDelimiterValue = "")
                .lowercase(Locale.ROOT)
                .trim()
            return ext in ZIP_EXTENSIONS
        }

        /**
         * Applies a quick extension chip (such as `.txt`, `.md`, `.csv`, `.json`, `.html`) to [currentInput].
         * If [currentInput] is blank, returns `"notes$extensionChip"`.
         * If [currentInput] already has an extension, replaces it with [extensionChip]; otherwise appends [extensionChip].
         */
        fun applyExtensionChip(currentInput: String, extensionChip: String): String {
            val normalizedExt = if (extensionChip.startsWith(".")) extensionChip else ".$extensionChip"
            val trimmed = currentInput.trim()
            if (trimmed.isEmpty()) {
                return "notes$normalizedExt"
            }
            val baseName = if (trimmed.contains('.')) {
                trimmed.substringBeforeLast('.').ifBlank { "notes" }
            } else {
                trimmed
            }
            return "$baseName$normalizedExt"
        }
    }

    /**
     * Inspects detailed properties for a file or folder at [filePath].
     */
    suspend fun getFileProperties(filePath: String): FilePropertiesInfo? = withContext(Dispatchers.IO) {
        val target = File(filePath)
        if (!target.exists()) return@withContext null

        val isDir = target.isDirectory
        val sizeBytes = if (isDir) {
            computeDirectorySize(target)
        } else {
            target.length()
        }
        val itemCount = if (isDir) {
            target.listFiles()?.size ?: 0
        } else {
            1
        }
        val mime = if (isDir) {
            "Folder / Directory"
        } else {
            FileActionHelper.resolveMimeType(target.name)
        }

        val permissions = buildString {
            append(if (target.canRead()) "Readable" else "Read-Restricted")
            append(" • ")
            append(if (target.canWrite()) "Writable" else "Read-Only")
            if (target.isHidden) {
                append(" • Hidden")
            }
        }

        val exactBytesFormatted = NumberFormat.getNumberInstance(Locale.US).format(sizeBytes) + " bytes"

        FilePropertiesInfo(
            name = target.name,
            fullPath = target.absolutePath,
            parentFolder = target.parentFile?.absolutePath ?: "/",
            sizeBytes = sizeBytes,
            formattedSize = FileScannerRepository.formatFileSize(sizeBytes),
            exactBytesFormatted = exactBytesFormatted,
            lastModifiedMillis = target.lastModified(),
            formattedModifiedDate = FileScannerRepository.formatLastModifiedDate(target.lastModified()),
            mimeType = mime,
            isDirectory = isDir,
            itemCount = itemCount,
            permissionsSummary = permissions
        )
    }

    private fun computeDirectorySize(dir: File): Long {
        var total = 0L
        val stack = ArrayDeque<File>()
        stack.add(dir)
        while (stack.isNotEmpty()) {
            val current = stack.removeFirst()
            val children = runCatching { current.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    stack.addLast(child)
                } else {
                    total += child.length()
                }
            }
        }
        return total
    }

    private fun addFileOrDirectoryToZip(
        zos: ZipOutputStream,
        file: File,
        parentEntryPrefix: String
    ): Int {
        val entryName = if (parentEntryPrefix.isEmpty()) {
            file.name
        } else {
            "$parentEntryPrefix/${file.name}"
        }

        if (file.isDirectory) {
            val children = file.listFiles().orEmpty()
            if (children.isEmpty()) {
                zos.putNextEntry(ZipEntry("$entryName/"))
                zos.closeEntry()
                return 0
            }
            var count = 0
            for (child in children) {
                count += addFileOrDirectoryToZip(zos, child, entryName)
            }
            return count
        } else {
            val entry = ZipEntry(entryName).apply {
                time = file.lastModified()
            }
            zos.putNextEntry(entry)
            BufferedInputStream(FileInputStream(file)).use { bis ->
                val buffer = ByteArray(64 * 1024)
                var read: Int
                while (bis.read(buffer).also { read = it } != -1) {
                    zos.write(buffer, 0, read)
                }
            }
            zos.closeEntry()
            return 1
        }
    }

    private fun copyDirectoryRecursively(
        sourceDir: File,
        destDir: File,
        scannedPaths: MutableList<String>
    ): Boolean {
        if (!destDir.exists() && !destDir.mkdirs()) return false
        val children = sourceDir.listFiles().orEmpty()
        var allOk = true
        for (child in children) {
            val targetChild = File(destDir, child.name)
            val ok = if (child.isDirectory) {
                copyDirectoryRecursively(child, targetChild, scannedPaths)
            } else {
                copySingleFileSafely(child, targetChild).also { copied ->
                    if (copied) scannedPaths.add(targetChild.absolutePath)
                }
            }
            if (!ok) allOk = false
        }
        return allOk
    }

    private fun copySingleFileSafely(sourceFile: File, destFile: File): Boolean {
        return try {
            val expectedSize = sourceFile.length()
            destFile.parentFile?.mkdirs()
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
                true
            } else {
                destFile.delete()
                false
            }
        } catch (e: Exception) {
            if (destFile.exists()) destFile.delete()
            false
        }
    }

    private fun moveSingleItemSafely(
        source: File,
        destination: File,
        scannedPaths: MutableList<String>
    ): Boolean {
        return try {
            if (source.renameTo(destination)) {
                return destination.exists()
            }
            if (source.isDirectory) {
                val copied = copyDirectoryRecursively(source, destination, scannedPaths)
                if (copied) {
                    source.deleteRecursively()
                } else {
                    destination.deleteRecursively()
                    false
                }
            } else {
                val copied = copySingleFileSafely(source, destination)
                if (copied) {
                    if (source.delete()) {
                        true
                    } else {
                        destination.delete()
                        false
                    }
                } else {
                    false
                }
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun scanPaths(context: Context?, paths: List<String>) {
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
