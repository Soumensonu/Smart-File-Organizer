package com.smartfileorganizer.feature.whatsapp

import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.VideoFile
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class WhatsAppMediaCategory(
    val label: String,
    val icon: ImageVector,
    val accentColor: Color
) {
    IMAGES("Images", Icons.Default.Image, Color(0xFF10B981)),
    VIDEOS("Videos", Icons.Default.VideoFile, Color(0xFF3B82F6)),
    DOCUMENTS("Documents", Icons.Default.Description, Color(0xFFF59E0B)),
    VOICE_AND_AUDIO("Voice & Audio", Icons.Default.AudioFile, Color(0xFF8B5CF6))
}

enum class WhatsAppDirectionFilter(val label: String) {
    ALL("All Media"),
    RECEIVED("Received"),
    SENT("Sent Files")
}

data class WhatsAppMediaItem(
    val scannedFile: ScannedFile,
    val mediaCategory: WhatsAppMediaCategory,
    val isSentMedia: Boolean
)

/**
 * Scans standard WhatsApp & WhatsApp Business media folders on [Dispatchers.IO]:
 * - `Android/media/com.whatsapp/WhatsApp/Media`
 * - `WhatsApp/Media`
 * - `Android/media/com.whatsapp.w4b/WhatsApp Business/Media`
 * - `WhatsApp Business/Media`
 */
suspend fun scanWhatsAppMediaFiles(
    customRoot: File? = null
): List<WhatsAppMediaItem> = withContext(Dispatchers.IO) {
    val rootDir = customRoot ?: runCatching {
        Environment.getExternalStorageDirectory()
    }.getOrNull() ?: return@withContext emptyList()

    val candidateMediaRoots = listOf(
        File(rootDir, "Android/media/com.whatsapp/WhatsApp/Media"),
        File(rootDir, "WhatsApp/Media"),
        File(rootDir, "Android/media/com.whatsapp.w4b/WhatsApp Business/Media"),
        File(rootDir, "WhatsApp Business/Media")
    ).filter { it.exists() && it.isDirectory }

    if (candidateMediaRoots.isEmpty()) return@withContext emptyList()

    val visitedCanonicalPaths = mutableSetOf<String>()
    val items = mutableListOf<WhatsAppMediaItem>()

    val queue = ArrayDeque<File>()
    candidateMediaRoots.forEach { queue.add(it) }

    while (queue.isNotEmpty()) {
        val dir = queue.removeFirst()
        val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
        for (child in children) {
            if (child.name.startsWith(".")) continue
            if (child.isDirectory) {
                queue.addLast(child)
            } else if (child.isFile) {
                val canonical = runCatching { child.canonicalPath }.getOrDefault(child.absolutePath)
                if (!visitedCanonicalPaths.add(canonical)) continue

                val ext = child.extension.lowercase(Locale.ROOT)
                val waCategory = classifyWhatsAppFile(child, ext) ?: continue
                val isSent = child.parentFile?.name.equals("Sent", ignoreCase = true) ||
                    child.absolutePath.contains("/Sent/", ignoreCase = true)

                val scannerCategoryId = when (waCategory) {
                    WhatsAppMediaCategory.IMAGES -> FileScannerRepository.CATEGORY_IMAGES
                    WhatsAppMediaCategory.VIDEOS -> FileScannerRepository.CATEGORY_VIDEOS
                    WhatsAppMediaCategory.DOCUMENTS -> FileScannerRepository.CATEGORY_DOCUMENTS
                    WhatsAppMediaCategory.VOICE_AND_AUDIO -> FileScannerRepository.CATEGORY_AUDIO
                }

                items.add(
                    WhatsAppMediaItem(
                        scannedFile = ScannedFile(
                            id = child.absolutePath,
                            name = child.name,
                            path = child.absolutePath,
                            sizeBytes = child.length(),
                            lastModified = child.lastModified(),
                            extension = ext,
                            categoryId = scannerCategoryId
                        ),
                        mediaCategory = waCategory,
                        isSentMedia = isSent
                    )
                )
            }
        }
    }

    items.sortedByDescending { it.scannedFile.lastModified }
}

private fun classifyWhatsAppFile(file: File, ext: String): WhatsAppMediaCategory? {
    val pathLower = file.absolutePath.lowercase(Locale.ROOT)
    return when {
        ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic") ||
            pathLower.contains("images") || pathLower.contains("stickers") ->
            WhatsAppMediaCategory.IMAGES

        ext in setOf("mp4", "mkv", "mov", "3gp", "avi", "webm") ||
            pathLower.contains("video") || pathLower.contains("animated gifs") ->
            WhatsAppMediaCategory.VIDEOS

        ext in setOf("opus", "mp3", "m4a", "aac", "wav", "ogg", "amr") ||
            pathLower.contains("voice notes") || pathLower.contains("audio") ->
            WhatsAppMediaCategory.VOICE_AND_AUDIO

        ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "zip", "rar", "apk") ||
            pathLower.contains("documents") ->
            WhatsAppMediaCategory.DOCUMENTS

        else -> null
    }
}

