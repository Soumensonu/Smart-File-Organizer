package com.smartfileorganizer.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smartfileorganizer.data.preferences.ExplorerIconSize
import com.smartfileorganizer.data.preferences.ExplorerSortField
import com.smartfileorganizer.data.preferences.ExplorerViewConfig
import com.smartfileorganizer.data.preferences.ExplorerViewMode
import java.io.File

/**
 * Clean dark-mode modal bottom sheet for configuring Explorer layout, icon size,
 * sorting field/order, per-folder persistence, and hidden files visibility.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewAndSortBottomSheet(
    config: ExplorerViewConfig,
    showHiddenFiles: Boolean,
    onConfigChange: (ExplorerViewConfig) -> Unit,
    onShowHiddenFilesChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("view_and_sort_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "View & Sort",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // View Mode
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "View mode",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExplorerViewMode.entries.forEach { mode ->
                        val selected = config.viewMode == mode
                        val icon = when (mode) {
                            ExplorerViewMode.GRID -> Icons.Default.GridView
                            ExplorerViewMode.COMPACT -> Icons.Default.ViewAgenda
                            ExplorerViewMode.LIST -> Icons.AutoMirrored.Filled.ViewList
                        }
                        Surface(
                            onClick = { onConfigChange(config.copy(viewMode = mode)) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("view_mode_${mode.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = mode.label,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Icon Size
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Icon size",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExplorerIconSize.entries.forEach { sizeOption ->
                        FilterChip(
                            selected = config.iconSize == sizeOption,
                            onClick = { onConfigChange(config.copy(iconSize = sizeOption)) },
                            label = {
                                Text(
                                    text = sizeOption.label,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("icon_size_${sizeOption.name.lowercase()}")
                        )
                    }
                }
            }

            // Sort By + Direction
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sort by",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        onClick = { onConfigChange(config.copy(ascending = !config.ascending)) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.testTag("sort_direction_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (config.ascending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                contentDescription = if (config.ascending) "Ascending" else "Descending",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (config.ascending) "Ascending" else "Descending",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExplorerSortField.entries.forEach { field ->
                        FilterChip(
                            selected = config.sortField == field,
                            onClick = { onConfigChange(config.copy(sortField = field)) },
                            label = {
                                Text(
                                    text = field.label,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            modifier = Modifier.testTag("sort_field_${field.name.lowercase()}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Apply to all folders toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onConfigChange(config.copy(applyToAllFolders = !config.applyToAllFolders))
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Apply to all folders",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (config.applyToAllFolders) "Uses this layout everywhere" else "Saved only for this folder",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.applyToAllFolders,
                    onCheckedChange = { onConfigChange(config.copy(applyToAllFolders = it)) },
                    modifier = Modifier.testTag("apply_all_folders_switch")
                )
            }

            // Show hidden files toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onShowHiddenFilesChange(!showHiddenFiles) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Show hidden files",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Reveal dotfiles and manually hidden items",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = showHiddenFiles,
                    onCheckedChange = onShowHiddenFilesChange,
                    modifier = Modifier.testTag("view_sheet_show_hidden_switch")
                )
            }
        }
    }
}

/**
 * Clean modal bottom sheet invoked from the multi-select bottom bar's "More" button.
 * Provides Compress ZIP, Move to, Copy to, Share, Favorites, Pin to top, Hide, and Properties.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionMoreActionsBottomSheet(
    selectedCount: Int,
    allFavorited: Boolean,
    allPinnedToTop: Boolean,
    allHidden: Boolean,
    onCompressZip: () -> Unit,
    onMoveTo: () -> Unit,
    onCopyTo: () -> Unit,
    onShare: (() -> Unit)?,
    onToggleFavorite: () -> Unit,
    onTogglePinToTop: () -> Unit,
    onToggleHide: () -> Unit,
    onEncrypt: (() -> Unit)? = null,
    onDecrypt: (() -> Unit)? = null,
    onProperties: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("selection_more_actions_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = if (selectedCount == 1) "More actions" else "More actions ($selectedCount selected)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            SheetActionItem(
                icon = Icons.Default.FolderZip,
                label = "Compress (to ZIP)",
                tint = Color(0xFFF59E0B),
                testTag = "more_sheet_compress_zip",
                onClick = {
                    onDismiss()
                    onCompressZip()
                }
            )
            SheetActionItem(
                icon = Icons.AutoMirrored.Filled.DriveFileMove,
                label = "Move to",
                tint = MaterialTheme.colorScheme.primary,
                testTag = "more_sheet_move_to",
                onClick = {
                    onDismiss()
                    onMoveTo()
                }
            )
            SheetActionItem(
                icon = Icons.Default.ContentCopy,
                label = "Copy to",
                tint = Color(0xFF06B6D4),
                testTag = "more_sheet_copy_to",
                onClick = {
                    onDismiss()
                    onCopyTo()
                }
            )
            if (onShare != null) {
                SheetActionItem(
                    icon = Icons.Default.Share,
                    label = "Share",
                    tint = Color(0xFF10B981),
                    testTag = "more_sheet_share",
                    onClick = {
                        onDismiss()
                        onShare()
                    }
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            )
            SheetActionItem(
                icon = if (allFavorited) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                label = if (allFavorited) "Remove from Favorites" else "Add to Favorites",
                tint = Color(0xFFEC4899),
                testTag = "more_sheet_favorite",
                onClick = {
                    onDismiss()
                    onToggleFavorite()
                }
            )
            SheetActionItem(
                icon = Icons.Default.PushPin,
                label = if (allPinnedToTop) "Unpin from top" else "Pin to top",
                tint = Color(0xFF8B5CF6),
                testTag = "more_sheet_pin_top",
                onClick = {
                    onDismiss()
                    onTogglePinToTop()
                }
            )
            SheetActionItem(
                icon = if (allHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                label = if (allHidden) "Unhide" else "Hide",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                testTag = "more_sheet_hide",
                onClick = {
                    onDismiss()
                    onToggleHide()
                }
            )
            if (onEncrypt != null) {
                SheetActionItem(
                    icon = Icons.Default.Lock,
                    label = "Encrypt (Lock)",
                    tint = Color(0xFF3B82F6),
                    testTag = "more_sheet_encrypt",
                    onClick = {
                        onDismiss()
                        onEncrypt()
                    }
                )
            }
            if (onDecrypt != null) {
                SheetActionItem(
                    icon = Icons.Default.LockOpen,
                    label = "Decrypt (Unlock)",
                    tint = Color(0xFF10B981),
                    testTag = "more_sheet_decrypt",
                    onClick = {
                        onDismiss()
                        onDecrypt()
                    }
                )
            }
            if (onProperties != null) {
                SheetActionItem(
                    icon = Icons.Default.Info,
                    label = "Properties",
                    tint = MaterialTheme.colorScheme.onSurface,
                    testTag = "more_sheet_properties",
                    onClick = {
                        onDismiss()
                        onProperties()
                    }
                )
            }
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Dialog displaying saved Favorites or Bookmarks (pinned folders) from the Navigation Drawer.
 */
@Composable
fun SavedPathsDialog(
    title: String,
    emptyMessage: String,
    paths: List<String>,
    isBookmarkMode: Boolean,
    onOpenPath: (String) -> Unit,
    onRemovePath: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (isBookmarkMode) Icons.Default.Bookmark else Icons.Default.Favorite,
                contentDescription = title,
                tint = if (isBookmarkMode) Color(0xFFF59E0B) else Color(0xFFEC4899)
            )
        },
        title = {
            Text(text = title, fontWeight = FontWeight.ExtraBold)
        },
        text = {
            if (paths.isEmpty()) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((paths.size * 68).coerceAtMost(320).dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items = paths, key = { it }) { path ->
                        val file = File(path)
                        val isDir = file.isDirectory
                        Surface(
                            onClick = {
                                onDismiss()
                                onOpenPath(path)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isDir) Icons.Default.Folder else Icons.Default.Description,
                                    contentDescription = null,
                                    tint = if (isDir) Color(0xFFF59E0B) else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.name.ifBlank { path },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = file.parent ?: path,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onRemovePath(path) }) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Remove",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
