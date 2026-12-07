package com.smartfileorganizer.feature.home

import android.os.Environment
import android.os.StatFs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smartfileorganizer.data.organizer.MovedFileRecord
import com.smartfileorganizer.data.organizer.OrganizationResult
import com.smartfileorganizer.data.scanner.FileScannerRepository
import kotlinx.coroutines.launch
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
        accentColor = Color(0xFF2563EB),
        fileCount = countsByCategory[FileScannerRepository.CATEGORY_IMAGES] ?: 0
    ),
    FileCategoryUiModel(
        id = FileScannerRepository.CATEGORY_VIDEOS,
        name = "Videos",
        extensionsHint = "MP4, MKV, MOV, AVI",
        icon = Icons.Default.VideoFile,
        accentColor = Color(0xFFDC2626),
        fileCount = countsByCategory[FileScannerRepository.CATEGORY_VIDEOS] ?: 0
    ),
    FileCategoryUiModel(
        id = FileScannerRepository.CATEGORY_AUDIO,
        name = "Audio",
        extensionsHint = "MP3, WAV, FLAC, M4A",
        icon = Icons.Default.AudioFile,
        accentColor = Color(0xFF7C3AED),
        fileCount = countsByCategory[FileScannerRepository.CATEGORY_AUDIO] ?: 0
    ),
    FileCategoryUiModel(
        id = FileScannerRepository.CATEGORY_DOCUMENTS,
        name = "Documents",
        extensionsHint = "PDF, DOCX, XLSX, TXT",
        icon = Icons.Default.Description,
        accentColor = Color(0xFF059669),
        fileCount = countsByCategory[FileScannerRepository.CATEGORY_DOCUMENTS] ?: 0
    ),
    FileCategoryUiModel(
        id = FileScannerRepository.CATEGORY_APKS,
        name = "APKs",
        extensionsHint = "APK, APKS, XAPK",
        icon = Icons.Default.Android,
        accentColor = Color(0xFF16A34A),
        fileCount = countsByCategory[FileScannerRepository.CATEGORY_APKS] ?: 0
    ),
    FileCategoryUiModel(
        id = FileScannerRepository.CATEGORY_ARCHIVES,
        name = "Archives",
        extensionsHint = "ZIP, RAR, 7Z, TAR",
        icon = Icons.Default.FolderZip,
        accentColor = Color(0xFFD97706),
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
            accentColor = Color(0xFF2563EB),
            fileCount = fileCount
        )
}

/**
 * Main Home Dashboard Screen for Smart File Organizer.
 * Displays:
 * - Top App Bar titled "Smart File Organizer" with Refresh button and scanning indicator
 * - Storage Overview Card using [StatFs]
 * - Conditional "Undo Last Organize (X files)" banner with confirmation dialog when lastMovedRecords is non-empty
 * - 2-Column Grid of File Categories with real-time scanned file counts
 * - "Find Duplicate Files" action card to detect SHA-256 identical files and reclaim storage
 * - Prominent "Scan & Organize Files" bottom action button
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
    lastMovedRecords: List<MovedFileRecord> = emptyList(),
    isUndoingOrganization: Boolean = false,
    onUndoLastOrganization: (((OrganizationResult) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        onInitialLoad()
    }

    val countsByCategory = remember(uiState.scannedFilesByCategory) {
        uiState.scannedFilesByCategory.mapValues { it.value.size }
    }
    val categories = remember(countsByCategory) {
        getInitialCategories(countsByCategory)
    }

    var showUndoConfirmationDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_dashboard_screen"),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "Smart File Organizer",
                            fontWeight = FontWeight.Bold
                        )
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
                                    strokeWidth = 2.dp,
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
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 8.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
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
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("scan_and_organize_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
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
                            fontWeight = FontWeight.SemiBold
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
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .widthIn(max = 700.dp)
                    .fillMaxSize()
                    .testTag("categories_grid"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Storage Overview Card (Full width span)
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
                            .padding(top = 8.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "File Categories",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (uiState.isScanning) {
                                "Scanning storage..."
                            } else {
                                "${uiState.totalScannedFiles} files found"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (uiState.isScanning) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                // 2-Column Grid of File Categories
                items(
                    items = categories,
                    key = { it.id }
                ) { category ->
                    FileCategoryCard(
                        category = category,
                        isScanning = uiState.isScanning,
                        onClick = { onCategoryClick(category.id) }
                    )
                }

                // Smart Utilities Header & "Find Duplicate Files" Action Card (Full width span)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Text(
                            text = "Smart Cleanup Utilities",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FindDuplicatesActionCard(
                            onClick = {
                                if (onFindDuplicatesClick != null) {
                                    onFindDuplicatesClick()
                                }
                            }
                        )
                    }
                }
            }
        }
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
                    text = "Undo Last Organize?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to move ${lastMovedRecords.size} recently organized files from SmartOrganized back to their original directories?",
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
                    Text("Revert Files")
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
}

/**
 * Banner card displayed on HomeScreen when [lastMovedRecords] is non-empty,
 * allowing the user to safely revert the most recent organization batch.
 */
