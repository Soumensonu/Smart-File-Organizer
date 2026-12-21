package com.smartfileorganizer.feature.organize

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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smartfileorganizer.core.ui.components.ThreeDElevatedCard
import com.smartfileorganizer.core.ui.components.ThreeDIconOrb
import com.smartfileorganizer.core.ui.components.ThreeDMetricPod
import com.smartfileorganizer.core.ui.components.ThreeDPrimaryButton
import com.smartfileorganizer.data.organizer.FileOrganizerRepository
import com.smartfileorganizer.data.organizer.OrganizationPlanItem
import com.smartfileorganizer.data.organizer.OrganizationResult
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.feature.home.getCategoryUiModelById
import java.io.File

/**
 * 3D Elevated Screen presenting the Organization Plan Preview for cluttered files in Root & Download.
 * Allows selecting/deselecting files, reviewing source -> destination folder paths,
 * and safely executing the non-destructive file move.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizePreviewScreen(
    uiState: OrganizeUiState,
    onLoadPlan: () -> Unit,
    onToggleItemSelection: (String) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onConfirmOrganize: (android.content.Context) -> Unit,
    onBackClick: () -> Unit,
    onOrganizationCompleteDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    BackHandler(enabled = !uiState.isOrganizing) {
        onBackClick()
    }

    LaunchedEffect(Unit) {
        onLoadPlan()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("organize_preview_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Organization Preview",
                        fontWeight = FontWeight.ExtraBold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        enabled = !uiState.isOrganizing,
                        modifier = Modifier.testTag("organize_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate Back"
                        )
                    }
                },
                actions = {
                    if (uiState.planItems.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                if (uiState.allSelected) {
                                    onDeselectAll()
                                } else {
                                    onSelectAll()
                                }
                            },
                            enabled = !uiState.isOrganizing,
                            modifier = Modifier.testTag("toggle_select_all_button")
                        ) {
                            Text(
                                text = if (uiState.allSelected) "Deselect All" else "Select All",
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
        bottomBar = {
            if (uiState.planItems.isNotEmpty()) {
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
                            onClick = { onConfirmOrganize(context) },
                            enabled = uiState.selectedItemsCount > 0 && !uiState.isOrganizing,
                            primaryColor = Color(0xFF3B82F6),
                            secondaryColor = Color(0xFF4F46E5),
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .height(58.dp)
                                .testTag("confirm_and_organize_button")
                        ) {
                            if (uiState.isOrganizing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Organizing Files...",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesomeMotion,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Confirm & Organize (${uiState.selectedItemsCount} files)",
                                    style = MaterialTheme.typography.titleMedium,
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
                uiState.isLoadingPlan -> {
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
                            text = "Analyzing unorganized files...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                uiState.planItems.isEmpty() -> {
                    AllCleanEmptyState(onBackToHomeClick = onBackClick)
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize()
                            .testTag("organize_plan_list"),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 3D Summary Header Card
                        item {
                            OrganizationSummaryHeaderCard(
                                selectedCount = uiState.selectedItemsCount,
                                totalCandidateCount = uiState.planItems.size,
                                selectedSizeBytes = uiState.selectedTotalBytes
                            )
                        }

                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Files to Organize",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${uiState.selectedItemsCount} of ${uiState.planItems.size} selected",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(
                            items = uiState.planItems,
                            key = { it.file.id },
                            contentType = { "plan_item" }
                        ) { planItem ->
                            OrganizationPlanItemRow(
                                item = planItem,
                                enabled = !uiState.isOrganizing,
                                onToggleSelection = { onToggleItemSelection(planItem.file.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Completion Dialog when organization finishes
    uiState.organizationResult?.let { result ->
        OrganizationCompletionDialog(
            result = result,
            onDoneClick = onOrganizationCompleteDone
        )
    }
}

/**
 * 3D Elevated Summary Header Card showing total selected files count, total size to organize,
 * and target root folder (`Internal Storage/SmartOrganized/`).
 */
