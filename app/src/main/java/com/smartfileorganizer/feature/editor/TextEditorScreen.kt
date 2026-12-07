package com.smartfileorganizer.feature.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartfileorganizer.core.ui.components.ThreeDElevatedCard
import com.smartfileorganizer.data.fileops.FileOperationsRepository
import com.smartfileorganizer.data.scanner.FileScannerRepository
import kotlinx.coroutines.launch
import java.io.File

/**
 * Built-in Lightweight Text & Code File Editor Screen (`AppRoute.TEXT_EDITOR`).
 * Features:
 * - Top App Bar showing filename, live unsaved-changes badge, and a prominent "Save" button.
 * - Full-screen scrollable monospace editor inside a 3D tactile container.
 * - Real-time character count, line count, and UTF-8 size footer.
 * - Unsaved changes confirmation dialog if the user presses Back without saving.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextEditorScreen(
    filePath: String,
    fileOpsRepository: FileOperationsRepository = remember { FileOperationsRepository() },
    onFileSaved: () -> Unit = {},
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val fileName = remember(filePath) {
        File(filePath).name.ifBlank { "Untitled.txt" }
    }

    var isLoading by remember(filePath) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var loadError by remember(filePath) { mutableStateOf<String?>(null) }
    var savedContent by remember(filePath) { mutableStateOf("") }
    var editorContent by remember(filePath) { mutableStateOf("") }
    var showUnsavedChangesDialog by remember { mutableStateOf(false) }

    val hasUnsavedChanges = !isLoading && loadError == null && editorContent != savedContent

    val lineCount = remember(editorContent) {
        if (editorContent.isEmpty()) 1 else editorContent.count { it == '\n' } + 1
    }
    val charCount = editorContent.length
    val byteSizeFormatted = remember(editorContent) {
        FileScannerRepository.formatFileSize(editorContent.toByteArray(Charsets.UTF_8).size.toLong())
    }

    fun handleAttemptBack() {
        if (hasUnsavedChanges) {
            showUnsavedChangesDialog = true
        } else {
            onBackClick()
        }
    }

    fun performSave(exitAfterSave: Boolean = false) {
        if (isSaving) return
        isSaving = true
        coroutineScope.launch {
            val ok = fileOpsRepository.saveTextFile(
                context = context,
                filePath = filePath,
                content = editorContent
            )
            isSaving = false
            if (ok) {
                savedContent = editorContent
                onFileSaved()
                if (exitAfterSave) {
                    onBackClick()
                } else {
                    snackbarHostState.showSnackbar("Saved \"$fileName\"")
                }
            } else {
                snackbarHostState.showSnackbar("Could not save changes to \"$fileName\"")
            }
        }
    }

    BackHandler {
        handleAttemptBack()
    }

    LaunchedEffect(filePath) {
        isLoading = true
        loadError = null
        val loaded = fileOpsRepository.readTextFile(filePath)
        if (loaded != null) {
            savedContent = loaded
            editorContent = loaded
        } else {
            loadError = "Unable to open \"$fileName\" for editing."
        }
        isLoading = false
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("text_editor_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = fileName,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("text_editor_file_title")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        color = if (hasUnsavedChanges) {
                                            Color(0xFFF59E0B)
                                        } else {
                                            Color(0xFF10B981)
                                        },
                                        shape = CircleShape
                                    )
                            )
                            Text(
                                text = if (hasUnsavedChanges) "Unsaved changes" else "Saved",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasUnsavedChanges) {
                                    Color(0xFFF59E0B)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.testTag("text_editor_status_subtitle")
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { handleAttemptBack() },
                        modifier = Modifier.testTag("text_editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate Back"
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = { performSave(exitAfterSave = false) },
                        enabled = !isLoading && loadError == null && !isSaving,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .testTag("text_editor_save_button")
                    ) {
                        Icon(
                            imageVector = if (hasUnsavedChanges) Icons.Default.Save else Icons.Default.Check,
                            contentDescription = "Save File",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Save",
                            fontWeight = FontWeight.Bold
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                loadError != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = loadError ?: "Could not load file.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThreeDElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            shape = RoundedCornerShape(20.dp),
                            accentTint = MaterialTheme.colorScheme.primary,
                            elevation = 8.dp
                        ) {
                            OutlinedTextField(
                                value = editorContent,
                                onValueChange = { editorContent = it },
                                placeholder = {
                                    Text(
                                        text = "Start typing...",
                                        fontFamily = FontFamily.Monospace
                                    )
                                },
                                textStyle = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent
                                ),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                                    .testTag("text_editor_content_input")
                            )
                        }

                        // Character & Line count footer bar
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("text_editor_stats_footer")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "$lineCount ${if (lineCount == 1) "line" else "lines"} • $charCount ${if (charCount == 1) "char" else "chars"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Text(
                                    text = "UTF-8 • $byteSizeFormatted",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUnsavedChangesDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedChangesDialog = false },
            modifier = Modifier.testTag("text_editor_unsaved_dialog"),
            title = {
                Text(
                    text = "Save changes to \"$fileName\"?",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = "You have unsaved edits in this file. Would you like to save them before closing?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            showUnsavedChangesDialog = false
                            onBackClick()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("text_editor_discard_button")
                    ) {
                        Text("Discard")
                    }

                    Button(
                        onClick = {
                            showUnsavedChangesDialog = false
                            performSave(exitAfterSave = true)
                        },
                        modifier = Modifier.testTag("text_editor_save_and_exit_button")
                    ) {
                        Text("Save")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showUnsavedChangesDialog = false },
                    modifier = Modifier.testTag("text_editor_cancel_unsaved_button")
                ) {
                    Text("Keep Editing")
                }
            }
        )
    }
}
