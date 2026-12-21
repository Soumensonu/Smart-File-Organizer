package com.smartfileorganizer.feature.cleaner

import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderDelete
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smartfileorganizer.core.ui.components.SafeDeleteConfirmDialog
import com.smartfileorganizer.core.ui.components.ThreeDElevatedCard
import com.smartfileorganizer.core.ui.components.ThreeDIconOrb
import com.smartfileorganizer.core.ui.components.ThreeDMetricPod
import com.smartfileorganizer.core.ui.components.ThreeDPrimaryButton
import com.smartfileorganizer.core.utils.FileActionHelper
import com.smartfileorganizer.core.utils.FileThumbnailView
import com.smartfileorganizer.core.utils.MediaThumbnailLoader
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import com.smartfileorganizer.feature.category.MediaPreviewDialog
import com.smartfileorganizer.feature.home.getCategoryUiModelById
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 50 MB threshold for Large Files cleanup.
 */
const val LARGE_FILE_THRESHOLD_BYTES: Long = 50L * 1024L * 1024L

enum class CleanerTab(val label: String) {
    LARGE_FILES("Large Files (> 50 MB)"),
    EMPTY_FOLDERS("Empty Folders")
}

/**
 * Scans external storage on [Dispatchers.IO] to locate empty folders (skipping hidden folders,
 * `Android/data`, `Android/obb`, and `.SmartOrganizerTrash`).
 */
suspend fun scanEmptyFoldersOnDevice(
    customRoot: File? = null
): List<File> = withContext(Dispatchers.IO) {
    val rootDir = customRoot ?: runCatching {
        Environment.getExternalStorageDirectory()
    }.getOrNull() ?: return@withContext emptyList()

    if (!rootDir.exists() || !rootDir.canRead()) return@withContext emptyList()

    val rootPath = rootDir.absolutePath
    val restrictedAndroidPath = "$rootPath/Android"
    val emptyFolders = mutableListOf<File>()
    val queue = ArrayDeque<File>()
    queue.add(rootDir)

    while (queue.isNotEmpty()) {
        val current = queue.removeFirst()
        val children = runCatching { current.listFiles() }.getOrNull() ?: continue

        if (current.absolutePath != rootPath && children.isEmpty()) {
            emptyFolders.add(current)
            continue
        }

        for (child in children) {
            if (!child.isDirectory) continue
            if (child.name.startsWith(".")) continue
            val childPath = child.absolutePath
            if (
                childPath.equals(restrictedAndroidPath, ignoreCase = true) ||
                childPath.startsWith("$restrictedAndroidPath/", ignoreCase = true)
            ) {
                continue
            }
            queue.addLast(child)
        }
    }

    emptyFolders.sortedBy { it.name.lowercase() }
}

