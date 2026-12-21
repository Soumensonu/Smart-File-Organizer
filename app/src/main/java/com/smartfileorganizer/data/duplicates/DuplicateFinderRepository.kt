package com.smartfileorganizer.data.duplicates

import com.smartfileorganizer.data.scanner.ScannedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * Repository that detects 100% content-identical duplicate files across scanned storage
 * on [Dispatchers.IO]:
 * 1. Groups all scanned files by exact `sizeBytes` (ignoring files with `sizeBytes <= 0L` or unique sizes).
 * 2. Computes SHA-256 checksums via buffered stream reading for same-sized candidates.
 * 3. Returns [DuplicateGroup] items sorted by wasted space (`fileSizeBytes * (files.size - 1)`) descending.
 */
class DuplicateFinderRepository {

    companion object {
        private val HEX_CHARS = "0123456789abcdef".toCharArray()

        /**
         * Computes the lowercase hexadecimal SHA-256 hash of [file] using a 64 KB stream buffer
         * and zero-allocation hex lookup. Returns null if the file cannot be read or does not exist.
         */
        fun computeFileSha256(
            file: File,
            checkActive: () -> Unit = {}
        ): String? {
            if (!file.exists() || !file.isFile || !file.canRead()) return null
            return try {
                val digest = MessageDigest.getInstance("SHA-256")
                FileInputStream(file).use { inputStream ->
                    val buffer = ByteArray(64 * 1024)
                    var bytesRead: Int
                    while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                        checkActive()
                        digest.update(buffer, 0, bytesRead)
                    }
                }
                val hashBytes = digest.digest()
                val chars = CharArray(hashBytes.size * 2)
                for (i in hashBytes.indices) {
                    val v = hashBytes[i].toInt() and 0xFF
                    chars[i * 2] = HEX_CHARS[v ushr 4]
                    chars[i * 2 + 1] = HEX_CHARS[v and 0x0F]
                }
                String(chars)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }

    /**
     * Finds all content-identical duplicate groups from a list of [ScannedFile] items.
     */
    suspend fun findDuplicateGroups(
        allScannedFiles: List<ScannedFile>
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        // Step 1: Filter out empty/zero-byte files and group by exact sizeBytes
        val sizeGroups = allScannedFiles
            .filter { it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .filter { (_, group) -> group.size > 1 }

        if (sizeGroups.isEmpty()) {
            return@withContext emptyList()
        }

        val duplicateGroups = mutableListOf<DuplicateGroup>()

        val ctx = currentCoroutineContext()
        // Step 2: For files sharing the exact same byte size, compute SHA-256 checksum
        for ((fileSizeBytes, sameSizeFiles) in sizeGroups) {
            ctx.ensureActive()
            val filesByHash = mutableMapOf<String, MutableList<ScannedFile>>()

            for (scannedFile in sameSizeFiles) {
                ctx.ensureActive()
                val fileObj = File(scannedFile.path)
                val sha256 = computeFileSha256(fileObj) { ctx.ensureActive() } ?: continue
                filesByHash.getOrPut(sha256) { mutableListOf() }.add(scannedFile)
            }

            // Step 3: Any hash bucket with 2+ files is a confirmed 100% content duplicate group
            for ((hash, identicalFiles) in filesByHash) {
                if (identicalFiles.size > 1) {
                    // Sort copies oldest-first (by lastModified ascending, then path)
                    // so index 0 is consistently the oldest/original copy to preserve by default.
                    val sortedCopies = identicalFiles.sortedWith(
                        compareBy<ScannedFile> {
                            if (it.lastModified > 0L) it.lastModified else Long.MAX_VALUE
                        }.thenBy { it.path }
                    )

                    duplicateGroups.add(
                        DuplicateGroup(
                            hash = hash,
                            fileSizeBytes = fileSizeBytes,
                            files = sortedCopies
                        )
                    )
                }
            }
        }

        // Sort duplicate groups by wasted space descending
        duplicateGroups.sortedByDescending { it.wastedSpaceBytes }
    }

    /**
     * Permanently deletes the specified duplicate file paths from storage on [Dispatchers.IO].
     * Returns the number of successfully deleted files and total bytes freed.
     */
    suspend fun deleteDuplicateFiles(
        filesToDelete: List<ScannedFile>
    ): Pair<Int, Long> = withContext(Dispatchers.IO) {
        var deletedCount = 0
        var freedBytes = 0L

        for (scannedFile in filesToDelete) {
            try {
                val target = File(scannedFile.path)
                val length = if (target.exists()) target.length() else scannedFile.sizeBytes
                if (!target.exists() || target.delete()) {
                    deletedCount++
                    freedBytes += length
                }
            } catch (_: Exception) {
            }
        }

        Pair(deletedCount, freedBytes)
    }
}
