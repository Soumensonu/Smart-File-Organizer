package com.smartfileorganizer.feature.explorer

import android.os.Environment
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smartfileorganizer.core.ui.components.CompressZipDialog
import com.smartfileorganizer.core.ui.components.CreateNewFileDialog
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
import com.smartfileorganizer.core.ui.components.SafeDeleteConfirmDialog
import com.smartfileorganizer.core.ui.components.SelectionMoreActionsBottomSheet
import com.smartfileorganizer.core.ui.components.ThreeDElevatedCard
import com.smartfileorganizer.core.ui.components.ThreeDIconOrb
import com.smartfileorganizer.core.ui.components.ViewAndSortBottomSheet
import com.smartfileorganizer.core.ui.components.ZipExtractDialog
import com.smartfileorganizer.core.ui.components.ZipExtractingProgressDialog
import com.smartfileorganizer.core.ui.components.galleryDragSelect
import com.smartfileorganizer.core.utils.FileActionHelper
import com.smartfileorganizer.core.utils.FileThumbnailView
import com.smartfileorganizer.core.utils.MediaThumbnailLoader
import com.smartfileorganizer.data.crypto.FileEncryptionManager
import com.smartfileorganizer.data.fileops.FileOperationsRepository
import com.smartfileorganizer.data.fileops.FilePropertiesInfo
import com.smartfileorganizer.data.preferences.ExplorerIconSize
import com.smartfileorganizer.data.preferences.ExplorerPreferences
import com.smartfileorganizer.data.preferences.ExplorerViewMode
import com.smartfileorganizer.data.preferences.QuickMovePreferences
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import com.smartfileorganizer.data.trash.TrashRepository
import com.smartfileorganizer.feature.category.MediaPreviewDialog
import com.smartfileorganizer.feature.home.getCategoryUiModelById
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * UI entry representing a single file or directory inside [StorageExplorerScreen].
 */
data class StorageDirectoryEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val childItemCount: Int = 0,
    val scannedFile: ScannedFile? = null
)

