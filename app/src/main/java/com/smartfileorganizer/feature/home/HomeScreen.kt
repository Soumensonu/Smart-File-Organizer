package com.smartfileorganizer.feature.home

import android.os.Environment
import android.os.StatFs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.smartfileorganizer.core.ui.components.AppSettingsDialog
import com.smartfileorganizer.core.ui.components.HomeDrawerSheetContent
import com.smartfileorganizer.core.ui.components.SavedPathsDialog
import com.smartfileorganizer.core.ui.components.ThreeDElevatedCard
import com.smartfileorganizer.core.ui.components.ThreeDIconOrb
import com.smartfileorganizer.core.ui.components.ThreeDMetricPod
import com.smartfileorganizer.core.ui.components.ThreeDPrimaryButton
import com.smartfileorganizer.core.update.AppUpdateChecker
import com.smartfileorganizer.core.update.InstallLaunchResult
import com.smartfileorganizer.core.update.UpdateCheckResult
import com.smartfileorganizer.core.update.UpdateInfo
import com.smartfileorganizer.core.utils.FileActionHelper
import com.smartfileorganizer.data.fileops.FileOperationsRepository
import com.smartfileorganizer.data.organizer.MovedFileRecord
import com.smartfileorganizer.data.organizer.OrganizationResult
import com.smartfileorganizer.data.preferences.ExplorerPreferences
import com.smartfileorganizer.data.preferences.QuickMovePreferences
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import com.smartfileorganizer.feature.recent.filterRecentFiles
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * Data model representing device storage metrics queried via [StatFs].
 */
data class StorageStats(
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) {
            (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val usedPercentage: Int
        get() = (usedFraction * 100f).toInt()
}

/**
 * Data model representing each File Category displayed on the Home Dashboard.
 */
data class FileCategoryUiModel(
    val id: String,
    val name: String,
    val extensionsHint: String,
    val icon: ImageVector,
    val accentColor: Color,
    val fileCount: Int = 0
)

/**
 * Utility object for querying internal/external storage metrics using [StatFs].
 */
object StorageStatsProvider {

    fun getDeviceStorageStats(): StorageStats {
        return try {
            val path = Environment.getExternalStorageDirectory()
            val statFs = StatFs(path.absolutePath)
            val blockSize = statFs.blockSizeLong
            val totalBlocks = statFs.blockCountLong
            val availableBlocks = statFs.availableBlocksLong

            val totalBytes = totalBlocks * blockSize
            val freeBytes = availableBlocks * blockSize
            val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)

            StorageStats(
                totalBytes = totalBytes,
                usedBytes = usedBytes,
                freeBytes = freeBytes
            )
        } catch (e: Exception) {
            StorageStats(totalBytes = 0L, usedBytes = 0L, freeBytes = 0L)
        }
    }

    fun formatStorageSize(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0

        return if (bytes >= gb) {
            String.format(Locale.US, "%.2f GB", bytes / gb)
        } else {
            String.format(Locale.US, "%.1f MB", bytes / mb)
        }
    }
}

/**
 * Returns the 6 File Categories for the Home Dashboard grid, enriched with dynamic file counts.
 */
