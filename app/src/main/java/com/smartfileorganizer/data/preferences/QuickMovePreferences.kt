package com.smartfileorganizer.data.preferences

import android.content.Context
import android.content.SharedPreferences
import java.io.File
import java.util.Locale

/**
 * Represents a pinned destination folder together with its direct visible subfolders
 * for instant one-tap Move or Copy actions.
 */
data class QuickMoveDestination(
    val path: String,
    val name: String,
    val subfolders: List<File> = emptyList()
)

/**
 * Minimal string-set persistence contract so [QuickMovePreferences] can be used with
 * Android [SharedPreferences] at runtime and an in-memory store in JVM unit tests.
 */
interface PinnedFolderStore {
    fun getAll(): Set<String>
    fun putAll(paths: Set<String>)
}

private class SharedPrefsPinnedFolderStore(
    private val prefs: SharedPreferences
) : PinnedFolderStore {
    override fun getAll(): Set<String> {
        return prefs.getStringSet(KEY_PINNED_FOLDERS, emptySet())
            ?.toSet()
            .orEmpty()
    }

    override fun putAll(paths: Set<String>) {
        prefs.edit()
            .putStringSet(KEY_PINNED_FOLDERS, paths.toSet())
            .apply()
    }

    companion object {
        const val KEY_PINNED_FOLDERS = "pinned_quick_move_folders"
    }
}

/**
 * Persists user-pinned favorite destination folders for one-tap Move and Copy actions.
 * Backed by [SharedPreferences] (`quick_move_prefs`).
 */
class QuickMovePreferences internal constructor(
    private val store: PinnedFolderStore
) {
    constructor(context: Context) : this(
        store = SharedPrefsPinnedFolderStore(
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        )
    )

    /**
     * Returns all pinned folder paths sorted alphabetically by folder name.
     */
    fun getPinnedFolders(): List<String> {
        return store.getAll()
            .map { normalizePath(it) }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedBy { File(it).name.lowercase(Locale.ROOT) }
    }

    /**
     * Pins [folderPath] as a favorite destination.
     * Returns `true` if the folder was newly added, `false` if invalid or already pinned.
     */
    fun pinFolder(folderPath: String): Boolean {
        val normalized = normalizePath(folderPath)
        if (normalized.isEmpty()) return false
        val current = store.getAll().map { normalizePath(it) }.toMutableSet()
        val added = current.add(normalized)
        if (added) {
            store.putAll(current)
        }
        return added
    }

    /**
     * Removes [folderPath] from pinned destinations.
     * Returns `true` if the folder was present and removed.
     */
    fun unpinFolder(folderPath: String): Boolean {
        val normalized = normalizePath(folderPath)
        val current = store.getAll().map { normalizePath(it) }.toMutableSet()
        val removed = current.remove(normalized)
        if (removed) {
            store.putAll(current)
        }
        return removed
    }

    /**
     * Returns `true` if [folderPath] is currently pinned.
     */
    fun isFolderPinned(folderPath: String): Boolean {
        val normalized = normalizePath(folderPath)
        if (normalized.isEmpty()) return false
        return store.getAll().any { normalizePath(it) == normalized }
    }

    /**
     * Toggles the pinned status of [folderPath] and returns the resulting pinned state (`true` = pinned).
     */
    fun togglePinFolder(folderPath: String): Boolean {
        return if (isFolderPinned(folderPath)) {
            unpinFolder(folderPath)
            false
        } else {
            pinFolder(folderPath)
            true
        }
    }

    companion object {
        const val PREFS_NAME = "quick_move_prefs"

        fun normalizePath(rawPath: String): String {
            val trimmed = rawPath.trim()
            if (trimmed.isEmpty()) return ""
            return if (trimmed.length > 1 && trimmed.endsWith('/')) {
                trimmed.trimEnd('/')
            } else {
                trimmed
            }
        }

        /**
         * Resolves pinned folder paths into [QuickMoveDestination] items including any direct
         * visible subfolders inside each pinned parent folder.
         */
        fun resolveQuickMoveDestinations(
            pinnedPaths: List<String>,
            includeMissing: Boolean = false
        ): List<QuickMoveDestination> {
            return pinnedPaths.mapNotNull { path ->
                val dir = File(path)
                if (!includeMissing && (!dir.exists() || !dir.isDirectory)) {
                    return@mapNotNull null
                }
                val directSubfolders = if (dir.exists() && dir.isDirectory) {
                    runCatching {
                        dir.listFiles()
                            .orEmpty()
                            .filter { it.isDirectory && !it.name.startsWith(".") }
                            .sortedBy { it.name.lowercase(Locale.ROOT) }
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                QuickMoveDestination(
                    path = dir.absolutePath,
                    name = dir.name.ifBlank { "Storage" },
                    subfolders = directSubfolders
                )
            }
        }
    }
}
