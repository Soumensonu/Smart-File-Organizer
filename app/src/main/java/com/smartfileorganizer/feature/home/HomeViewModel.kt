package com.smartfileorganizer.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI State for the Home Dashboard and Category file browser.
 */
data class HomeUiState(
    val isScanning: Boolean = false,
    val scannedFilesByCategory: Map<String, List<ScannedFile>> = emptyMap(),
    val totalScannedFiles: Int = 0,
    val totalScannedSizeBytes: Long = 0L,
    val storageStats: StorageStats = StorageStatsProvider.getDeviceStorageStats()
)

/**
 * ViewModel managing device storage scanning, categorized file state, and file deletions.
 */
class HomeViewModel(
    private val scannerRepository: FileScannerRepository = FileScannerRepository()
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
     * Performs a full storage scan on [kotlinx.coroutines.Dispatchers.IO] and updates [uiState].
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
            val allFiles = filesByCategory.values.flatten()
            val totalCount = allFiles.size
            val totalSize = allFiles.sumOf { it.sizeBytes }

            _uiState.update {
                it.copy(
                    isScanning = false,
                    scannedFilesByCategory = filesByCategory,
                    totalScannedFiles = totalCount,
                    totalScannedSizeBytes = totalSize,
                    storageStats = StorageStatsProvider.getDeviceStorageStats()
                )
            }
        }
    }

    /**
     * Deletes a scanned file from device storage and updates the in-memory category map and totals.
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
     * Deletes a batch of [files] from device storage and updates the in-memory category map and totals.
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

