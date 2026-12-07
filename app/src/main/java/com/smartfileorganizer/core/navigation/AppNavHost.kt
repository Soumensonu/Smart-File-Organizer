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
import com.smartfileorganizer.feature.duplicates.DuplicatesScreen
import com.smartfileorganizer.feature.duplicates.DuplicatesViewModel
import com.smartfileorganizer.feature.home.HomeScreen
import com.smartfileorganizer.feature.home.HomeViewModel
import com.smartfileorganizer.feature.organize.OrganizePreviewScreen
import com.smartfileorganizer.feature.organize.OrganizeViewModel

/**
 * Root Navigation Host for Smart File Organizer.
 * Integrates the StoragePermissionGate, HomeViewModel, HomeScreen, CategoryFilesScreen,
 * OrganizePreviewScreen, and DuplicatesScreen.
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
    }
}