@Composable
fun OrganizationSummaryHeaderCard(
    selectedCount: Int,
    totalCandidateCount: Int,
    selectedSizeBytes: Long,
    modifier: Modifier = Modifier
) {
    val accent = Color(0xFF3B82F6)
    ThreeDElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("organization_summary_header_card"),
        shape = RoundedCornerShape(24.dp),
        accentTint = accent,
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
                    icon = Icons.Default.FolderSpecial,
                    accentColor = accent,
                    orbSize = 48.dp,
                    iconSize = 24.dp,
                    cornerRadius = 15.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Target Root Folder",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                    Text(
                        text = "Internal Storage/${FileOrganizerRepository.ORGANIZED_ROOT_FOLDER_NAME}/",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThreeDMetricPod(
                    label = "Selected Files",
                    value = "$selectedCount / $totalCandidateCount files",
                    modifier = Modifier.weight(1f),
                    valueColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                ThreeDMetricPod(
                    label = "Total Size to Organize",
                    value = FileScannerRepository.formatFileSize(selectedSizeBytes),
                    modifier = Modifier.weight(1f),
                    valueColor = Color(0xFF34D399)
                )
            }
        }
    }
}

/**
 * 3D Elevated row in the Organization Plan list showing Checkbox, File Name,
 * Source Folder -> Destination Subfolder badge, and File Size.
 */
@Composable
fun OrganizationPlanItemRow(
    item: OrganizationPlanItem,
    enabled: Boolean,
    onToggleSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categoryMeta = remember(item.file.categoryId) { getCategoryUiModelById(item.file.categoryId) }
    val sourceFolderDisplay = remember(item.file.path) { resolveReadableSourceFolder(item.file.path) }
    val destFolderDisplay = remember(item.targetCategoryName) {
        "${FileOrganizerRepository.ORGANIZED_ROOT_FOLDER_NAME}/${item.targetCategoryName}"
    }
    val isRenamedForConflict = item.destinationFileName != item.file.name

    ThreeDElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("plan_item_row_${item.file.name}"),
        shape = RoundedCornerShape(18.dp),
        accentTint = categoryMeta.accentColor,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        selectedBorderColor = if (item.isSelected) categoryMeta.accentColor else null,
        elevation = if (item.isSelected) 8.dp else 3.dp,
        enabled = enabled,
        onClick = onToggleSelection
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isSelected,
                onCheckedChange = { onToggleSelection() },
                enabled = enabled,
                modifier = Modifier.testTag("plan_item_checkbox_${item.file.name}")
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.file.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = FileScannerRepository.formatFileSize(item.file.sizeBytes),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Source Folder -> Destination Subfolder badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = sourceFolderDisplay,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "moves to",
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = destFolderDisplay,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (isRenamedForConflict) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Will be saved as \"${item.destinationFileName}\"",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}

private fun resolveReadableSourceFolder(filePath: String): String {
    val parentFile = File(filePath).parentFile ?: return "Root"
    val parentName = parentFile.name
    return if (parentName.isBlank() || parentName == "0" || parentName == "sdcard") {
        "Internal Storage (Root)"
    } else {
        parentName
    }
}

/**
 * Clean 3D Empty State displayed when no unorganized files are found in Root or Download.
 */
@Composable
fun AllCleanEmptyState(
    onBackToHomeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp)
            .testTag("organize_all_clean_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ThreeDIconOrb(
            icon = Icons.Default.DoneAll,
            accentColor = Color(0xFF10B981),
            orbSize = 88.dp,
            iconSize = 44.dp,
            cornerRadius = 28.dp,
            contentDescription = "All Clean"
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "All Clean!",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Everything looks neat! No messy files found in Downloads.",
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
                .testTag("back_to_dashboard_button")
        ) {
            Text(
                text = "Back to Dashboard",
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Completion Dialog summarizing how many files were organized and a "Done" button.
 */
@Composable
fun OrganizationCompletionDialog(
    result: OrganizationResult,
    onDoneClick: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDoneClick,
        icon = {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Organization Complete",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
        },
        title = {
            Text(
                text = "Organization Complete",
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Your selected files have been safely organized into Internal Storage/${FileOrganizerRepository.ORGANIZED_ROOT_FOLDER_NAME}/.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryResultRow(
                            label = "Files Organized",
                            value = "${result.movedCount} files"
                        )
                        SummaryResultRow(
                            label = "Organized Volume",
                            value = FileScannerRepository.formatFileSize(result.freedClutterBytes)
                        )
                        if (result.failedCount > 0) {
                            SummaryResultRow(
                                label = "Failed / Skipped",
                                value = "${result.failedCount} files"
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDoneClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("organization_done_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Done",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@Composable
private fun SummaryResultRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
