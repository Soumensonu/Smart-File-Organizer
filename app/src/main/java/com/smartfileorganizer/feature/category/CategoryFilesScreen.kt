package com.smartfileorganizer.feature.category

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smartfileorganizer.core.utils.FileActionHelper
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import com.smartfileorganizer.feature.home.getCategoryUiModelById
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Supported sort modes for files inside a category.
 */
enum class CategoryFileSortOption(val label: String) {
    NEWEST_FIRST("Newest First"),
    OLDEST_FIRST("Oldest First"),
    LARGEST_SIZE("Largest Size"),
    NAME_ASC("Name (A–Z)")
}

/**
 * Pure helper that filters [files] by [searchQuery] (case-insensitive substring match on filename)
 * and sorts the matching files according to [sortOption].
 */
fun filterAndSortCategoryFiles(
    files: List<ScannedFile>,
    searchQuery: String,
    sortOption: CategoryFileSortOption
): List<ScannedFile> {
    val trimmedQuery = searchQuery.trim()
    val filtered = if (trimmedQuery.isEmpty()) {
        files
    } else {
        files.filter { file ->
            file.name.contains(trimmedQuery, ignoreCase = true)
        }
    }

    return when (sortOption) {
        CategoryFileSortOption.NEWEST_FIRST ->
            filtered.sortedWith(
                compareByDescending<ScannedFile> { it.lastModified }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )

        CategoryFileSortOption.OLDEST_FIRST ->
            filtered.sortedWith(
                compareBy<ScannedFile> { it.lastModified }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )

        CategoryFileSortOption.LARGEST_SIZE ->
            filtered.sortedWith(
                compareByDescending<ScannedFile> { it.sizeBytes }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )

        CategoryFileSortOption.NAME_ASC ->
            filtered.sortedWith(
                compareBy<ScannedFile> { it.name.lowercase(Locale.ROOT) }
                    .thenByDescending { it.lastModified }
            )
    }
}

