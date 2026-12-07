package com.smartfileorganizer.feature.category

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smartfileorganizer.core.utils.FileActionHelper
import com.smartfileorganizer.core.utils.FileThumbnailView
import com.smartfileorganizer.core.utils.MediaThumbnailLoader
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import com.smartfileorganizer.feature.home.getCategoryUiModelById
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Supported sort modes for files inside a category.
 */
enum class CategoryFileSortOption(val label: String) {
    NEWEST_FIRST("Newest First"),
    OLDEST_FIRST("Oldest First"),
    LARGEST_SIZE("Largest Size"),
    NAME_ASC("Name (A–Z)")
}

/**
 * Supported layout modes for [CategoryFilesScreen].
 */
enum class CategoryViewMode {
    LIST,
    GRID
}

/**
 * Returns the default [CategoryViewMode] for [categoryId]:
 * [CategoryViewMode.GRID] for visual media (`images`, `videos`) and [CategoryViewMode.LIST] for others.
 */
fun defaultViewModeForCategory(categoryId: String): CategoryViewMode {
    return if (MediaThumbnailLoader.isVisualMediaCategory(categoryId)) {
        CategoryViewMode.GRID
    } else {
        CategoryViewMode.LIST
    }
}

/**
 * Pure helper that filters [files] by [searchQuery] (case-insensitive substring match on filename)
 * and sorts the matching files according to [sortOption].
 */
fun filterAndSortCategoryFiles(
    files: List<ScannedFile>,
    searchQuery: String,
    sortOption: CategoryFileSortOption
): List<ScannedFile> {
    val trimmedQuery = searchQuery.trim()
    val filtered = if (trimmedQuery.isEmpty()) {
        files
    } else {
        files.filter { file ->
            file.name.contains(trimmedQuery, ignoreCase = true)
        }
    }

    return when (sortOption) {
        CategoryFileSortOption.NEWEST_FIRST ->
            filtered.sortedWith(
                compareByDescending<ScannedFile> { it.lastModified }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )

        CategoryFileSortOption.OLDEST_FIRST ->
            filtered.sortedWith(
                compareBy<ScannedFile> { it.lastModified }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )

        CategoryFileSortOption.LARGEST_SIZE ->
            filtered.sortedWith(
                compareByDescending<ScannedFile> { it.sizeBytes }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )

        CategoryFileSortOption.NAME_ASC ->
            filtered.sortedWith(
                compareBy<ScannedFile> { it.name.lowercase(Locale.ROOT) }
                    .thenByDescending { it.lastModified }
            )
    }
}

