package com.smartfileorganizer.data.organizer

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Repository that builds organization plans for cluttered files (located directly in Root
 * or inside the Download directory), safely moves selected files into
 * `Internal Storage/SmartOrganized/<CategorySubfolder>` on [Dispatchers.IO],
 * and supports safe Undo back to original paths.
 */
class FileOrganizerRepository {

    companion object {
        const val ORGANIZED_ROOT_FOLDER_NAME = "SmartOrganized"

        private val CATEGORY_FOLDER_NAMES = mapOf(
            FileScannerRepository.CATEGORY_IMAGES to "Images",
            FileScannerRepository.CATEGORY_VIDEOS to "Videos",
            FileScannerRepository.CATEGORY_AUDIO to "Audio",
            FileScannerRepository.CATEGORY_DOCUMENTS to "Documents",
            FileScannerRepository.CATEGORY_APKS to "APKs",
            FileScannerRepository.CATEGORY_ARCHIVES to "Archives"
        )

        /**
         * Resolves the subfolder name inside `SmartOrganized/` for a given category ID.
         */
        fun resolveTargetSubfolderName(categoryId: String): String {
            return CATEGORY_FOLDER_NAMES[categoryId] ?: "Others"
        }

        /**
         * Generates a non-conflicting filename inside [destFolder].
         * E.g., if `report.pdf` already exists, returns `report (1).pdf`, `report (2).pdf`, etc.
         */
        fun resolveUniqueFileName(destFolder: File, originalFileName: String): String {
            val initialCandidate = File(destFolder, originalFileName)
            if (!initialCandidate.exists()) {
                return originalFileName
            }

            val dotIndex = originalFileName.lastIndexOf('.')
            val baseName = if (dotIndex > 0) {
                originalFileName.substring(0, dotIndex)
            } else {
                originalFileName
            }
            val extensionSuffix = if (dotIndex > 0) {
                originalFileName.substring(dotIndex) // includes leading dot
            } else {
                ""
            }

            var counter = 1
            while (true) {
                val candidateName = "$baseName ($counter)$extensionSuffix"
                if (!File(destFolder, candidateName).exists()) {
                    return candidateName
                }
                counter++
            }
        }
    }

    /**
     * Builds an organization plan from all currently scanned files.
     * Candidate files are those located:
     * 1. Directly inside [Environment.getExternalStorageDirectory] root, OR
     * 2. Anywhere inside the `Download` (or `Downloads`) folder,
     * while excluding any file already inside `SmartOrganized/`.
     */
    suspend fun buildOrganizationPlan(
        scannedFilesByCategory: Map<String, List<ScannedFile>>
    ): List<OrganizationPlanItem> = withContext(Dispatchers.IO) {
        val rootDir = try {
            Environment.getExternalStorageDirectory()
        } catch (e: Exception) {
            null
        } ?: return@withContext emptyList()

        val rootPath = rootDir.absolutePath
        val smartOrganizedBaseDir = File(rootDir, ORGANIZED_ROOT_FOLDER_NAME)
        val smartOrganizedPath = smartOrganizedBaseDir.absolutePath
        val downloadDirPath = File(rootDir, "Download").absolutePath
        val downloadsDirPath = File(rootDir, "Downloads").absolutePath

        val allScannedFiles = scannedFilesByCategory.values.flatten()
        val plannedItems = mutableListOf<OrganizationPlanItem>()

        // Track planned destination names per folder so multiple files with the same name in
        // a single batch also receive distinct destination previews.
        val plannedNamesByFolder = mutableMapOf<String, MutableSet<String>>()

        for (scannedFile in allScannedFiles) {
            val fileObj = File(scannedFile.path)
            val parentDir = fileObj.parentFile ?: continue
            val parentPath = parentDir.absolutePath

            // Exclude files already inside SmartOrganized/
            if (
                parentPath.equals(smartOrganizedPath, ignoreCase = true) ||
                parentPath.startsWith("$smartOrganizedPath/", ignoreCase = true)
            ) {
                continue
            }

            val isDirectlyInRoot = parentPath.equals(rootPath, ignoreCase = true)
            val isInsideDownload = parentPath.equals(downloadDirPath, ignoreCase = true) ||
                parentPath.startsWith("$downloadDirPath/", ignoreCase = true) ||
                parentPath.equals(downloadsDirPath, ignoreCase = true) ||
                parentPath.startsWith("$downloadsDirPath/", ignoreCase = true)

            if (isDirectlyInRoot || isInsideDownload) {
                val targetCategoryName = resolveTargetSubfolderName(scannedFile.categoryId)
                val destFolder = File(smartOrganizedBaseDir, targetCategoryName)
                val destFolderPath = destFolder.absolutePath

                val reservedSet = plannedNamesByFolder.getOrPut(destFolderPath) { mutableSetOf() }
                val uniqueName = computePreviewUniqueName(destFolder, scannedFile.name, reservedSet)
                reservedSet.add(uniqueName.lowercase())

                plannedItems.add(
                    OrganizationPlanItem(
                        file = scannedFile,
                        targetCategoryName = targetCategoryName,
                        destinationFolderPath = destFolderPath,
                        destinationFileName = uniqueName,
                        isSelected = true
                    )
                )
            }
        }

        plannedItems.sortedByDescending { it.file.lastModified }
    }