fun getInitialCategories(
    countsByCategory: Map<String, Int> = emptyMap()
): List<FileCategoryUiModel> = listOf(
    FileCategoryUiModel(
        id = FileScannerRepository.CATEGORY_IMAGES,
        name = "Images",
        extensionsHint = "JPG, PNG, WEBP, HEIC",
        icon = Icons.Default.Image,
        accentColor = Color(0xFF3B82F6),
        fileCount = countsByCategory[FileScannerRepository.CATEGORY_IMAGES] ?: 0
    ),
    FileCategoryUiModel(
        id = FileScannerRepository.CATEGORY_VIDEOS,
        name = "Videos",
        extensionsHint = "MP4, MKV, MOV, AVI",
        icon = Icons.Default.VideoFile,
        accentColor = Color(0xFFEF4444),
        fileCount = countsByCategory[FileScannerRepository.CATEGORY_VIDEOS] ?: 0
    ),
    FileCategoryUiModel(
        id = FileScannerRepository.CATEGORY_AUDIO,
        name = "Audio",
        extensionsHint = "MP3, WAV, FLAC, M4A",
        icon = Icons.Default.AudioFile,
        accentColor = Color(0xFF8B5CF6),
        fileCount = countsByCategory[FileScannerRepository.CATEGORY_AUDIO] ?: 0
    ),
    FileCategoryUiModel(
        id = FileScannerRepository.CATEGORY_DOCUMENTS,
        name = "Documents",
        extensionsHint = "PDF, DOCX, XLSX, TXT",
        icon = Icons.Default.Description,
        accentColor = Color(0xFF10B981),
        fileCount = countsByCategory[FileScannerRepository.CATEGORY_DOCUMENTS] ?: 0
    ),
    FileCategoryUiModel(
        id = FileScannerRepository.CATEGORY_APKS,
        name = "APKs",
        extensionsHint = "APK, APKS, XAPK",
        icon = Icons.Default.Android,
        accentColor = Color(0xFF22C55E),
        fileCount = countsByCategory[FileScannerRepository.CATEGORY_APKS] ?: 0
    ),
    FileCategoryUiModel(
        id = FileScannerRepository.CATEGORY_ARCHIVES,
        name = "Archives",
        extensionsHint = "ZIP, RAR, 7Z, TAR",
        icon = Icons.Default.FolderZip,
        accentColor = Color(0xFFF59E0B),
        fileCount = countsByCategory[FileScannerRepository.CATEGORY_ARCHIVES] ?: 0
    )
)

/**
 * Helper to look up a category's UI definition by its [categoryId].
 */
fun getCategoryUiModelById(categoryId: String, fileCount: Int = 0): FileCategoryUiModel {
    return getInitialCategories(mapOf(categoryId to fileCount))
        .firstOrNull { it.id == categoryId }
        ?: FileCategoryUiModel(
            id = categoryId,
            name = categoryId.replaceFirstChar { it.uppercase() },
            extensionsHint = "",
            icon = Icons.Default.Description,
            accentColor = Color(0xFF3B82F6),
            fileCount = fileCount
        )
}