/**
 * Screen displaying all scanned files belonging to a specific [categoryId].
 * Features:
 * - List / Grid view toggle (defaulting to Grid for Images & Videos, List for other categories)
 * - Real EXIF-aware photo and video frame thumbnails via [FileThumbnailView]
 * - Multi-selection mode with Select All / Deselect All, Batch Share, and Batch Delete (with AlertDialog)
 * - Full-Screen Uncropped Popup Preview ([MediaPreviewDialog]) using [ContentScale.Fit] when tapping any photo/video
 * - Real-time filename Search bar and Sort chip selector
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryFilesScreen(
    categoryId: String,
    files: List<ScannedFile>,
    onBackClick: () -> Unit,
    onDeleteFile: (ScannedFile, (Boolean) -> Unit) -> Unit,
    onDeleteMultipleFiles: (List<ScannedFile>, (Int, Long) -> Unit) -> Unit = { list, cb ->
        var deletedCount = 0
        var freedBytes = 0L
        list.forEach { f ->
            onDeleteFile(f) { ok ->
                if (ok) {
                    deletedCount++
                    freedBytes += f.sizeBytes
                }
            }
        }
        cb(deletedCount, freedBytes)
    },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isVisualMediaCategory = remember(categoryId) {
        MediaThumbnailLoader.isVisualMediaCategory(categoryId)
    }
    val categoryMeta = remember(categoryId, files.size) {
        getCategoryUiModelById(categoryId = categoryId, fileCount = files.size)
    }

    var searchQuery by rememberSaveable(categoryId) { mutableStateOf("") }
    var selectedSortOption by rememberSaveable(categoryId) {
        mutableStateOf(CategoryFileSortOption.NEWEST_FIRST)
    }
    var viewMode by rememberSaveable(categoryId) {
        mutableStateOf(defaultViewModeForCategory(categoryId))
    }

    var isMultiSelectMode by rememberSaveable(categoryId) { mutableStateOf(false) }
    var selectedFileIds by remember(categoryId) { mutableStateOf(setOf<String>()) }

    var previewFileId by remember(categoryId) { mutableStateOf<String?>(null) }
    var filePendingSingleDeletion by remember { mutableStateOf<ScannedFile?>(null) }
    var showBatchDeleteConfirmDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    // Prune any deleted file IDs from selection set automatically
    val activeFileIds = remember(files) { files.map { it.id }.toSet() }
    val validSelectedIds = remember(selectedFileIds, activeFileIds) {
        selectedFileIds.intersect(activeFileIds)
    }

    BackHandler {
        if (isMultiSelectMode || validSelectedIds.isNotEmpty()) {
            isMultiSelectMode = false
            selectedFileIds = emptySet()
        } else {
            onBackClick()
        }
    }

    val totalCategorySizeBytes = remember(files) {
        files.sumOf { it.sizeBytes }
    }

    val displayedFiles = remember(files, searchQuery, selectedSortOption) {
        filterAndSortCategoryFiles(
            files = files,
            searchQuery = searchQuery,
            sortOption = selectedSortOption
        )
    }

    val selectedFilesList = remember(files, validSelectedIds) {
        files.filter { it.id in validSelectedIds }
    }

    val selectedTotalSizeBytes = remember(selectedFilesList) {
        selectedFilesList.sumOf { it.sizeBytes }
    }

    fun toggleFileSelection(fileId: String) {
        val nextSet = if (fileId in validSelectedIds) {
            validSelectedIds - fileId
        } else {
            validSelectedIds + fileId
        }
        selectedFileIds = nextSet
        if (nextSet.isNotEmpty()) {
            isMultiSelectMode = true
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("category_files_screen_$categoryId"),
        topBar = {
            TopAppBar(
                title = {
                    if (isMultiSelectMode) {
                        Column {
                            Text(
                                text = "${validSelectedIds.size} Selected",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = FileScannerRepository.formatFileSize(selectedTotalSizeBytes),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Column {
                            Text(
                                text = categoryMeta.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${files.size} files • ${FileScannerRepository.formatFileSize(totalCategorySizeBytes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (isMultiSelectMode) {
                                isMultiSelectMode = false
                                selectedFileIds = emptySet()
                            } else {
                                onBackClick()
                            }
                        },
                        modifier = Modifier.testTag("category_back_button")
                    ) {
                        Icon(
                            imageVector = if (isMultiSelectMode) {
                                Icons.Default.Close
                            } else {
                                Icons.AutoMirrored.Filled.ArrowBack
                            },
                            contentDescription = if (isMultiSelectMode) {
                                "Exit selection mode"
                            } else {
                                "Navigate Back"
                            }
                        )
                    }
                },
                actions = {
                    if (files.isNotEmpty()) {
                        if (isMultiSelectMode) {
                            val allDisplayedSelected = displayedFiles.isNotEmpty() &&
                                displayedFiles.all { it.id in validSelectedIds }

                            TextButton(
                                onClick = {
                                    selectedFileIds = if (allDisplayedSelected) {
                                        validSelectedIds - displayedFiles.map { it.id }.toSet()
                                    } else {
                                        validSelectedIds + displayedFiles.map { it.id }
                                    }
                                },
                                modifier = Modifier.testTag("category_select_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SelectAll,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (allDisplayedSelected) "Deselect All" else "Select All")
                            }
                        } else {
                            IconButton(
                                onClick = { isMultiSelectMode = true },
                                modifier = Modifier.testTag("category_multiselect_toggle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Checklist,
                                    contentDescription = "Select multiple files"
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                viewMode = if (viewMode == CategoryViewMode.GRID) {
                                    CategoryViewMode.LIST
                                } else {
                                    CategoryViewMode.GRID
                                }
                            },
                            modifier = Modifier.testTag("category_view_mode_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (viewMode == CategoryViewMode.GRID) {
                                    Icons.AutoMirrored.Filled.ViewList
                                } else {
                                    Icons.Default.GridView
                                },
                                contentDescription = if (viewMode == CategoryViewMode.GRID) {
                                    "Switch to List view"
                                } else {
                                    "Switch to Grid view"
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = {
            if (isMultiSelectMode || validSelectedIds.isNotEmpty()) {
                CategoryBatchActionBar(
                    selectedCount = validSelectedIds.size,
                    selectedSizeBytes = selectedTotalSizeBytes,
                    onShareSelected = {
                        val paths = selectedFilesList.map { it.path }
                        val result = FileActionHelper.shareMultipleFiles(context, paths)
                        if (!result.isSuccess && result.errorMessage != null) {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(result.errorMessage)
                            }
                        }
                    },
                    onDeleteSelected = {
                        if (selectedFilesList.isNotEmpty()) {
                            showBatchDeleteConfirmDialog = true
                        }
                    }
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (files.isEmpty()) {
                CategoryEmptyState(
                    categoryName = categoryMeta.name,
                    extensionsHint = categoryMeta.extensionsHint,
                    accentColor = categoryMeta.accentColor
                )
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                ) {
                    CategorySearchAndSortControls(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        onClearSearch = { searchQuery = "" },
                        selectedSortOption = selectedSortOption,
                        onSortOptionSelected = { selectedSortOption = it },
                        accentColor = categoryMeta.accentColor,
                        resultCount = displayedFiles.size,
                        totalCount = files.size,
                        isVisualMedia = isVisualMediaCategory
                    )

                    if (displayedFiles.isEmpty()) {
                        SearchNoResultsEmptyState(
                            searchQuery = searchQuery,
                            onClearSearch = { searchQuery = "" }
                        )
                    } else if (viewMode == CategoryViewMode.GRID) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 154.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("category_files_grid"),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 24.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(
                                items = displayedFiles,
                                key = { _, file -> file.id }
                            ) { _, file ->
                                val isSelected = file.id in validSelectedIds
                                ScannedFileGridCard(
                                    file = file,
                                    categoryIcon = categoryMeta.icon,
                                    accentColor = categoryMeta.accentColor,
                                    isMultiSelectMode = isMultiSelectMode,
                                    isSelected = isSelected,
                                    onCardClick = {
                                        if (isVisualMediaCategory) {
                                            previewFileId = file.id
                                        } else if (isMultiSelectMode) {
                                            toggleFileSelection(file.id)
                                        } else {
                                            val result = FileActionHelper.openFile(context, file.path)
                                            if (!result.isSuccess && result.errorMessage != null) {
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(result.errorMessage)
                                                }
                                            }
                                        }
                                    },
                                    onLongClick = {
                                        isMultiSelectMode = true
                                        toggleFileSelection(file.id)
                                    },
                                    onToggleSelect = {
                                        toggleFileSelection(file.id)
                                    },
                                    onDeleteClick = {
                                        filePendingSingleDeletion = file
                                    }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("category_files_list"),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 8.dp,
                                bottom = 24.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(
                                items = displayedFiles,
                                key = { _, file -> file.id }
                            ) { _, file ->
                                val isSelected = file.id in validSelectedIds
                                ScannedFileListItem(
                                    file = file,
                                    categoryIcon = categoryMeta.icon,
                                    accentColor = categoryMeta.accentColor,
                                    isMultiSelectMode = isMultiSelectMode,
                                    isSelected = isSelected,
                                    isVisualMedia = isVisualMediaCategory,
                                    onPrimaryClick = {
                                        if (isVisualMediaCategory) {
                                            previewFileId = file.id
                                        } else if (isMultiSelectMode) {
                                            toggleFileSelection(file.id)
                                        } else {
                                            val result = FileActionHelper.openFile(context, file.path)
                                            if (!result.isSuccess && result.errorMessage != null) {
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(result.errorMessage)
                                                }
                                            }
                                        }
                                    },
                                    onLongClick = {
                                        isMultiSelectMode = true
                                        toggleFileSelection(file.id)
                                    },
                                    onToggleSelect = {
                                        toggleFileSelection(file.id)
                                    },
                                    onShareClick = {
                                        val result = FileActionHelper.shareFile(context, file.path)
                                        if (!result.isSuccess && result.errorMessage != null) {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(result.errorMessage)
                                            }
                                        }
                                    },
                                    onDeleteClick = {
                                        filePendingSingleDeletion = file
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Full-Screen Uncropped Popup Preview Dialog for photos and videos
    val activePreviewFileId = previewFileId
    if (activePreviewFileId != null && displayedFiles.isNotEmpty()) {
        val currentIdx = displayedFiles.indexOfFirst { it.id == activePreviewFileId }
            .takeIf { it >= 0 } ?: 0

        MediaPreviewDialog(
            files = displayedFiles,
            currentIndex = currentIdx,
            selectedFileIds = validSelectedIds,
            accentColor = categoryMeta.accentColor,
            onIndexChange = { newIdx ->
                displayedFiles.getOrNull(newIdx)?.let { previewFileId = it.id }
            },
            onToggleSelectFile = { fileId ->
                toggleFileSelection(fileId)
            },
            onOpenExternally = { targetFile ->
                val result = FileActionHelper.openFile(context, targetFile.path)
                if (!result.isSuccess && result.errorMessage != null) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(result.errorMessage)
                    }
                }
            },
            onShareFile = { targetFile ->
                val result = FileActionHelper.shareFile(context, targetFile.path)
                if (!result.isSuccess && result.errorMessage != null) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(result.errorMessage)
                    }
                }
            },
            onRequestDeleteFile = { targetFile ->
                filePendingSingleDeletion = targetFile
            },
            onDismiss = {
                previewFileId = null
            }
        )
    }

    // Single-file Delete Confirmation AlertDialog
    filePendingSingleDeletion?.let { targetFile ->
        AlertDialog(
            onDismissRequest = { filePendingSingleDeletion = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Delete Confirmation Warning",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Delete File?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Are you sure you want to permanently delete this file?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = targetFile.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${FileScannerRepository.formatFileSize(targetFile.sizeBytes)} • ${targetFile.path}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val fileToRemove = targetFile
                        filePendingSingleDeletion = null

                        // Advance or close full-screen preview if deleting the currently previewed file
                        if (previewFileId == fileToRemove.id) {
                            val idx = displayedFiles.indexOfFirst { it.id == fileToRemove.id }
                            val nextNeighbor = displayedFiles.getOrNull(idx + 1)
                                ?: displayedFiles.getOrNull(idx - 1)
                            previewFileId = nextNeighbor?.id
                        }

                        onDeleteFile(fileToRemove) { deleted ->
                            if (deleted) {
                                selectedFileIds = selectedFileIds - fileToRemove.id
                            }
                            coroutineScope.launch {
                                if (deleted) {
                                    snackbarHostState.showSnackbar("Deleted \"${fileToRemove.name}\"")
                                } else {
                                    snackbarHostState.showSnackbar("Could not delete \"${fileToRemove.name}\"")
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_file_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { filePendingSingleDeletion = null },
                    modifier = Modifier.testTag("cancel_delete_file_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Batch Delete Confirmation AlertDialog
    if (showBatchDeleteConfirmDialog && selectedFilesList.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Batch Delete Confirmation Warning",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Delete ${selectedFilesList.size} Selected Files?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Are you sure you want to permanently delete ${selectedFilesList.size} selected files (${FileScannerRepository.formatFileSize(selectedTotalSizeBytes)}) from your device?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            selectedFilesList.take(4).forEach { file ->
                                Text(
                                    text = "• ${file.name} (${FileScannerRepository.formatFileSize(file.sizeBytes)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (selectedFilesList.size > 4) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "+ ${selectedFilesList.size - 4} more files",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val batchToRemove = selectedFilesList
                        showBatchDeleteConfirmDialog = false
                        onDeleteMultipleFiles(batchToRemove) { deletedCount, freedBytes ->
                            selectedFileIds = emptySet()
                            isMultiSelectMode = false
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    "Deleted $deletedCount files (${FileScannerRepository.formatFileSize(freedBytes)} freed)"
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_batch_delete_button")
                ) {
                    Text("Delete All (${selectedFilesList.size})")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showBatchDeleteConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_batch_delete_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CategorySearchAndSortControls(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    selectedSortOption: CategoryFileSortOption,
    onSortOptionSelected: (CategoryFileSortOption) -> Unit,
    accentColor: Color,
    resultCount: Int,
    totalCount: Int,
    isVisualMedia: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("category_search_input"),
            placeholder = {
                Text(
                    text = "Search files by name...",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search files"
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = onClearSearch,
                        modifier = Modifier.testTag("category_search_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search query"
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Sort,
                contentDescription = "Sort options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )

            CategoryFileSortOption.entries.forEach { option ->
                val isSelected = option == selectedSortOption
                FilterChip(
                    selected = isSelected,
                    onClick = { onSortOptionSelected(option) },
                    label = {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor.copy(alpha = 0.16f),
                        selectedLabelColor = accentColor
                    ),
                    modifier = Modifier.testTag("sort_chip_${option.name.lowercase(Locale.ROOT)}")
                )
            }
        }

        if (searchQuery.isNotBlank() || isVisualMedia) {
            Spacer(modifier = Modifier.height(4.dp))
            val countText = if (searchQuery.isNotBlank()) {
                "Showing $resultCount of $totalCount files"
            } else {
                "Tap to preview • Long-press to select multiple"
            }
            Text(
                text = countText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScannedFileGridCard(
    file: ScannedFile,
    categoryIcon: ImageVector,
    accentColor: Color,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    onCardClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVisualMedia = remember(file.categoryId) {
        MediaThumbnailLoader.isVisualMediaCategory(file.categoryId)
    }

    com.smartfileorganizer.core.ui.components.ThreeDElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("scanned_file_grid_item_${file.name}"),
        shape = RoundedCornerShape(18.dp),
        accentTint = accentColor,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        selectedBorderColor = if (isSelected) accentColor else null,
        elevation = if (isSelected) 12.dp else 7.dp,
        onClick = onCardClick,
        onLongClick = onLongClick
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                FileThumbnailView(
                    file = file,
                    fallbackIcon = categoryIcon,
                    accentColor = accentColor,
                    contentScale = ContentScale.Crop,
                    iconSize = 36.dp,
                    targetSizePx = 360,
                    modifier = Modifier.fillMaxSize()
                )

                // Top-left selection checkbox badge (always accessible in grid for quick batch selection)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) accentColor else Color.Black.copy(alpha = 0.45f)
                        )
                        .clickable(onClick = onToggleSelect)
                        .testTag("grid_select_checkbox_${file.name}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSelected) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.RadioButtonUnchecked
                        },
                        contentDescription = if (isSelected) {
                            "Deselect ${file.name}"
                        } else {
                            "Select ${file.name}"
                        },
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Top-right full-screen uncropped preview indicator badge for photos/videos
                if (isVisualMedia) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = "Open full uncropped preview",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = FileScannerRepository.formatFileSize(file.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (!isMultiSelectMode) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("delete_file_button_${file.name}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete ${file.name}",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScannedFileListItem(
    file: ScannedFile,
    categoryIcon: ImageVector,
    accentColor: Color,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    isVisualMedia: Boolean,
    onPrimaryClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    com.smartfileorganizer.core.ui.components.ThreeDElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("scanned_file_item_${file.name}"),
        shape = RoundedCornerShape(18.dp),
        accentTint = accentColor,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        selectedBorderColor = if (isSelected) accentColor else null,
        elevation = if (isSelected) 10.dp else 6.dp,
        onClick = onPrimaryClick,
        onLongClick = onLongClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isMultiSelectMode) {
                IconButton(
                    onClick = onToggleSelect,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("list_select_checkbox_${file.name}")
                ) {
                    Icon(
                        imageVector = if (isSelected) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.RadioButtonUnchecked
                        },
                        contentDescription = if (isSelected) {
                            "Deselect ${file.name}"
                        } else {
                            "Select ${file.name}"
                        },
                        tint = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            FileThumbnailView(
                file = file,
                fallbackIcon = categoryIcon,
                accentColor = accentColor,
                contentScale = ContentScale.Crop,
                iconSize = 22.dp,
                targetSizePx = 220,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${FileScannerRepository.formatFileSize(file.sizeBytes)} • ${FileScannerRepository.formatLastModifiedDate(file.lastModified)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            if (isVisualMedia && isMultiSelectMode) {
                IconButton(
                    onClick = onPrimaryClick,
                    modifier = Modifier.testTag("preview_file_button_${file.name}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Fullscreen,
                        contentDescription = "Preview ${file.name}",
                        tint = accentColor
                    )
                }
            }

            IconButton(
                onClick = onShareClick,
                modifier = Modifier.testTag("share_file_button_${file.name}")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Share ${file.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.testTag("delete_file_button_${file.name}")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete ${file.name}",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun CategoryBatchActionBar(
    selectedCount: Int,
    selectedSizeBytes: Long,
    onShareSelected: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    Surface(
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_batch_action_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$selectedCount selected",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = FileScannerRepository.formatFileSize(selectedSizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FilledTonalButton(
                onClick = onShareSelected,
                enabled = selectedCount > 0,
                modifier = Modifier.testTag("batch_share_selected_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share")
            }

            Button(
                onClick = onDeleteSelected,
                enabled = selectedCount > 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("batch_delete_selected_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete ($selectedCount)")
            }
        }
    }
}

@Composable
private fun SearchNoResultsEmptyState(
    searchQuery: String,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp)
            .testTag("category_search_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.SearchOff,
            contentDescription = "No matching files",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "No matching files",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "No files in this category match \"$searchQuery\".",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = onClearSearch,
            modifier = Modifier.testTag("clear_search_empty_button")
        ) {
            Text("Clear Search")
        }
    }
}

@Composable
private fun CategoryEmptyState(
    categoryName: String,
    extensionsHint: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp)
            .testTag("category_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.FolderOpen,
                contentDescription = "No files found",
                tint = accentColor,
                modifier = Modifier.size(42.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "No $categoryName Found",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (extensionsHint.isNotBlank()) {
                "No files matching ($extensionsHint) were found on your device storage."
            } else {
                "No files were found in this category on your device storage."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
