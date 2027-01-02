package com.smartfileorganizer.core.navigation

import androidx.navigation.NavHostController

/**
 * Encapsulates navigation actions to navigate between destinations.
 */
class NavigationActions(val navController: NavHostController) {
    fun navigateToHome() {
        navController.navigate(AppRoute.HOME) {
            popUpTo(navController.graph.startDestinationId) {
                inclusive = true
            }
            launchSingleTop = true
        }
    }

    fun navigateToPermission() {
        navController.navigate(AppRoute.PERMISSION) {
            popUpTo(navController.graph.startDestinationId) {
                inclusive = true
            }
            launchSingleTop = true
        }
    }

    fun navigateToCategoryFiles(categoryId: String) {
        navController.navigate(AppRoute.categoryFilesRoute(categoryId)) {
            launchSingleTop = true
        }
    }

    fun navigateToOrganizePreview() {
        navController.navigate(AppRoute.ORGANIZE_PREVIEW) {
            launchSingleTop = true
        }
    }

    fun navigateToDuplicates() {
        navController.navigate(AppRoute.DUPLICATES) {
            launchSingleTop = true
        }
    }

    fun navigateToTrash() {
        navController.navigate(AppRoute.TRASH) {
            launchSingleTop = true
        }
    }

    fun navigateToExplorer(initialPath: String? = null) {
        navController.navigate(AppRoute.explorerRoute(initialPath)) {
            launchSingleTop = true
        }
    }

    fun navigateToCleaner() {
        navController.navigate(AppRoute.CLEANER) {
            launchSingleTop = true
        }
    }

    fun navigateToWhatsAppCleaner() {
        navController.navigate(AppRoute.WHATSAPP_CLEANER) {
            launchSingleTop = true
        }
    }

    fun navigateToRecentFiles() {
        navController.navigate(AppRoute.RECENT_FILES) {
            launchSingleTop = true
        }
    }

    fun navigateToTextEditor(filePath: String) {
        navController.navigate(AppRoute.textEditorRoute(filePath)) {
            launchSingleTop = true
        }
    }

    fun navigateToVideoPlayer(filePath: String) {
        navController.navigate(AppRoute.videoPlayerRoute(filePath)) {
            launchSingleTop = true
        }
    }

    fun navigateToAudioPlayer(filePath: String) {
        navController.navigate(AppRoute.audioPlayerRoute(filePath)) {
            launchSingleTop = true
        }
    }

    fun navigateToPdfViewer(filePath: String) {
        navController.navigate(AppRoute.pdfViewerRoute(filePath)) {
            launchSingleTop = true
        }
    }

    fun navigateBack() {
        navController.popBackStack()
    }
}