    private fun computePreviewUniqueName(
        destFolder: File,
        originalFileName: String,
        reservedNamesLowercase: Set<String>
    ): String {
        if (
            !File(destFolder, originalFileName).exists() &&
            !reservedNamesLowercase.contains(originalFileName.lowercase())
        ) {
            return originalFileName
        }

        val dotIndex = originalFileName.lastIndexOf('.')
        val baseName = if (dotIndex > 0) {
            originalFileName.substring(0, dotIndex)
        } else {
            originalFileName
        }
        val extensionSuffix = if (dotIndex > 0) {
            originalFileName.substring(dotIndex)
        } else {
            ""
        }

        var counter = 1
        while (true) {
            val candidateName = "$baseName ($counter)$extensionSuffix"
            if (
                !File(destFolder, candidateName).exists() &&
                !reservedNamesLowercase.contains(candidateName.lowercase())
            ) {
                return candidateName
            }
            counter++
        }
    }

    /**
     * Executes the organization plan for all items where [OrganizationPlanItem.isSelected] is true.
     * Records every successfully moved file in [OrganizationResult.movedRecords] for Undo support.
     */
    suspend fun executeOrganizationPlan(
        context: Context?,
        planItems: List<OrganizationPlanItem>
    ): OrganizationResult = withContext(Dispatchers.IO) {
        val selectedItems = planItems.filter { it.isSelected }
        if (selectedItems.isEmpty()) {
            return@withContext OrganizationResult(
                movedCount = 0,
                failedCount = 0,
                freedClutterBytes = 0L,
                movedRecords = emptyList()
            )
        }

        var movedCount = 0
        var failedCount = 0
        var freedClutterBytes = 0L
        val movedRecords = mutableListOf<MovedFileRecord>()
        val pathsToScanInMediaStore = mutableListOf<String>()

        for (item in selectedItems) {
            val sourceFile = File(item.file.path)
            if (!sourceFile.exists() || !sourceFile.isFile) {
                failedCount++
                continue
            }

            val destFolder = File(item.destinationFolderPath)
            if (!destFolder.exists()) {
                val created = destFolder.mkdirs()
                if (!created && !destFolder.exists()) {
                    failedCount++
                    continue
                }
            }

            val originalPath = sourceFile.absolutePath
            val finalFileName = resolveUniqueFileName(destFolder, sourceFile.name)
            val destFile = File(destFolder, finalFileName)
            val originalSize = sourceFile.length()

            val moveSucceeded = moveFileSafely(sourceFile, destFile, originalSize)
            if (moveSucceeded) {
                movedCount++
                freedClutterBytes += originalSize
                val destinationPath = destFile.absolutePath
                movedRecords.add(
                    MovedFileRecord(
                        originalPath = originalPath,
                        destinationPath = destinationPath,
                        sizeBytes = originalSize
                    )
                )
                pathsToScanInMediaStore.add(destinationPath)
                pathsToScanInMediaStore.add(originalPath)
            } else {
                failedCount++
            }
        }

        scanPathsInMediaStore(context, pathsToScanInMediaStore)

        OrganizationResult(
            movedCount = movedCount,
            failedCount = failedCount,
            freedClutterBytes = freedClutterBytes,
            movedRecords = movedRecords
        )
    }