/**
 * Main 3D Elevated Home Dashboard Screen for Smart File Organizer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onRefreshScan: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onInitialLoad: () -> Unit = {},
    onScanAndOrganizeClick: (() -> Unit)? = null,
    onFindDuplicatesClick: (() -> Unit)? = null,
    onBrowseStorageClick: (() -> Unit)? = null,
    onOpenExplorerAtPath: ((String) -> Unit)? = null,
    onLargeFilesCleanerClick: (() -> Unit)? = null,
    onWhatsAppCleanerClick: (() -> Unit)? = null,
    onRecycleBinClick: (() -> Unit)? = null,
    onRecentFilesClick: (() -> Unit)? = null,
    onOpenTextEditor: ((String) -> Unit)? = null,
    onOpenVideoPlayer: ((String) -> Unit)? = null,
    onOpenAudioPlayer: ((startPath: String, playlist: List<String>) -> Unit)? = null,
    onOpenPdfViewer: ((String) -> Unit)? = null,
    lastMovedRecords: List<MovedFileRecord> = emptyList(),
    isUndoingOrganization: Boolean = false,
    onUndoLastOrganization: (((OrganizationResult) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val explorerPrefs = remember(context) { ExplorerPreferences(context) }
    val quickMovePrefs = remember(context) { QuickMovePreferences(context) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var showHiddenFiles by remember { mutableStateOf(explorerPrefs.isShowHiddenFiles()) }
    var applyToAllFolders by remember { mutableStateOf(explorerPrefs.isApplyToAllFolders()) }
    var favoritePaths by remember { mutableStateOf(explorerPrefs.getFavorites().toList().sorted()) }
    var bookmarkPaths by remember { mutableStateOf(quickMovePrefs.getPinnedFolders()) }
    var showFavoritesDialog by remember { mutableStateOf(false) }
    var showBookmarksDialog by remember { mutableStateOf(false) }
    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    var hasCheckedForUpdates by rememberSaveable { mutableStateOf(false) }
    var isCheckingForUpdates by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var updateDownloadProgress by remember { mutableFloatStateOf(0f) }
    var updateStatusMessage by remember { mutableStateOf<String?>(null) }
    val currentVersionName = remember(context) {
        AppUpdateChecker.getCurrentAppVersionName(context)
    }

    LaunchedEffect(Unit) {
        onInitialLoad()
        if (!hasCheckedForUpdates) {
            hasCheckedForUpdates = true
            val currentVersion = AppUpdateChecker.getCurrentAppVersionName(context)
            val foundUpdate = AppUpdateChecker.checkForUpdate(currentVersion)
            if (foundUpdate != null) {
                availableUpdate = foundUpdate
            }
        }
    }

    LaunchedEffect(drawerState.isOpen) {
        if (drawerState.isOpen) {
            showHiddenFiles = explorerPrefs.isShowHiddenFiles()
            applyToAllFolders = explorerPrefs.isApplyToAllFolders()
            favoritePaths = explorerPrefs.getFavorites().toList().sorted()
            bookmarkPaths = quickMovePrefs.getPinnedFolders()
        }
    }

    val countsByCategory = remember(uiState.scannedFilesByCategory) {
        uiState.scannedFilesByCategory.mapValues { it.value.size }
    }
    val categories = remember(countsByCategory) {
        getInitialCategories(countsByCategory)
    }
    val allRecentFiles = remember(uiState.scannedFilesByCategory) {
        filterRecentFiles(uiState.scannedFilesByCategory.values.flatten())
    }
    val previewRecentFiles = remember(allRecentFiles) {
        allRecentFiles.take(5)
    }
    val displayBookmarkPaths = remember(bookmarkPaths) {
        resolveHomeBookmarkPaths(bookmarkPaths)
    }

    var showUndoConfirmationDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    fun openRecentFileSmart(file: ScannedFile) {
        when {
            FileOperationsRepository.isVideoFile(file.name) && onOpenVideoPlayer != null -> onOpenVideoPlayer(file.path)
            FileOperationsRepository.isAudioFile(file.name) && onOpenAudioPlayer != null -> {
                val playlist = allRecentFiles.filter { FileOperationsRepository.isAudioFile(it.name) }.map { it.path }
                onOpenAudioPlayer(file.path, playlist.ifEmpty { listOf(file.path) })
            }
            FileOperationsRepository.isPdfFile(file.name) && onOpenPdfViewer != null -> onOpenPdfViewer(file.path)
            FileOperationsRepository.isEditableTextFile(file.name) && onOpenTextEditor != null -> onOpenTextEditor(file.path)
            else -> {
                val res = FileActionHelper.openFile(context, file.path)
                if (!res.isSuccess && res.errorMessage != null) {
                    coroutineScope.launch { snackbarHostState.showSnackbar(res.errorMessage) }
                }
            }
        }
    }

    fun triggerManualUpdateCheck() {
        if (isCheckingForUpdates) return
        isCheckingForUpdates = true
        coroutineScope.launch {
            when (val result = AppUpdateChecker.checkForUpdateDetailed(currentVersionName)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    availableUpdate = result.info
                }
                is UpdateCheckResult.UpToDate -> {
                    snackbarHostState.showSnackbar(
                        message = "You're up to date (v${result.currentVersion})."
                    )
                }
                is UpdateCheckResult.Error -> {
                    snackbarHostState.showSnackbar(message = result.message)
                }
            }
            isCheckingForUpdates = false
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            HomeDrawerSheetContent(
                currentVersion = currentVersionName,
                favoritesCount = favoritePaths.size,
                bookmarksCount = bookmarkPaths.size,
                trashCount = uiState.trashedFiles.size,
                showHiddenFiles = showHiddenFiles,
                isCheckingForUpdates = isCheckingForUpdates,
                onHomeClick = {
                    coroutineScope.launch { drawerState.close() }
                },
                onInternalStorageClick = {
                    coroutineScope.launch { drawerState.close() }
                    onBrowseStorageClick?.invoke()
                },
                onFavoritesClick = {
                    favoritePaths = explorerPrefs.getFavorites().toList().sorted()
                    coroutineScope.launch { drawerState.close() }
                    showFavoritesDialog = true
                },
                onDuplicatesClick = {
                    coroutineScope.launch { drawerState.close() }
                    onFindDuplicatesClick?.invoke()
                },
                onRecycleBinClick = {
                    coroutineScope.launch { drawerState.close() }
                    onRecycleBinClick?.invoke()
                },
                onBookmarksClick = {
                    bookmarkPaths = quickMovePrefs.getPinnedFolders()
                    coroutineScope.launch { drawerState.close() }
                    showBookmarksDialog = true
                },
                onToggleShowHiddenFiles = { enabled ->
                    showHiddenFiles = enabled
                    explorerPrefs.setShowHiddenFiles(enabled)
                },
                onSettingsClick = {
                    coroutineScope.launch { drawerState.close() }
                    showSettingsDialog = true
                },
                onCheckForUpdatesClick = {
                    coroutineScope.launch { drawerState.close() }
                    triggerManualUpdateCheck()
                }
            )
        }
    ) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_dashboard_screen"),
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = { coroutineScope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("home_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Open navigation menu"
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "Smart File Organizer",
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Clean, fast, and organized storage",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.SansSerif,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onRefreshScan,
                            enabled = !uiState.isScanning && !isUndoingOrganization,
                            modifier = Modifier.testTag("refresh_storage_button")
                        ) {
                            if (uiState.isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh & Rescan Files"
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )

                AnimatedVisibility(visible = uiState.isScanning || isUndoingOrganization) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .testTag("scanning_progress_indicator"),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 6.dp,
                shadowElevation = 12.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ThreeDPrimaryButton(
                        onClick = {
                            if (onScanAndOrganizeClick != null) {
                                onScanAndOrganizeClick()
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = "Scanned ${uiState.totalScannedFiles} files (${FileScannerRepository.formatFileSize(uiState.totalScannedSizeBytes)})."
                                    )
                                }
                            }
                        },
                        enabled = !isUndoingOrganization,
                        primaryColor = Color(0xFF3B82F6),
                        secondaryColor = Color(0xFF4F46E5),
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("scan_and_organize_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesomeMotion,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Scan & Organize Files",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .testTag("categories_grid"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 3D Storage Overview Hero Card (Full width span)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    StorageOverviewCard(
                        storageStats = uiState.storageStats,
                        totalScannedFiles = uiState.totalScannedFiles,
                        totalScannedSizeBytes = uiState.totalScannedSizeBytes,
                        isScanning = uiState.isScanning
                    )
                }

                // Undo Last Organization Banner (Shown whenever lastMovedRecords is non-empty)
                if (lastMovedRecords.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        UndoLastOrganizationBanner(
                            movedCount = lastMovedRecords.size,
                            isUndoing = isUndoingOrganization,
                            onUndoClick = { showUndoConfirmationDialog = true }
                        )
                    }
                }

                // Section Header (Full width span)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 0.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "File Categories",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (uiState.isScanning) {
                                    "Scanning..."
                                } else {
                                    "${uiState.totalScannedFiles} files"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Compact 3-Column Grid (2 rows x 3 items)
                items(
                    items = categories,
                    key = { it.id },
                    contentType = { "category_card" }
                ) { category ->
                    FileCategoryCard(
                        category = category,
                        isScanning = uiState.isScanning,
                        onClick = { onCategoryClick(category.id) }
                    )
                }

                // Compact Horizontal Bookmarks Row
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HomeBookmarksRow(
                        bookmarkPaths = displayBookmarkPaths,
                        onOpenFolder = { path ->
                            if (onOpenExplorerAtPath != null) onOpenExplorerAtPath(path)
                            else onBrowseStorageClick?.invoke()
                        },
                        onAddBookmarkClick = {
                            bookmarkPaths = quickMovePrefs.getPinnedFolders()
                            showAddBookmarkDialog = true
                        },
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                // New / Recent Files Section (last 7 days, preview of 5 + View all)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HomeNewFilesSection(
                        recentFiles = previewRecentFiles,
                        totalRecentCount = allRecentFiles.size,
                        onFileClick = { file -> openRecentFileSmart(file) },
                        onViewAllClick = { onRecentFilesClick?.invoke() },
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                // Storage Tools Section (Full width span)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Storage Tools",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // 1. Browse Storage (Internal Storage Folder Explorer)
                        StorageToolActionCard(
                            title = "Browse Storage",
                            subtitle = "Explore folders, copy, move, rename, and manage ZIP files",
                            icon = Icons.Default.FolderOpen,
                            accentColor = Color(0xFFF59E0B),
                            testTag = "browse_storage_tool_card",
                            onClick = { onBrowseStorageClick?.invoke() }
                        )

                        // 2. Find Duplicate Files
                        FindDuplicatesActionCard(
                            onClick = {
                                onFindDuplicatesClick?.invoke()
                            }
                        )

                        // 3. Large Files & Junk (Large Files > 50 MB + Empty Folders)
                        StorageToolActionCard(
                            title = "Large Files & Junk",
                            subtitle = "Find files over 50 MB and remove empty folders",
                            icon = Icons.Default.CleaningServices,
                            accentColor = Color(0xFFEF4444),
                            testTag = "large_files_cleaner_card",
                            onClick = { onLargeFilesCleanerClick?.invoke() }
                        )

                        // 4. WhatsApp Cleaner
                        StorageToolActionCard(
                            title = "WhatsApp Cleaner",
                            subtitle = "Clean up sent and received WhatsApp photos, videos, and voice notes",
                            icon = Icons.Default.ChatBubble,
                            accentColor = Color(0xFF10B981),
                            testTag = "whatsapp_cleaner_card",
                            onClick = { onWhatsAppCleanerClick?.invoke() }
                        )

                        // 5. Recycle Bin (30-Day Trash with count badge)
                        StorageToolActionCard(
                            title = "Recycle Bin",
                            subtitle = "Restore deleted files within 30 days or empty the bin",
                            icon = Icons.Default.DeleteOutline,
                            accentColor = Color(0xFF8B5CF6),
                            badgeText = if (uiState.trashedFiles.isNotEmpty()) {
                                "${uiState.trashedFiles.size} items"
                            } else {
                                "Empty"
                            },
                            testTag = "recycle_bin_tool_card",
                            onClick = { onRecycleBinClick?.invoke() }
                        )

                        // 6. Manual Check for Updates row
                        CheckForUpdatesCard(
                            currentVersion = currentVersionName,
                            isChecking = isCheckingForUpdates,
                            onClick = { triggerManualUpdateCheck() }
                        )
                    }
                }
            }
        }
    }
    }

    if (showFavoritesDialog) {
        SavedPathsDialog(
            title = "Favorites",
            emptyMessage = "No favorite files or folders yet. Select any item in Explorer and tap More → Add to Favorites.",
            paths = favoritePaths,
            isBookmarkMode = false,
            onOpenPath = { path ->
                val f = File(path)
                if (f.isDirectory) {
                    if (onOpenExplorerAtPath != null) onOpenExplorerAtPath(path)
                    else onBrowseStorageClick?.invoke()
                } else {
                    val res = FileActionHelper.openFile(context, path)
                    if (!res.isSuccess && res.errorMessage != null) {
                        coroutineScope.launch { snackbarHostState.showSnackbar(res.errorMessage) }
                    }
                }
            },
            onRemovePath = { path ->
                explorerPrefs.removeFavorite(path)
                favoritePaths = explorerPrefs.getFavorites().toList().sorted()
            },
            onDismiss = { showFavoritesDialog = false }
        )
    }

    if (showBookmarksDialog) {
        SavedPathsDialog(
            title = "Bookmarks",
            emptyMessage = "No bookmarked folders yet. Tap the star icon inside any folder in Explorer to bookmark it.",
            paths = bookmarkPaths,
            isBookmarkMode = true,
            onOpenPath = { path ->
                if (onOpenExplorerAtPath != null) onOpenExplorerAtPath(path)
                else onBrowseStorageClick?.invoke()
            },
            onRemovePath = { path ->
                quickMovePrefs.unpinFolder(path)
                bookmarkPaths = quickMovePrefs.getPinnedFolders()
            },
            onDismiss = { showBookmarksDialog = false }
        )
    }

    if (showAddBookmarkDialog) {
        AddBookmarkQuickDialog(
            pinnedPaths = bookmarkPaths,
            onTogglePin = { path ->
                quickMovePrefs.togglePinFolder(path)
                bookmarkPaths = quickMovePrefs.getPinnedFolders()
            },
            onBrowseExplorer = {
                onBrowseStorageClick?.invoke()
            },
            onDismiss = { showAddBookmarkDialog = false }
        )
    }

    if (showSettingsDialog) {
        AppSettingsDialog(
            currentVersion = currentVersionName,
            showHiddenFiles = showHiddenFiles,
            applyToAllFolders = applyToAllFolders,
            onToggleShowHiddenFiles = { enabled ->
                showHiddenFiles = enabled
                explorerPrefs.setShowHiddenFiles(enabled)
            },
            onToggleApplyToAllFolders = { enabled ->
                applyToAllFolders = enabled
                explorerPrefs.setApplyToAllFolders(enabled)
            },
            onCheckForUpdates = { triggerManualUpdateCheck() },
            onDismiss = { showSettingsDialog = false }
        )
    }

    // Confirmation Dialog before reverting the last organization batch
    if (showUndoConfirmationDialog && lastMovedRecords.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showUndoConfirmationDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo Organization",
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Undo Organization?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Move these ${lastMovedRecords.size} files back to their original folders?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUndoConfirmationDialog = false
                        onUndoLastOrganization?.invoke { undoResult ->
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    message = "Restored ${undoResult.movedCount} files to their original folders."
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_undo_organize_button")
                ) {
                    Text("Undo")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showUndoConfirmationDialog = false },
                    modifier = Modifier.testTag("cancel_undo_organize_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // 3D Update Available Dialog (triggered automatically when GitHub Releases has a newer APK)
    availableUpdate?.let { update ->
        UpdateAvailableDialog(
            updateInfo = update,
            isDownloading = isDownloadingUpdate,
            downloadProgress = updateDownloadProgress,
            statusMessage = updateStatusMessage,
            onUpdateNow = {
                if (isDownloadingUpdate) return@UpdateAvailableDialog
                isDownloadingUpdate = true
                updateDownloadProgress = 0f
                updateStatusMessage = null
                coroutineScope.launch {
                    val apkFile = AppUpdateChecker.downloadApk(
                        context = context,
                        updateInfo = update,
                        onProgress = { progress ->
                            updateDownloadProgress = progress
                        }
                    )
                    isDownloadingUpdate = false
                    if (apkFile == null) {
                        updateStatusMessage = "Download failed. Check your connection and try again."
                    } else {
                        when (AppUpdateChecker.launchApkInstaller(context, apkFile)) {
                            InstallLaunchResult.LAUNCHED -> {
                                availableUpdate = null
                            }
                            InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION -> {
                                updateStatusMessage = "Allow app installs in Settings, then tap Update Now again."
                            }
                            InstallLaunchResult.FAILED -> {
                                updateStatusMessage = "Unable to open the installer. Please try again."
                            }
                        }
                    }
                }
            },
            onLater = {
                if (!isDownloadingUpdate) {
                    availableUpdate = null
                    updateStatusMessage = null
                }
            }
        )
    }
}

/**
 * Sleek 3D-themed dialog informing the user of a newer GitHub Release APK.
 */
