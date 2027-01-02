package com.smartfileorganizer.core.navigation

import java.net.URLEncoder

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
    const val TRASH = "trash"
    const val ARG_INITIAL_PATH = "initialPath"
    const val EXPLORER = "explorer?initialPath={$ARG_INITIAL_PATH}"
    const val CLEANER = "cleaner"
    const val WHATSAPP_CLEANER = "whatsapp_cleaner"
    const val RECENT_FILES = "recent_files"
    const val ARG_FILE_PATH = "path"
    const val TEXT_EDITOR = "text_editor?path={$ARG_FILE_PATH}"
    const val VIDEO_PLAYER = "video_player?path={$ARG_FILE_PATH}"
    const val AUDIO_PLAYER = "audio_player?path={$ARG_FILE_PATH}"
    const val PDF_VIEWER = "pdf_viewer?path={$ARG_FILE_PATH}"

    fun explorerRoute(initialPath: String? = null): String {
        return if (initialPath.isNullOrBlank()) {
            "explorer"
        } else {
            val encoded = URLEncoder.encode(initialPath, Charsets.UTF_8.name())
            "explorer?initialPath=$encoded"
        }
    }

    fun categoryFilesRoute(categoryId: String): String = "category_files/$categoryId"

    fun textEditorRoute(filePath: String): String {
        val encoded = URLEncoder.encode(filePath, Charsets.UTF_8.name())
        return "text_editor?path=$encoded"
    }

    fun videoPlayerRoute(filePath: String): String {
        val encoded = URLEncoder.encode(filePath, Charsets.UTF_8.name())
        return "video_player?path=$encoded"
    }

    fun audioPlayerRoute(filePath: String): String {
        val encoded = URLEncoder.encode(filePath, Charsets.UTF_8.name())
        return "audio_player?path=$encoded"
    }

    fun pdfViewerRoute(filePath: String): String {
        val encoded = URLEncoder.encode(filePath, Charsets.UTF_8.name())
        return "pdf_viewer?path=$encoded"
    }
}
