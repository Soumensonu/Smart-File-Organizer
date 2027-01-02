package com.smartfileorganizer.feature.category

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.smartfileorganizer.core.ui.components.CompressZipDialog
import com.smartfileorganizer.core.ui.components.CryptoProgressDialog
import com.smartfileorganizer.core.ui.components.DecryptFileDialog
import com.smartfileorganizer.core.ui.components.EncryptFileDialog
import com.smartfileorganizer.core.ui.components.FileMoreActionsDialog
import com.smartfileorganizer.core.ui.components.FilePropertiesDialog
import com.smartfileorganizer.core.ui.components.FolderPickerActionMode
import com.smartfileorganizer.core.ui.components.FolderPickerDialog
import com.smartfileorganizer.core.ui.components.OpenAsMimeDialog
import com.smartfileorganizer.core.ui.components.ProMultiSelectActionBar
import com.smartfileorganizer.core.ui.components.RenameFileDialog
import com.smartfileorganizer.core.ui.components.SelectionMoreActionsBottomSheet
import com.smartfileorganizer.core.ui.components.ThreeDElevatedCard
import com.smartfileorganizer.core.ui.components.ZipExtractDialog
import com.smartfileorganizer.core.ui.components.ZipExtractingProgressDialog
import com.smartfileorganizer.core.ui.components.galleryDragSelect
import com.smartfileorganizer.core.utils.FileActionHelper
import com.smartfileorganizer.core.utils.FileThumbnailView
import com.smartfileorganizer.core.utils.MediaThumbnailLoader
import com.smartfileorganizer.data.crypto.FileEncryptionManager
import com.smartfileorganizer.data.fileops.FileOperationsRepository
import com.smartfileorganizer.data.fileops.FilePropertiesInfo
import com.smartfileorganizer.data.preferences.ExplorerPreferences
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import com.smartfileorganizer.feature.home.getCategoryUiModelById
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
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
 * Sub-filter chips displayed inside the Documents category screen.
 */
enum class DocumentSubFilter(val label: String, val extensions: Set<String>) {
    ALL("All", emptySet()),
    DOC("DOC", setOf("doc", "docx", "rtf", "odt")),
    XLS("XLS", setOf("xls", "xlsx", "ods")),
    PPT("PPT", setOf("ppt", "pptx", "odp")),
    PDF("PDF", setOf("pdf")),
    TXT("TXT", setOf("txt", "json", "md", "csv", "xml", "log")),
    EBOOK("EBOOK", setOf("epub", "mobi", "azw3", "fb2"));

    fun matches(fileName: String): Boolean {
        if (this == ALL) return true
        val ext = File(fileName).extension.lowercase(Locale.ROOT)
        return ext in extensions
    }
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
 * - Multi-selection mode with Select All / Deselect All, Batch Copy, Batch Move, Batch ZIP, Batch Share, and Batch Delete
 * - Full-Screen Uncropped Popup Preview ([MediaPreviewDialog]) using [ContentScale.Fit] when tapping any photo/video
 * - More (⋮) Menu on every file supporting Open As, Copy To, Move To, Rename, Compress to ZIP, Extract ZIP, Properties, Share, Recycle Bin, and Delete Permanently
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
    onMoveFileToTrash: ((ScannedFile, (Boolean) -> Unit) -> Unit)? = null,
    onMoveMultipleFilesToTrash: ((List<ScannedFile>, (Int, Long) -> Unit) -> Unit)? = null,
    onOpenTextEditor: ((String) -> Unit)? = null,
    onOpenVideoPlayer: ((String) -> Unit)? = null,
    onOpenAudioPlayer: ((startPath: String, playlist: List<String>) -> Unit)? = null,
    onOpenPdfViewer: ((String) -> Unit)? = null,
    onRefreshScan: () -> Unit = {},
    fileOpsRepository: FileOperationsRepository = remember { FileOperationsRepository() },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isVisualMediaCategory = remember(categoryId) {
        MediaThumbnailLoader.isVisualMediaCategory(categoryId)
    }
    val categoryMeta = remember(categoryId, files.size) {
        getCategoryUiModelById(categoryId = categoryId, fileCount = files.size)
    }