/**
 * Screen displaying all scanned files belonging to a specific [categoryId].
 * Features:
 * - Top App Bar with Category Name, file count subtitle, and back navigation button
 * - Inline real-time Search bar (`OutlinedTextField`) with clear `X` button
 * - Sort chip selector supporting Newest First, Oldest First, Largest Size, and Name (A–Z)
 * - Tapping a file row opens the file via [FileActionHelper.openFile]
 * - Share icon button ([FileActionHelper.shareFile]) alongside Delete icon button
 * - Mandatory AlertDialog confirmation before deleting a file
 * - Clean Empty State when 0 files exist in the category or no files match the search query
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryFilesScreen(
    categoryId: String,
    files: List<ScannedFile>,
    onBackClick: () -> Unit,
    onDeleteFile: (ScannedFile, (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)

    val context = LocalContext.current
    val categoryMeta = remember(categoryId, files.size) {
        getCategoryUiModelById(categoryId = categoryId, fileCount = files.size)
    }

    var searchQuery by rememberSaveable(categoryId) { mutableStateOf("") }
    var selectedSortOption by rememberSaveable(categoryId) {
        mutableStateOf(CategoryFileSortOption.NEWEST_FIRST)
    }
    var filePendingDeletion by remember { mutableStateOf<ScannedFile?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val totalCategorySizeBytes = remember(files) {
        files.sumOf { it.sizeBytes }
    }

    val displayedFiles = remember(files, searchQuery, selectedSortOption) {
        filterAndSortCategoryFiles(
            files = files,
            searchQuery = searchQuery,
            sortOption = selectedSortOption
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("category_files_screen_$categoryId"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = categoryMeta.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${files.size} files • ${FileScannerRepository.formatFileSize(totalCategorySizeBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("category_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate Back"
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
            if (files.isEmpty()) {
                CategoryEmptyState(
                    categoryName = categoryMeta.name,
                    extensionsHint = categoryMeta.extensionsHint,
                    accentColor = categoryMeta.accentColor
                )
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = 700.dp)
                        .fillMaxSize()
                ) {
                    CategorySearchAndSortControls(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        onClearSearch = { searchQuery = "" },
                        selectedSortOption = selectedSortOption,
                        onSortOptionSelected = { selectedSortOption = it },
                        accentColor = categoryMeta.accentColor,
                        resultCount = displayedFiles.size,
                        totalCount = files.size
                    )

                    if (displayedFiles.isEmpty()) {
                        SearchNoResultsEmptyState(
                            searchQuery = searchQuery,
                            onClearSearch = { searchQuery = "" }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("category_files_list"),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 8.dp,
                                bottom = 20.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(
                                items = displayedFiles,
                                key = { it.id }
                            ) { file ->
                                ScannedFileListItem(
                                    file = file,
                                    categoryIcon = categoryMeta.icon,
                                    accentColor = categoryMeta.accentColor,
                                    onOpenClick = {
                                        val result = FileActionHelper.openFile(context, file.path)
                                        if (!result.isSuccess && result.errorMessage != null) {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(result.errorMessage)
                                            }
                                        }
                                    },
                                    onShareClick = {
                                        val result = FileActionHelper.shareFile(context, file.path)
                                        if (!result.isSuccess && result.errorMessage != null) {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(result.errorMessage)
                                            }
                                        }
                                    },
                                    onDeleteClick = {
                                        filePendingDeletion = file
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Strict UX Rule: AlertDialog confirmation before deleting the file from storage
    filePendingDeletion?.let { targetFile ->
        AlertDialog(
            onDismissRequest = { filePendingDeletion = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Delete Confirmation Warning",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Delete File?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Are you sure you want to permanently delete this file?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = targetFile.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${FileScannerRepository.formatFileSize(targetFile.sizeBytes)} • ${targetFile.path}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val fileToRemove = targetFile
                        filePendingDeletion = null
                        onDeleteFile(fileToRemove) { deleted ->
                            coroutineScope.launch {
                                if (deleted) {
                                    snackbarHostState.showSnackbar("Deleted \"${fileToRemove.name}\"")
                                } else {
                                    snackbarHostState.showSnackbar("Could not delete \"${fileToRemove.name}\"")
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_file_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { filePendingDeletion = null },
                    modifier = Modifier.testTag("cancel_delete_file_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CategorySearchAndSortControls(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    selectedSortOption: CategoryFileSortOption,
    onSortOptionSelected: (CategoryFileSortOption) -> Unit,
    accentColor: Color,
    resultCount: Int,
    totalCount: Int
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("category_search_input"),
            placeholder = {
                Text(
                    text = "Search files by name...",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search files"
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = onClearSearch,
                        modifier = Modifier.testTag("category_search_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search query"
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Sort,
                contentDescription = "Sort options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )

            CategoryFileSortOption.entries.forEach { option ->
                val isSelected = option == selectedSortOption
                FilterChip(
                    selected = isSelected,
                    onClick = { onSortOptionSelected(option) },
                    label = {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor.copy(alpha = 0.16f),
                        selectedLabelColor = accentColor
                    ),
                    modifier = Modifier.testTag("sort_chip_${option.name.lowercase(Locale.ROOT)}")
                )
            }
        }

        if (searchQuery.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Showing $resultCount of $totalCount files",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ScannedFileListItem(
    file: ScannedFile,
    categoryIcon: ImageVector,
    accentColor: Color,
    onOpenClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenClick)
            .testTag("scanned_file_item_${file.name}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${FileScannerRepository.formatFileSize(file.sizeBytes)} • ${FileScannerRepository.formatLastModifiedDate(file.lastModified)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(
                onClick = onShareClick,
                modifier = Modifier.testTag("share_file_button_${file.name}")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Share ${file.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.testTag("delete_file_button_${file.name}")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete ${file.name}",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun SearchNoResultsEmptyState(
    searchQuery: String,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp)
            .testTag("category_search_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.SearchOff,
            contentDescription = "No matching files",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "No matching files",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "No files in this category match \"$searchQuery\".",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = onClearSearch,
            modifier = Modifier.testTag("clear_search_empty_button")
        ) {
            Text("Clear Search")
        }
    }
}

@Composable
private fun CategoryEmptyState(
    categoryName: String,
    extensionsHint: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp)
            .testTag("category_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.FolderOpen,
                contentDescription = "No files found",
                tint = accentColor,
                modifier = Modifier.size(42.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "No $categoryName Found",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (extensionsHint.isNotBlank()) {
                "No files matching ($extensionsHint) were found on your device storage."
            } else {
                "No files were found in this category on your device storage."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
