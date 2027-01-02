package com.smartfileorganizer.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartfileorganizer.core.update.AppUpdateChecker

/**
 * Pro dark-mode side navigation drawer content for Smart File Organizer.
 */
@Composable
fun HomeDrawerSheetContent(
    currentVersion: String,
    favoritesCount: Int,
    bookmarksCount: Int,
    trashCount: Int,
    showHiddenFiles: Boolean,
    isCheckingForUpdates: Boolean,
    onHomeClick: () -> Unit,
    onInternalStorageClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onDuplicatesClick: () -> Unit,
    onRecycleBinClick: () -> Unit,
    onBookmarksClick: () -> Unit,
    onToggleShowHiddenFiles: (Boolean) -> Unit,
    onSettingsClick: () -> Unit,
    onCheckForUpdatesClick: () -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerContentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .width(304.dp)
            .testTag("home_navigation_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Drawer Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ThreeDIconOrb(
                    icon = Icons.Default.FolderSpecial,
                    accentColor = Color(0xFF3B82F6),
                    orbSize = 48.dp,
                    iconSize = 24.dp,
                    cornerRadius = 15.dp,
                    contentDescription = "Smart File Organizer"
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Smart File Organizer",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "v${AppUpdateChecker.normalizeVersion(currentVersion)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            DrawerSectionLabel("Storage")

            NavigationDrawerItem(
                label = { Text("Home", fontWeight = FontWeight.SemiBold) },
                icon = { Icon(Icons.Default.Home, contentDescription = null) },
                selected = true,
                onClick = onHomeClick,
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("drawer_item_home")
            )
            NavigationDrawerItem(
                label = { Text("Internal Storage", fontWeight = FontWeight.Medium) },
                icon = { Icon(Icons.Default.SdStorage, contentDescription = null, tint = Color(0xFFF59E0B)) },
                selected = false,
                onClick = onInternalStorageClick,
                modifier = Modifier.testTag("drawer_item_internal_storage")
            )
            NavigationDrawerItem(
                label = { Text("Favorites", fontWeight = FontWeight.Medium) },
                icon = { Icon(Icons.Default.Favorite, contentDescription = null, tint = Color(0xFFEC4899)) },
                badge = if (favoritesCount > 0) {
                    { Text("$favoritesCount", fontWeight = FontWeight.Bold) }
                } else null,
                selected = false,
                onClick = onFavoritesClick,
                modifier = Modifier.testTag("drawer_item_favorites")
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            DrawerSectionLabel("Tools")

            NavigationDrawerItem(
                label = { Text("File Analyzer / Duplicates", fontWeight = FontWeight.Medium) },
                icon = { Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color(0xFF06B6D4)) },
                selected = false,
                onClick = onDuplicatesClick,
                modifier = Modifier.testTag("drawer_item_duplicates")
            )
            NavigationDrawerItem(
                label = { Text("Recycle Bin", fontWeight = FontWeight.Medium) },
                icon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = Color(0xFF8B5CF6)) },
                badge = if (trashCount > 0) {
                    { Text("$trashCount", fontWeight = FontWeight.Bold) }
                } else null,
                selected = false,
                onClick = onRecycleBinClick,
                modifier = Modifier.testTag("drawer_item_recycle_bin")
            )
            NavigationDrawerItem(
                label = { Text("Bookmarks", fontWeight = FontWeight.Medium) },
                icon = { Icon(Icons.Default.Bookmark, contentDescription = null, tint = Color(0xFFF59E0B)) },
                badge = if (bookmarksCount > 0) {
                    { Text("$bookmarksCount", fontWeight = FontWeight.Bold) }
                } else null,
                selected = false,
                onClick = onBookmarksClick,
                modifier = Modifier.testTag("drawer_item_bookmarks")
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            DrawerSectionLabel("Display")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onToggleShowHiddenFiles(!showHiddenFiles) }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("drawer_toggle_hidden_files"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (showHiddenFiles) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = null,
                        tint = if (showHiddenFiles) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Show hidden files",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Switch(
                    checked = showHiddenFiles,
                    onCheckedChange = onToggleShowHiddenFiles,
                    modifier = Modifier.testTag("drawer_hidden_files_switch")
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            NavigationDrawerItem(
                label = { Text("Settings", fontWeight = FontWeight.Medium) },
                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                selected = false,
                onClick = onSettingsClick,
                modifier = Modifier.testTag("drawer_item_settings")
            )
            NavigationDrawerItem(
                label = {
                    Text(
                        text = if (isCheckingForUpdates) "Checking for updates..." else "Check for Updates",
                        fontWeight = FontWeight.Medium
                    )
                },
                icon = { Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = Color(0xFF10B981)) },
                selected = false,
                onClick = onCheckForUpdatesClick,
                modifier = Modifier.testTag("drawer_item_check_updates")
            )
        }
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 4.dp)
    )
}

/**
 * Compact dark-mode Settings dialog opened from the Navigation Drawer.
 */
@Composable
fun AppSettingsDialog(
    currentVersion: String,
    showHiddenFiles: Boolean,
    applyToAllFolders: Boolean,
    onToggleShowHiddenFiles: (Boolean) -> Unit,
    onToggleApplyToAllFolders: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text("Settings", fontWeight = FontWeight.ExtraBold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleShowHiddenFiles(!showHiddenFiles) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show hidden files", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Display dotfiles in Explorer",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = showHiddenFiles,
                        onCheckedChange = onToggleShowHiddenFiles
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleApplyToAllFolders(!applyToAllFolders) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Unified folder layout", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Apply Explorer View & Sort to all folders",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = applyToAllFolders,
                        onCheckedChange = onToggleApplyToAllFolders
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onDismiss()
                            onCheckForUpdates()
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Check for Updates", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Installed version v${AppUpdateChecker.normalizeVersion(currentVersion)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = Color(0xFF10B981)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}