/**
 * 3D Elevated WhatsApp Media Cleaner Screen (`AppRoute.WHATSAPP_CLEANER`).
 * Categorizes WhatsApp Images, Videos, Documents, and Voice Notes with a filter for Sent vs Received media.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppCleanerScreen(
    onMoveFilesToTrash: (List<ScannedFile>, (Int, Long) -> Unit) -> Unit,
    onDeleteFilesPermanently: (List<ScannedFile>, (Int, Long) -> Unit) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler { onBackClick() }

    var allWhatsAppItems by remember { mutableStateOf<List<WhatsAppMediaItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var selectedCategory by remember { mutableStateOf(WhatsAppMediaCategory.IMAGES) }
    var directionFilter by remember { mutableStateOf(WhatsAppDirectionFilter.ALL) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var showConfirmCleanDialog by remember { mutableStateOf(false) }
    var previewFileId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refreshTrigger) {
        isLoading = true
        allWhatsAppItems = scanWhatsAppMediaFiles()
        isLoading = false
    }

    val filteredItems = remember(allWhatsAppItems, selectedCategory, directionFilter) {
        allWhatsAppItems.filter { item ->
            val catMatch = item.mediaCategory == selectedCategory
            val dirMatch = when (directionFilter) {
                WhatsAppDirectionFilter.ALL -> true
                WhatsAppDirectionFilter.RECEIVED -> !item.isSentMedia
                WhatsAppDirectionFilter.SENT -> item.isSentMedia
            }
            catMatch && dirMatch
        }
    }

    val activeFilteredIds = remember(filteredItems) {
        filteredItems.map { it.scannedFile.id }.toSet()
    }
    val validSelectedIds = remember(selectedIds, allWhatsAppItems) {
        val allIds = allWhatsAppItems.map { it.scannedFile.id }.toSet()
        selectedIds.intersect(allIds)
    }

    val selectedScannedFiles = remember(allWhatsAppItems, validSelectedIds) {
        allWhatsAppItems.map { it.scannedFile }.filter { it.id in validSelectedIds }
    }
    val selectedBytes = remember(selectedScannedFiles) {
        selectedScannedFiles.sumOf { it.sizeBytes }
    }
    val totalWhatsAppBytes = remember(allWhatsAppItems) {
        allWhatsAppItems.sumOf { it.scannedFile.sizeBytes }
    }

    fun toggleSelection(fileId: String) {
        selectedIds = if (fileId in validSelectedIds) {
            validSelectedIds - fileId
        } else {
            validSelectedIds + fileId
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("whatsapp_cleaner_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "WhatsApp Cleaner",
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${allWhatsAppItems.size} files • ${FileScannerRepository.formatFileSize(totalWhatsAppBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("whatsapp_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate Back"
                        )
                    }
                },
                actions = {
                    if (filteredItems.isNotEmpty()) {
                        val allCurrentSelected = activeFilteredIds.all { it in validSelectedIds }
                        TextButton(
                            onClick = {
                                selectedIds = if (allCurrentSelected) {
                                    validSelectedIds - activeFilteredIds
                                } else {
                                    validSelectedIds + activeFilteredIds
                                }
                            },
                            modifier = Modifier.testTag("whatsapp_select_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SelectAll,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (allCurrentSelected) "Clear" else "Select All")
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
            if (validSelectedIds.isNotEmpty()) {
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
                            onClick = { showConfirmCleanDialog = true },
                            primaryColor = Color(0xFF10B981),
                            secondaryColor = Color(0xFF059669),
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("whatsapp_clean_selected_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Clean Up Selected (${validSelectedIds.size} • ${FileScannerRepository.formatFileSize(selectedBytes)})",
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
            // Category Tabs (Images, Videos, Documents, Voice & Audio)
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WhatsAppMediaCategory.entries.forEach { cat ->
                    val count = allWhatsAppItems.count { it.mediaCategory == cat }
                    val isSelected = selectedCategory == cat
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = cat },
                        label = {
                            Text(
                                text = "${cat.label} ($count)",
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cat.accentColor.copy(alpha = 0.18f),
                            selectedLabelColor = cat.accentColor
                        ),
                        modifier = Modifier.testTag("whatsapp_cat_${cat.name.lowercase()}")
                    )
                }
            }

            // Sent vs Received Filter Row
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WhatsAppDirectionFilter.entries.forEach { filter ->
                    val isSelected = directionFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { directionFilter = filter },
                        label = {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.testTag("whatsapp_filter_${filter.name.lowercase()}")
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

                filteredItems.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp)
                            .testTag("whatsapp_empty_state"),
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
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "No WhatsApp ${selectedCategory.label} Found",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Your WhatsApp ${selectedCategory.label.lowercase()} folder is clean for this filter.",
                            style = MaterialTheme.typography.bodyMedium,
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
                            .testTag("whatsapp_files_list"),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            val currentCategoryBytes = filteredItems.sumOf { it.scannedFile.sizeBytes }
                            ThreeDElevatedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                                accentTint = selectedCategory.accentColor,
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ThreeDMetricPod(
                                        label = selectedCategory.label,
                                        value = "${filteredItems.size} files",
                                        modifier = Modifier.weight(1f)
                                    )
                                    ThreeDMetricPod(
                                        label = "Folder Size",
                                        value = FileScannerRepository.formatFileSize(currentCategoryBytes),
                                        modifier = Modifier.weight(1f),
                                        valueColor = selectedCategory.accentColor
                                    )
                                    ThreeDMetricPod(
                                        label = "Selected",
                                        value = FileScannerRepository.formatFileSize(selectedBytes),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        items(
                            items = filteredItems,
                            key = { it.scannedFile.id },
                            contentType = { "whatsapp_item" }
                        ) { item ->
                            val file = item.scannedFile
                            val isSelected = file.id in validSelectedIds

                            ThreeDElevatedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("whatsapp_item_${file.name}"),
                                shape = RoundedCornerShape(18.dp),
                                accentTint = item.mediaCategory.accentColor,
                                selectedBorderColor = if (isSelected) item.mediaCategory.accentColor else null,
                                onClick = {
                                    if (MediaThumbnailLoader.isVisualMediaCategory(file.categoryId)) {
                                        previewFileId = file.id
                                    } else {
                                        toggleSelection(file.id)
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
                                        onCheckedChange = { toggleSelection(file.id) }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    FileThumbnailView(
                                        file = file,
                                        fallbackIcon = item.mediaCategory.icon,
                                        accentColor = item.mediaCategory.accentColor,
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
                                            text = "${FileScannerRepository.formatFileSize(file.sizeBytes)} • ${FileScannerRepository.formatLastModifiedDate(file.lastModified)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (item.isSentMedia) {
                                            Color(0xFF3B82F6).copy(alpha = 0.16f)
                                        } else {
                                            Color(0xFF10B981).copy(alpha = 0.16f)
                                        }
                                    ) {
                                        Text(
                                            text = if (item.isSentMedia) "Sent" else "Received",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (item.isSentMedia) Color(0xFF3B82F6) else Color(0xFF10B981),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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

    val activePreviewId = previewFileId
    if (activePreviewId != null && filteredItems.isNotEmpty()) {
        val visualFiles = filteredItems.map { it.scannedFile }
            .filter { MediaThumbnailLoader.isVisualMediaCategory(it.categoryId) }
        val idx = visualFiles.indexOfFirst { it.id == activePreviewId }.takeIf { it >= 0 } ?: 0
        if (visualFiles.isNotEmpty()) {
            MediaPreviewDialog(
                files = visualFiles,
                currentIndex = idx,
                selectedFileIds = validSelectedIds,
                accentColor = selectedCategory.accentColor,
                onIndexChange = { nextIdx ->
                    visualFiles.getOrNull(nextIdx)?.let { previewFileId = it.id }
                },
                onToggleSelectFile = { toggleSelection(it) },
                onOpenExternally = { FileActionHelper.openFile(context, it.path) },
                onShareFile = { FileActionHelper.shareFile(context, it.path) },
                onRequestDeleteFile = { target ->
                    previewFileId = null
                    selectedIds = setOf(target.id)
                    showConfirmCleanDialog = true
                },
                onDismiss = { previewFileId = null }
            )
        }
    }

    if (showConfirmCleanDialog && selectedScannedFiles.isNotEmpty()) {
        SafeDeleteConfirmDialog(
            title = "Clean Up ${selectedScannedFiles.size} WhatsApp Files?",
            subtitle = "Move selected WhatsApp files to the Recycle Bin for 30 days or delete them forever.",
            itemSummary = "${selectedScannedFiles.size} files • ${FileScannerRepository.formatFileSize(selectedBytes)}",
            onMoveToTrash = {
                val targets = selectedScannedFiles
                onMoveFilesToTrash(targets) { count, bytes ->
                    selectedIds = emptySet()
                    refreshTrigger++
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            "Moved $count WhatsApp files (${FileScannerRepository.formatFileSize(bytes)}) to Recycle Bin."
                        )
                    }
                }
            },
            onDeletePermanently = {
                val targets = selectedScannedFiles
                onDeleteFilesPermanently(targets) { count, bytes ->
                    selectedIds = emptySet()
                    refreshTrigger++
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            "Deleted $count WhatsApp files (${FileScannerRepository.formatFileSize(bytes)} freed)."
                        )
                    }
                }
            },
            onDismiss = { showConfirmCleanDialog = false }
        )
    }
}
