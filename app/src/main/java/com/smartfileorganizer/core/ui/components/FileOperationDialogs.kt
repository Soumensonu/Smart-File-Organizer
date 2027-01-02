package com.smartfileorganizer.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smartfileorganizer.core.utils.OpenAsMimeCategory
import com.smartfileorganizer.data.crypto.FileEncryptionManager
import com.smartfileorganizer.data.fileops.FileOperationsRepository
import com.smartfileorganizer.data.fileops.FilePropertiesInfo
import java.io.File
import java.util.Locale

/**
 * Action Menu Dialog presented when the user taps the More (⋮) icon on a file or folder.
 */
@Composable
fun FileMoreActionsDialog(
    fileName: String,
    isDirectory: Boolean = false,
    isZipFile: Boolean = fileName.lowercase(Locale.ROOT).endsWith(".zip"),
    isEncryptedFile: Boolean = FileEncryptionManager.isEncryptedFile(fileName),
    onEditTextClick: (() -> Unit)? = null,
    onOpenAsClick: (() -> Unit)? = null,
    onCopyToClick: () -> Unit,
    onMoveToClick: () -> Unit,
    onRenameClick: () -> Unit,
    onCompressToZipClick: () -> Unit,
    onExtractZipClick: (() -> Unit)? = null,
    onEncryptClick: (() -> Unit)? = null,
    onDecryptClick: (() -> Unit)? = null,
    onPropertiesClick: () -> Unit,
    onShareClick: (() -> Unit)? = null,
    onMoveToTrashClick: () -> Unit,
    onDeletePermanentlyClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("file_more_actions_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isDirectory) "Folder options" else "File options",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                if (!isDirectory && onEditTextClick != null) {
                    FileActionMenuRow(
                        icon = Icons.Default.EditNote,
                        label = "Edit Text",
                        subtitle = "Open in built-in text & code editor",
                        tint = MaterialTheme.colorScheme.primary,
                        testTag = "menu_action_edit_text",
                        onClick = {
                            onDismiss()
                            onEditTextClick()
                        }
                    )
                }

                if (!isDirectory && onOpenAsClick != null) {
                    FileActionMenuRow(
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        label = "Open As...",
                        subtitle = "Text, Image, Audio, Video, or Other app",
                        testTag = "menu_action_open_as",
                        onClick = {
                            onDismiss()
                            onOpenAsClick()
                        }
                    )
                }

                FileActionMenuRow(
                    icon = Icons.Default.ContentCopy,
                    label = "Copy To...",
                    subtitle = "Copy to another folder",
                    testTag = "menu_action_copy_to",
                    onClick = {
                        onDismiss()
                        onCopyToClick()
                    }
                )

                FileActionMenuRow(
                    icon = Icons.AutoMirrored.Filled.DriveFileMove,
                    label = "Move To...",
                    subtitle = "Move to another folder",
                    testTag = "menu_action_move_to",
                    onClick = {
                        onDismiss()
                        onMoveToClick()
                    }
                )

                FileActionMenuRow(
                    icon = Icons.Default.Edit,
                    label = "Rename",
                    subtitle = "Change name",
                    testTag = "menu_action_rename",
                    onClick = {
                        onDismiss()
                        onRenameClick()
                    }
                )

                FileActionMenuRow(
                    icon = Icons.Default.FolderZip,
                    label = "Compress to ZIP",
                    subtitle = "Create a .zip archive",
                    testTag = "menu_action_compress_zip",
                    onClick = {
                        onDismiss()
                        onCompressToZipClick()
                    }
                )

                if (isZipFile && onExtractZipClick != null) {
                    FileActionMenuRow(
                        icon = Icons.Default.Unarchive,
                        label = "Extract ZIP...",
                        subtitle = "Unpack archive into a folder",
                        testTag = "menu_action_extract_zip",
                        onClick = {
                            onDismiss()
                            onExtractZipClick()
                        }
                    )
                }

                if (!isDirectory && !isEncryptedFile && onEncryptClick != null) {
                    FileActionMenuRow(
                        icon = Icons.Default.Lock,
                        label = "Encrypt (Lock)",
                        subtitle = "Protect file with AES-256-GCM password",
                        tint = Color(0xFF3B82F6),
                        testTag = "menu_action_encrypt",
                        onClick = {
                            onDismiss()
                            onEncryptClick()
                        }
                    )
                }

                if (!isDirectory && isEncryptedFile && onDecryptClick != null) {
                    FileActionMenuRow(
                        icon = Icons.Default.LockOpen,
                        label = "Decrypt (Unlock)",
                        subtitle = "Restore encrypted .sfoenc file",
                        tint = Color(0xFF10B981),
                        testTag = "menu_action_decrypt",
                        onClick = {
                            onDismiss()
                            onDecryptClick()
                        }
                    )
                }

                if (!isDirectory && onShareClick != null) {
                    FileActionMenuRow(
                        icon = Icons.Default.Share,
                        label = "Share",
                        subtitle = "Send via another app",
                        testTag = "menu_action_share",
                        onClick = {
                            onDismiss()
                            onShareClick()
                        }
                    )
                }

                FileActionMenuRow(
                    icon = Icons.Default.Info,
                    label = "Properties",
                    subtitle = "View full path, size, and date",
                    testTag = "menu_action_properties",
                    onClick = {
                        onDismiss()
                        onPropertiesClick()
                    }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )

                FileActionMenuRow(
                    icon = Icons.Default.Delete,
                    label = "Move to Recycle Bin",
                    subtitle = "Keep in Recycle Bin for 30 days",
                    tint = Color(0xFFF59E0B),
                    testTag = "menu_action_move_to_trash",
                    onClick = {
                        onDismiss()
                        onMoveToTrashClick()
                    }
                )

                FileActionMenuRow(
                    icon = Icons.Default.DeleteForever,
                    label = "Delete Permanently",
                    subtitle = "Remove immediately from device",
                    tint = MaterialTheme.colorScheme.error,
                    testTag = "menu_action_delete_permanently",
                    onClick = {
                        onDismiss()
                        onDeletePermanentlyClick()
                    }
                )
            }
        }
    }
}