    val explorerPrefs = remember(context) { ExplorerPreferences(context) }
    var showHiddenFiles by remember { mutableStateOf(explorerPrefs.isShowHiddenFiles()) }
    var favoritePaths by remember { mutableStateOf(explorerPrefs.getFavorites()) }
    var pinnedTopPaths by remember { mutableStateOf(explorerPrefs.getPinnedTopItems()) }
    var hiddenListPaths by remember { mutableStateOf(explorerPrefs.getHiddenPaths()) }
    var showSelectionMoreSheet by remember { mutableStateOf(false) }
    var selectedDocFilter by rememberSaveable(categoryId) {
        mutableStateOf(DocumentSubFilter.ALL)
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

    // Power-user file operation dialog states
    var activeMoreMenuFile by remember { mutableStateOf<ScannedFile?>(null) }
    var openAsFile by remember { mutableStateOf<ScannedFile?>(null) }
    var renameTargetFile by remember { mutableStateOf<ScannedFile?>(null) }
    var compressTargetFiles by remember { mutableStateOf<List<ScannedFile>?>(null) }
    var folderPickerTarget by remember {
        mutableStateOf<Pair<FolderPickerActionMode, List<ScannedFile>>?>(null)
    }
    var activeFileProperties by remember { mutableStateOf<FilePropertiesInfo?>(null) }
    var zipActionFile by remember { mutableStateOf<ScannedFile?>(null) }
    var extractingZipName by remember { mutableStateOf<String?>(null) }
    var extractingCount by remember { mutableIntStateOf(0) }
    var extractingCurrentEntry by remember { mutableStateOf("") }

    var encryptTargetFiles by remember { mutableStateOf<List<ScannedFile>?>(null) }
    var decryptTargetFiles by remember { mutableStateOf<List<ScannedFile>?>(null) }
    var activeCryptoIsEncrypt by remember { mutableStateOf(true) }
    var activeCryptoFileName by remember { mutableStateOf<String?>(null) }
    var activeCryptoProgress by remember { mutableStateOf(0f) }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val isDocumentsCategory = categoryId == FileScannerRepository.CATEGORY_DOCUMENTS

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

    val visibleCategoryFiles = remember(files, showHiddenFiles, hiddenListPaths) {
        if (showHiddenFiles) {
            files
        } else {
            files.filter { file ->
                val norm = ExplorerPreferences.normalizePath(file.path)
                !file.name.startsWith(".") && norm !in hiddenListPaths
            }
        }
    }

    val docFilterCounts = remember(visibleCategoryFiles, isDocumentsCategory) {
        if (!isDocumentsCategory) {
            emptyMap()
        } else {
            DocumentSubFilter.entries.associateWith { filter ->
                if (filter == DocumentSubFilter.ALL) {
                    visibleCategoryFiles.size
                } else {
                    visibleCategoryFiles.count { filter.matches(it.name) }
                }
            }
        }
    }

    val displayedFiles = remember(
        visibleCategoryFiles,
        isDocumentsCategory,
        selectedDocFilter,
        searchQuery,
        selectedSortOption,
        pinnedTopPaths
    ) {
        val subFiltered = if (isDocumentsCategory && selectedDocFilter != DocumentSubFilter.ALL) {
            visibleCategoryFiles.filter { selectedDocFilter.matches(it.name) }
        } else {
            visibleCategoryFiles
        }
        val sorted = filterAndSortCategoryFiles(
            files = subFiltered,
            searchQuery = searchQuery,
            sortOption = selectedSortOption
        )
        if (pinnedTopPaths.isEmpty()) {
            sorted
        } else {
            val (pinned, others) = sorted.partition {
                ExplorerPreferences.normalizePath(it.path) in pinnedTopPaths
            }
            pinned + others
        }
    }

    val selectedFilesList = remember(files, validSelectedIds) {
        files.filter { it.id in validSelectedIds }
    }

    val selectedTotalSizeBytes = remember(selectedFilesList) {
        selectedFilesList.sumOf { it.sizeBytes }
    }

    val displayedAudioPaths = remember(displayedFiles) {
        displayedFiles
            .filter { FileOperationsRepository.isAudioFile(it.name) }
            .map { it.path }
    }

    fun selectFileForDrag(fileId: String) {
        if (fileId !in validSelectedIds) {
            selectedFileIds = validSelectedIds + fileId
        }
        isMultiSelectMode = true
    }

    fun openFileSmart(file: ScannedFile) {
        when {
            FileEncryptionManager.isEncryptedFile(file.name) -> {
                decryptTargetFiles = listOf(file)
            }
            FileOperationsRepository.isVideoFile(file.name) && onOpenVideoPlayer != null -> {
                onOpenVideoPlayer(file.path)
            }
            isVisualMediaCategory -> {
                previewFileId = file.id
            }
            FileOperationsRepository.isAudioFile(file.name) && onOpenAudioPlayer != null -> {
                onOpenAudioPlayer(file.path, displayedAudioPaths.ifEmpty { listOf(file.path) })
            }
            FileOperationsRepository.isPdfFile(file.name) && onOpenPdfViewer != null -> {
                onOpenPdfViewer(file.path)
            }
            FileOperationsRepository.isEditableTextFile(file.name) && onOpenTextEditor != null -> {
                onOpenTextEditor(file.path)
            }
            FileOperationsRepository.isZipFile(file.name) -> {
                zipActionFile = file
            }
            else -> {
                val result = FileActionHelper.openFile(context, file.path)
                if (!result.isSuccess && result.errorMessage != null) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(result.errorMessage)
                    }
                }
            }
        }
    }

    fun startZipExtraction(
        zipFile: ScannedFile,
        destDir: String,
        clearSelection: Boolean = false
    ) {
        if (extractingZipName != null) return
        extractingZipName = zipFile.name
        extractingCount = 0
        extractingCurrentEntry = ""
        coroutineScope.launch {
            val res = fileOpsRepository.extractZip(
                context = context,
                zipFilePath = zipFile.path,
                targetDirPath = destDir,
                onProgress = { count, currentName ->
                    extractingCount = count
                    extractingCurrentEntry = currentName
                }
            )
            extractingZipName = null
            if (res.isSuccess) {
                if (clearSelection) {
                    selectedFileIds = emptySet()
                    isMultiSelectMode = false
                }
                onRefreshScan()
            }
            snackbarHostState.showSnackbar(res.message)
        }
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

    val gridState = rememberLazyGridState()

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
                            val allDisplayedSelected = remember(displayedFiles, validSelectedIds) {
                                displayedFiles.isNotEmpty() && displayedFiles.all { it.id in validSelectedIds }
                            }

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
                ProMultiSelectActionBar(
                    selectedCount = validSelectedIds.size,
                    canRename = validSelectedIds.size == 1,
                    testTag = "category_batch_action_bar",
                    onCopy = {
                        if (selectedFilesList.isNotEmpty()) {
                            folderPickerTarget = FolderPickerActionMode.COPY to selectedFilesList
                        }
                    },
                    onCut = {
                        if (selectedFilesList.isNotEmpty()) {
                            folderPickerTarget = FolderPickerActionMode.MOVE to selectedFilesList
                        }
                    },
                    onDelete = {
                        if (selectedFilesList.isNotEmpty()) {
                            showBatchDeleteConfirmDialog = true
                        }
                    },
                    onRename = {
                        selectedFilesList.singleOrNull()?.let { renameTargetFile = it }
                    },
                    onMore = {
                        if (selectedFilesList.isNotEmpty()) {
                            showSelectionMoreSheet = true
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
                    if (isDocumentsCategory) {
                        DocumentsSubFilterRow(
                            selectedFilter = selectedDocFilter,
                            counts = docFilterCounts,
                            accentColor = categoryMeta.accentColor,
                            onSelectFilter = { selectedDocFilter = it }
                        )
                    }

                    CategorySearchAndSortControls(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        onClearSearch = { searchQuery = "" },
                        selectedSortOption = selectedSortOption,
                        onSortOptionSelected = { selectedSortOption = it },
                        accentColor = categoryMeta.accentColor,
                        resultCount = displayedFiles.size,
                        totalCount = visibleCategoryFiles.size,
                        isVisualMedia = isVisualMediaCategory
                    )

                    if (displayedFiles.isEmpty()) {
                        SearchNoResultsEmptyState(
                            searchQuery = if (searchQuery.isNotBlank()) {
                                searchQuery
                            } else {
                                "${selectedDocFilter.label} files"
                            },
                            buttonLabel = if (searchQuery.isNotBlank()) "Clear Search" else "Show All Documents",
                            onClearSearch = {
                                if (searchQuery.isNotBlank()) {
                                    searchQuery = ""
                                } else {
                                    selectedDocFilter = DocumentSubFilter.ALL
                                }
                            }
                        )
                    } else if (viewMode == CategoryViewMode.GRID) {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 154.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .galleryDragSelect(
                                    gridState = gridState,
                                    keysDependency = displayedFiles,
                                    onSelectKey = { hitId -> selectFileForDrag(hitId) }
                                )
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
                                key = { _, file -> file.id },
                                contentType = { _, _ -> "file_grid_item" }
                            ) { _, file ->
                                val isSelected = file.id in validSelectedIds
                                val normPath = ExplorerPreferences.normalizePath(file.path)
                                ScannedFileGridCard(
                                    file = file,
                                    categoryIcon = categoryMeta.icon,
                                    accentColor = categoryMeta.accentColor,
                                    isMultiSelectMode = isMultiSelectMode,
                                    isSelected = isSelected,
                                    isFavorite = normPath in favoritePaths,
                                    isPinnedToTop = normPath in pinnedTopPaths,
                                    onCardClick = {
                                        if (isMultiSelectMode) {
                                            toggleFileSelection(file.id)
                                        } else {
                                            openFileSmart(file)
                                        }
                                    },
                                    onLongClick = null,
                                    onToggleSelect = {
                                        toggleFileSelection(file.id)
                                    },
                                    onMoreClick = {
                                        activeMoreMenuFile = file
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
                                key = { _, file -> file.id },
                                contentType = { _, _ -> "file_list_item" }
                            ) { _, file ->
                                val isSelected = file.id in validSelectedIds
                                val normPath = ExplorerPreferences.normalizePath(file.path)
                                ScannedFileListItem(
                                    file = file,
                                    categoryIcon = categoryMeta.icon,
                                    accentColor = categoryMeta.accentColor,
                                    isMultiSelectMode = isMultiSelectMode,
                                    isSelected = isSelected,
                                    isVisualMedia = isVisualMediaCategory,
                                    isFavorite = normPath in favoritePaths,
                                    isPinnedToTop = normPath in pinnedTopPaths,
                                    onPrimaryClick = {
                                        if (isMultiSelectMode) {
                                            toggleFileSelection(file.id)
                                        } else {
                                            openFileSmart(file)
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
                                    onMoreClick = {
                                        activeMoreMenuFile = file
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
                if (FileOperationsRepository.isVideoFile(targetFile.name) && onOpenVideoPlayer != null) {
                    previewFileId = null
                    onOpenVideoPlayer(targetFile.path)
                } else {
                    val result = FileActionHelper.openFile(context, targetFile.path)
                    if (!result.isSuccess && result.errorMessage != null) {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(result.errorMessage)
                        }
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

    // More (⋮) File Actions Dialog
    activeMoreMenuFile?.let { file ->
        FileMoreActionsDialog(
            fileName = file.name,
            isDirectory = false,
            onEditTextClick = if (onOpenTextEditor != null && FileOperationsRepository.isEditableTextFile(file.name)) {
                { onOpenTextEditor(file.path) }
            } else {
                null
            },
            onOpenAsClick = {
                openAsFile = file
            },
            onCopyToClick = {
                folderPickerTarget = FolderPickerActionMode.COPY to listOf(file)
            },
            onMoveToClick = {
                folderPickerTarget = FolderPickerActionMode.MOVE to listOf(file)
            },
            onRenameClick = {
                renameTargetFile = file
            },
            onCompressToZipClick = {
                compressTargetFiles = listOf(file)
            },
            onExtractZipClick = if (file.name.lowercase(Locale.ROOT).endsWith(".zip")) {
                { folderPickerTarget = FolderPickerActionMode.EXTRACT to listOf(file) }
            } else {
                null
            },
            onEncryptClick = if (!FileEncryptionManager.isEncryptedFile(file.name)) {
                { encryptTargetFiles = listOf(file) }
            } else {
                null
            },
            onDecryptClick = if (FileEncryptionManager.isEncryptedFile(file.name)) {
                { decryptTargetFiles = listOf(file) }
            } else {
                null
            },
            onPropertiesClick = {
                coroutineScope.launch {
                    activeFileProperties = fileOpsRepository.getFileProperties(file.path)
                }
            },
            onShareClick = {
                val res = FileActionHelper.shareFile(context, file.path)
                if (!res.isSuccess && res.errorMessage != null) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(res.errorMessage)
                    }
                }
            },
            onMoveToTrashClick = {
                if (onMoveFileToTrash != null) {
                    onMoveFileToTrash(file) { moved ->
                        if (moved) {
                            selectedFileIds = selectedFileIds - file.id
                        }
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                if (moved) "Moved \"${file.name}\" to Recycle Bin" else "Could not move \"${file.name}\""
                            )
                        }
                    }
                } else {
                    filePendingSingleDeletion = file
                }
            },
            onDeletePermanentlyClick = {
                filePendingSingleDeletion = file
            },
            onDismiss = { activeMoreMenuFile = null }
        )
    }

    openAsFile?.let { file ->
        OpenAsMimeDialog(
            fileName = file.name,
            onSelectCategory = { category ->
                val res = FileActionHelper.openFileAs(context, file.path, category.mimeType)
                if (!res.isSuccess && res.errorMessage != null) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(res.errorMessage)
                    }
                }
            },
            onDismiss = { openAsFile = null }
        )
    }

    renameTargetFile?.let { file ->
        RenameFileDialog(
            currentName = file.name,
            onConfirmRename = { newName ->
                coroutineScope.launch {
                    val res = fileOpsRepository.renameFile(context, file.path, newName)
                    if (res.isSuccess) {
                        onRefreshScan()
                    }
                    snackbarHostState.showSnackbar(res.message)
                }
            },
            onDismiss = { renameTargetFile = null }
        )
    }

    compressTargetFiles?.let { targetFiles ->
        val defaultZip = if (targetFiles.size == 1) {
            File(targetFiles.first().name).nameWithoutExtension.ifBlank { "Archive" } + ".zip"
        } else {
            "${categoryMeta.name}_Archive.zip"
        }
        val parentFolder = File(targetFiles.first().path).parentFile?.absolutePath
            ?: "/storage/emulated/0"

        CompressZipDialog(
            defaultZipName = defaultZip,
            itemCount = targetFiles.size,
            onConfirmCompress = { zipName ->
                coroutineScope.launch {
                    val res = fileOpsRepository.compressToZip(
                        context = context,
                        sourcePaths = targetFiles.map { it.path },
                        targetDirPath = parentFolder,
                        zipFileName = zipName
                    )
                    if (res.isSuccess) {
                        selectedFileIds = emptySet()
                        isMultiSelectMode = false
                        onRefreshScan()
                    }
                    snackbarHostState.showSnackbar(res.message)
                }
            },
            onDismiss = { compressTargetFiles = null }
        )
    }

    folderPickerTarget?.let { (mode, targetFiles) ->
        val startFolder = File(targetFiles.first().path).parentFile?.absolutePath
        val quickMovePrefs = remember(context) {
            com.smartfileorganizer.data.preferences.QuickMovePreferences(context)
        }
        FolderPickerDialog(
            mode = mode,
            itemCount = targetFiles.size,
            initialDirectoryPath = startFolder,
            quickMovePreferences = quickMovePrefs,
            onConfirmDestination = { destDir ->
                folderPickerTarget = null
                if (mode == FolderPickerActionMode.EXTRACT) {
                    startZipExtraction(
                        zipFile = targetFiles.first(),
                        destDir = destDir,
                        clearSelection = true
                    )
                } else {
                    coroutineScope.launch {
                        val paths = targetFiles.map { it.path }
                        val res = when (mode) {
                            FolderPickerActionMode.COPY ->
                                fileOpsRepository.copyFilesToDirectory(context, paths, destDir)
                            FolderPickerActionMode.MOVE ->
                                fileOpsRepository.moveFilesToDirectory(context, paths, destDir)
                            FolderPickerActionMode.EXTRACT -> error("Handled above")
                        }
                        if (res.isSuccess) {
                            selectedFileIds = emptySet()
                            isMultiSelectMode = false
                            onRefreshScan()
                        }
                        snackbarHostState.showSnackbar(res.message)
                    }
                }
            },
            onDismiss = { folderPickerTarget = null }
        )
    }

    zipActionFile?.let { file ->
        ZipExtractDialog(
            archiveName = file.name,
            formattedSize = FileScannerRepository.formatFileSize(file.sizeBytes),
            onExtractHere = {
                val parentDir = File(file.path).parentFile?.absolutePath ?: "/storage/emulated/0"
                startZipExtraction(file, parentDir)
            },
            onExtractToFolder = {
                folderPickerTarget = FolderPickerActionMode.EXTRACT to listOf(file)
            },
            onOpenExternally = {
                val result = FileActionHelper.openFile(context, file.path)
                if (!result.isSuccess && result.errorMessage != null) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(result.errorMessage)
                    }
                }
            },
            onDismiss = { zipActionFile = null }
        )
    }

    extractingZipName?.let { activeZip ->
        ZipExtractingProgressDialog(
            archiveName = activeZip,
            extractedCount = extractingCount,
            currentEntryName = extractingCurrentEntry
        )
    }

    activeFileProperties?.let { props ->
        FilePropertiesDialog(
            properties = props,
            onDismiss = { activeFileProperties = null }
        )
    }

    if (showSelectionMoreSheet && selectedFilesList.isNotEmpty()) {
        val selectedPaths = selectedFilesList.map { ExplorerPreferences.normalizePath(it.path) }
        val allFavorited = selectedPaths.all { it in favoritePaths }
        val allPinnedToTop = selectedPaths.all { it in pinnedTopPaths }
        val allHidden = selectedFilesList.all { file ->
            file.name.startsWith(".") || ExplorerPreferences.normalizePath(file.path) in hiddenListPaths
        }

        SelectionMoreActionsBottomSheet(
            selectedCount = selectedFilesList.size,
            allFavorited = allFavorited,
            allPinnedToTop = allPinnedToTop,
            allHidden = allHidden,
            onCompressZip = {
                compressTargetFiles = selectedFilesList
            },
            onMoveTo = {
                folderPickerTarget = FolderPickerActionMode.MOVE to selectedFilesList
            },
            onCopyTo = {
                folderPickerTarget = FolderPickerActionMode.COPY to selectedFilesList
            },
            onShare = {
                val paths = selectedFilesList.map { it.path }
                val res = FileActionHelper.shareMultipleFiles(context, paths)
                if (!res.isSuccess && res.errorMessage != null) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(res.errorMessage)
                    }
                }
            },
            onToggleFavorite = {
                if (allFavorited) {
                    selectedFilesList.forEach { explorerPrefs.removeFavorite(it.path) }
                } else {
                    explorerPrefs.addFavorites(selectedFilesList.map { it.path })
                }
                favoritePaths = explorerPrefs.getFavorites()
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (allFavorited) "Removed from Favorites" else "Added to Favorites"
                    )
                }
            },
            onTogglePinToTop = {
                if (allPinnedToTop) {
                    selectedFilesList.forEach { explorerPrefs.removePinToTop(it.path) }
                } else {
                    explorerPrefs.addPinsToTop(selectedFilesList.map { it.path })
                }
                pinnedTopPaths = explorerPrefs.getPinnedTopItems()
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (allPinnedToTop) "Unpinned from top" else "Pinned to top"
                    )
                }
            },
            onToggleHide = {
                val targets = selectedFilesList
                coroutineScope.launch {
                    var changed = 0
                    withContext(Dispatchers.IO) {
                        targets.forEach { file ->
                            val norm = ExplorerPreferences.normalizePath(file.path)
                            if (allHidden) {
                                if (file.name.startsWith(".") && file.name.length > 1) {
                                    val unhiddenName = file.name.removePrefix(".")
                                    val res = fileOpsRepository.renameFile(context, file.path, unhiddenName)
                                    if (res.isSuccess) changed++
                                }
                                explorerPrefs.removeHiddenPath(norm)
                                changed++
                            } else {
                                val dotName = if (file.name.startsWith(".")) file.name else ".${file.name}"
                                val res = fileOpsRepository.renameFile(context, file.path, dotName)
                                if (res.isSuccess) {
                                    changed++
                                } else {
                                    explorerPrefs.addHiddenPath(norm)
                                    changed++
                                }
                            }
                        }
                    }
                    hiddenListPaths = explorerPrefs.getHiddenPaths()
                    showHiddenFiles = explorerPrefs.isShowHiddenFiles()
                    selectedFileIds = emptySet()
                    isMultiSelectMode = false
                    onRefreshScan()
                    snackbarHostState.showSnackbar(
                        if (allHidden) {
                            "Unhidden ${targets.size} item(s)"
                        } else if (changed > 0) {
                            "Hidden ${targets.size} item(s)"
                        } else {
                            "Could not hide selected items"
                        }
                    )
                }
            },
            onEncrypt = selectedFilesList.filter { !FileEncryptionManager.isEncryptedFile(it.name) }
                .takeIf { it.isNotEmpty() }
                ?.let { encryptable -> { encryptTargetFiles = encryptable } },
            onDecrypt = selectedFilesList.filter { FileEncryptionManager.isEncryptedFile(it.name) }
                .takeIf { it.isNotEmpty() }
                ?.let { decryptable -> { decryptTargetFiles = decryptable } },
            onProperties = if (selectedFilesList.size == 1) {
                {
                    val single = selectedFilesList.first()
                    coroutineScope.launch {
                        activeFileProperties = fileOpsRepository.getFileProperties(single.path)
                    }
                }
            } else {
                null
            },
            onDismiss = { showSelectionMoreSheet = false }
        )
    }

    encryptTargetFiles?.let { targets ->
        val display = if (targets.size == 1) targets.first().name else "${targets.size} selected files"
        EncryptFileDialog(
            targetDisplayName = display,
            itemCount = targets.size,
            onConfirmEncrypt = { passwordChars, deleteOriginal ->
                encryptTargetFiles = null
                activeCryptoIsEncrypt = true
                coroutineScope.launch {
                    var successCount = 0
                    var lastMessage = ""
                    try {
                        targets.forEach { target ->
                            activeCryptoFileName = target.name
                            activeCryptoProgress = 0f
                            val res = FileEncryptionManager.encryptFile(
                                context = context,
                                inputPath = target.path,
                                password = passwordChars.clone(),
                                deleteOriginal = deleteOriginal,
                                onProgress = { p -> activeCryptoProgress = p }
                            )
                            if (res.isSuccess) successCount++
                            lastMessage = res.message
                        }
                    } finally {
                        java.util.Arrays.fill(passwordChars, '\u0000')
                        activeCryptoFileName = null
                    }
                    if (successCount > 0) {
                        selectedFileIds = emptySet()
                        isMultiSelectMode = false
                        onRefreshScan()
                    }
                    snackbarHostState.showSnackbar(
                        if (targets.size == 1) lastMessage
                        else "Locked $successCount of ${targets.size} file(s)."
                    )
                }
            },
            onDismiss = { encryptTargetFiles = null }
        )
    }

    decryptTargetFiles?.let { targets ->
        val display = if (targets.size == 1) targets.first().name else "${targets.size} encrypted files"
        DecryptFileDialog(
            targetDisplayName = display,
            itemCount = targets.size,
            onConfirmDecrypt = { passwordChars, deleteEncrypted ->
                decryptTargetFiles = null
                activeCryptoIsEncrypt = false
                coroutineScope.launch {
                    var successCount = 0
                    var lastMessage = ""
                    try {
                        targets.forEach { target ->
                            activeCryptoFileName = target.name
                            activeCryptoProgress = 0f
                            val res = FileEncryptionManager.decryptFile(
                                context = context,
                                inputPath = target.path,
                                password = passwordChars.clone(),
                                deleteEncryptedAfterSuccess = deleteEncrypted,
                                onProgress = { p -> activeCryptoProgress = p }
                            )
                            if (res.isSuccess) successCount++
                            lastMessage = res.message
                        }
                    } finally {
                        java.util.Arrays.fill(passwordChars, '\u0000')
                        activeCryptoFileName = null
                    }
                    if (successCount > 0) {
                        selectedFileIds = emptySet()
                        isMultiSelectMode = false
                        onRefreshScan()
                    }
                    snackbarHostState.showSnackbar(
                        if (targets.size == 1) lastMessage
                        else if (successCount == 0) lastMessage
                        else "Unlocked $successCount of ${targets.size} file(s)."
                    )
                }
            },
            onDismiss = { decryptTargetFiles = null }
        )
    }

    activeCryptoFileName?.let { activeName ->
        CryptoProgressDialog(
            isEncrypting = activeCryptoIsEncrypt,
            fileName = activeName,
            progress = activeCryptoProgress
        )
    }

    // Single-file Delete Confirmation AlertDialog (preserves existing testTags)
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onMoveFileToTrash != null) {
                        FilledTonalButton(
                            onClick = {
                                val fileToTrash = targetFile
                                filePendingSingleDeletion = null
                                if (previewFileId == fileToTrash.id) {
                                    val idx = displayedFiles.indexOfFirst { it.id == fileToTrash.id }
                                    val nextNeighbor = displayedFiles.getOrNull(idx + 1)
                                        ?: displayedFiles.getOrNull(idx - 1)
                                    previewFileId = nextNeighbor?.id
                                }
                                onMoveFileToTrash(fileToTrash) { moved ->
                                    if (moved) {
                                        selectedFileIds = selectedFileIds - fileToTrash.id
                                    }
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (moved) "Moved \"${fileToTrash.name}\" to Recycle Bin" else "Could not move \"${fileToTrash.name}\""
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.testTag("move_single_file_to_trash_button")
                        ) {
                            Text("Recycle Bin")
                        }
                    }

                    Button(
                        onClick = {
                            val fileToRemove = targetFile
                            filePendingSingleDeletion = null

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

    // Batch Delete Confirmation AlertDialog (preserves existing testTags)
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onMoveMultipleFilesToTrash != null) {
                        FilledTonalButton(
                            onClick = {
                                val batchToTrash = selectedFilesList
                                showBatchDeleteConfirmDialog = false
                                onMoveMultipleFilesToTrash(batchToTrash) { count, bytes ->
                                    selectedFileIds = emptySet()
                                    isMultiSelectMode = false
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            "Moved $count files (${FileScannerRepository.formatFileSize(bytes)}) to Recycle Bin"
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.testTag("move_batch_to_trash_button")
                        ) {
                            Text("Recycle Bin")
                        }
                    }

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
private fun DocumentsSubFilterRow(
    selectedFilter: DocumentSubFilter,
    counts: Map<DocumentSubFilter, Int>,
    accentColor: Color,
    onSelectFilter: (DocumentSubFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp)
            .testTag("documents_sub_filter_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DocumentSubFilter.entries.forEach { filter ->
            val selected = filter == selectedFilter
            val count = counts[filter] ?: 0
            FilterChip(
                selected = selected,
                onClick = { onSelectFilter(filter) },
                label = {
                    Text(
                        text = if (count > 0 || filter == DocumentSubFilter.ALL) {
                            "${filter.label} ($count)"
                        } else {
                            filter.label
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accentColor.copy(alpha = 0.2f),
                    selectedLabelColor = accentColor
                ),
                modifier = Modifier.testTag("doc_filter_chip_${filter.name.lowercase(Locale.ROOT)}")
            )
        }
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
    isFavorite: Boolean,
    isPinnedToTop: Boolean,
    onCardClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onToggleSelect: () -> Unit,
    onMoreClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVisualMedia = remember(file.categoryId) {
        MediaThumbnailLoader.isVisualMediaCategory(file.categoryId)
    }

    ThreeDElevatedCard(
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

                // Top-left selection checkbox badge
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

                // Top-right badge indicators (favorite / pin / preview)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isPinnedToTop) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = "Pinned to top",
                                tint = Color(0xFFA78BFA),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (isFavorite) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "Favorite",
                                tint = Color(0xFFEC4899),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (isVisualMedia) {
                        Box(
                            modifier = Modifier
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
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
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
                        onClick = onMoreClick,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("more_file_options_${file.name}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More options for ${file.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .size(28.dp)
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
    isFavorite: Boolean,
    isPinnedToTop: Boolean,
    onPrimaryClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onShareClick: () -> Unit,
    onMoreClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ThreeDElevatedCard(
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPinnedToTop) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned to top",
                            tint = Color(0xFF8B5CF6),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (isFavorite) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Favorite",
                            tint = Color(0xFFEC4899),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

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
                modifier = Modifier
                    .size(36.dp)
                    .testTag("share_file_button_${file.name}")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Share ${file.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("delete_file_button_${file.name}")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete ${file.name}",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onMoreClick,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("more_file_options_${file.name}")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More options for ${file.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SearchNoResultsEmptyState(
    searchQuery: String,
    buttonLabel: String = "Clear Search",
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
            Text(buttonLabel)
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
