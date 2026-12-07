package com.smartfileorganizer.feature.duplicates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartfileorganizer.data.duplicates.DuplicateFinderRepository
import com.smartfileorganizer.data.duplicates.DuplicateGroup
import com.smartfileorganizer.data.scanner.ScannedFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI State for the Duplicate File Finder & Cleaner screen.
 */
data class DuplicatesUiState(
    val isScanningDuplicates: Boolean = false,
    val isDeletingDuplicates: Boolean = false,
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val selectedForDeletionIds: Set<String> = emptySet(),
    val lastDeletedCount: Int? = null,
    val lastFreedBytes: Long? = null
) {
    /**
     * Total recoverable storage space across all duplicate groups (keeping 1 original per group).
     */
    val totalRecoverableBytes: Long
        get() = duplicateGroups.sumOf { it.wastedSpaceBytes }

    /**
     * All [ScannedFile] items currently selected for deletion across all groups.
     */
    val selectedFilesToDelete: List<ScannedFile>
        get() = duplicateGroups
            .flatMap { it.files }
            .filter { selectedForDeletionIds.contains(it.id) }

    val selectedCount: Int
        get() = selectedFilesToDelete.size

    val selectedBytesToFree: Long
        get() = selectedFilesToDelete.sumOf { it.sizeBytes }
}

/**
 * ViewModel managing SHA-256 duplicate file detection, safe selection rules
 * (keeping the oldest/first copy unchecked as "Keep Original" by default),
 * and batch deletion of selected duplicate copies.
 */
class DuplicatesViewModel(
    private val duplicateFinderRepository: DuplicateFinderRepository = DuplicateFinderRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(DuplicatesUiState())
    val uiState: StateFlow<DuplicatesUiState> = _uiState.asStateFlow()

    /**
     * Analyzes all scanned files to detect SHA-256 identical duplicate groups.
     * Pre-selects extra copies (indices 1..N-1) for deletion while keeping index 0 unchecked ("Keep Original").
     */
    fun analyzeDuplicates(scannedFilesByCategory: Map<String, List<ScannedFile>>) {
        if (_uiState.value.isScanningDuplicates) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanningDuplicates = true,
                    lastDeletedCount = null,
                    lastFreedBytes = null
                )
            }

            val allScannedFiles = scannedFilesByCategory.values.flatten()
            val groups = duplicateFinderRepository.findDuplicateGroups(allScannedFiles)

            // Pre-select extra copies (index >= 1) in each group while keeping index 0 unchecked
            val defaultSelectedIds = mutableSetOf<String>()
            for (group in groups) {
                group.files.drop(1).forEach { extraCopy ->
                    defaultSelectedIds.add(extraCopy.id)
                }
            }

            _uiState.update {
                it.copy(
                    isScanningDuplicates = false,
                    duplicateGroups = groups,
                    selectedForDeletionIds = defaultSelectedIds
                )
            }
        }
    }

    /**
     * Toggles whether a specific copy in a duplicate group is marked for deletion.
     */
    fun toggleDuplicateSelection(fileId: String) {
        _uiState.update { state ->
            val updatedSet = state.selectedForDeletionIds.toMutableSet()
            if (updatedSet.contains(fileId)) {
                updatedSet.remove(fileId)
            } else {
                updatedSet.add(fileId)
            }
            state.copy(selectedForDeletionIds = updatedSet)
        }
    }

    /**
     * Resets selection to the smart default: keeps the oldest/first copy in each group
     * and selects all extra copies for cleanup.
     */
    fun selectSmartDuplicates() {
        _uiState.update { state ->
            val smartSelection = state.duplicateGroups
                .flatMap { it.files.drop(1) }
                .map { it.id }
                .toSet()
            state.copy(selectedForDeletionIds = smartSelection)
        }
    }

    /**
     * Deselects all duplicate files.
     */
    fun clearSelection() {
        _uiState.update { state ->
            state.copy(selectedForDeletionIds = emptySet())
        }
    }

    /**
     * Permanently deletes all currently selected duplicate files and updates the duplicate groups list.
     */
    fun deleteSelectedDuplicates(onComplete: (Int, Long) -> Unit = { _, _ -> }) {
        val currentState = _uiState.value
        val filesToDelete = currentState.selectedFilesToDelete
        if (currentState.isDeletingDuplicates || filesToDelete.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isDeletingDuplicates = true) }

            val (deletedCount, freedBytes) = duplicateFinderRepository.deleteDuplicateFiles(filesToDelete)
            val deletedIdSet = filesToDelete.map { it.id }.toSet()

            // Remove deleted files from groups and drop any group that now has fewer than 2 remaining copies
            val remainingGroups = currentState.duplicateGroups.mapNotNull { group ->
                val survivingFiles = group.files.filterNot { deletedIdSet.contains(it.id) }
                if (survivingFiles.size > 1) {
                    group.copy(files = survivingFiles)
                } else {
                    null
                }
            }

            // Re-calculate default selection for any remaining duplicate groups
            val remainingSelectedIds = remainingGroups
                .flatMap { it.files.drop(1) }
                .map { it.id }
                .toSet()

            _uiState.update {
                it.copy(
                    isDeletingDuplicates = false,
                    duplicateGroups = remainingGroups,
                    selectedForDeletionIds = remainingSelectedIds,
                    lastDeletedCount = deletedCount,
                    lastFreedBytes = freedBytes
                )
            }

            onComplete(deletedCount, freedBytes)
        }
    }
}