@Composable
private fun FileActionMenuRow(
    icon: ImageVector,
    label: String,
    subtitle: String,
    testTag: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 11.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = tint
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * "Open As" Dialog allowing the user to open any file explicitly as Text, Image, Audio, Video, or Other.
 */
@Composable
fun OpenAsMimeDialog(
    fileName: String,
    onSelectCategory: (OpenAsMimeCategory) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Open As",
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OpenAsMimeCategory.entries.forEach { category ->
                    val icon = when (category) {
                        OpenAsMimeCategory.TEXT -> Icons.Default.Description
                        OpenAsMimeCategory.IMAGE -> Icons.Default.Image
                        OpenAsMimeCategory.AUDIO -> Icons.Default.AudioFile
                        OpenAsMimeCategory.VIDEO -> Icons.Default.VideoFile
                        OpenAsMimeCategory.OTHER -> Icons.AutoMirrored.Filled.OpenInNew
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onDismiss()
                                onSelectCategory(category)
                            }
                            .testTag("open_as_option_${category.name.lowercase(Locale.ROOT)}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = category.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = category.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Dialog for renaming a file or folder.
 */
@Composable
fun RenameFileDialog(
    currentName: String,
    onConfirmRename: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var inputName by remember(currentName) { mutableStateOf(currentName) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Rename",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = inputName,
                    onValueChange = {
                        inputName = it
                        errorMessage = null
                    },
                    label = { Text("New name") },
                    singleLine = true,
                    isError = errorMessage != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_file_input")
                )
                errorMessage?.let { err ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = inputName.trim()
                    if (trimmed.isEmpty() || trimmed.contains('/') || trimmed.contains('\\')) {
                        errorMessage = "Please enter a valid name."
                    } else {
                        onDismiss()
                        onConfirmRename(trimmed)
                    }
                },
                modifier = Modifier.testTag("confirm_rename_file_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Dialog for specifying a `.zip` archive filename before compressing one or more files.
 */
@Composable
fun CompressZipDialog(
    defaultZipName: String,
    itemCount: Int,
    onConfirmCompress: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var zipNameInput by remember(defaultZipName) { mutableStateOf(defaultZipName) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Compress to ZIP",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column {
                Text(
                    text = "Create a .zip archive containing $itemCount ${if (itemCount == 1) "item" else "items"}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = zipNameInput,
                    onValueChange = {
                        zipNameInput = it
                        errorMessage = null
                    },
                    label = { Text("Archive name (.zip)") },
                    singleLine = true,
                    isError = errorMessage != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compress_zip_name_input")
                )
                errorMessage?.let { err ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = zipNameInput.trim()
                    if (trimmed.isEmpty() || trimmed.contains('/') || trimmed.contains('\\')) {
                        errorMessage = "Enter a valid archive name."
                    } else {
                        onDismiss()
                        onConfirmCompress(trimmed)
                    }
                },
                modifier = Modifier.testTag("confirm_compress_zip_button")
            ) {
                Text("Compress")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Dialog displaying detailed properties for a file or folder.
 */
@Composable
fun FilePropertiesDialog(
    properties: FilePropertiesInfo,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Properties",
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PropertyDetailItem(label = "Name", value = properties.name)
                PropertyDetailItem(
                    label = "Size",
                    value = "${properties.formattedSize} (${properties.exactBytesFormatted})"
                )
                if (properties.isDirectory) {
                    PropertyDetailItem(label = "Contents", value = "${properties.itemCount} items")
                }
                PropertyDetailItem(label = "Type", value = properties.mimeType)
                PropertyDetailItem(label = "Modified", value = properties.formattedModifiedDate)
                PropertyDetailItem(label = "Folder", value = properties.parentFolder)
                PropertyDetailItem(label = "Full Path", value = properties.fullPath)
                PropertyDetailItem(label = "Access", value = properties.permissionsSummary)
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_properties_dialog_button")
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun PropertyDetailItem(
    label: String,
    value: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Safe Delete / Move to Recycle Bin choice dialog so users can move items to the 30-day Recycle Bin
 * or delete them permanently.
 */
@Composable
fun SafeDeleteConfirmDialog(
    title: String,
    subtitle: String,
    itemSummary: String,
    onMoveToTrash: () -> Unit,
    onDeletePermanently: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = itemSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onDeletePermanently()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_file_button")
                ) {
                    Text("Delete Forever")
                }

                Button(
                    onClick = {
                        onDismiss()
                        onMoveToTrash()
                    },
                    modifier = Modifier.testTag("move_to_trash_confirm_button")
                ) {
                    Text("Move to Recycle Bin")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_delete_file_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Dialog for creating a new text or code file with quick extension chips (`.txt`, `.md`, `.csv`, `.json`, `.html`)
 * and an optional initial content box.
 */
@Composable
fun CreateNewFileDialog(
    onConfirmCreateFile: (fileName: String, initialContent: String) -> Unit,
    onDismiss: () -> Unit
) {
    var fileNameInput by remember { mutableStateOf("notes.txt") }
    var initialContentInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val activeExtension = remember(fileNameInput) {
        val trimmed = fileNameInput.trim()
        if (trimmed.contains('.')) {
            "." + trimmed.substringAfterLast('.').lowercase(Locale.ROOT)
        } else {
            ".txt"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("create_new_file_dialog"),
        title = {
            Column {
                Text(
                    text = "Create New File",
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Choose a file name, format, and optional starting text",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fileNameInput,
                    onValueChange = {
                        fileNameInput = it
                        errorMessage = null
                    },
                    label = { Text("File name") },
                    placeholder = { Text("notes.txt") },
                    singleLine = true,
                    isError = errorMessage != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_file_name_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Quick format",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FileOperationsRepository.QUICK_CREATE_EXTENSIONS.forEach { ext ->
                            val isSelected = activeExtension == ext
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    fileNameInput = FileOperationsRepository.applyExtensionChip(
                                        currentInput = fileNameInput,
                                        extensionChip = ext
                                    )
                                    errorMessage = null
                                },
                                label = {
                                    Text(
                                        text = ext,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("create_file_ext_chip_${ext.removePrefix(".")}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = initialContentInput,
                    onValueChange = { initialContentInput = it },
                    label = { Text("Initial content (optional)") },
                    placeholder = { Text("Write notes, markdown, JSON, or code...") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_file_initial_content_input")
                )

                errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = fileNameInput.trim()
                    if (trimmed.isEmpty() || trimmed.contains('/') || trimmed.contains('\\')) {
                        errorMessage = "Please enter a valid file name."
                    } else {
                        onDismiss()
                        onConfirmCreateFile(trimmed, initialContentInput)
                    }
                },
                modifier = Modifier.testTag("confirm_create_file_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_create_file_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Clean 3D elevated dialog shown when tapping a `.zip` archive in Explorer or Archives category.
 * Offers "Extract Here", "Extract to Folder", and "Open with another app".
 */
@Composable
fun ZipExtractDialog(
    archiveName: String,
    formattedSize: String? = null,
    onExtractHere: () -> Unit,
    onExtractToFolder: () -> Unit,
    onOpenExternally: () -> Unit,
    onDismiss: () -> Unit
) {
    val archiveAmber = Color(0xFFF59E0B)
    val subfolderName = remember(archiveName) {
        File(archiveName).nameWithoutExtension.ifBlank { "Extracted" }
    }

    Dialog(onDismissRequest = onDismiss) {
        ThreeDElevatedCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("zip_extract_dialog"),
            shape = RoundedCornerShape(26.dp),
            accentTint = archiveAmber,
            containerColor = MaterialTheme.colorScheme.surface,
            elevation = 16.dp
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
                        icon = Icons.Default.FolderZip,
                        accentColor = archiveAmber,
                        orbSize = 52.dp,
                        iconSize = 26.dp,
                        cornerRadius = 16.dp,
                        contentDescription = "ZIP Archive"
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = archiveName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = buildString {
                                append("ZIP archive")
                                if (!formattedSize.isNullOrBlank()) {
                                    append(" • ")
                                    append(formattedSize)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Target folder preview pod
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Unarchive,
                            contentDescription = null,
                            tint = archiveAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Extracts into folder \"$subfolderName/\"",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Primary action: Extract Here
                ThreeDPrimaryButton(
                    onClick = {
                        onDismiss()
                        onExtractHere()
                    },
                    primaryColor = archiveAmber,
                    secondaryColor = Color(0xFFD97706),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("zip_extract_here_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Unarchive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Extract Here",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Secondary action: Extract to Folder
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onExtractToFolder()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("zip_extract_to_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Extract to Folder",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenExternally()
                        },
                        modifier = Modifier.testTag("zip_open_external_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open with another app")
                    }

                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("zip_extract_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

/**
 * Lightweight modal progress dialog displayed while extracting a `.zip` archive on `Dispatchers.IO`.
 */
@Composable
fun ZipExtractingProgressDialog(
    archiveName: String,
    extractedCount: Int,
    currentEntryName: String
) {
    val archiveAmber = Color(0xFFF59E0B)
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        ThreeDElevatedCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("zip_extracting_progress_dialog"),
            shape = RoundedCornerShape(24.dp),
            accentTint = archiveAmber,
            containerColor = MaterialTheme.colorScheme.surface,
            elevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = archiveAmber,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Extracting archive...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = archiveName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = archiveAmber,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Text(
                    text = if (currentEntryName.isNotBlank()) {
                        "$extractedCount files extracted • $currentEntryName"
                    } else {
                        "Preparing files..."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
