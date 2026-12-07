package com.smartfileorganizer.feature.organize

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartfileorganizer.data.organizer.FileOrganizerRepository
import com.smartfileorganizer.data.organizer.MovedFileRecord
import com.smartfileorganizer.data.organizer.OrganizationPlanItem
import com.smartfileorganizer.data.organizer.OrganizationResult
import com.smartfileorganizer.data.scanner.ScannedFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI State for the Organization Preview, Execution, and Undo workflow.
 */
data class OrganizeUiState(
    val isLoadingPlan: Boolean = false,
    val planItems: List<OrganizationPlanItem> = emptyList(),
    val isOrganizing: Boolean = false,
    val isUndoing: Boolean = false,
    val organizationResult: OrganizationResult? = null,
    val lastMovedRecords: List<MovedFileRecord> = emptyList()
) {
    val selectedItemsCount: Int
        get() = planItems.count { it.isSelected }

    val selectedTotalBytes: Long
        get() = planItems.filter { it.isSelected }.sumOf { it.file.sizeBytes }

    val allSelected: Boolean
        get() = planItems.isNotEmpty() && planItems.all { it.isSelected }

    val canUndoLastOrganization: Boolean
        get() = lastMovedRecords.isNotEmpty() && !isUndoing && !isOrganizing
}

/**
 * ViewModel managing the organization plan generation, item selection state,
 * execution of non-destructive file movements, and undoing the last organization batch.
 */
class OrganizeViewModel(
    private val organizerRepository: FileOrganizerRepository = FileOrganizerRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrganizeUiState())
    val uiState: StateFlow<OrganizeUiState> = _uiState.asStateFlow()

    /**
     * Generates an organization plan from the latest scanned files grouped by category.
     */
    fun loadOrganizationPlan(scannedFilesByCategory: Map<String, List<ScannedFile>>) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingPlan = true,
                    organizationResult = null
                )
            }
            val plan = organizerRepository.buildOrganizationPlan(scannedFilesByCategory)
            _uiState.update {
                it.copy(
                    isLoadingPlan = false,
                    planItems = plan
                )
            }
        }
    }

    /**
     * Toggles selection state for an individual [OrganizationPlanItem] by its file ID.
     */
    fun toggleItemSelection(fileId: String) {
        _uiState.update { state ->
            val updatedItems = state.planItems.map { item ->
                if (item.file.id == fileId) {
                    item.copy(isSelected = !item.isSelected)
                } else {
                    item
                }
            }
            state.copy(planItems = updatedItems)
        }
    }

    /**
     * Marks all candidate items in the plan as selected.
     */
    fun selectAll() {
        _uiState.update { state ->
            state.copy(
                planItems = state.planItems.map { it.copy(isSelected = true) }
            )
        }
    }

    /**
     * Deselects all candidate items in the plan.
     */
    fun deselectAll() {
        _uiState.update { state ->
            state.copy(
                planItems = state.planItems.map { it.copy(isSelected = false) }
            )
        }
    }

    /**
     * Executes the organization plan for all currently selected items and stores
     * [OrganizeUiState.lastMovedRecords] for Undo capability.
     */
    fun executeOrganization(context: Context?) {
        val currentState = _uiState.value
        if (currentState.isOrganizing || currentState.selectedItemsCount == 0) return

        viewModelScope.launch {
            _uiState.update { it.copy(isOrganizing = true) }
            val result = organizerRepository.executeOrganizationPlan(
                context = context,
                planItems = currentState.planItems
            )
            _uiState.update {
                it.copy(
                    isOrganizing = false,
                    organizationResult = result,
                    lastMovedRecords = if (result.movedRecords.isNotEmpty()) {
                        result.movedRecords
                    } else {
                        it.lastMovedRecords
                    }
                )
            }
        }
    }

    /**
     * Reverts the most recent file organization batch back to their original paths.
     */
    fun undoLastOrganization(
        context: Context?,
        onComplete: (OrganizationResult) -> Unit = {}
    ) {
        val currentState = _uiState.value
        val recordsToUndo = currentState.lastMovedRecords
        if (currentState.isUndoing || recordsToUndo.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isUndoing = true) }
            val undoResult = organizerRepository.undoLastOrganization(
                context = context,
                records = recordsToUndo
            )
            _uiState.update {
                it.copy(
                    isUndoing = false,
                    lastMovedRecords = emptyList()
                )
            }
            onComplete(undoResult)
        }
    }

    /**
     * Clears the organization result dialog state.
     */
    fun clearOrganizationResult() {
        _uiState.update { it.copy(organizationResult = null) }
    }
}
