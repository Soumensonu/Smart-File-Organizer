package com.smartfileorganizer.feature.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import com.smartfileorganizer.data.trash.TrashRepository
import com.smartfileorganizer.data.trash.TrashedFileEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI State for the Home Dashboard, Category file browser, and Recycle Bin summary.
 */
data class HomeUiState(
    val isScanning: Boolean = false,
    val scannedFilesByCategory: Map<String, List<ScannedFile>> = emptyMap(),
    val totalScannedFiles: Int = 0,
    val totalScannedSizeBytes: Long = 0L,
    val storageStats: StorageStats = StorageStatsProvider.getDeviceStorageStats(),
    val trashedFiles: List<TrashedFileEntry> = emptyList()
)

/**
 * ViewModel managing device storage scanning, categorized file state, Recycle Bin operations, and file deletions.
 */
class HomeViewModel(
    private val scannerRepository: FileScannerRepository = FileScannerRepository(),
    private val trashRepository: TrashRepository = TrashRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var hasTriggeredInitialScan = false

    /**
     * Triggers an initial scan automatically once when the HomeScreen loads after permission is granted.
     */
    fun triggerInitialScanIfNeeded() {
        if (!hasTriggeredInitialScan) {
            hasTriggeredInitialScan = true
            scanFiles()
        }
    }

    /**
     * Performs a full storage scan on [kotlinx.coroutines.Dispatchers.IO], refreshes the 30-day
     * Recycle Bin (auto-purging expired items), and updates [uiState].
     */
    fun scanFiles() {
        if (_uiState.value.isScanning) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanning = true,
                    storageStats = StorageStatsProvider.getDeviceStorageStats()
                )
            }

            val filesByCategory = scannerRepository.scanExternalStorage()
            val trashed = trashRepository.loadTrashedFiles()
            val allFiles = filesByCategory.values.flatten()
            val totalCount = allFiles.size
            val totalSize = allFiles.sumOf { it.sizeBytes }

            _uiState.update {
                it.copy(
                    isScanning = false,
                    scannedFilesByCategory = filesByCategory,
                    totalScannedFiles = totalCount,
                    totalScannedSizeBytes = totalSize,
                    storageStats = StorageStatsProvider.getDeviceStorageStats(),
                    trashedFiles = trashed
                )
            }
        }
    }

    /**
     * Reloads the Recycle Bin index and auto-purges items older than 30 days.
     */
    fun refreshTrash() {
        viewModelScope.launch {
            val trashed = trashRepository.loadTrashedFiles()
            _uiState.update { it.copy(trashedFiles = trashed) }
        }
    }

    /**
     * Moves a single scanned file to the 30-day Recycle Bin and updates in-memory state.
     */
    fun moveScannedFileToTrash(
        context: Context?,
        file: ScannedFile,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = trashRepository.moveFilesToTrash(context, listOf(file.path))
            if (result.isSuccess) {
                val trashed = trashRepository.loadTrashedFiles()
                _uiState.update { currentState ->
                    val updatedCategoryList = currentState.scannedFilesByCategory[file.categoryId]
                        .orEmpty()
                        .filterNot { it.id == file.id }

                    val updatedMap = currentState.scannedFilesByCategory.toMutableMap().apply {
                        put(file.categoryId, updatedCategoryList)
                    }

                    val allRemainingFiles = updatedMap.values.flatten()
                    currentState.copy(
                        scannedFilesByCategory = updatedMap,
                        totalScannedFiles = allRemainingFiles.size,
                        totalScannedSizeBytes = allRemainingFiles.sumOf { it.sizeBytes },
                        storageStats = StorageStatsProvider.getDeviceStorageStats(),
                        trashedFiles = trashed
                    )
                }
            }
            onResult(result.isSuccess)
        }
    }

    /**
     * Moves a batch of scanned files to the 30-day Recycle Bin and updates in-memory state.
     */
    fun moveMultipleScannedFilesToTrash(
        context: Context?,
        files: List<ScannedFile>,
        onResult: (Int, Long) -> Unit = { _, _ -> }
    ) {
        if (files.isEmpty()) {
            onResult(0, 0L)
            return
        }

        viewModelScope.launch {
            val result = trashRepository.moveFilesToTrash(context, files.map { it.path })
            if (result.isSuccess) {
                val removedIds = files.map { it.id }.toSet()
                val trashed = trashRepository.loadTrashedFiles()
                _uiState.update { currentState ->
                    val updatedMap = currentState.scannedFilesByCategory.mapValues { (_, list) ->
                        list.filterNot { it.id in removedIds }
                    }
                    val allRemainingFiles = updatedMap.values.flatten()
                    currentState.copy(
                        scannedFilesByCategory = updatedMap,
                        totalScannedFiles = allRemainingFiles.size,
                        totalScannedSizeBytes = allRemainingFiles.sumOf { it.sizeBytes },
                        storageStats = StorageStatsProvider.getDeviceStorageStats(),
                        trashedFiles = trashed
                    )
                }
            }
            onResult(result.affectedCount, result.totalBytes)
        }
    }

    /**
     * Restores selected items from the Recycle Bin back to their original paths and rescans storage.
     */
    fun restoreFromTrash(
        context: Context?,
        trashedIds: Set<String>,
        onResult: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = trashRepository.restoreFromTrash(context, trashedIds)
            val trashed = trashRepository.loadTrashedFiles()
            _uiState.update { it.copy(trashedFiles = trashed) }
            onResult(res.message)
            scanFiles()
        }
    }

    /**
     * Permanently deletes selected items from the Recycle Bin.
     */
    fun deleteFromTrashPermanently(
        trashedIds: Set<String>,
        onResult: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = trashRepository.deletePermanentlyFromTrash(trashedIds)
            val trashed = trashRepository.loadTrashedFiles()
            _uiState.update {
                it.copy(
                    trashedFiles = trashed,
                    storageStats = StorageStatsProvider.getDeviceStorageStats()
                )
            }
            onResult(res.message)
        }
    }

    /**
     * Empties all items from the Recycle Bin permanently.
     */
    fun emptyTrash(onResult: (String) -> Unit = {}) {
        viewModelScope.launch {
            val res = trashRepository.emptyTrash()
            _uiState.update {
                it.copy(
                    trashedFiles = emptyList(),
                    storageStats = StorageStatsProvider.getDeviceStorageStats()
                )
            }
            onResult(res.message)
        }
    }

    /**
     * Permanently deletes a scanned file from device storage and updates the in-memory category map and totals.
     */
    fun deleteScannedFile(file: ScannedFile, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val deleted = scannerRepository.deleteFile(file.path)
            if (deleted) {
                _uiState.update { currentState ->
                    val updatedCategoryList = currentState.scannedFilesByCategory[file.categoryId]
                        .orEmpty()
                        .filterNot { it.id == file.id }

                    val updatedMap = currentState.scannedFilesByCategory.toMutableMap().apply {
                        put(file.categoryId, updatedCategoryList)
                    }

                    val allRemainingFiles = updatedMap.values.flatten()
                    currentState.copy(
                        scannedFilesByCategory = updatedMap,
                        totalScannedFiles = allRemainingFiles.size,
                        totalScannedSizeBytes = allRemainingFiles.sumOf { it.sizeBytes },
                        storageStats = StorageStatsProvider.getDeviceStorageStats()
                    )
                }
            }
            onResult(deleted)
        }
    }

    /**
     * Permanently deletes a batch of [files] from device storage and updates the in-memory category map and totals.
     * Invokes [onResult] with `(deletedCount, freedBytes)`.
     */
    fun deleteMultipleScannedFiles(
        files: List<ScannedFile>,
        onResult: (Int, Long) -> Unit = { _, _ -> }
    ) {
        if (files.isEmpty()) {
            onResult(0, 0L)
            return
        }

        viewModelScope.launch {
            val deletedFileIds = mutableSetOf<String>()
            var freedBytes = 0L

            for (file in files) {
                if (scannerRepository.deleteFile(file.path)) {
                    deletedFileIds.add(file.id)
                    freedBytes += file.sizeBytes
                }
            }

            if (deletedFileIds.isNotEmpty()) {
                _uiState.update { currentState ->
                    val updatedMap = currentState.scannedFilesByCategory.mapValues { (_, list) ->
                        list.filterNot { it.id in deletedFileIds }
                    }

                    val allRemainingFiles = updatedMap.values.flatten()
                    currentState.copy(
                        scannedFilesByCategory = updatedMap,
                        totalScannedFiles = allRemainingFiles.size,
                        totalScannedSizeBytes = allRemainingFiles.sumOf { it.sizeBytes },
                        storageStats = StorageStatsProvider.getDeviceStorageStats()
                    )
                }
            }

            onResult(deletedFileIds.size, freedBytes)
        }
    }
}
