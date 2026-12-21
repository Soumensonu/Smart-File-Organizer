package com.smartfileorganizer.core.ui.components

import android.os.Environment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.smartfileorganizer.data.preferences.QuickMoveDestination
import com.smartfileorganizer.data.preferences.QuickMovePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Mode for [FolderPickerDialog] controlling title and primary CTA label.
 */
enum class FolderPickerActionMode(
    val title: String,
    val primaryActionText: String
) {
    COPY(
        title = "Copy to Folder",
        primaryActionText = "Copy Here"
    ),
    MOVE(
        title = "Move to Folder",
        primaryActionText = "Move Here"
    ),
    EXTRACT(
        title = "Extract Archive To",
        primaryActionText = "Extract Here"
    )
}

/**
 * Interactive folder browser dialog starting at [Environment.getExternalStorageDirectory] ("Internal Storage")
 * with:
 * - Prominent 3D **Quick Destinations** section at the top during Move and Copy actions (pinned folders + direct subfolders)
 *   for instant one-tap moving/copying.
 * - Pin/Star toggles on both the active folder bar and individual folder rows.
 * - Breadcrumb / Up navigation, a "New Folder" creation button, and a dynamic action button
 *   ("Copy Here", "Move Here", or "Extract Here").
 */
@Composable
fun FolderPickerDialog(
    mode: FolderPickerActionMode,
    itemCount: Int = 1,
    initialDirectoryPath: String? = null,
    quickMovePreferences: QuickMovePreferences? = null,
    onConfirmDestination: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val resolvedQuickMovePrefs = remember(context, quickMovePreferences) {
        quickMovePreferences ?: QuickMovePreferences(context)
    }

    val rootDir = remember {
        runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
            ?: File("/storage/emulated/0")
    }
    val rootPath = rootDir.absolutePath

    var currentDirPath by remember {
        val startDir = initialDirectoryPath?.let { File(it) }
        mutableStateOf(
            if (startDir != null && startDir.exists() && startDir.isDirectory) {
                startDir.absolutePath
            } else {
                rootPath
            }
        )
    }

    var subfolders by remember { mutableStateOf<List<File>>(emptyList()) }
    var pinnedPaths by remember { mutableStateOf(resolvedQuickMovePrefs.getPinnedFolders()) }
    var quickDestinations by remember { mutableStateOf<List<QuickMoveDestination>>(emptyList()) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderNameInput by remember { mutableStateOf("") }
    var createFolderError by remember { mutableStateOf<String?>(null) }

    val showQuickDestinations = mode == FolderPickerActionMode.MOVE || mode == FolderPickerActionMode.COPY
    val isCurrentPinned = remember(currentDirPath, pinnedPaths) {
        val normalizedCurrent = QuickMovePreferences.normalizePath(currentDirPath)
        pinnedPaths.any { QuickMovePreferences.normalizePath(it) == normalizedCurrent }
    }

    LaunchedEffect(currentDirPath, refreshTrigger) {
        subfolders = withContext(Dispatchers.IO) {
            val dir = File(currentDirPath)
            val children = runCatching { dir.listFiles() }.getOrNull().orEmpty()
            children
                .filter { it.isDirectory && !it.name.startsWith(".") }
                .sortedBy { it.name.lowercase(Locale.ROOT) }
        }
    }

    LaunchedEffect(pinnedPaths, refreshTrigger, showQuickDestinations) {
        if (showQuickDestinations) {
            quickDestinations = withContext(Dispatchers.IO) {
                QuickMovePreferences.resolveQuickMoveDestinations(pinnedPaths, includeMissing = false)
            }
        }
    }

    val isAtRoot = currentDirPath == rootPath || !currentDirPath.startsWith(rootPath)
    val readableBreadcrumb = remember(currentDirPath, rootPath) {
        if (currentDirPath == rootPath) {
            "Internal Storage"
        } else {
            "Internal Storage" + currentDirPath.removePrefix(rootPath).replace("/", " › ")
        }
    }

    val starAmber = Color(0xFFF59E0B)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("folder_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$itemCount ${if (itemCount == 1) "item" else "items"} selected",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            newFolderNameInput = ""
                            createFolderError = null
                            showCreateFolderDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("folder_picker_new_folder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CreateNewFolder,
                            contentDescription = "New Folder",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "New Folder",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Prominent Quick Destinations Section (Move / Copy modes)
                if (showQuickDestinations) {
                    Spacer(modifier = Modifier.height(12.dp))
                    QuickDestinationsSection(
                        mode = mode,
                        destinations = quickDestinations,
                        onInstantSelect = { targetPath -> onConfirmDestination(targetPath) },
                        onUnpinFolder = { targetPath ->
                            resolvedQuickMovePrefs.unpinFolder(targetPath)
                            pinnedPaths = resolvedQuickMovePrefs.getPinnedFolders()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Browse All Folders Header
                if (showQuickDestinations) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Browse All Folders",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Current Path Breadcrumb, Up Navigation & Pin Toggle Bar
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isAtRoot) {
                            IconButton(
                                onClick = {
                                    val parent = File(currentDirPath).parentFile
                                    currentDirPath = if (parent != null && parent.absolutePath.startsWith(rootPath)) {
                                        parent.absolutePath
                                    } else {
                                        rootPath
                                    }
                                },
                                modifier = Modifier.testTag("folder_picker_up_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Go Up One Folder",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = readableBreadcrumb,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }

                        // Pin / Unpin current folder toggle
                        if (showQuickDestinations) {
                            IconButton(
                                onClick = {
                                    resolvedQuickMovePrefs.togglePinFolder(currentDirPath)
                                    pinnedPaths = resolvedQuickMovePrefs.getPinnedFolders()
                                },
                                modifier = Modifier.testTag("folder_picker_pin_current_button")
                            ) {
                                Icon(
                                    imageVector = if (isCurrentPinned) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = if (isCurrentPinned) "Unpin folder" else "Pin folder to Quick Destinations",
                                    tint = if (isCurrentPinned) starAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Subfolders List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = if (showQuickDestinations && quickDestinations.isNotEmpty()) 230.dp else 300.dp)
                        .testTag("folder_picker_list"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (subfolders.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No subfolders inside this directory.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(
                            items = subfolders,
                            key = { it.absolutePath },
                            contentType = { "subfolder_item" }
                        ) { folder ->
                            val isPinned = pinnedPaths.any {
                                QuickMovePreferences.normalizePath(it) ==
                                    QuickMovePreferences.normalizePath(folder.absolutePath)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { currentDirPath = folder.absolutePath }
                                    .testTag("folder_picker_item_${folder.name}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = starAmber,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (showQuickDestinations) {
                                        IconButton(
                                            onClick = {
                                                resolvedQuickMovePrefs.togglePinFolder(folder.absolutePath)
                                                pinnedPaths = resolvedQuickMovePrefs.getPinnedFolders()
                                            },
                                            modifier = Modifier.testTag("folder_picker_pin_item_${folder.name}")
                                        ) {
                                            Icon(
                                                imageVector = if (isPinned) Icons.Default.Star else Icons.Default.StarBorder,
                                                contentDescription = if (isPinned) "Unpin ${folder.name}" else "Pin ${folder.name}",
                                                tint = if (isPinned) starAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Open folder",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(14.dp))

                // Bottom Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("folder_picker_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = { onConfirmDestination(currentDirPath) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("folder_picker_confirm_button")
                    ) {
                        Text(
                            text = mode.primaryActionText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    // Inline Create New Folder Sub-Dialog
    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = {
                Text(
                    text = "New Folder",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = newFolderNameInput,
                        onValueChange = {
                            newFolderNameInput = it
                            createFolderError = null
                        },
                        label = { Text("Folder name") },
                        singleLine = true,
                        isError = createFolderError != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_folder_name_input")
                    )
                    createFolderError?.let { err ->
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
                        val trimmed = newFolderNameInput.trim()
                        if (trimmed.isEmpty() || trimmed.contains('/') || trimmed.contains('\\')) {
                            createFolderError = "Enter a valid folder name."
                        } else {
                            val candidate = File(currentDirPath, trimmed)
                            if (candidate.exists()) {
                                createFolderError = "A folder with this name already exists."
                            } else if (candidate.mkdirs()) {
                                showCreateFolderDialog = false
                                currentDirPath = candidate.absolutePath
                                refreshTrigger++
                            } else {
                                createFolderError = "Could not create folder."
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_create_folder_button")
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun QuickDestinationsSection(
    mode: FolderPickerActionMode,
    destinations: List<QuickMoveDestination>,
    onInstantSelect: (String) -> Unit,
    onUnpinFolder: (String) -> Unit
) {
    val starAmber = Color(0xFFF59E0B)
    val actionVerb = if (mode == FolderPickerActionMode.MOVE) "Move" else "Copy"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_destinations_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = null,
                tint = starAmber,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Quick Destinations",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.weight(1f))
            if (destinations.isNotEmpty()) {
                Text(
                    text = "Tap to $actionVerb",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (destinations.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.StarBorder,
                        contentDescription = null,
                        tint = starAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Tap the star on any folder to pin it for one-tap ${actionVerb.lowercase(Locale.ROOT)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 160.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val visibleDestinations = destinations.take(4)
                visibleDestinations.forEach { dest ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThreeDElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_destination_card_${dest.name}"),
                            shape = RoundedCornerShape(14.dp),
                            accentTint = starAmber,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            elevation = 6.dp,
                            onClick = { onInstantSelect(dest.path) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ThreeDIconOrb(
                                    icon = Icons.Default.Folder,
                                    accentColor = starAmber,
                                    orbSize = 34.dp,
                                    iconSize = 18.dp,
                                    cornerRadius = 10.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dest.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$actionVerb here instantly",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { onUnpinFolder(dest.path) },
                                    modifier = Modifier.testTag("quick_destination_unpin_${dest.name}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "Unpin ${dest.name}",
                                        tint = starAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Direct subfolder quick chips for instant one-tap move/copy
                        if (dest.subfolders.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(start = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                dest.subfolders.take(8).forEach { sub ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        tonalElevation = 3.dp,
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onInstantSelect(sub.absolutePath) }
                                            .testTag("quick_destination_subfolder_${sub.name}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Folder,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = sub.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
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
}
