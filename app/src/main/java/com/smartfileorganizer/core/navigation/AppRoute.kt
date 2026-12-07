package com.smartfileorganizer.core.navigation

/**
 * Route definitions for Smart File Organizer navigation.
 * Uses stable route constants for Navigation Compose baseline.
 */
object AppRoute {
    const val PERMISSION = "permission"
    const val HOME = "home"
    const val ARG_CATEGORY_ID = "categoryId"
    const val CATEGORY_FILES = "category_files/{$ARG_CATEGORY_ID}"
    const val ORGANIZE_PREVIEW = "organize_preview"
    const val DUPLICATES = "duplicates"

    fun categoryFilesRoute(categoryId: String): String = "category_files/$categoryId"
}
