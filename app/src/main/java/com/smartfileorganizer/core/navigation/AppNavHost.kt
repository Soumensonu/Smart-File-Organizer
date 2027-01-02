package com.smartfileorganizer.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smartfileorganizer.core.permissions.StoragePermissionGate
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.feature.category.CategoryFilesScreen
import com.smartfileorganizer.feature.cleaner.StorageCleanerScreen
import com.smartfileorganizer.feature.document.DocumentViewerScreen
import com.smartfileorganizer.feature.duplicates.DuplicatesScreen
import com.smartfileorganizer.feature.duplicates.DuplicatesViewModel
import com.smartfileorganizer.feature.editor.TextEditorScreen
import com.smartfileorganizer.feature.explorer.StorageExplorerScreen
import com.smartfileorganizer.feature.home.HomeScreen
import com.smartfileorganizer.feature.home.HomeViewModel
import com.smartfileorganizer.feature.media.AudioPlaybackService
import com.smartfileorganizer.feature.media.InAppAudioPlayerScreen
import com.smartfileorganizer.feature.media.InAppVideoPlayerScreen
import com.smartfileorganizer.feature.organize.OrganizePreviewScreen
import com.smartfileorganizer.feature.organize.OrganizeViewModel
import com.smartfileorganizer.feature.recent.RecentFilesScreen
import com.smartfileorganizer.feature.trash.TrashScreen
import com.smartfileorganizer.feature.whatsapp.WhatsAppCleanerScreen
import java.net.URLDecoder

/**
 * Root Navigation Host for Smart File Organizer.
 * Integrates the StoragePermissionGate, HomeViewModel, HomeScreen, CategoryFilesScreen,
 * OrganizePreviewScreen, DuplicatesScreen, StorageExplorerScreen, StorageCleanerScreen,
 * WhatsAppCleanerScreen, and TrashScreen.
 */
