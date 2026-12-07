package com.smartfileorganizer.data.scanner

/**
 * Represents an individual file discovered by the storage scanner.
 */
data class ScannedFile(
    val id: String,
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String,
    val categoryId: String
)
