package com.smartfileorganizer.data.organizer

import com.smartfileorganizer.data.scanner.ScannedFile

/**
 * Represents a planned file organization operation for a single cluttered file.
 */
data class OrganizationPlanItem(
    val file: ScannedFile,
    val targetCategoryName: String,
    val destinationFolderPath: String,
    val destinationFileName: String,
    val isSelected: Boolean = true
)

/**
 * Records the exact original and destination paths of a successfully moved file
 * so it can be safely reverted during an Undo operation.
 */
data class MovedFileRecord(
    val originalPath: String,
    val destinationPath: String,
    val sizeBytes: Long = 0L
)

/**
 * Summary result returned after executing or undoing an organization plan.
 */
data class OrganizationResult(
    val movedCount: Int,
    val failedCount: Int,
    val freedClutterBytes: Long,
    val movedRecords: List<MovedFileRecord> = emptyList()
)
