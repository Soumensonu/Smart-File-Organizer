package com.smartfileorganizer.feature.duplicates

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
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
import com.smartfileorganizer.data.duplicates.DuplicateGroup
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import com.smartfileorganizer.feature.home.getCategoryUiModelById
import kotlinx.coroutines.launch

/**
 * 3D Elevated Duplicate File Cleaner Screen displaying:
 * - Summary Card with total duplicate groups found and total recoverable space
 * - List of [DuplicateGroup] cards showing all identical copies with folder paths,
 *   keeping the oldest/first copy unchecked as "Keep Original" by default and pre-selecting
 *   extra copies for cleanup
 * - Warning indicator if all copies in a group are checked for deletion
 * - Mandatory AlertDialog confirmation before permanently deleting selected duplicate files
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesScreen(
    uiState: DuplicatesUiState,
    onAnalyzeDuplicates: () -> Unit,
    onToggleFileSelection: (String) -> Unit,
    onSelectSmartDefaults: () -> Unit,
    onClearSelection: () -> Unit,
    onConfirmDeleteDuplicates: ((Int, Long) -> Unit) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = !uiState.isDeletingDuplicates) {
        onBackClick()
    }

    LaunchedEffect(Unit) {
        onAnalyzeDuplicates()
    }

    var showDeleteConfirmationDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val anyGroupAllCopiesSelected = remember(uiState.duplicateGroups, uiState.selectedForDeletionIds) {
        uiState.duplicateGroups.any { group ->
            group.files.all { uiState.selectedForDeletionIds.contains(it.id) }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("duplicates_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Duplicate Files",
                        fontWeight = FontWeight.ExtraBold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        enabled = !uiState.isDeletingDuplicates,
                        modifier = Modifier.testTag("duplicates_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate Back"
                        )
                    }
                },
                actions = {
                    if (uiState.duplicateGroups.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                if (uiState.selectedCount > 0) {
                                    onClearSelection()
                                } else {
                                    onSelectSmartDefaults()
                                }
                            },
                            enabled = !uiState.isDeletingDuplicates,
                            modifier = Modifier.testTag("duplicates_smart_select_button")
                        ) {
                            Text(
                                text = if (uiState.selectedCount > 0) "Clear" else "Auto-Select",
                                fontWeight = FontWeight.SemiBold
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
            if (uiState.duplicateGroups.isNotEmpty()) {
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
                            onClick = { showDeleteConfirmationDialog = true },
                            enabled = uiState.selectedCount > 0 && !uiState.isDeletingDuplicates,
                            primaryColor = Color(0xFFEF4444),
                            secondaryColor = Color(0xFFDC2626),
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .height(58.dp)
                                .testTag("delete_selected_duplicates_button")
                        ) {
                            if (uiState.isDeletingDuplicates) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Deleting Duplicates...",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Delete Selected Duplicates (${uiState.selectedCount} • ${FileScannerRepository.formatFileSize(uiState.selectedBytesToFree)})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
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
            when {
                uiState.isScanningDuplicates -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Scanning for duplicate files...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "This may take a moment",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                uiState.duplicateGroups.isEmpty() -> {
                    NoDuplicatesEmptyState(onBackToHomeClick = onBackClick)
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize()
                            .testTag("duplicate_groups_list"),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 3D Summary Card
                        item {
                            DuplicatesSummaryCard(
                                totalGroupsCount = uiState.duplicateGroups.size,
                                totalRecoverableBytes = uiState.totalRecoverableBytes,
                                selectedCount = uiState.selectedCount,
                                selectedBytes = uiState.selectedBytesToFree
                            )
                        }

                        itemsIndexed(
                            items = uiState.duplicateGroups,
                            key = { _, group -> group.hash },
                            contentType = { _, _ -> "duplicate_group" }
                        ) { index, group ->
                            DuplicateGroupCard(
                                groupNumber = index + 1,
                                group = group,
                                selectedIds = uiState.selectedForDeletionIds,
                                enabled = !uiState.isDeletingDuplicates,
                                onToggleFileSelection = onToggleFileSelection
                            )
                        }
                    }
                }
            }
        }
    }

    // Strict UX Rule: AlertDialog confirmation before permanently deleting selected duplicates
    if (showDeleteConfirmationDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmationDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Delete Duplicates Warning",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Delete Selected Duplicates?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Are you sure you want to permanently delete ${uiState.selectedCount} duplicate files and free up ${FileScannerRepository.formatFileSize(uiState.selectedBytesToFree)}?",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    if (anyGroupAllCopiesSelected) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Warning: You have selected all copies in at least one group, including the original copy.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmationDialog = false
                        onConfirmDeleteDuplicates { deletedCount, freedBytes ->
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    message = "Deleted $deletedCount duplicate files (${FileScannerRepository.formatFileSize(freedBytes)} freed)"
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_duplicates_button")
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showDeleteConfirmationDialog = false },
                    modifier = Modifier.testTag("cancel_delete_duplicates_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * 3D Elevated Summary Card displaying total duplicate groups found and total recoverable space.
 */
