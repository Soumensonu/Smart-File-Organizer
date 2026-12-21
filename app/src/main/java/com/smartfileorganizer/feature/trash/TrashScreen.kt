package com.smartfileorganizer.feature.trash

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
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smartfileorganizer.core.ui.components.ThreeDElevatedCard
import com.smartfileorganizer.core.ui.components.ThreeDIconOrb
import com.smartfileorganizer.core.ui.components.ThreeDMetricPod
import com.smartfileorganizer.core.ui.components.ThreeDPrimaryButton
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.trash.TrashedFileEntry
import com.smartfileorganizer.feature.home.getCategoryUiModelById
import kotlinx.coroutines.launch

/**
 * 3D Elevated Recycle Bin / Trash Screen displaying files moved to `.SmartOrganizerTrash`.
 * Allows restoring individual or batch files back to their original paths, deleting permanently,
 * or emptying the entire Recycle Bin.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    trashedFiles: List<TrashedFileEntry>,
    onRefreshTrash: () -> Unit,
    onRestoreFiles: (Set<String>, (String) -> Unit) -> Unit,
    onDeletePermanently: (Set<String>, (String) -> Unit) -> Unit,
    onEmptyTrash: ((String) -> Unit) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackClick() }

    LaunchedEffect(Unit) {
        onRefreshTrash()
    }

    var selectedTrashIds by remember { mutableStateOf(setOf<String>()) }
    var showEmptyTrashDialog by remember { mutableStateOf(false) }
    var showDeleteSelectedDialog by remember { mutableStateOf(false) }

    val activeIds = remember(trashedFiles) { trashedFiles.map { it.trashedId }.toSet() }
    val validSelectedIds = remember(selectedTrashIds, activeIds) {
        selectedTrashIds.intersect(activeIds)
    }

    val totalTrashBytes = remember(trashedFiles) { trashedFiles.sumOf { it.sizeBytes } }
    val selectedBytes = remember(trashedFiles, validSelectedIds) {
        trashedFiles.filter { it.trashedId in validSelectedIds }.sumOf { it.sizeBytes }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    fun toggleId(id: String) {
        selectedTrashIds = if (id in validSelectedIds) {
            validSelectedIds - id
        } else {
            validSelectedIds + id
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("trash_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Recycle Bin",
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Items are kept for 30 days before removal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("trash_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate Back"
                        )
                    }
                },
                actions = {
                    if (trashedFiles.isNotEmpty()) {
                        val allSelected = validSelectedIds.size == trashedFiles.size
                        TextButton(
                            onClick = {
                                selectedTrashIds = if (allSelected) {
                                    emptySet()
                                } else {
                                    activeIds
                                }
                            },
                            modifier = Modifier.testTag("trash_select_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SelectAll,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (allSelected) "Clear" else "Select All")
                        }

                        TextButton(
                            onClick = { showEmptyTrashDialog = true },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.testTag("empty_trash_button")
                        ) {
                            Text(
                                text = "Empty",
                                fontWeight = FontWeight.Bold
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
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (validSelectedIds.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 8.dp,
                    shadowElevation = 12.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showDeleteSelectedDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("trash_delete_selected_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteForever,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Delete (${validSelectedIds.size})",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        ThreeDPrimaryButton(
                            onClick = {
                                val idsToRestore = validSelectedIds
                                onRestoreFiles(idsToRestore) { msg ->
                                    selectedTrashIds = emptySet()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            },
                            primaryColor = Color(0xFF10B981),
                            secondaryColor = Color(0xFF059669),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("trash_restore_selected_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Restore (${validSelectedIds.size})",
                                fontWeight = FontWeight.Bold
                            )
                        }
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
            if (trashedFiles.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp)
                        .testTag("trash_empty_state"),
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
                        text = "Recycle Bin is Empty",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Files moved to the Recycle Bin stay here for 30 days so you can restore them anytime.",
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
                        .testTag("trash_files_list"),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ThreeDElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            accentTint = Color(0xFFF59E0B),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            elevation = 10.dp
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ThreeDMetricPod(
                                        label = "Items in Bin",
                                        value = "${trashedFiles.size} files",
                                        modifier = Modifier.weight(1f),
                                        valueColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    ThreeDMetricPod(
                                        label = "Total Size",
                                        value = FileScannerRepository.formatFileSize(totalTrashBytes),
                                        modifier = Modifier.weight(1f),
                                        valueColor = Color(0xFFF59E0B)
                                    )
                                    ThreeDMetricPod(
                                        label = "Selected",
                                        value = FileScannerRepository.formatFileSize(selectedBytes),
                                        modifier = Modifier.weight(1f),
                                        valueColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    items(
                        items = trashedFiles,
                        key = { it.trashedId },
                        contentType = { "trash_item" }
                    ) { entry ->
                        val isSelected = entry.trashedId in validSelectedIds
                        val categoryMeta = getCategoryUiModelById(entry.categoryId)
                        val daysLeft = entry.daysRemaining()

                        ThreeDElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("trash_item_${entry.fileName}"),
                            shape = RoundedCornerShape(18.dp),
                            accentTint = categoryMeta.accentColor,
                            selectedBorderColor = if (isSelected) categoryMeta.accentColor else null,
                            onClick = { toggleId(entry.trashedId) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { toggleId(entry.trashedId) }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                ThreeDIconOrb(
                                    icon = categoryMeta.icon,
                                    accentColor = categoryMeta.accentColor,
                                    orbSize = 42.dp,
                                    iconSize = 20.dp,
                                    cornerRadius = 12.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.fileName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${FileScannerRepository.formatFileSize(entry.sizeBytes)} • $daysLeft days left",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFF59E0B),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "From: ${entry.originalPath}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                FilledTonalButton(
                                    onClick = {
                                        onRestoreFiles(setOf(entry.trashedId)) { msg ->
                                            selectedTrashIds = selectedTrashIds - entry.trashedId
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(msg)
                                            }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("restore_single_button_${entry.fileName}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Restore,
                                        contentDescription = "Restore ${entry.fileName}",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Restore",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmptyTrashDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Empty Recycle Bin?",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = "Permanently delete all ${trashedFiles.size} files (${FileScannerRepository.formatFileSize(totalTrashBytes)})? This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEmptyTrashDialog = false
                        onEmptyTrash { msg ->
                            selectedTrashIds = emptySet()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_empty_trash_button")
                ) {
                    Text("Empty Recycle Bin")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showEmptyTrashDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteSelectedDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteSelectedDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Delete Permanently?",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = "Permanently delete ${validSelectedIds.size} selected files (${FileScannerRepository.formatFileSize(selectedBytes)})? This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ids = validSelectedIds
                        showDeleteSelectedDialog = false
                        onDeletePermanently(ids) { msg ->
                            selectedTrashIds = emptySet()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_selected_trash_button")
                ) {
                    Text("Delete Forever")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteSelectedDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