/**
 * 3D Elevated Large Files & Empty Folders Cleaner Screen (`AppRoute.CLEANER`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageCleanerScreen(
    allScannedFiles: List<ScannedFile>,
    onMoveFilesToTrash: (List<ScannedFile>, (Int, Long) -> Unit) -> Unit,
    onDeleteFilesPermanently: (List<ScannedFile>, (Int, Long) -> Unit) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler { onBackClick() }

    var selectedTab by remember { mutableStateOf(CleanerTab.LARGE_FILES) }

    val largeFiles = remember(allScannedFiles) {
        allScannedFiles
            .filter { it.sizeBytes >= LARGE_FILE_THRESHOLD_BYTES }
            .sortedByDescending { it.sizeBytes }
    }

    var selectedLargeFileIds by remember { mutableStateOf(setOf<String>()) }
    val activeLargeIds = remember(largeFiles) { largeFiles.map { it.id }.toSet() }
    val validSelectedLargeIds = remember(selectedLargeFileIds, activeLargeIds) {
        selectedLargeFileIds.intersect(activeLargeIds)
    }

    val selectedLargeFiles = remember(largeFiles, validSelectedLargeIds) {
        largeFiles.filter { it.id in validSelectedLargeIds }
    }
    val selectedLargeBytes = remember(selectedLargeFiles) {
        selectedLargeFiles.sumOf { it.sizeBytes }
    }
    val totalLargeBytes = remember(largeFiles) {
        largeFiles.sumOf { it.sizeBytes }
    }

    var emptyFolders by remember { mutableStateOf<List<File>>(emptyList()) }
    var isScanningEmptyFolders by remember { mutableStateOf(false) }
    var emptyFoldersRefreshTrigger by remember { mutableIntStateOf(0) }

    var showConfirmDeleteLargeDialog by remember { mutableStateOf(false) }
    var previewFileId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(emptyFoldersRefreshTrigger) {
        isScanningEmptyFolders = true
        emptyFolders = scanEmptyFoldersOnDevice()
        isScanningEmptyFolders = false
    }

    fun toggleLargeFileSelection(id: String) {
        selectedLargeFileIds = if (id in validSelectedLargeIds) {
            validSelectedLargeIds - id
        } else {
            validSelectedLargeIds + id
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("storage_cleaner_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Large Files & Empty Folders",
                        fontWeight = FontWeight.ExtraBold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("cleaner_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate Back"
                        )
                    }
                },
                actions = {
                    if (selectedTab == CleanerTab.LARGE_FILES && largeFiles.isNotEmpty()) {
                        val allSelected = validSelectedLargeIds.size == largeFiles.size
                        TextButton(
                            onClick = {
                                selectedLargeFileIds = if (allSelected) {
                                    emptySet()
                                } else {
                                    activeLargeIds
                                }
                            },
                            modifier = Modifier.testTag("cleaner_select_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SelectAll,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (allSelected) "Clear" else "Select All")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (selectedTab == CleanerTab.LARGE_FILES && validSelectedLargeIds.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 8.dp,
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
                            onClick = { showConfirmDeleteLargeDialog = true },
                            primaryColor = Color(0xFFEF4444),
                            secondaryColor = Color(0xFFDC2626),
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("cleaner_remove_selected_large_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Clean Up Selected (${validSelectedLargeIds.size} • ${FileScannerRepository.formatFileSize(selectedLargeBytes)})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else if (selectedTab == CleanerTab.EMPTY_FOLDERS && emptyFolders.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 8.dp,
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
                                val targets = emptyFolders
                                coroutineScope.launch {
                                    val removedCount = withContext(Dispatchers.IO) {
                                        var count = 0
                                        for (dir in targets) {
                                            if (dir.exists() && dir.isDirectory && dir.listFiles()?.isEmpty() == true) {
                                                if (dir.delete()) count++
                                            }
                                        }
                                        count
                                    }
                                    emptyFoldersRefreshTrigger++
                                    snackbarHostState.showSnackbar("Removed $removedCount empty folders.")
                                }
                            },
                            primaryColor = Color(0xFFF59E0B),
                            secondaryColor = Color(0xFFD97706),
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("cleaner_remove_empty_folders_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderDelete,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Remove All Empty Folders (${emptyFolders.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Tab Selector Row
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CleanerTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedTab = tab },
                        label = {
                            Text(
                                text = tab.label,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("cleaner_tab_${tab.name.lowercase()}")
                    )
                }
            }

            if (selectedTab == CleanerTab.LARGE_FILES) {
                if (largeFiles.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp)
                            .testTag("no_large_files_empty_state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        ThreeDIconOrb(
                            icon = Icons.Default.CheckCircle,
                            accentColor = Color(0xFF10B981),
                            orbSize = 84.dp,
                            iconSize = 42.dp,
                            cornerRadius = 26.dp
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "No Large Files Found",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No files over 50 MB were found on your device.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize()
                            .testTag("large_files_list"),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            ThreeDElevatedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                                accentTint = Color(0xFFEF4444),
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ThreeDMetricPod(
                                        label = "Large Files",
                                        value = "${largeFiles.size} files",
                                        modifier = Modifier.weight(1f)
                                    )
                                    ThreeDMetricPod(
                                        label = "Total Space",
                                        value = FileScannerRepository.formatFileSize(totalLargeBytes),
                                        modifier = Modifier.weight(1f),
                                        valueColor = Color(0xFFEF4444)
                                    )
                                    ThreeDMetricPod(
                                        label = "Selected",
                                        value = FileScannerRepository.formatFileSize(selectedLargeBytes),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        items(
                            items = largeFiles,
                            key = { it.id },
                            contentType = { "large_file" }
                        ) { file ->
                            val isSelected = file.id in validSelectedLargeIds
                            val categoryMeta = getCategoryUiModelById(file.categoryId)

                            ThreeDElevatedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("large_file_item_${file.name}"),
                                shape = RoundedCornerShape(18.dp),
                                accentTint = categoryMeta.accentColor,
                                selectedBorderColor = if (isSelected) categoryMeta.accentColor else null,
                                onClick = {
                                    if (MediaThumbnailLoader.isVisualMediaCategory(file.categoryId)) {
                                        previewFileId = file.id
                                    } else {
                                        toggleLargeFileSelection(file.id)
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { toggleLargeFileSelection(file.id) }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    FileThumbnailView(
                                        file = file,
                                        fallbackIcon = categoryMeta.icon,
                                        accentColor = categoryMeta.accentColor,
                                        contentScale = ContentScale.Crop,
                                        iconSize = 22.dp,
                                        targetSizePx = 200,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = file.path,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Text(
                                            text = FileScannerRepository.formatFileSize(file.sizeBytes),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                when {
                    isScanningEmptyFolders -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    emptyFolders.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp)
                                .testTag("no_empty_folders_state"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            ThreeDIconOrb(
                                icon = Icons.Default.CheckCircle,
                                accentColor = Color(0xFF10B981),
                                orbSize = 84.dp,
                                iconSize = 42.dp,
                                cornerRadius = 26.dp
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Text(
                                text = "No Empty Folders",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Your storage has no leftover empty folders.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxSize()
                                .testTag("empty_folders_list"),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(
                                items = emptyFolders,
                                key = { it.absolutePath },
                                contentType = { "empty_folder" }
                            ) { folder ->
                                ThreeDElevatedCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("empty_folder_item_${folder.name}"),
                                    shape = RoundedCornerShape(16.dp),
                                    accentTint = Color(0xFFF59E0B)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ThreeDIconOrb(
                                            icon = Icons.Default.FolderOff,
                                            accentColor = Color(0xFFF59E0B),
                                            orbSize = 42.dp,
                                            iconSize = 20.dp,
                                            cornerRadius = 12.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = folder.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = folder.absolutePath,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val activePreviewId = previewFileId
    if (activePreviewId != null && largeFiles.isNotEmpty()) {
        val visualLarge = largeFiles.filter { MediaThumbnailLoader.isVisualMediaCategory(it.categoryId) }
        val idx = visualLarge.indexOfFirst { it.id == activePreviewId }.takeIf { it >= 0 } ?: 0
        if (visualLarge.isNotEmpty()) {
            MediaPreviewDialog(
                files = visualLarge,
                currentIndex = idx,
                selectedFileIds = validSelectedLargeIds,
                accentColor = MaterialTheme.colorScheme.primary,
                onIndexChange = { nextIdx ->
                    visualLarge.getOrNull(nextIdx)?.let { previewFileId = it.id }
                },
                onToggleSelectFile = { toggleLargeFileSelection(it) },
                onOpenExternally = { FileActionHelper.openFile(context, it.path) },
                onShareFile = { FileActionHelper.shareFile(context, it.path) },
                onRequestDeleteFile = { target ->
                    previewFileId = null
                    selectedLargeFileIds = setOf(target.id)
                    showConfirmDeleteLargeDialog = true
                },
                onDismiss = { previewFileId = null }
            )
        }
    }

    if (showConfirmDeleteLargeDialog && selectedLargeFiles.isNotEmpty()) {
        SafeDeleteConfirmDialog(
            title = "Clean Up ${selectedLargeFiles.size} Large Files?",
            subtitle = "You can move these files to the Recycle Bin for 30 days or delete them forever.",
            itemSummary = "${selectedLargeFiles.size} files • ${FileScannerRepository.formatFileSize(selectedLargeBytes)}",
            onMoveToTrash = {
                val targets = selectedLargeFiles
                onMoveFilesToTrash(targets) { count, bytes ->
                    selectedLargeFileIds = emptySet()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            "Moved $count files (${FileScannerRepository.formatFileSize(bytes)}) to Recycle Bin."
                        )
                    }
                }
            },
            onDeletePermanently = {
                val targets = selectedLargeFiles
                onDeleteFilesPermanently(targets) { count, bytes ->
                    selectedLargeFileIds = emptySet()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            "Deleted $count files (${FileScannerRepository.formatFileSize(bytes)} freed)."
                        )
                    }
                }
            },
            onDismiss = { showConfirmDeleteLargeDialog = false }
        )
    }
}
