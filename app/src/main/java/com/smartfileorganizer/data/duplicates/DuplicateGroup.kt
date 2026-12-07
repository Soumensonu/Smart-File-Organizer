package com.smartfileorganizer.data.duplicates

import com.smartfileorganizer.data.scanner.ScannedFile

/**
 * Represents a group of 2 or more files that share the exact same byte size
 * and identical SHA-256 cryptographic hash.
 */
data class DuplicateGroup(
    val hash: String,
    val fileSizeBytes: Long,
    val files: List<ScannedFile>
) {
    /**
     * Total recoverable / wasted storage space if all extra duplicate copies are removed
     * while preserving 1 original copy.
     */
    val wastedSpaceBytes: Long
        get() = if (files.size > 1) fileSizeBytes * (files.size - 1) else 0L
}