@Composable
fun DuplicatesSummaryCard(
    totalGroupsCount: Int,
    totalRecoverableBytes: Long,
    selectedCount: Int,
    selectedBytes: Long,
    modifier: Modifier = Modifier
) {
    val tealAccent = Color(0xFF06B6D4)
    ThreeDElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("duplicates_summary_card"),
        shape = RoundedCornerShape(24.dp),
        accentTint = tealAccent,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        elevation = 12.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ThreeDIconOrb(
                    icon = Icons.Default.ContentCopy,
                    accentColor = tealAccent,
                    orbSize = 48.dp,
                    iconSize = 24.dp,
                    cornerRadius = 15.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Duplicate Copies Found",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "One original copy is kept safe automatically",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThreeDMetricPod(
                    label = "Groups",
                    value = "$totalGroupsCount groups",
                    modifier = Modifier.weight(1f),
                    valueColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                ThreeDMetricPod(
                    label = "Selected ($selectedCount)",
                    value = FileScannerRepository.formatFileSize(selectedBytes),
                    modifier = Modifier.weight(1f),
                    valueColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                ThreeDMetricPod(
                    label = "Recoverable",
                    value = FileScannerRepository.formatFileSize(totalRecoverableBytes),
                    modifier = Modifier.weight(1f),
                    valueColor = Color(0xFF34D399)
                )
            }
        }
    }
}

/**
 * 3D Elevated card displaying a single [DuplicateGroup] listing all identical copies.
 */
@Composable
fun DuplicateGroupCard(
    groupNumber: Int,
    group: DuplicateGroup,
    selectedIds: Set<String>,
    enabled: Boolean,
    onToggleFileSelection: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val firstFile = group.files.firstOrNull()
    val categoryId = firstFile?.categoryId ?: "documents"
    val categoryMeta = remember(categoryId) { getCategoryUiModelById(categoryId) }
    val allCopiesSelected = remember(group.files, selectedIds) {
        group.files.all { selectedIds.contains(it.id) }
    }

    ThreeDElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("duplicate_group_card_$groupNumber"),
        shape = RoundedCornerShape(20.dp),
        accentTint = categoryMeta.accentColor,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        elevation = 8.dp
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    ThreeDIconOrb(
                        icon = categoryMeta.icon,
                        accentColor = categoryMeta.accentColor,
                        orbSize = 42.dp,
                        iconSize = 20.dp,
                        cornerRadius = 12.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = firstFile?.name ?: "Duplicate Group #$groupNumber",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${group.files.size} identical copies • ${FileScannerRepository.formatFileSize(group.fileSizeBytes)} each",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = "Save ${FileScannerRepository.formatFileSize(group.wastedSpaceBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (allCopiesSelected) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "All copies selected! Uncheck at least 1 copy to keep an original.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                group.files.forEachIndexed { copyIndex, file ->
                    val isSelectedForDeletion = selectedIds.contains(file.id)
                    val isOriginalCandidate = copyIndex == 0

                    DuplicateCopyRow(
                        file = file,
                        isOriginalCandidate = isOriginalCandidate,
                        isSelectedForDeletion = isSelectedForDeletion,
                        enabled = enabled,
                        onToggle = { onToggleFileSelection(file.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DuplicateCopyRow(
    file: ScannedFile,
    isOriginalCandidate: Boolean,
    isSelectedForDeletion: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelectedForDeletion) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isSelectedForDeletion,
                onCheckedChange = { onToggle() },
                enabled = enabled,
                modifier = Modifier.testTag("duplicate_checkbox_${file.name}")
            )

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    if (!isSelectedForDeletion && isOriginalCandidate) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Keep Original",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else if (isSelectedForDeletion) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Selected for Cleanup",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = file.path,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = FileScannerRepository.formatLastModifiedDate(file.lastModified),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
        }
    }
}

@Composable
private fun NoDuplicatesEmptyState(
    onBackToHomeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp)
            .testTag("no_duplicates_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ThreeDIconOrb(
            icon = Icons.Default.DoneAll,
            accentColor = Color(0xFF10B981),
            orbSize = 88.dp,
            iconSize = 44.dp,
            cornerRadius = 28.dp,
            contentDescription = "No Duplicates Found"
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "No Duplicates Found!",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "No duplicate files found on your device.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(28.dp))

        ThreeDPrimaryButton(
            onClick = onBackToHomeClick,
            primaryColor = Color(0xFF10B981),
            secondaryColor = Color(0xFF059669),
            modifier = Modifier
                .height(50.dp)
                .testTag("duplicates_back_to_dashboard_button")
        ) {
            Text(
                text = "Back to Dashboard",
                fontWeight = FontWeight.Bold
            )
        }
    }
}