@Composable
fun UpdateAvailableDialog(
    updateInfo: UpdateInfo,
    isDownloading: Boolean,
    downloadProgress: Float,
    statusMessage: String?,
    onUpdateNow: () -> Unit,
    onLater: () -> Unit
) {
    val accentEmerald = Color(0xFF10B981)
    Dialog(onDismissRequest = { if (!isDownloading) onLater() }) {
        ThreeDElevatedCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("update_available_dialog"),
            shape = RoundedCornerShape(26.dp),
            accentTint = accentEmerald,
            containerColor = MaterialTheme.colorScheme.surface,
            elevation = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ThreeDIconOrb(
                        icon = Icons.Default.SystemUpdate,
                        accentColor = accentEmerald,
                        orbSize = 52.dp,
                        iconSize = 26.dp,
                        cornerRadius = 16.dp,
                        contentDescription = "Update Available"
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Update Available (v${updateInfo.latestVersion})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "A newer version is ready to install",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Release notes recessed pod
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "What's new",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = updateInfo.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("update_release_notes_text")
                        )
                    }
                }

                if (isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Downloading update...",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${(downloadProgress * 100f).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentEmerald
                            )
                        }
                        LinearProgressIndicator(
                            progress = { downloadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .testTag("update_download_progress_bar"),
                            color = accentEmerald,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }

                if (statusMessage != null) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onLater,
                        enabled = !isDownloading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("update_later_button")
                    ) {
                        Text(
                            text = "Later",
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    ThreeDPrimaryButton(
                        onClick = onUpdateNow,
                        enabled = !isDownloading,
                        primaryColor = accentEmerald,
                        secondaryColor = Color(0xFF059669),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("update_now_button")
                    ) {
                        Text(
                            text = if (isDownloading) "Downloading..." else "Update Now",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable 3D Elevated Action Card for the Storage Tools section on HomeScreen.
 */
@Composable
fun StorageToolActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    testTag: String,
    badgeText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ThreeDElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(22.dp),
        accentTint = accentColor,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        elevation = 9.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                ThreeDIconOrb(
                    icon = icon,
                    accentColor = accentColor,
                    orbSize = 50.dp,
                    iconSize = 24.dp,
                    cornerRadius = 16.dp,
                    contentDescription = title
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (badgeText != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accentColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(
                        width = 1.dp,
                        color = accentColor.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Open $title",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * 3D Elevated row card on HomeScreen allowing users to manually check GitHub Releases for updates.
 */
@Composable
fun CheckForUpdatesCard(
    currentVersion: String,
    isChecking: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentBlue = Color(0xFF3B82F6)
    ThreeDElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("check_for_updates_card"),
        shape = RoundedCornerShape(22.dp),
        accentTint = accentBlue,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        elevation = 9.dp,
        onClick = if (isChecking) null else onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                ThreeDIconOrb(
                    icon = Icons.Default.SystemUpdate,
                    accentColor = accentBlue,
                    orbSize = 50.dp,
                    iconSize = 24.dp,
                    cornerRadius = 16.dp,
                    contentDescription = "Check for Updates"
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Check for Updates",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accentBlue.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "v${AppUpdateChecker.normalizeVersion(currentVersion)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentBlue,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isChecking) {
                            "Checking GitHub Releases..."
                        } else {
                            "See if a newer version is available to download"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentBlue.copy(alpha = 0.16f))
                    .border(
                        width = 1.dp,
                        color = accentBlue.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = accentBlue
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Check for Updates",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * 3D Elevated Banner card displayed on HomeScreen when [lastMovedRecords] is non-empty,
 * allowing the user to safely revert the most recent organization batch.
 */
@Composable
fun UndoLastOrganizationBanner(
    movedCount: Int,
    isUndoing: Boolean,
    onUndoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ThreeDElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("undo_last_organize_banner"),
        shape = RoundedCornerShape(20.dp),
        accentTint = Color(0xFF8B5CF6),
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        elevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                ThreeDIconOrb(
                    icon = Icons.AutoMirrored.Filled.Undo,
                    accentColor = Color(0xFF8B5CF6),
                    orbSize = 44.dp,
                    iconSize = 20.dp,
                    cornerRadius = 14.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Files Organized",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "$movedCount files moved to SmartOrganized",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            FilledTonalButton(
                onClick = onUndoClick,
                enabled = !isUndoing,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("undo_last_organize_button")
            ) {
                if (isUndoing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Undoing...")
                } else {
                    Text(
                        text = "Undo",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * 3D Elevated Action Card on the HomeScreen that navigates to the Duplicate File Finder screen.
 */
@Composable
fun FindDuplicatesActionCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tealAccent = Color(0xFF06B6D4)
    ThreeDElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("find_duplicate_files_card"),
        shape = RoundedCornerShape(22.dp),
        accentTint = tealAccent,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        elevation = 10.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                ThreeDIconOrb(
                    icon = Icons.Default.ContentCopy,
                    accentColor = tealAccent,
                    orbSize = 50.dp,
                    iconSize = 24.dp,
                    cornerRadius = 16.dp,
                    contentDescription = "Find Duplicate Files"
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = "Find Duplicate Files",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Find and remove duplicate copies to free up space",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tealAccent.copy(alpha = 0.2f))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Open Duplicate Finder",
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * 3D Elevated Hero Card displaying Total Storage, Used Storage, and Free Storage (in GB/MB)
 * queried via [StatFs].
 *
 * Includes the layout fix ensuring the top-right total capacity badge (e.g. "225.88 GB")
 * always renders on a single line without vertical wrapping.
 */
@Composable
fun StorageOverviewCard(
    storageStats: StorageStats,
    totalScannedFiles: Int = 0,
    totalScannedSizeBytes: Long = 0L,
    isScanning: Boolean = false,
    modifier: Modifier = Modifier
) {
    val heroAccent = Color(0xFF3B82F6)
    ThreeDElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("storage_overview_card"),
        shape = RoundedCornerShape(24.dp),
        accentTint = heroAccent,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        elevation = 14.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left title & subtitle row gets Modifier.weight(1f) so it never squeezes the right badge
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ThreeDIconOrb(
                        icon = Icons.Default.Storage,
                        accentColor = heroAccent,
                        orbSize = 42.dp,
                        iconSize = 21.dp,
                        cornerRadius = 13.dp,
                        contentDescription = "Device Storage"
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Device Storage",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = if (isScanning) {
                                "${storageStats.usedPercentage}% Used • Scanning..."
                            } else {
                                "${storageStats.usedPercentage}% Used • $totalScannedFiles files found"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.SansSerif,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.84f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Top-right 3D capacity pill badge — strictly single-line (no vertical wrapping)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF4F46E5).copy(alpha = 0.28f),
                                    heroAccent.copy(alpha = 0.28f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = StorageStatsProvider.formatStorageSize(storageStats.totalBytes),
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 3D Glowing Gradient Progress Track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.Black.copy(alpha = 0.26f))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(5.dp)
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(storageStats.usedFraction.coerceIn(0.03f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(5.dp))
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF4F46E5),
                                    Color(0xFF3B82F6),
                                    Color(0xFF06B6D4)
                                )
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 3 Recessed 3D Glass Metric Pods
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThreeDMetricPod(
                    label = "Total Storage",
                    value = StorageStatsProvider.formatStorageSize(storageStats.totalBytes),
                    modifier = Modifier.weight(1f),
                    valueColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                ThreeDMetricPod(
                    label = "Used Storage",
                    value = StorageStatsProvider.formatStorageSize(storageStats.usedBytes),
                    modifier = Modifier.weight(1f),
                    valueColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                ThreeDMetricPod(
                    label = "Free Storage",
                    value = StorageStatsProvider.formatStorageSize(storageStats.freeBytes),
                    modifier = Modifier.weight(1f),
                    valueColor = Color(0xFF34D399)
                )
            }
        }
    }
}

/**
 * Compact 3D Elevated Category Card in the 3-column grid showing a crisp icon orb,
 * compact file count pill badge, and concise category title.
 */
@Composable
fun FileCategoryCard(
    category: FileCategoryUiModel,
    isScanning: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ThreeDElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("category_card_${category.id}"),
        shape = RoundedCornerShape(18.dp),
        accentTint = category.accentColor,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        elevation = 7.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                ThreeDIconOrb(
                    icon = category.icon,
                    accentColor = category.accentColor,
                    orbSize = 40.dp,
                    iconSize = 20.dp,
                    cornerRadius = 13.dp,
                    contentDescription = category.name,
                    modifier = Modifier.align(Alignment.Center)
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = category.accentColor.copy(alpha = 0.16f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .border(
                            width = 1.dp,
                            color = category.accentColor.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(8.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(9.dp),
                                strokeWidth = 1.5.dp,
                                color = category.accentColor
                            )
                        } else {
                            Text(
                                text = "${category.fileCount}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Text(
                text = category.name,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
