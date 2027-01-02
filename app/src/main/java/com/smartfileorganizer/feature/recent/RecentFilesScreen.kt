package com.smartfileorganizer.feature.recent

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.smartfileorganizer.core.ui.components.RenameFileDialog
import com.smartfileorganizer.core.ui.components.SafeDeleteConfirmDialog
import com.smartfileorganizer.core.ui.components.ThreeDElevatedCard
import com.smartfileorganizer.core.ui.components.ThreeDIconOrb
import com.smartfileorganizer.core.ui.components.ZipExtractDialog
import com.smartfileorganizer.core.ui.components.ZipExtractingProgressDialog
import com.smartfileorganizer.core.utils.FileActionHelper
import com.smartfileorganizer.core.utils.FileThumbnailView
import com.smartfileorganizer.data.crypto.FileEncryptionManager
import com.smartfileorganizer.data.fileops.FileOperationsRepository
import com.smartfileorganizer.data.fileops.FilePropertiesInfo
import com.smartfileorganizer.data.preferences.QuickMovePreferences
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import com.smartfileorganizer.feature.home.getCategoryUiModelById
import kotlinx.coroutines.launch
import java.io.File
import java.util.Arrays
import java.util.Locale

const val RECENT_FILES_WINDOW_MILLIS: Long = 7L * 24L * 60L * 60L * 1000L

/**
 * Pure helper returning files modified within the last [windowMillis] (default 7 days), sorted newest first.
 */
fun filterRecentFiles(
    allFiles: List<ScannedFile>,
    nowMillis: Long = System.currentTimeMillis(),
    windowMillis: Long = RECENT_FILES_WINDOW_MILLIS
): List<ScannedFile> {
    val cutoff = nowMillis - windowMillis
    return allFiles
        .filter { it.lastModified >= cutoff }
        .sortedByDescending { it.lastModified }
}

/**
 * Formats a recent file timestamp as a compact relative time label (`Just now`, `2h ago`, `Yesterday`, `3d ago`).
 */
fun formatRelativeTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    if (timestampMillis <= 0L) return "Recent"
    val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
    val minute = 60_000L
    val hour = 60L * minute
    val day = 24L * hour
    return when {
        diff < minute -> "Just now"
        diff < hour -> "${diff / minute}m ago"
        diff < day -> "${diff / hour}h ago"
        diff < 2L * day -> "Yesterday"
        else -> "${diff / day}d ago"
    }
}