    /**
     * Reverts a list of [MovedFileRecord] entries back to their original directories.
     * - Prevents overwrites if a new file with the same name appeared at the original location.
     * - Updates [MediaScannerConnection] for all restored paths.
     */
    suspend fun undoLastOrganization(
        context: Context?,
        records: List<MovedFileRecord>
    ): OrganizationResult = withContext(Dispatchers.IO) {
        if (records.isEmpty()) {
            return@withContext OrganizationResult(
                movedCount = 0,
                failedCount = 0,
                freedClutterBytes = 0L,
                movedRecords = emptyList()
            )
        }

        var restoredCount = 0
        var failedCount = 0
        var restoredBytes = 0L
        val pathsToScanInMediaStore = mutableListOf<String>()
        val touchedCategoryFolders = mutableSetOf<File>()

        for (record in records) {
            val movedFile = File(record.destinationPath)
            if (!movedFile.exists() || !movedFile.isFile) {
                failedCount++
                continue
            }

            val originalTargetFile = File(record.originalPath)
            val originalParentFolder = originalTargetFile.parentFile
            if (originalParentFolder == null) {
                failedCount++
                continue
            }

            if (!originalParentFolder.exists()) {
                val created = originalParentFolder.mkdirs()
                if (!created && !originalParentFolder.exists()) {
                    failedCount++
                    continue
                }
            }

            // Prevent overwriting if a new file with the same name appeared in the original folder
            val safeRestoreName = resolveUniqueFileName(originalParentFolder, originalTargetFile.name)
            val finalRestoreFile = File(originalParentFolder, safeRestoreName)
            val currentFileSize = movedFile.length()
            val movedParentFolder = movedFile.parentFile

            val restoreSucceeded = moveFileSafely(movedFile, finalRestoreFile, currentFileSize)
            if (restoreSucceeded) {
                restoredCount++
                restoredBytes += currentFileSize
                pathsToScanInMediaStore.add(finalRestoreFile.absolutePath)
                pathsToScanInMediaStore.add(movedFile.absolutePath)
                if (movedParentFolder != null) {
                    touchedCategoryFolders.add(movedParentFolder)
                }
            } else {
                failedCount++
            }
        }

        // Clean up empty SmartOrganized category folders if they have no remaining files
        for (folder in touchedCategoryFolders) {
            try {
                if (folder.exists() && folder.isDirectory && folder.listFiles()?.isEmpty() == true) {
                    folder.delete()
                }
            } catch (_: Exception) {
            }
        }

        scanPathsInMediaStore(context, pathsToScanInMediaStore)

        OrganizationResult(
            movedCount = restoredCount,
            failedCount = failedCount,
            freedClutterBytes = restoredBytes,
            movedRecords = emptyList()
        )
    }

    private fun scanPathsInMediaStore(context: Context?, paths: List<String>) {
        if (context != null && paths.isNotEmpty()) {
            try {
                MediaScannerConnection.scanFile(
                    context.applicationContext,
                    paths.toTypedArray(),
                    null,
                    null
                )
            } catch (_: Exception) {
                // Ignore MediaScanner errors in test or headless environments
            }
        }
    }

    /**
     * Safely moves [sourceFile] to [destFile]:
     * 1. Attempts fast filesystem `renameTo`.
     * 2. If `renameTo` returns false, performs a buffered stream copy, verifies destination exists
     *    and byte length equals [expectedSize], and only then deletes [sourceFile].
     * 3. If copy or verification fails, deletes partial [destFile] and preserves [sourceFile].
     */
    private fun moveFileSafely(
        sourceFile: File,
        destFile: File,
        expectedSize: Long
    ): Boolean {
        return try {
            if (destFile.exists()) {
                return false
            }

            if (sourceFile.renameTo(destFile)) {
                return destFile.exists()
            }

            // Fallback: Copy stream -> Verify size -> Delete source
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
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
                if (destFile.exists()) {
                    destFile.delete()
                }
                false
            }
        } catch (e: Exception) {
            if (destFile.exists() && sourceFile.exists()) {
                destFile.delete()
            }
            false
        }
    }
}