@Composable
fun UndoLastOrganizationBanner(
    movedCount: Int,
    isUndoing: Boolean,
    onUndoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("undo_last_organize_banner"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Recent Organization Batch",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "$movedCount files moved to SmartOrganized",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            FilledTonalButton(
                onClick = onUndoClick,
                enabled = !isUndoing,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("undo_last_organize_button")
            ) {
                if (isUndoing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reverting...")
                } else {
                    Text(
                        text = "Undo Last Organize ($movedCount files)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Action Card on the HomeScreen that navigates to the Duplicate File Finder screen.
 */
@Composable
fun FindDuplicatesActionCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("find_duplicate_files_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.tertiary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Find Duplicate Files",
                        tint = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = "Find Duplicate Files",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Scan for 100% identical files using SHA-256 checksums and reclaim wasted space",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open Duplicate Finder",
                tint = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}

/**
 * Displays Total Storage, Used Storage, and Free Storage (in GB/MB) queried via [StatFs].
 */
@Composable
fun StorageOverviewCard(
    storageStats: StorageStats,
    totalScannedFiles: Int = 0,
    totalScannedSizeBytes: Long = 0L,
    isScanning: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("storage_overview_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = "Device Storage",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Device Storage",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (isScanning) {
                                "${storageStats.usedPercentage}% Used • Scanning..."
                            } else {
                                "${storageStats.usedPercentage}% Used • $totalScannedFiles categorizable files (${FileScannerRepository.formatFileSize(totalScannedSizeBytes)})"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = StorageStatsProvider.formatStorageSize(storageStats.totalBytes),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            LinearProgressIndicator(
                progress = { storageStats.usedFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                strokeCap = StrokeCap.Round
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StorageMetricColumn(
                    label = "Total Storage",
                    value = StorageStatsProvider.formatStorageSize(storageStats.totalBytes),
                    alignment = Alignment.Start
                )
                StorageMetricColumn(
                    label = "Used Storage",
                    value = StorageStatsProvider.formatStorageSize(storageStats.usedBytes),
                    alignment = Alignment.CenterHorizontally
                )
                StorageMetricColumn(
                    label = "Free Storage",
                    value = StorageStatsProvider.formatStorageSize(storageStats.freeBytes),
                    alignment = Alignment.End
                )
            }
        }
    }
}

@Composable
private fun StorageMetricColumn(
    label: String,
    value: String,
    alignment: Alignment.Horizontal
) {
    Column(horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

/**
 * Individual Category Card in the 2-column grid showing icon, category name,
 * supported formats hint, and dynamic file count (or scanning indicator).
 */
@Composable
fun FileCategoryCard(
    category: FileCategoryUiModel,
    isScanning: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("category_card_${category.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(category.accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = category.name,
                        tint = category.accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.8.dp,
                                color = category.accentColor
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = "${category.fileCount} files",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = category.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = category.extensionsHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