/**
 * 3D Elevated Internal Storage Folder Explorer (`AppRoute.EXPLORER`).
 * Enables browsing all folders (`Download`, `Documents`, `Pictures`, `DCIM`, `SmartOrganized`, etc.),
 * creating new folders & files, inspecting item counts/sizes, previewing photos/videos, editing text/code files,
 * and running all file operations (`Copy`, `Move`, `Rename`, `ZIP`, `Unzip`, `Recycle Bin`, `Properties`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageExplorerScreen(
    initialDirectoryPath: String? = null,
    fileOpsRepository: FileOperationsRepository = remember { FileOperationsRepository() },
    trashRepository: TrashRepository = remember { TrashRepository() },
    quickMovePreferences: QuickMovePreferences? = null,
    onOpenTextEditor: (String) -> Unit = {},
    onOpenVideoPlayer: ((String) -> Unit)? = null,
    onOpenAudioPlayer: ((startPath: String, playlist: List<String>) -> Unit)? = null,
    onOpenPdfViewer: ((String) -> Unit)? = null,
    onStorageMutated: () -> Unit = {},
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedQuickMovePrefs = remember(context, quickMovePreferences) {
        quickMovePreferences ?: QuickMovePreferences(context)
    }
    val explorerPrefs = remember(context) { ExplorerPreferences(context) }
    var pinnedFolderPaths by remember { mutableStateOf(resolvedQuickMovePrefs.getPinnedFolders()) }
    var showHiddenFiles by remember { mutableStateOf(explorerPrefs.isShowHiddenFiles()) }
    var favoritePaths by remember { mutableStateOf(explorerPrefs.getFavorites()) }
    var pinnedTopPaths by remember { mutableStateOf(explorerPrefs.getPinnedTopItems()) }
    var hiddenListPaths by remember { mutableStateOf(explorerPrefs.getHiddenPaths()) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val rootDir = remember {
        runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
            ?: File("/storage/emulated/0")
    }
    val rootPath = rootDir.absolutePath
    val resolvedStartDir = remember(initialDirectoryPath, rootPath) {
        val candidate = initialDirectoryPath?.let { File(it) }
        if (candidate != null && candidate.exists() && candidate.isDirectory && candidate.absolutePath.startsWith(rootPath)) {
            candidate.absolutePath
        } else {
            rootPath
        }
    }

    var currentDirPath by remember { mutableStateOf(resolvedStartDir) }
    var viewConfig by remember(currentDirPath) {
        mutableStateOf(explorerPrefs.getViewConfigForFolder(currentDirPath))
    }
    var entries by remember { mutableStateOf<List<StorageDirectoryEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    // Dialog states
    var activeMoreEntry by remember { mutableStateOf<StorageDirectoryEntry?>(null) }
    var openAsEntry by remember { mutableStateOf<StorageDirectoryEntry?>(null) }
    var renameEntry by remember { mutableStateOf<StorageDirectoryEntry?>(null) }
    var compressEntry by remember { mutableStateOf<StorageDirectoryEntry?>(null) }
    var deleteEntry by remember { mutableStateOf<StorageDirectoryEntry?>(null) }
    var folderPickerState by remember {
        mutableStateOf<Pair<FolderPickerActionMode, StorageDirectoryEntry>?>(null)
    }
    var activeProperties by remember { mutableStateOf<FilePropertiesInfo?>(null) }
    var showNewItemMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showViewAndSortSheet by remember { mutableStateOf(false) }
    var showSelectionMoreSheet by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var newFolderNameInput by remember { mutableStateOf("") }
    var previewVisualFilePath by remember { mutableStateOf<String?>(null) }
    var zipActionEntry by remember { mutableStateOf<StorageDirectoryEntry?>(null) }
    var extractingZipName by remember { mutableStateOf<String?>(null) }
    var extractingCount by remember { mutableIntStateOf(0) }
    var extractingCurrentEntry by remember { mutableStateOf("") }

    var encryptTargetEntries by remember { mutableStateOf<List<StorageDirectoryEntry>?>(null) }
    var decryptTargetEntries by remember { mutableStateOf<List<StorageDirectoryEntry>?>(null) }
    var activeCryptoIsEncrypt by remember { mutableStateOf(true) }
    var activeCryptoFileName by remember { mutableStateOf<String?>(null) }
    var activeCryptoProgress by remember { mutableStateOf(0f) }

    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedEntryPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var batchFolderPickerMode by remember { mutableStateOf<FolderPickerActionMode?>(null) }
    var showBatchCompressDialog by remember { mutableStateOf(false) }
    var showBatchDeleteDialog by remember { mutableStateOf(false) }

    val gridState = rememberLazyGridState()
    val isAtRoot = currentDirPath == rootPath || !currentDirPath.startsWith(rootPath)

    BackHandler {
        if (isMultiSelectMode || selectedEntryPaths.isNotEmpty()) {
            isMultiSelectMode = false
            selectedEntryPaths = emptySet()
        } else if (!isAtRoot) {
            val parent = File(currentDirPath).parentFile
            currentDirPath = if (parent != null && parent.absolutePath.startsWith(rootPath)) {
                parent.absolutePath
            } else {
                rootPath
            }
        } else {
            onBackClick()
        }
    }

    LaunchedEffect(currentDirPath, refreshTrigger, showHiddenFiles, viewConfig, pinnedTopPaths, hiddenListPaths) {
        isLoading = true
        entries = withContext(Dispatchers.IO) {
            val dir = File(currentDirPath)
            val children = runCatching { dir.listFiles() }.getOrNull().orEmpty()
            val mapped = children
                .filter { child ->
                    if (showHiddenFiles) true
                    else !child.name.startsWith(".") &&
                        ExplorerPreferences.normalizePath(child.absolutePath) !in hiddenListPaths
                }
                .map { child ->
                    if (child.isDirectory) {
                        val subItems = runCatching {
                            child.listFiles()?.count { f ->
                                if (showHiddenFiles) true
                                else !f.name.startsWith(".") &&
                                    ExplorerPreferences.normalizePath(f.absolutePath) !in hiddenListPaths
                            } ?: 0
                        }.getOrDefault(0)
                        StorageDirectoryEntry(
                            path = child.absolutePath,
                            name = child.name,
                            isDirectory = true,
                            sizeBytes = 0L,
                            lastModified = child.lastModified(),
                            childItemCount = subItems
                        )
                    } else {
                        val ext = child.extension.lowercase(Locale.ROOT)
                        val categoryId = FileScannerRepository.resolveCategoryId(ext) ?: "documents"
                        val scanned = ScannedFile(
                            id = child.absolutePath,
                            name = child.name,
                            path = child.absolutePath,
                            sizeBytes = child.length(),
                            lastModified = child.lastModified(),
                            extension = ext,
                            categoryId = categoryId
                        )
                        StorageDirectoryEntry(
                            path = child.absolutePath,
                            name = child.name,
                            isDirectory = false,
                            sizeBytes = child.length(),
                            lastModified = child.lastModified(),
                            scannedFile = scanned
                        )
                    }
                }
            ExplorerPreferences.sortItems(
                items = mapped,
                config = viewConfig,
                pinnedTopPaths = pinnedTopPaths,
                pathSelector = { it.path },
                nameSelector = { it.name },
                isDirSelector = { it.isDirectory },
                sizeSelector = { it.sizeBytes },
                modifiedSelector = { it.lastModified }
            )
        }
        isLoading = false
    }

    val breadcrumbText = remember(currentDirPath, rootPath) {
        if (currentDirPath == rootPath) {
            "Internal Storage"
        } else {
            "Internal Storage" + currentDirPath.removePrefix(rootPath).replace("/", " › ")
        }
    }

    val visualMediaFilesInFolder = remember(entries) {
        entries.mapNotNull { it.scannedFile }
            .filter { MediaThumbnailLoader.isVisualMediaCategory(it.categoryId) }
    }

    val audioPathsInFolder = remember(entries) {
        entries.filter { !it.isDirectory && FileOperationsRepository.isAudioFile(it.name) }
            .map { it.path }
    }

    val activePaths = remember(entries) { entries.map { it.path }.toSet() }
    val validSelectedPaths = remember(selectedEntryPaths, activePaths) {
        selectedEntryPaths.intersect(activePaths)
    }

    fun toggleEntrySelection(path: String) {
        val next = if (path in validSelectedPaths) {
            validSelectedPaths - path
        } else {
            validSelectedPaths + path
        }
        selectedEntryPaths = next
        isMultiSelectMode = next.isNotEmpty()
    }

    fun selectEntryForDrag(path: String) {
        if (path !in validSelectedPaths) {
            selectedEntryPaths = validSelectedPaths + path
        }
        isMultiSelectMode = true
    }

    fun openEntrySmart(entry: StorageDirectoryEntry) {
        if (entry.isDirectory) {
            selectedEntryPaths = emptySet()
            isMultiSelectMode = false
            currentDirPath = entry.path
            return
        }
        val sf = entry.scannedFile
        when {
            FileEncryptionManager.isEncryptedFile(entry.name) -> {
                decryptTargetEntries = listOf(entry)
            }
            FileOperationsRepository.isVideoFile(entry.name) && onOpenVideoPlayer != null -> {
                onOpenVideoPlayer(entry.path)
            }
            sf != null && MediaThumbnailLoader.isVisualMediaCategory(sf.categoryId) -> {
                previewVisualFilePath = sf.path
            }
            FileOperationsRepository.isAudioFile(entry.name) && onOpenAudioPlayer != null -> {
                onOpenAudioPlayer(entry.path, audioPathsInFolder.ifEmpty { listOf(entry.path) })
            }
            FileOperationsRepository.isPdfFile(entry.name) && onOpenPdfViewer != null -> {
                onOpenPdfViewer(entry.path)
            }
            FileOperationsRepository.isEditableTextFile(entry.name) -> {
                onOpenTextEditor(entry.path)
            }
            FileOperationsRepository.isZipFile(entry.name) -> {
                zipActionEntry = entry
            }
            else -> {
                val res = FileActionHelper.openFile(context, entry.path)
                if (!res.isSuccess && res.errorMessage != null) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(res.errorMessage)
                    }
                }
            }
        }
    }

    fun startZipExtraction(
        zipPath: String,
        zipName: String,
        destDir: String,
        clearSelection: Boolean = false
    ) {
        if (extractingZipName != null) return
        extractingZipName = zipName
        extractingCount = 0
        extractingCurrentEntry = ""
        coroutineScope.launch {
            val res = fileOpsRepository.extractZip(
                context = context,
                zipFilePath = zipPath,
                targetDirPath = destDir,
                onProgress = { count, currentName ->
                    extractingCount = count
                    extractingCurrentEntry = currentName
                }
            )
            extractingZipName = null
            if (res.isSuccess) {
                if (clearSelection) {
                    selectedEntryPaths = emptySet()
                    isMultiSelectMode = false
                }
                refreshTrigger++
                onStorageMutated()
            }
            snackbarHostState.showSnackbar(res.message)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("storage_explorer_screen"),
        topBar = {
            TopAppBar(
                title = {
                    if (isMultiSelectMode) {
                        Column {
                            Text(
                                text = "${validSelectedPaths.size} Selected",
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                            Text(
                                text = "Tap or slide across items",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Column {
                            Text(
                                text = if (isAtRoot) "Browse Storage" else File(currentDirPath).name,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${entries.size} items",
                                style = MaterialTheme.typography.labelSmall,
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
                                selectedEntryPaths = emptySet()
                            } else if (!isAtRoot) {
                                val parent = File(currentDirPath).parentFile
                                currentDirPath = if (parent != null && parent.absolutePath.startsWith(rootPath)) {
                                    parent.absolutePath
                                } else {
                                    rootPath
                                }
                            } else {
                                onBackClick()
                            }
                        },
                        modifier = Modifier.testTag("explorer_back_button")
                    ) {
                        Icon(
                            imageVector = if (isMultiSelectMode) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isMultiSelectMode) "Clear selection" else "Navigate Back"
                        )
                    }
                },
                actions = {
                    if (isMultiSelectMode) {
                        val allSelected = entries.isNotEmpty() && entries.all { it.path in validSelectedPaths }
                        IconButton(
                            onClick = {
                                selectedEntryPaths = if (allSelected) {
                                    emptySet()
                                } else {
                                    entries.map { it.path }.toSet()
                                }
                            },
                            modifier = Modifier.testTag("explorer_select_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SelectAll,
                                contentDescription = if (allSelected) "Deselect All" else "Select All"
                            )
                        }
                    }

                    val isCurrentPinned = pinnedFolderPaths.any {
                        QuickMovePreferences.normalizePath(it) ==
                            QuickMovePreferences.normalizePath(currentDirPath)
                    }
                    IconButton(
                        onClick = {
                            val nowPinned = resolvedQuickMovePrefs.togglePinFolder(currentDirPath)
                            pinnedFolderPaths = resolvedQuickMovePrefs.getPinnedFolders()
                            val folderLabel = if (isAtRoot) "Internal Storage" else File(currentDirPath).name
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    if (nowPinned) {
                                        "Pinned \"$folderLabel\" to Quick Destinations"
                                    } else {
                                        "Removed \"$folderLabel\" from Quick Destinations"
                                    }
                                )
                            }
                        },
                        modifier = Modifier.testTag("explorer_pin_current_folder_button")
                    ) {
                        Icon(
                            imageVector = if (isCurrentPinned) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (isCurrentPinned) "Unpin current folder" else "Pin current folder",
                            tint = if (isCurrentPinned) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box {
                        FilledTonalIconButton(
                            onClick = { showNewItemMenu = true },
                            modifier = Modifier.testTag("explorer_new_item_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "New File or Folder"
                            )
                        }

                        DropdownMenu(
                            expanded = showNewItemMenu,
                            onDismissRequest = { showNewItemMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("New File", fontWeight = FontWeight.SemiBold) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.NoteAdd,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    showNewItemMenu = false
                                    showCreateFileDialog = true
                                },
                                modifier = Modifier.testTag("explorer_menu_new_file")
                            )
                            DropdownMenuItem(
                                text = { Text("New Folder", fontWeight = FontWeight.SemiBold) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.CreateNewFolder,
                                        contentDescription = null,
                                        tint = Color(0xFFF59E0B)
                                    )
                                },
                                onClick = {
                                    showNewItemMenu = false
                                    newFolderNameInput = ""
                                    showCreateFolderDialog = true
                                },
                                modifier = Modifier.testTag("explorer_menu_new_folder")
                            )
                        }
                    }

                    // 3-dot Overflow Menu: New Folder, Refresh, View & Sort, Show Hidden Files
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("explorer_overflow_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More options"
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("New Folder", fontWeight = FontWeight.Medium) },
                                leadingIcon = {
                                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = Color(0xFFF59E0B))
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    newFolderNameInput = ""
                                    showCreateFolderDialog = true
                                },
                                modifier = Modifier.testTag("explorer_overflow_new_folder")
                            )
                            DropdownMenuItem(
                                text = { Text("Refresh", fontWeight = FontWeight.Medium) },
                                leadingIcon = {
                                    Icon(Icons.Default.Refresh, contentDescription = null)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    refreshTrigger++
                                },
                                modifier = Modifier.testTag("explorer_overflow_refresh")
                            )
                            DropdownMenuItem(
                                text = { Text("View & Sort", fontWeight = FontWeight.Medium) },
                                leadingIcon = {
                                    Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showViewAndSortSheet = true
                                },
                                modifier = Modifier.testTag("explorer_overflow_view_sort")
                            )
                            DropdownMenuItem(
                                text = { Text("Show Hidden Files", fontWeight = FontWeight.Medium) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (showHiddenFiles) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = null,
                                        tint = if (showHiddenFiles) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingIcon = {
                                    if (showHiddenFiles) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Enabled",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    val next = !showHiddenFiles
                                    showHiddenFiles = next
                                    explorerPrefs.setShowHiddenFiles(next)
                                },
                                modifier = Modifier.testTag("explorer_overflow_show_hidden")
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
            if (isMultiSelectMode && validSelectedPaths.isNotEmpty()) {
                ProMultiSelectActionBar(
                    selectedCount = validSelectedPaths.size,
                    canRename = validSelectedPaths.size == 1,
                    testTag = "explorer_batch_action_bar",
                    onCopy = { batchFolderPickerMode = FolderPickerActionMode.COPY },
                    onCut = { batchFolderPickerMode = FolderPickerActionMode.MOVE },
                    onDelete = { showBatchDeleteDialog = true },
                    onRename = {
                        val singlePath = validSelectedPaths.singleOrNull()
                        val target = entries.firstOrNull { it.path == singlePath }
                        if (target != null) {
                            renameEntry = target
                        }
                    },
                    onMore = { showSelectionMoreSheet = true }
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Breadcrumb bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = breadcrumbText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                entries.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp)
                            .testTag("explorer_empty_folder_state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        ThreeDIconOrb(
                            icon = Icons.Default.FolderOpen,
                            accentColor = Color(0xFFF59E0B),
                            orbSize = 76.dp,
                            iconSize = 38.dp,
                            cornerRadius = 24.dp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "This Folder is Empty",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                viewConfig.viewMode == ExplorerViewMode.GRID -> {
                    val minGridCellSize = when (viewConfig.iconSize) {
                        ExplorerIconSize.BIGGER -> 172.dp
                        ExplorerIconSize.MEDIUM -> 148.dp
                        ExplorerIconSize.SMALLER -> 114.dp
                    }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = minGridCellSize),
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                            .galleryDragSelect(
                                gridState = gridState,
                                keysDependency = entries,
                                onSelectKey = { hitPath -> selectEntryForDrag(hitPath) }
                            )
                            .testTag("explorer_entries_grid"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = entries,
                            key = { it.path },
                            contentType = { if (it.isDirectory) "dir_grid" else "file_grid" }
                        ) { entry ->
                            val isSelected = entry.path in validSelectedPaths
                            val normalized = ExplorerPreferences.normalizePath(entry.path)
                            ExplorerEntryGridCard(
                                entry = entry,
                                isSelected = isSelected,
                                isFavorite = normalized in favoritePaths,
                                isPinnedToTop = normalized in pinnedTopPaths,
                                iconSizeOption = viewConfig.iconSize,
                                onCardClick = {
                                    if (isMultiSelectMode) {
                                        toggleEntrySelection(entry.path)
                                    } else {
                                        openEntrySmart(entry)
                                    }
                                },
                                onToggleSelect = {
                                    toggleEntrySelection(entry.path)
                                },
                                onMoreClick = {
                                    activeMoreEntry = entry
                                }
                            )
                        }
                    }
                }

                else -> {
                    val isCompact = viewConfig.viewMode == ExplorerViewMode.COMPACT
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize()
                            .testTag("explorer_entries_list"),
                        contentPadding = PaddingValues(
                            horizontal = if (isCompact) 14.dp else 20.dp,
                            vertical = if (isCompact) 8.dp else 14.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
                    ) {
                        items(
                            items = entries,
                            key = { it.path },
                            contentType = { if (it.isDirectory) "dir_list" else "file_list" }
                        ) { entry ->
                            val normalized = ExplorerPreferences.normalizePath(entry.path)
                            val isEntryPinned = entry.isDirectory && pinnedFolderPaths.any {
                                QuickMovePreferences.normalizePath(it) == normalized
                            }
                            ExplorerEntryRow(
                                entry = entry,
                                isCompact = isCompact,
                                iconSizeOption = viewConfig.iconSize,
                                isPinnedFolder = isEntryPinned,
                                isFavorite = normalized in favoritePaths,
                                isPinnedToTop = normalized in pinnedTopPaths,
                                isSelected = entry.path in validSelectedPaths,
                                isMultiSelectMode = isMultiSelectMode,
                                onTogglePinFolder = if (entry.isDirectory && !isMultiSelectMode) {
                                    {
                                        val nowPinned = resolvedQuickMovePrefs.togglePinFolder(entry.path)
                                        pinnedFolderPaths = resolvedQuickMovePrefs.getPinnedFolders()
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(
                                                if (nowPinned) {
                                                    "Pinned \"${entry.name}\" to Quick Destinations"
                                                } else {
                                                    "Removed \"${entry.name}\" from Quick Destinations"
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    null
                                },
                                onPrimaryClick = {
                                    if (isMultiSelectMode) {
                                        toggleEntrySelection(entry.path)
                                    } else {
                                        openEntrySmart(entry)
                                    }
                                },
                                onLongClick = {
                                    toggleEntrySelection(entry.path)
                                },
                                onMoreClick = {
                                    activeMoreEntry = entry
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Visual media full-screen preview
    val activePreviewPath = previewVisualFilePath
    if (activePreviewPath != null && visualMediaFilesInFolder.isNotEmpty()) {
        val idx = visualMediaFilesInFolder.indexOfFirst { it.path == activePreviewPath }
            .takeIf { it >= 0 } ?: 0
        MediaPreviewDialog(
            files = visualMediaFilesInFolder,
            currentIndex = idx,
            selectedFileIds = emptySet(),
            accentColor = MaterialTheme.colorScheme.primary,
            onIndexChange = { nextIdx ->
                visualMediaFilesInFolder.getOrNull(nextIdx)?.let { previewVisualFilePath = it.path }
            },
            onToggleSelectFile = {},
            onOpenExternally = { file ->
                if (FileOperationsRepository.isVideoFile(file.name) && onOpenVideoPlayer != null) {
                    previewVisualFilePath = null
                    onOpenVideoPlayer(file.path)
                } else {
                    FileActionHelper.openFile(context, file.path)
                }
            },
            onShareFile = { file ->
                FileActionHelper.shareFile(context, file.path)
            },
            onRequestDeleteFile = { file ->
                previewVisualFilePath = null
                entries.firstOrNull { it.path == file.path }?.let { deleteEntry = it }
            },
            onDismiss = { previewVisualFilePath = null }
        )
    }

    // More (⋮) Dialog
    activeMoreEntry?.let { entry ->
        FileMoreActionsDialog(
            fileName = entry.name,
            isDirectory = entry.isDirectory,
            onEditTextClick = if (!entry.isDirectory && FileOperationsRepository.isEditableTextFile(entry.name)) {
                { onOpenTextEditor(entry.path) }
            } else {
                null
            },
            onOpenAsClick = if (!entry.isDirectory) {
                { openAsEntry = entry }
            } else {
                null
            },
            onCopyToClick = {
                folderPickerState = FolderPickerActionMode.COPY to entry
            },
            onMoveToClick = {
                folderPickerState = FolderPickerActionMode.MOVE to entry
            },
            onRenameClick = {
                renameEntry = entry
            },
            onCompressToZipClick = {
                compressEntry = entry
            },
            onExtractZipClick = if (!entry.isDirectory && entry.name.lowercase(Locale.ROOT).endsWith(".zip")) {
                { folderPickerState = FolderPickerActionMode.EXTRACT to entry }
            } else {
                null
            },
            onEncryptClick = if (!entry.isDirectory && !FileEncryptionManager.isEncryptedFile(entry.name)) {
                { encryptTargetEntries = listOf(entry) }
            } else {
                null
            },
            onDecryptClick = if (!entry.isDirectory && FileEncryptionManager.isEncryptedFile(entry.name)) {
                { decryptTargetEntries = listOf(entry) }
            } else {
                null
            },
            onPropertiesClick = {
                coroutineScope.launch {
                    activeProperties = fileOpsRepository.getFileProperties(entry.path)
                }
            },
            onShareClick = if (!entry.isDirectory) {
                {
                    val res = FileActionHelper.shareFile(context, entry.path)
                    if (!res.isSuccess && res.errorMessage != null) {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(res.errorMessage)
                        }
                    }
                }
            } else {
                null
            },
            onMoveToTrashClick = {
                deleteEntry = entry
            },
            onDeletePermanentlyClick = {
                deleteEntry = entry
            },
            onDismiss = { activeMoreEntry = null }
        )
    }

    openAsEntry?.let { entry ->
        OpenAsMimeDialog(
            fileName = entry.name,
            onSelectCategory = { mimeCat ->
                val res = FileActionHelper.openFileAs(context, entry.path, mimeCat.mimeType)
                if (!res.isSuccess && res.errorMessage != null) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(res.errorMessage)
                    }
                }
            },
            onDismiss = { openAsEntry = null }
        )
    }

    renameEntry?.let { entry ->
        RenameFileDialog(
            currentName = entry.name,
            onConfirmRename = { newName ->
                coroutineScope.launch {
                    val res = fileOpsRepository.renameFile(context, entry.path, newName)
                    if (res.isSuccess) {
                        refreshTrigger++
                        onStorageMutated()
                    }
                    snackbarHostState.showSnackbar(res.message)
                }
            },
            onDismiss = { renameEntry = null }
        )
    }

    compressEntry?.let { entry ->
        val defaultZip = File(entry.name).nameWithoutExtension.ifBlank { "Archive" } + ".zip"
        CompressZipDialog(
            defaultZipName = defaultZip,
            itemCount = 1,
            onConfirmCompress = { zipName ->
                coroutineScope.launch {
                    val res = fileOpsRepository.compressToZip(
                        context = context,
                        sourcePaths = listOf(entry.path),
                        targetDirPath = currentDirPath,
                        zipFileName = zipName
                    )
                    if (res.isSuccess) {
                        refreshTrigger++
                        onStorageMutated()
                    }
                    snackbarHostState.showSnackbar(res.message)
                }
            },
            onDismiss = { compressEntry = null }
        )
    }

    folderPickerState?.let { (mode, entry) ->
        FolderPickerDialog(
            mode = mode,
            itemCount = 1,
            initialDirectoryPath = currentDirPath,
            quickMovePreferences = resolvedQuickMovePrefs,
            onConfirmDestination = { destFolder ->
                folderPickerState = null
                pinnedFolderPaths = resolvedQuickMovePrefs.getPinnedFolders()
                if (mode == FolderPickerActionMode.EXTRACT) {
                    startZipExtraction(entry.path, entry.name, destFolder)
                } else {
                    coroutineScope.launch {
                        val res = when (mode) {
                            FolderPickerActionMode.COPY ->
                                fileOpsRepository.copyFilesToDirectory(context, listOf(entry.path), destFolder)
                            FolderPickerActionMode.MOVE ->
                                fileOpsRepository.moveFilesToDirectory(context, listOf(entry.path), destFolder)
                            FolderPickerActionMode.EXTRACT -> error("Handled above")
                        }
                        if (res.isSuccess) {
                            refreshTrigger++
                            onStorageMutated()
                        }
                        snackbarHostState.showSnackbar(res.message)
                    }
                }
            },
            onDismiss = {
                pinnedFolderPaths = resolvedQuickMovePrefs.getPinnedFolders()
                folderPickerState = null
            }
        )
    }

    zipActionEntry?.let { entry ->
        ZipExtractDialog(
            archiveName = entry.name,
            formattedSize = FileScannerRepository.formatFileSize(entry.sizeBytes),
            onExtractHere = {
                val parentDir = File(entry.path).parentFile?.absolutePath ?: currentDirPath
                startZipExtraction(entry.path, entry.name, parentDir)
            },
            onExtractToFolder = {
                folderPickerState = FolderPickerActionMode.EXTRACT to entry
            },
            onOpenExternally = {
                val res = FileActionHelper.openFile(context, entry.path)
                if (!res.isSuccess && res.errorMessage != null) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(res.errorMessage)
                    }
                }
            },
            onDismiss = { zipActionEntry = null }
        )
    }

    extractingZipName?.let { activeZip ->
        ZipExtractingProgressDialog(
            archiveName = activeZip,
            extractedCount = extractingCount,
            currentEntryName = extractingCurrentEntry
        )
    }

    deleteEntry?.let { entry ->
        SafeDeleteConfirmDialog(
            title = "Remove \"${entry.name}\"?",
            subtitle = "You can move this item to the Recycle Bin for 30 days or delete it forever.",
            itemSummary = entry.path,
            onMoveToTrash = {
                coroutineScope.launch {
                    if (entry.isDirectory) {
                        val deleted = withContext(Dispatchers.IO) { File(entry.path).deleteRecursively() }
                        if (deleted) {
                            refreshTrigger++
                            onStorageMutated()
                            snackbarHostState.showSnackbar("Removed folder \"${entry.name}\".")
                        }
                    } else {
                        val res = trashRepository.moveFilesToTrash(context, listOf(entry.path))
                        if (res.isSuccess) {
                            refreshTrigger++
                            onStorageMutated()
                        }
                        snackbarHostState.showSnackbar(res.message)
                    }
                }
            },
            onDeletePermanently = {
                coroutineScope.launch {
                    val deleted = withContext(Dispatchers.IO) {
                        val f = File(entry.path)
                        if (f.isDirectory) f.deleteRecursively() else f.delete()
                    }
                    if (deleted) {
                        refreshTrigger++
                        onStorageMutated()
                        snackbarHostState.showSnackbar("Deleted \"${entry.name}\".")
                    } else {
                        snackbarHostState.showSnackbar("Could not delete \"${entry.name}\".")
                    }
                }
            },
            onDismiss = { deleteEntry = null }
        )
    }

    activeProperties?.let { props ->
        FilePropertiesDialog(
            properties = props,
            onDismiss = { activeProperties = null }
        )
    }

    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = {
                Text(
                    text = "New Folder",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                OutlinedTextField(
                    value = newFolderNameInput,
                    onValueChange = { newFolderNameInput = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explorer_new_folder_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = newFolderNameInput
                        showCreateFolderDialog = false
                        coroutineScope.launch {
                            val res = fileOpsRepository.createFolder(currentDirPath, name)
                            if (res.isSuccess) {
                                refreshTrigger++
                            }
                            snackbarHostState.showSnackbar(res.message)
                        }
                    },
                    modifier = Modifier.testTag("explorer_confirm_new_folder_button")
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCreateFileDialog) {
        CreateNewFileDialog(
            onConfirmCreateFile = { fileName, initialContent ->
                showCreateFileDialog = false
                coroutineScope.launch {
                    val createdFile = fileOpsRepository.createFile(
                        context = context,
                        parentDirPath = currentDirPath,
                        fileName = fileName,
                        initialContent = initialContent
                    )
                    if (createdFile != null) {
                        refreshTrigger++
                        onStorageMutated()
                        snackbarHostState.showSnackbar("Created \"${createdFile.name}\"")
                    } else {
                        snackbarHostState.showSnackbar("Could not create file \"$fileName\"")
                    }
                }
            },
            onDismiss = { showCreateFileDialog = false }
        )
    }

    batchFolderPickerMode?.let { mode ->
        val selectedPathsList = validSelectedPaths.toList()
        FolderPickerDialog(
            mode = mode,
            itemCount = selectedPathsList.size,
            initialDirectoryPath = currentDirPath,
            quickMovePreferences = resolvedQuickMovePrefs,
            onConfirmDestination = { destFolder ->
                batchFolderPickerMode = null
                pinnedFolderPaths = resolvedQuickMovePrefs.getPinnedFolders()
                if (mode == FolderPickerActionMode.EXTRACT) {
                    val firstPath = selectedPathsList.first()
                    startZipExtraction(
                        zipPath = firstPath,
                        zipName = File(firstPath).name,
                        destDir = destFolder,
                        clearSelection = true
                    )
                } else {
                    coroutineScope.launch {
                        val res = when (mode) {
                            FolderPickerActionMode.COPY ->
                                fileOpsRepository.copyFilesToDirectory(context, selectedPathsList, destFolder)
                            FolderPickerActionMode.MOVE ->
                                fileOpsRepository.moveFilesToDirectory(context, selectedPathsList, destFolder)
                            FolderPickerActionMode.EXTRACT -> error("Handled above")
                        }
                        if (res.isSuccess) {
                            selectedEntryPaths = emptySet()
                            isMultiSelectMode = false
                            refreshTrigger++
                            onStorageMutated()
                        }
                        snackbarHostState.showSnackbar(res.message)
                    }
                }
            },
            onDismiss = {
                pinnedFolderPaths = resolvedQuickMovePrefs.getPinnedFolders()
                batchFolderPickerMode = null
            }
        )
    }

    if (showBatchCompressDialog && validSelectedPaths.isNotEmpty()) {
        val selectedPathsList = validSelectedPaths.toList()
        CompressZipDialog(
            defaultZipName = "${File(currentDirPath).name.ifBlank { "Archive" }}_Selected.zip",
            itemCount = selectedPathsList.size,
            onConfirmCompress = { zipName ->
                showBatchCompressDialog = false
                coroutineScope.launch {
                    val res = fileOpsRepository.compressToZip(
                        context = context,
                        sourcePaths = selectedPathsList,
                        targetDirPath = currentDirPath,
                        zipFileName = zipName
                    )
                    if (res.isSuccess) {
                        selectedEntryPaths = emptySet()
                        isMultiSelectMode = false
                        refreshTrigger++
                        onStorageMutated()
                    }
                    snackbarHostState.showSnackbar(res.message)
                }
            },
            onDismiss = { showBatchCompressDialog = false }
        )
    }

    if (showBatchDeleteDialog && validSelectedPaths.isNotEmpty()) {
        val selectedPathsList = validSelectedPaths.toList()
        SafeDeleteConfirmDialog(
            title = "Remove ${selectedPathsList.size} Selected Items?",
            subtitle = "Move files to Recycle Bin for 30 days or delete them forever.",
            itemSummary = "${selectedPathsList.size} items in ${File(currentDirPath).name}",
            onMoveToTrash = {
                showBatchDeleteDialog = false
                coroutineScope.launch {
                    val filesOnly = selectedPathsList.filter { File(it).isFile }
                    val dirsOnly = selectedPathsList.filter { File(it).isDirectory }
                    var handled = 0
                    if (filesOnly.isNotEmpty()) {
                        val res = trashRepository.moveFilesToTrash(context, filesOnly)
                        if (res.isSuccess) handled += filesOnly.size
                    }
                    if (dirsOnly.isNotEmpty()) {
                        withContext(Dispatchers.IO) {
                            dirsOnly.forEach { if (File(it).deleteRecursively()) handled++ }
                        }
                    }
                    selectedEntryPaths = emptySet()
                    isMultiSelectMode = false
                    refreshTrigger++
                    onStorageMutated()
                    snackbarHostState.showSnackbar("Removed $handled items.")
                }
            },
            onDeletePermanently = {
                showBatchDeleteDialog = false
                coroutineScope.launch {
                    val deletedCount = withContext(Dispatchers.IO) {
                        selectedPathsList.count { path ->
                            val f = File(path)
                            if (f.isDirectory) f.deleteRecursively() else f.delete()
                        }
                    }
                    selectedEntryPaths = emptySet()
                    isMultiSelectMode = false
                    refreshTrigger++
                    onStorageMutated()
                    snackbarHostState.showSnackbar("Deleted $deletedCount items.")
                }
            },
            onDismiss = { showBatchDeleteDialog = false }
        )
    }

    if (showViewAndSortSheet) {
        ViewAndSortBottomSheet(
            config = viewConfig,
            showHiddenFiles = showHiddenFiles,
            onConfigChange = { nextConfig ->
                viewConfig = nextConfig
                explorerPrefs.saveViewConfig(currentDirPath, nextConfig)
            },
            onShowHiddenFilesChange = { nextShow ->
                showHiddenFiles = nextShow
                explorerPrefs.setShowHiddenFiles(nextShow)
            },
            onDismiss = { showViewAndSortSheet = false }
        )
    }

    if (showSelectionMoreSheet && validSelectedPaths.isNotEmpty()) {
        val selectedList = entries.filter { it.path in validSelectedPaths }
        val normalizedList = selectedList.map { ExplorerPreferences.normalizePath(it.path) }
        val allFavorited = normalizedList.isNotEmpty() && normalizedList.all { it in favoritePaths }
        val allPinnedTop = normalizedList.isNotEmpty() && normalizedList.all { it in pinnedTopPaths }
        val allHidden = selectedList.isNotEmpty() && selectedList.all {
            it.name.startsWith(".") || ExplorerPreferences.normalizePath(it.path) in hiddenListPaths
        }
        val onlyFiles = selectedList.filter { !it.isDirectory }.map { it.path }

        SelectionMoreActionsBottomSheet(
            selectedCount = selectedList.size,
            allFavorited = allFavorited,
            allPinnedToTop = allPinnedTop,
            allHidden = allHidden,
            onCompressZip = { showBatchCompressDialog = true },
            onMoveTo = { batchFolderPickerMode = FolderPickerActionMode.MOVE },
            onCopyTo = { batchFolderPickerMode = FolderPickerActionMode.COPY },
            onShare = if (onlyFiles.isNotEmpty()) {
                {
                    val res = if (onlyFiles.size == 1) {
                        FileActionHelper.shareFile(context, onlyFiles.first())
                    } else {
                        FileActionHelper.shareMultipleFiles(context, onlyFiles)
                    }
                    if (!res.isSuccess && res.errorMessage != null) {
                        coroutineScope.launch { snackbarHostState.showSnackbar(res.errorMessage) }
                    }
                }
            } else null,
            onToggleFavorite = {
                if (allFavorited) {
                    normalizedList.forEach { explorerPrefs.removeFavorite(it) }
                } else {
                    explorerPrefs.addFavorites(normalizedList)
                }
                favoritePaths = explorerPrefs.getFavorites()
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (allFavorited) "Removed from Favorites" else "Added to Favorites"
                    )
                }
            },
            onTogglePinToTop = {
                if (allPinnedTop) {
                    normalizedList.forEach { explorerPrefs.removePinToTop(it) }
                } else {
                    explorerPrefs.addPinsToTop(normalizedList)
                }
                pinnedTopPaths = explorerPrefs.getPinnedTopItems()
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (allPinnedTop) "Unpinned from top" else "Pinned to top"
                    )
                }
            },
            onToggleHide = {
                coroutineScope.launch {
                    var changedCount = 0
                    withContext(Dispatchers.IO) {
                        selectedList.forEach { entry ->
                            val file = File(entry.path)
                            val norm = ExplorerPreferences.normalizePath(entry.path)
                            if (allHidden) {
                                if (entry.name.startsWith(".")) {
                                    val newName = entry.name.removePrefix(".").ifBlank { entry.name }
                                    val target = File(file.parentFile, newName)
                                    if (!target.exists() && file.renameTo(target)) {
                                        changedCount++
                                    } else {
                                        explorerPrefs.removeHiddenPath(norm)
                                        changedCount++
                                    }
                                } else {
                                    explorerPrefs.removeHiddenPath(norm)
                                    changedCount++
                                }
                            } else {
                                val target = File(file.parentFile, ".${entry.name.removePrefix(".")}")
                                if (!entry.name.startsWith(".") && !target.exists() && file.renameTo(target)) {
                                    changedCount++
                                } else {
                                    explorerPrefs.addHiddenPath(norm)
                                    changedCount++
                                }
                            }
                        }
                    }
                    hiddenListPaths = explorerPrefs.getHiddenPaths()
                    selectedEntryPaths = emptySet()
                    isMultiSelectMode = false
                    refreshTrigger++
                    onStorageMutated()
                    snackbarHostState.showSnackbar(
                        if (allHidden) "Unhid $changedCount item(s)" else "Hid $changedCount item(s)"
                    )
                }
            },
            onEncrypt = selectedList.filter { !it.isDirectory && !FileEncryptionManager.isEncryptedFile(it.name) }
                .takeIf { it.isNotEmpty() }
                ?.let { encryptable -> { encryptTargetEntries = encryptable } },
            onDecrypt = selectedList.filter { !it.isDirectory && FileEncryptionManager.isEncryptedFile(it.name) }
                .takeIf { it.isNotEmpty() }
                ?.let { decryptable -> { decryptTargetEntries = decryptable } },
            onProperties = if (selectedList.size == 1) {
                {
                    coroutineScope.launch {
                        activeProperties = fileOpsRepository.getFileProperties(selectedList.first().path)
                    }
                }
            } else null,
            onDismiss = { showSelectionMoreSheet = false }
        )
    }

    encryptTargetEntries?.let { targets ->
        val display = if (targets.size == 1) targets.first().name else "${targets.size} selected files"
        EncryptFileDialog(
            targetDisplayName = display,
            itemCount = targets.size,
            onConfirmEncrypt = { passwordChars, deleteOriginal ->
                encryptTargetEntries = null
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
                        selectedEntryPaths = emptySet()
                        isMultiSelectMode = false
                        refreshTrigger++
                        onStorageMutated()
                    }
                    snackbarHostState.showSnackbar(
                        if (targets.size == 1) lastMessage
                        else "Locked $successCount of ${targets.size} file(s)."
                    )
                }
            },
            onDismiss = { encryptTargetEntries = null }
        )
    }

    decryptTargetEntries?.let { targets ->
        val display = if (targets.size == 1) targets.first().name else "${targets.size} encrypted files"
        DecryptFileDialog(
            targetDisplayName = display,
            itemCount = targets.size,
            onConfirmDecrypt = { passwordChars, deleteEncrypted ->
                decryptTargetEntries = null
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
                        selectedEntryPaths = emptySet()
                        isMultiSelectMode = false
                        refreshTrigger++
                        onStorageMutated()
                    }
                    snackbarHostState.showSnackbar(
                        if (targets.size == 1) lastMessage
                        else if (successCount == 0) lastMessage
                        else "Unlocked $successCount of ${targets.size} file(s)."
                    )
                }
            },
            onDismiss = { decryptTargetEntries = null }
        )
    }

    activeCryptoFileName?.let { activeName ->
        CryptoProgressDialog(
            isEncrypting = activeCryptoIsEncrypt,
            fileName = activeName,
            progress = activeCryptoProgress
        )
    }
}

@Composable
private fun ExplorerEntryRow(
    entry: StorageDirectoryEntry,
    isCompact: Boolean = false,
    iconSizeOption: ExplorerIconSize = ExplorerIconSize.MEDIUM,
    isPinnedFolder: Boolean = false,
    isFavorite: Boolean = false,
    isPinnedToTop: Boolean = false,
    isSelected: Boolean = false,
    isMultiSelectMode: Boolean = false,
    onTogglePinFolder: (() -> Unit)? = null,
    onPrimaryClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onMoreClick: () -> Unit
) {
    val accentColor = if (entry.isDirectory) {
        Color(0xFFF59E0B)
    } else {
        getCategoryUiModelById(entry.scannedFile?.categoryId ?: "documents").accentColor
    }
    val visualSize = when {
        isCompact && iconSizeOption == ExplorerIconSize.BIGGER -> 40.dp
        isCompact && iconSizeOption == ExplorerIconSize.MEDIUM -> 34.dp
        isCompact && iconSizeOption == ExplorerIconSize.SMALLER -> 28.dp
        iconSizeOption == ExplorerIconSize.BIGGER -> 56.dp
        iconSizeOption == ExplorerIconSize.MEDIUM -> 48.dp
        else -> 40.dp
    }
    val cornerRadius = if (isCompact) 10.dp else 14.dp

    ThreeDElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("explorer_entry_${entry.name}"),
        shape = RoundedCornerShape(if (isCompact) 14.dp else 18.dp),
        accentTint = accentColor,
        selectedBorderColor = if (isSelected) accentColor else null,
        elevation = if (isSelected) 10.dp else if (isCompact) 3.dp else 6.dp,
        onClick = onPrimaryClick,
        onLongClick = onLongClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (isCompact) 10.dp else 14.dp,
                    vertical = if (isCompact) 6.dp else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isMultiSelectMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (isSelected) "Selected" else "Not selected",
                    tint = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(if (isCompact) 18.dp else 22.dp)
                )
                Spacer(modifier = Modifier.width(if (isCompact) 8.dp else 10.dp))
            }

            if (entry.isDirectory) {
                ThreeDIconOrb(
                    icon = Icons.Default.Folder,
                    accentColor = Color(0xFFF59E0B),
                    orbSize = visualSize,
                    iconSize = visualSize * 0.52f,
                    cornerRadius = cornerRadius
                )
            } else if (FileEncryptionManager.isEncryptedFile(entry.name)) {
                ThreeDIconOrb(
                    icon = Icons.Default.Lock,
                    accentColor = Color(0xFF3B82F6),
                    orbSize = visualSize,
                    iconSize = visualSize * 0.48f,
                    cornerRadius = cornerRadius,
                    contentDescription = "Encrypted file"
                )
            } else {
                val sf = entry.scannedFile
                val catMeta = getCategoryUiModelById(sf?.categoryId ?: "documents")
                if (sf != null) {
                    FileThumbnailView(
                        file = sf,
                        fallbackIcon = catMeta.icon,
                        accentColor = catMeta.accentColor,
                        contentScale = ContentScale.Crop,
                        iconSize = visualSize * 0.46f,
                        targetSizePx = 200,
                        modifier = Modifier
                            .size(visualSize)
                            .clip(RoundedCornerShape(cornerRadius))
                    )
                } else {
                    ThreeDIconOrb(
                        icon = Icons.Default.Description,
                        accentColor = accentColor,
                        orbSize = visualSize,
                        iconSize = visualSize * 0.5f,
                        cornerRadius = cornerRadius
                    )
                }
            }

            Spacer(modifier = Modifier.width(if (isCompact) 10.dp else 14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isPinnedToTop) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned to top",
                            tint = Color(0xFF8B5CF6),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (isFavorite) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Favorite",
                            tint = Color(0xFFEC4899),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = entry.name,
                        style = if (isCompact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (!isCompact) {
                    Spacer(modifier = Modifier.height(3.dp))
                }
                val metaSubtitle = if (entry.isDirectory) {
                    "${entry.childItemCount} ${if (entry.childItemCount == 1) "item" else "items"} • ${FileScannerRepository.formatLastModifiedDate(entry.lastModified)}"
                } else {
                    "${FileScannerRepository.formatFileSize(entry.sizeBytes)} • ${FileScannerRepository.formatLastModifiedDate(entry.lastModified)}"
                }
                Text(
                    text = metaSubtitle,
                    style = if (isCompact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (entry.isDirectory && onTogglePinFolder != null && !isCompact) {
                IconButton(
                    onClick = onTogglePinFolder,
                    modifier = Modifier.testTag("explorer_pin_folder_${entry.name}")
                ) {
                    Icon(
                        imageVector = if (isPinnedFolder) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (isPinnedFolder) "Unpin ${entry.name}" else "Pin ${entry.name}",
                        tint = if (isPinnedFolder) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isMultiSelectMode) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.testTag("explorer_more_button_${entry.name}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options for ${entry.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(if (isCompact) 18.dp else 22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExplorerEntryGridCard(
    entry: StorageDirectoryEntry,
    isSelected: Boolean,
    isFavorite: Boolean = false,
    isPinnedToTop: Boolean = false,
    iconSizeOption: ExplorerIconSize = ExplorerIconSize.MEDIUM,
    onCardClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onMoreClick: () -> Unit
) {
    val accentColor = if (entry.isDirectory) {
        Color(0xFFF59E0B)
    } else {
        getCategoryUiModelById(entry.scannedFile?.categoryId ?: "documents").accentColor
    }
    val orbSize = when (iconSizeOption) {
        ExplorerIconSize.BIGGER -> 68.dp
        ExplorerIconSize.MEDIUM -> 58.dp
        ExplorerIconSize.SMALLER -> 44.dp
    }

    ThreeDElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("explorer_grid_entry_${entry.name}"),
        shape = RoundedCornerShape(18.dp),
        accentTint = accentColor,
        selectedBorderColor = if (isSelected) accentColor else null,
        elevation = if (isSelected) 12.dp else 6.dp,
        onClick = onCardClick
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.05f),
                contentAlignment = Alignment.Center
            ) {
                if (entry.isDirectory) {
                    ThreeDIconOrb(
                        icon = Icons.Default.Folder,
                        accentColor = Color(0xFFF59E0B),
                        orbSize = orbSize,
                        iconSize = orbSize * 0.5f,
                        cornerRadius = 16.dp
                    )
                } else if (FileEncryptionManager.isEncryptedFile(entry.name)) {
                    ThreeDIconOrb(
                        icon = Icons.Default.Lock,
                        accentColor = Color(0xFF3B82F6),
                        orbSize = orbSize,
                        iconSize = orbSize * 0.48f,
                        cornerRadius = 16.dp,
                        contentDescription = "Encrypted file"
                    )
                } else {
                    val sf = entry.scannedFile
                    val catMeta = getCategoryUiModelById(sf?.categoryId ?: "documents")
                    if (sf != null) {
                        FileThumbnailView(
                            file = sf,
                            fallbackIcon = catMeta.icon,
                            accentColor = catMeta.accentColor,
                            contentScale = ContentScale.Crop,
                            iconSize = orbSize * 0.55f,
                            targetSizePx = 320,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        ThreeDIconOrb(
                            icon = Icons.Default.Description,
                            accentColor = accentColor,
                            orbSize = orbSize,
                            iconSize = orbSize * 0.5f,
                            cornerRadius = 16.dp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) accentColor else Color.Black.copy(alpha = 0.42f))
                        .clickable(onClick = onToggleSelect),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "Deselect ${entry.name}" else "Select ${entry.name}",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (isPinnedToTop || isFavorite) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .padding(horizontal = 5.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isPinnedToTop) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = "Pinned to top",
                                tint = Color(0xFFC4B5FD),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        if (isFavorite) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "Favorite",
                                tint = Color(0xFFF472B6),
                                modifier = Modifier.size(12.dp)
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
                        text = entry.name,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (entry.isDirectory) "${entry.childItemCount} items" else FileScannerRepository.formatFileSize(entry.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options for ${entry.name}",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