@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: String = AppRoute.HOME,
    homeViewModel: HomeViewModel = viewModel(),
    organizeViewModel: OrganizeViewModel = viewModel(),
    duplicatesViewModel: DuplicatesViewModel = viewModel()
) {
    val context = LocalContext.current
    val navActions = remember(navController) { NavigationActions(navController) }
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val organizeUiState by organizeViewModel.uiState.collectAsStateWithLifecycle()
    val duplicatesUiState by duplicatesViewModel.uiState.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(AppRoute.HOME) {
            StoragePermissionGate(
                onPermissionGrantedContent = {
                    HomeScreen(
                        uiState = homeUiState,
                        onInitialLoad = { homeViewModel.triggerInitialScanIfNeeded() },
                        onRefreshScan = { homeViewModel.scanFiles() },
                        onCategoryClick = { categoryId ->
                            navActions.navigateToCategoryFiles(categoryId)
                        },
                        onScanAndOrganizeClick = {
                            navActions.navigateToOrganizePreview()
                        },
                        onFindDuplicatesClick = {
                            navActions.navigateToDuplicates()
                        },
                        onBrowseStorageClick = {
                            navActions.navigateToExplorer()
                        },
                        onOpenExplorerAtPath = { targetPath ->
                            navActions.navigateToExplorer(targetPath)
                        },
                        onLargeFilesCleanerClick = {
                            navActions.navigateToCleaner()
                        },
                        onWhatsAppCleanerClick = {
                            navActions.navigateToWhatsAppCleaner()
                        },
                        onRecycleBinClick = {
                            navActions.navigateToTrash()
                        },
                        onRecentFilesClick = {
                            navActions.navigateToRecentFiles()
                        },
                        onOpenTextEditor = { filePath ->
                            navActions.navigateToTextEditor(filePath)
                        },
                        onOpenVideoPlayer = { filePath ->
                            navActions.navigateToVideoPlayer(filePath)
                        },
                        onOpenAudioPlayer = { startPath, playlist ->
                            AudioPlaybackService.playPlaylist(context, playlist, startPath)
                            navActions.navigateToAudioPlayer(startPath)
                        },
                        onOpenPdfViewer = { filePath ->
                            navActions.navigateToPdfViewer(filePath)
                        },
                        lastMovedRecords = organizeUiState.lastMovedRecords,
                        isUndoingOrganization = organizeUiState.isUndoing,
                        onUndoLastOrganization = { onUndoFinished ->
                            organizeViewModel.undoLastOrganization(context) { undoResult ->
                                homeViewModel.scanFiles()
                                onUndoFinished(undoResult)
                            }
                        }
                    )
                }
            )
        }

        composable(
            route = AppRoute.CATEGORY_FILES,
            arguments = listOf(
                navArgument(AppRoute.ARG_CATEGORY_ID) {
                    type = NavType.StringType
                    defaultValue = FileScannerRepository.CATEGORY_IMAGES
                }
            )
        ) { backStackEntry ->
            val categoryId = backStackEntry.arguments?.getString(AppRoute.ARG_CATEGORY_ID)
                ?: FileScannerRepository.CATEGORY_IMAGES
            val categoryFiles = homeUiState.scannedFilesByCategory[categoryId].orEmpty()

            CategoryFilesScreen(
                categoryId = categoryId,
                files = categoryFiles,
                onBackClick = { navActions.navigateBack() },
                onDeleteFile = { file, onResult ->
                    homeViewModel.deleteScannedFile(file, onResult)
                },
                onDeleteMultipleFiles = { filesToRemove, onBatchResult ->
                    homeViewModel.deleteMultipleScannedFiles(filesToRemove, onBatchResult)
                },
                onMoveFileToTrash = { file, onResult ->
                    homeViewModel.moveScannedFileToTrash(context, file, onResult)
                },
                onMoveMultipleFilesToTrash = { filesToTrash, onBatchResult ->
                    homeViewModel.moveMultipleScannedFilesToTrash(context, filesToTrash, onBatchResult)
                },
                onOpenTextEditor = { filePath ->
                    navActions.navigateToTextEditor(filePath)
                },
                onOpenVideoPlayer = { filePath ->
                    navActions.navigateToVideoPlayer(filePath)
                },
                onOpenAudioPlayer = { startPath, playlist ->
                    AudioPlaybackService.playPlaylist(context, playlist, startPath)
                    navActions.navigateToAudioPlayer(startPath)
                },
                onOpenPdfViewer = { filePath ->
                    navActions.navigateToPdfViewer(filePath)
                },
                onRefreshScan = {
                    homeViewModel.scanFiles()
                }
            )
        }

        composable(AppRoute.ORGANIZE_PREVIEW) {
            OrganizePreviewScreen(
                uiState = organizeUiState,
                onLoadPlan = {
                    organizeViewModel.loadOrganizationPlan(homeUiState.scannedFilesByCategory)
                },
                onToggleItemSelection = { fileId ->
                    organizeViewModel.toggleItemSelection(fileId)
                },
                onSelectAll = { organizeViewModel.selectAll() },
                onDeselectAll = { organizeViewModel.deselectAll() },
                onConfirmOrganize = { ctx ->
                    organizeViewModel.executeOrganization(ctx)
                },
                onBackClick = {
                    navActions.navigateBack()
                },
                onOrganizationCompleteDone = {
                    organizeViewModel.clearOrganizationResult()
                    homeViewModel.scanFiles()
                    navActions.navigateBack()
                }
            )
        }

        composable(AppRoute.DUPLICATES) {
            DuplicatesScreen(
                uiState = duplicatesUiState,
                onAnalyzeDuplicates = {
                    duplicatesViewModel.analyzeDuplicates(homeUiState.scannedFilesByCategory)
                },
                onToggleFileSelection = { fileId ->
                    duplicatesViewModel.toggleDuplicateSelection(fileId)
                },
                onSelectSmartDefaults = {
                    duplicatesViewModel.selectSmartDuplicates()
                },
                onClearSelection = {
                    duplicatesViewModel.clearSelection()
                },
                onConfirmDeleteDuplicates = { onDeletedCallback ->
                    duplicatesViewModel.deleteSelectedDuplicates { deletedCount, freedBytes ->
                        homeViewModel.scanFiles()
                        onDeletedCallback(deletedCount, freedBytes)
                    }
                },
                onBackClick = {
                    homeViewModel.scanFiles()
                    navActions.navigateBack()
                }
            )
        }

        composable(AppRoute.TRASH) {
            TrashScreen(
                trashedFiles = homeUiState.trashedFiles,
                onRefreshTrash = { homeViewModel.refreshTrash() },
                onRestoreFiles = { ids, onResult ->
                    homeViewModel.restoreFromTrash(context, ids, onResult)
                },
                onDeletePermanently = { ids, onResult ->
                    homeViewModel.deleteFromTrashPermanently(ids, onResult)
                },
                onEmptyTrash = { onResult ->
                    homeViewModel.emptyTrash(onResult)
                },
                onBackClick = {
                    navActions.navigateBack()
                }
            )
        }

        composable(
            route = AppRoute.EXPLORER,
            arguments = listOf(
                navArgument(AppRoute.ARG_INITIAL_PATH) {
                    type = NavType.StringType
                    defaultValue = ""
                    nullable = true
                }
            )
        ) { backStackEntry ->
            val rawInitPath = backStackEntry.arguments?.getString(AppRoute.ARG_INITIAL_PATH).orEmpty()
            val decodedInitPath = remember(rawInitPath) {
                if (rawInitPath.isBlank()) null
                else runCatching { URLDecoder.decode(rawInitPath, Charsets.UTF_8.name()) }.getOrDefault(rawInitPath)
            }
            StorageExplorerScreen(
                initialDirectoryPath = decodedInitPath,
                onOpenTextEditor = { filePath ->
                    navActions.navigateToTextEditor(filePath)
                },
                onOpenVideoPlayer = { filePath ->
                    navActions.navigateToVideoPlayer(filePath)
                },
                onOpenAudioPlayer = { startPath, playlist ->
                    AudioPlaybackService.playPlaylist(context, playlist, startPath)
                    navActions.navigateToAudioPlayer(startPath)
                },
                onOpenPdfViewer = { filePath ->
                    navActions.navigateToPdfViewer(filePath)
                },
                onStorageMutated = {
                    homeViewModel.scanFiles()
                },
                onBackClick = {
                    navActions.navigateBack()
                }
            )
        }

        composable(AppRoute.CLEANER) {
            val allFiles = remember(homeUiState.scannedFilesByCategory) {
                homeUiState.scannedFilesByCategory.values.flatten()
            }
            StorageCleanerScreen(
                allScannedFiles = allFiles,
                onMoveFilesToTrash = { files, onResult ->
                    homeViewModel.moveMultipleScannedFilesToTrash(context, files, onResult)
                },
                onDeleteFilesPermanently = { files, onResult ->
                    homeViewModel.deleteMultipleScannedFiles(files, onResult)
                },
                onBackClick = {
                    navActions.navigateBack()
                }
            )
        }

        composable(AppRoute.WHATSAPP_CLEANER) {
            WhatsAppCleanerScreen(
                onMoveFilesToTrash = { files, onResult ->
                    homeViewModel.moveMultipleScannedFilesToTrash(context, files, onResult)
                },
                onDeleteFilesPermanently = { files, onResult ->
                    homeViewModel.deleteMultipleScannedFiles(files, onResult)
                },
                onBackClick = {
                    navActions.navigateBack()
                }
            )
        }

        composable(AppRoute.RECENT_FILES) {
            val allFiles = remember(homeUiState.scannedFilesByCategory) {
                homeUiState.scannedFilesByCategory.values.flatten()
            }
            RecentFilesScreen(
                allScannedFiles = allFiles,
                onBackClick = { navActions.navigateBack() },
                onDeleteFile = { file, onResult ->
                    homeViewModel.deleteScannedFile(file, onResult)
                },
                onMoveFileToTrash = { file, onResult ->
                    homeViewModel.moveScannedFileToTrash(context, file, onResult)
                },
                onOpenTextEditor = { filePath ->
                    navActions.navigateToTextEditor(filePath)
                },
                onOpenVideoPlayer = { filePath ->
                    navActions.navigateToVideoPlayer(filePath)
                },
                onOpenAudioPlayer = { startPath, playlist ->
                    AudioPlaybackService.playPlaylist(context, playlist, startPath)
                    navActions.navigateToAudioPlayer(startPath)
                },
                onOpenPdfViewer = { filePath ->
                    navActions.navigateToPdfViewer(filePath)
                },
                onRefreshScan = {
                    homeViewModel.scanFiles()
                }
            )
        }

        composable(
            route = AppRoute.TEXT_EDITOR,
            arguments = listOf(
                navArgument(AppRoute.ARG_FILE_PATH) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val rawArg = backStackEntry.arguments?.getString(AppRoute.ARG_FILE_PATH).orEmpty()
            val decodedPath = remember(rawArg) {
                runCatching { URLDecoder.decode(rawArg, Charsets.UTF_8.name()) }.getOrDefault(rawArg)
            }
            TextEditorScreen(
                filePath = decodedPath,
                onFileSaved = {
                    homeViewModel.scanFiles()
                },
                onBackClick = {
                    navActions.navigateBack()
                }
            )
        }

        composable(
            route = AppRoute.VIDEO_PLAYER,
            arguments = listOf(
                navArgument(AppRoute.ARG_FILE_PATH) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val rawArg = backStackEntry.arguments?.getString(AppRoute.ARG_FILE_PATH).orEmpty()
            val decodedPath = remember(rawArg) {
                runCatching { URLDecoder.decode(rawArg, Charsets.UTF_8.name()) }.getOrDefault(rawArg)
            }
            InAppVideoPlayerScreen(
                filePath = decodedPath,
                onBackClick = {
                    navActions.navigateBack()
                }
            )
        }

        composable(
            route = AppRoute.AUDIO_PLAYER,
            arguments = listOf(
                navArgument(AppRoute.ARG_FILE_PATH) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val rawArg = backStackEntry.arguments?.getString(AppRoute.ARG_FILE_PATH).orEmpty()
            val decodedPath = remember(rawArg) {
                runCatching { URLDecoder.decode(rawArg, Charsets.UTF_8.name()) }.getOrDefault(rawArg)
            }
            InAppAudioPlayerScreen(
                filePath = decodedPath,
                onBackClick = {
                    navActions.navigateBack()
                }
            )
        }

        composable(
            route = AppRoute.PDF_VIEWER,
            arguments = listOf(
                navArgument(AppRoute.ARG_FILE_PATH) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val rawArg = backStackEntry.arguments?.getString(AppRoute.ARG_FILE_PATH).orEmpty()
            val decodedPath = remember(rawArg) {
                runCatching { URLDecoder.decode(rawArg, Charsets.UTF_8.name()) }.getOrDefault(rawArg)
            }
            DocumentViewerScreen(
                filePath = decodedPath,
                onBackClick = {
                    navActions.navigateBack()
                }
            )
        }
    }
}