/**
 * Dedicated screen displaying all files modified within the last 7 days, sorted newest first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentFilesScreen(
    allScannedFiles: List<ScannedFile>,
    onBackClick: () -> Unit,
    onDeleteFile: (ScannedFile, (Boolean) -> Unit) -> Unit,
    onMoveFileToTrash: ((ScannedFile, (Boolean) -> Unit) -> Unit)? = null,
    onOpenTextEditor: ((String) -> Unit)? = null,
    onOpenVideoPlayer: ((String) -> Unit)? = null,
    onOpenAudioPlayer: ((startPath: String, playlist: List<String>) -> Unit)? = null,
    onOpenPdfViewer: ((String) -> Unit)? = null,
    onRefreshScan: () -> Unit = {},
    fileOpsRepository: FileOperationsRepository = remember { FileOperationsRepository() },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeMoreFile by remember { mutableStateOf<ScannedFile?>(null) }
    var openAsFile by remember { mutableStateOf<ScannedFile?>(null) }
    var renameTargetFile by remember { mutableStateOf<ScannedFile?>(null) }
    var compressTargetFile by remember { mutableStateOf<ScannedFile?>(null) }
    var folderPickerTarget by remember { mutableStateOf<Pair<FolderPickerActionMode, ScannedFile>?>(null) }
    var deleteTargetFile by remember { mutableStateOf<ScannedFile?>(null) }
    var activeProperties by remember { mutableStateOf<FilePropertiesInfo?>(null) }
    var zipActionFile by remember { mutableStateOf<ScannedFile?>(null) }
    var extractingZipName by remember { mutableStateOf<String?>(null) }
    var extractingCount by remember { mutableStateOf(0) }
    var extractingEntry by remember { mutableStateOf("") }

    var encryptTargetFile by remember { mutableStateOf<ScannedFile?>(null) }
    var decryptTargetFile by remember { mutableStateOf<ScannedFile?>(null) }
    var activeCryptoIsEncrypt by remember { mutableStateOf(true) }
    var activeCryptoFileName by remember { mutableStateOf<String?>(null) }
    var activeCryptoProgress by remember { mutableStateOf(0f) }

    val recentFiles = remember(allScannedFiles) {
        filterRecentFiles(allScannedFiles)
    }

    val displayedFiles = remember(recentFiles, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) recentFiles
        else recentFiles.filter { it.name.contains(q, ignoreCase = true) }
    }

    val audioPaths = remember(displayedFiles) {
        displayedFiles.filter { FileOperationsRepository.isAudioFile(it.name) }.map { it.path }
    }

    fun openSmart(file: ScannedFile) {
        when {
            FileEncryptionManager.isEncryptedFile(file.name) -> decryptTargetFile = file
            FileOperationsRepository.isVideoFile(file.name) && onOpenVideoPlayer != null -> onOpenVideoPlayer(file.path)
            FileOperationsRepository.isAudioFile(file.name) && onOpenAudioPlayer != null -> {
                onOpenAudioPlayer(file.path, audioPaths.ifEmpty { listOf(file.path) })
            }
            FileOperationsRepository.isPdfFile(file.name) && onOpenPdfViewer != null -> onOpenPdfViewer(file.path)
            FileOperationsRepository.isEditableTextFile(file.name) && onOpenTextEditor != null -> onOpenTextEditor(file.path)
            FileOperationsRepository.isZipFile(file.name) -> zipActionFile = file
            else -> {
                val res = FileActionHelper.openFile(context, file.path)
                if (!res.isSuccess && res.errorMessage != null) {
                    coroutineScope.launch { snackbarHostState.showSnackbar(res.errorMessage) }
                }
            }
        }
    }

    fun startZipExtract(zipFile: ScannedFile, destDir: String) {
        if (extractingZipName != null) return
        extractingZipName = zipFile.name
        extractingCount = 0
        extractingEntry = ""
        coroutineScope.launch {
            val res = fileOpsRepository.extractZip(
                context = context,
                zipFilePath = zipFile.path,
                targetDirPath = destDir,
                onProgress = { count, current ->
                    extractingCount = count
                    extractingEntry = current
                }
            )
            extractingZipName = null
            if (res.isSuccess) onRefreshScan()
            snackbarHostState.showSnackbar(res.message)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("recent_files_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "New Files",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Last 7 days • ${recentFiles.size} items",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("recent_files_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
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
            Column(
                modifier = Modifier
                    .widthIn(max = 780.dp)
                    .fillMaxSize()
            ) {
                if (recentFiles.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("recent_files_search_input"),
                        placeholder = { Text("Search recent files...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                }

                if (displayedFiles.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        ThreeDIconOrb(
                            icon = Icons.Default.Schedule,
                            accentColor = MaterialTheme.colorScheme.primary,
                            orbSize = 68.dp,
                            iconSize = 32.dp,
                            cornerRadius = 20.dp,
                            contentDescription = "No recent files"
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (searchQuery.isNotBlank()) "No matching recent files" else "No new files in the last 7 days",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Downloads, photos, and documents added this week will appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("recent_files_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = displayedFiles,
                            key = { it.id },
                            contentType = { "recent_file_row" }
                        ) { file ->
                            val meta = getCategoryUiModelById(file.categoryId)
                            ThreeDElevatedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recent_file_row_${file.name}"),
                                shape = RoundedCornerShape(16.dp),
                                accentTint = meta.accentColor,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                elevation = 5.dp,
                                onClick = { openSmart(file) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (FileEncryptionManager.isEncryptedFile(file.name)) {
                                        ThreeDIconOrb(
                                            icon = Icons.Default.Lock,
                                            accentColor = Color(0xFF3B82F6),
                                            orbSize = 46.dp,
                                            iconSize = 22.dp,
                                            cornerRadius = 12.dp,
                                            contentDescription = "Encrypted file"
                                        )
                                    } else {
                                        FileThumbnailView(
                                            file = file,
                                            fallbackIcon = meta.icon,
                                            accentColor = meta.accentColor,
                                            contentScale = ContentScale.Crop,
                                            iconSize = 22.dp,
                                            targetSizePx = 160,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = FontFamily.SansSerif,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${FileScannerRepository.formatFileSize(file.sizeBytes)} • ${formatRelativeTime(file.lastModified)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(
                                        onClick = { activeMoreFile = file },
                                        modifier = Modifier.testTag("recent_file_more_${file.name}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "More options for ${file.name}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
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

    activeMoreFile?.let { file ->
        FileMoreActionsDialog(
            fileName = file.name,
            isDirectory = false,
            onEditTextClick = if (onOpenTextEditor != null && FileOperationsRepository.isEditableTextFile(file.name)) {
                { onOpenTextEditor(file.path) }
            } else null,
            onOpenAsClick = { openAsFile = file },
            onCopyToClick = { folderPickerTarget = FolderPickerActionMode.COPY to file },
            onMoveToClick = { folderPickerTarget = FolderPickerActionMode.MOVE to file },
            onRenameClick = { renameTargetFile = file },
            onCompressToZipClick = { compressTargetFile = file },
            onExtractZipClick = if (file.name.lowercase(Locale.ROOT).endsWith(".zip")) {
                { folderPickerTarget = FolderPickerActionMode.EXTRACT to file }
            } else null,
            onEncryptClick = if (!FileEncryptionManager.isEncryptedFile(file.name)) {
                { encryptTargetFile = file }
            } else null,
            onDecryptClick = if (FileEncryptionManager.isEncryptedFile(file.name)) {
                { decryptTargetFile = file }
            } else null,
            onPropertiesClick = {
                coroutineScope.launch { activeProperties = fileOpsRepository.getFileProperties(file.path) }
            },
            onShareClick = {
                val res = FileActionHelper.shareFile(context, file.path)
                if (!res.isSuccess && res.errorMessage != null) {
                    coroutineScope.launch { snackbarHostState.showSnackbar(res.errorMessage) }
                }
            },
            onMoveToTrashClick = { deleteTargetFile = file },
            onDeletePermanentlyClick = { deleteTargetFile = file },
            onDismiss = { activeMoreFile = null }
        )
    }

    openAsFile?.let { file ->
        OpenAsMimeDialog(
            fileName = file.name,
            onSelectCategory = { cat ->
                val res = FileActionHelper.openFileAs(context, file.path, cat.mimeType)
                if (!res.isSuccess && res.errorMessage != null) {
                    coroutineScope.launch { snackbarHostState.showSnackbar(res.errorMessage) }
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
                    if (res.isSuccess) onRefreshScan()
                    snackbarHostState.showSnackbar(res.message)
                }
            },
            onDismiss = { renameTargetFile = null }
        )
    }

    compressTargetFile?.let { file ->
        val defaultZip = File(file.name).nameWithoutExtension.ifBlank { "Archive" } + ".zip"
        val parent = File(file.path).parentFile?.absolutePath ?: "/storage/emulated/0"
        CompressZipDialog(
            defaultZipName = defaultZip,
            itemCount = 1,
            onConfirmCompress = { zipName ->
                coroutineScope.launch {
                    val res = fileOpsRepository.compressToZip(context, listOf(file.path), parent, zipName)
                    if (res.isSuccess) onRefreshScan()
                    snackbarHostState.showSnackbar(res.message)
                }
            },
            onDismiss = { compressTargetFile = null }
        )
    }

    folderPickerTarget?.let { (mode, file) ->
        val quickMovePrefs = remember(context) { QuickMovePreferences(context) }
        FolderPickerDialog(
            mode = mode,
            itemCount = 1,
            initialDirectoryPath = File(file.path).parentFile?.absolutePath,
            quickMovePreferences = quickMovePrefs,
            onConfirmDestination = { destDir ->
                folderPickerTarget = null
                if (mode == FolderPickerActionMode.EXTRACT) {
                    startZipExtract(file, destDir)
                } else {
                    coroutineScope.launch {
                        val res = when (mode) {
                            FolderPickerActionMode.COPY -> fileOpsRepository.copyFilesToDirectory(context, listOf(file.path), destDir)
                            FolderPickerActionMode.MOVE -> fileOpsRepository.moveFilesToDirectory(context, listOf(file.path), destDir)
                            FolderPickerActionMode.EXTRACT -> error("Handled above")
                        }
                        if (res.isSuccess) onRefreshScan()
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
                startZipExtract(file, parentDir)
            },
            onExtractToFolder = {
                folderPickerTarget = FolderPickerActionMode.EXTRACT to file
            },
            onOpenExternally = {
                val res = FileActionHelper.openFile(context, file.path)
                if (!res.isSuccess && res.errorMessage != null) {
                    coroutineScope.launch { snackbarHostState.showSnackbar(res.errorMessage) }
                }
            },
            onDismiss = { zipActionFile = null }
        )
    }

    extractingZipName?.let { activeZip ->
        ZipExtractingProgressDialog(
            archiveName = activeZip,
            extractedCount = extractingCount,
            currentEntryName = extractingEntry
        )
    }

    encryptTargetFile?.let { target ->
        EncryptFileDialog(
            targetDisplayName = target.name,
            itemCount = 1,
            onConfirmEncrypt = { passwordChars, deleteOriginal ->
                encryptTargetFile = null
                activeCryptoIsEncrypt = true
                activeCryptoFileName = target.name
                activeCryptoProgress = 0f
                coroutineScope.launch {
                    val res = try {
                        FileEncryptionManager.encryptFile(
                            context = context,
                            inputPath = target.path,
                            password = passwordChars,
                            deleteOriginal = deleteOriginal,
                            onProgress = { p -> activeCryptoProgress = p }
                        )
                    } finally {
                        Arrays.fill(passwordChars, '\u0000')
                        activeCryptoFileName = null
                    }
                    if (res.isSuccess) onRefreshScan()
                    snackbarHostState.showSnackbar(res.message)
                }
            },
            onDismiss = { encryptTargetFile = null }
        )
    }

    decryptTargetFile?.let { target ->
        DecryptFileDialog(
            targetDisplayName = target.name,
            itemCount = 1,
            onConfirmDecrypt = { passwordChars, deleteEncrypted ->
                decryptTargetFile = null
                activeCryptoIsEncrypt = false
                activeCryptoFileName = target.name
                activeCryptoProgress = 0f
                coroutineScope.launch {
                    val res = try {
                        FileEncryptionManager.decryptFile(
                            context = context,
                            inputPath = target.path,
                            password = passwordChars,
                            deleteEncryptedAfterSuccess = deleteEncrypted,
                            onProgress = { p -> activeCryptoProgress = p }
                        )
                    } finally {
                        Arrays.fill(passwordChars, '\u0000')
                        activeCryptoFileName = null
                    }
                    if (res.isSuccess) onRefreshScan()
                    snackbarHostState.showSnackbar(res.message)
                }
            },
            onDismiss = { decryptTargetFile = null }
        )
    }

    activeCryptoFileName?.let { name ->
        CryptoProgressDialog(
            isEncrypting = activeCryptoIsEncrypt,
            fileName = name,
            progress = activeCryptoProgress
        )
    }

    deleteTargetFile?.let { file ->
        SafeDeleteConfirmDialog(
            title = "Remove \"${file.name}\"?",
            subtitle = "Move this file to the Recycle Bin for 30 days or delete it permanently.",
            itemSummary = file.path,
            onMoveToTrash = {
                if (onMoveFileToTrash != null) {
                    onMoveFileToTrash(file) { moved ->
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                if (moved) "Moved \"${file.name}\" to Recycle Bin" else "Could not move file"
                            )
                        }
                    }
                } else {
                    onDeleteFile(file) { ok ->
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(if (ok) "Deleted \"${file.name}\"" else "Could not delete file")
                        }
                    }
                }
            },
            onDeletePermanently = {
                onDeleteFile(file) { ok ->
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(if (ok) "Deleted \"${file.name}\"" else "Could not delete file")
                    }
                }
            },
            onDismiss = { deleteTargetFile = null }
        )
    }

    activeProperties?.let { props ->
        FilePropertiesDialog(properties = props, onDismiss = { activeProperties = null })
    }
}
