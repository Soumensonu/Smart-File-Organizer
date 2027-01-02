package com.smartfileorganizer.data.preferences

import android.content.Context
import android.content.SharedPreferences
import java.io.File
import java.util.Locale

enum class ExplorerViewMode(val label: String) {
    GRID("Grid"),
    COMPACT("Compact"),
    LIST("List")
}

enum class ExplorerIconSize(val label: String) {
    BIGGER("Bigger"),
    MEDIUM("Medium"),
    SMALLER("Smaller")
}

enum class ExplorerSortField(val label: String) {
    NAME("Name"),
    TYPE("Type"),
    SIZE("Size"),
    DATE("Date")
}

data class ExplorerViewConfig(
    val viewMode: ExplorerViewMode = ExplorerViewMode.LIST,
    val iconSize: ExplorerIconSize = ExplorerIconSize.MEDIUM,
    val sortField: ExplorerSortField = ExplorerSortField.NAME,
    val ascending: Boolean = true,
    val applyToAllFolders: Boolean = true
)

/**
 * Lightweight SharedPreferences store for pro Explorer settings:
 * - Show hidden files toggle (shared globally across Drawer & Explorer)
 * - View mode (Grid / Compact / List), Icon size (Bigger / Medium / Smaller), Sort field & direction
 * - Apply-to-all-folders vs per-folder configuration
 * - Favorite files/folders, Pin-to-top items, and manual hidden-list paths
 */
class ExplorerPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isShowHiddenFiles(): Boolean = prefs.getBoolean(KEY_SHOW_HIDDEN_FILES, false)

    fun setShowHiddenFiles(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_HIDDEN_FILES, show).apply()
    }

    fun isApplyToAllFolders(): Boolean = prefs.getBoolean(KEY_APPLY_TO_ALL_FOLDERS, true)

    fun setApplyToAllFolders(applyToAll: Boolean) {
        prefs.edit().putBoolean(KEY_APPLY_TO_ALL_FOLDERS, applyToAll).apply()
    }

    fun getGlobalViewConfig(): ExplorerViewConfig {
        val viewMode = runCatching {
            ExplorerViewMode.valueOf(prefs.getString(KEY_GLOBAL_VIEW_MODE, ExplorerViewMode.LIST.name)!!)
        }.getOrDefault(ExplorerViewMode.LIST)
        val iconSize = runCatching {
            ExplorerIconSize.valueOf(prefs.getString(KEY_GLOBAL_ICON_SIZE, ExplorerIconSize.MEDIUM.name)!!)
        }.getOrDefault(ExplorerIconSize.MEDIUM)
        val sortField = runCatching {
            ExplorerSortField.valueOf(prefs.getString(KEY_GLOBAL_SORT_FIELD, ExplorerSortField.NAME.name)!!)
        }.getOrDefault(ExplorerSortField.NAME)
        val ascending = prefs.getBoolean(KEY_GLOBAL_SORT_ASC, true)
        return ExplorerViewConfig(
            viewMode = viewMode,
            iconSize = iconSize,
            sortField = sortField,
            ascending = ascending,
            applyToAllFolders = isApplyToAllFolders()
        )
    }

    fun getViewConfigForFolder(folderPath: String): ExplorerViewConfig {
        val global = getGlobalViewConfig()
        if (global.applyToAllFolders) return global

        val keyPrefix = folderKeyPrefix(folderPath)
        val rawView = prefs.getString("${keyPrefix}_view", null) ?: return global
        val viewMode = runCatching { ExplorerViewMode.valueOf(rawView) }.getOrDefault(global.viewMode)
        val iconSize = runCatching {
            ExplorerIconSize.valueOf(prefs.getString("${keyPrefix}_size", global.iconSize.name)!!)
        }.getOrDefault(global.iconSize)
        val sortField = runCatching {
            ExplorerSortField.valueOf(prefs.getString("${keyPrefix}_sort", global.sortField.name)!!)
        }.getOrDefault(global.sortField)
        val ascending = prefs.getBoolean("${keyPrefix}_asc", global.ascending)

        return ExplorerViewConfig(
            viewMode = viewMode,
            iconSize = iconSize,
            sortField = sortField,
            ascending = ascending,
            applyToAllFolders = false
        )
    }

    fun saveViewConfig(folderPath: String, config: ExplorerViewConfig) {
        val editor = prefs.edit()
        editor.putBoolean(KEY_APPLY_TO_ALL_FOLDERS, config.applyToAllFolders)
        if (config.applyToAllFolders) {
            editor
                .putString(KEY_GLOBAL_VIEW_MODE, config.viewMode.name)
                .putString(KEY_GLOBAL_ICON_SIZE, config.iconSize.name)
                .putString(KEY_GLOBAL_SORT_FIELD, config.sortField.name)
                .putBoolean(KEY_GLOBAL_SORT_ASC, config.ascending)
        } else {
            val keyPrefix = folderKeyPrefix(folderPath)
            editor
                .putString("${keyPrefix}_view", config.viewMode.name)
                .putString("${keyPrefix}_size", config.iconSize.name)
                .putString("${keyPrefix}_sort", config.sortField.name)
                .putBoolean("${keyPrefix}_asc", config.ascending)
        }
        editor.apply()
    }

    fun getFavorites(): Set<String> = readPathSet(KEY_FAVORITES)

    fun isFavorite(path: String): Boolean {
        val normalized = normalizePath(path)
        return normalized.isNotEmpty() && getFavorites().contains(normalized)
    }

    fun toggleFavorite(path: String): Boolean = toggleInSet(KEY_FAVORITES, path)

    fun addFavorites(paths: Collection<String>) = addAllToSet(KEY_FAVORITES, paths)

    fun removeFavorite(path: String) {
        val normalized = normalizePath(path)
        val next = getFavorites().toMutableSet().apply { remove(normalized) }
        writePathSet(KEY_FAVORITES, next)
    }

    fun getPinnedTopItems(): Set<String> = readPathSet(KEY_PINNED_TOP)

    fun isPinnedToTop(path: String): Boolean {
        val normalized = normalizePath(path)
        return normalized.isNotEmpty() && getPinnedTopItems().contains(normalized)
    }

    fun togglePinToTop(path: String): Boolean = toggleInSet(KEY_PINNED_TOP, path)

    fun addPinsToTop(paths: Collection<String>) = addAllToSet(KEY_PINNED_TOP, paths)

    fun removePinToTop(path: String) {
        val normalized = normalizePath(path)
        val next = getPinnedTopItems().toMutableSet().apply { remove(normalized) }
        writePathSet(KEY_PINNED_TOP, next)
    }

    fun getHiddenPaths(): Set<String> = readPathSet(KEY_HIDDEN_PATHS)

    fun addHiddenPath(path: String) = addAllToSet(KEY_HIDDEN_PATHS, listOf(path))

    fun removeHiddenPath(path: String) {
        val normalized = normalizePath(path)
        val next = getHiddenPaths().toMutableSet().apply { remove(normalized) }
        writePathSet(KEY_HIDDEN_PATHS, next)
    }

    private fun readPathSet(key: String): Set<String> {
        return prefs.getStringSet(key, emptySet())
            ?.map { normalizePath(it) }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()
    }

    private fun writePathSet(key: String, values: Set<String>) {
        prefs.edit().putStringSet(key, values.toSet()).apply()
    }

    private fun toggleInSet(key: String, rawPath: String): Boolean {
        val normalized = normalizePath(rawPath)
        if (normalized.isEmpty()) return false
        val current = readPathSet(key).toMutableSet()
        val added = if (normalized in current) {
            current.remove(normalized)
            false
        } else {
            current.add(normalized)
            true
        }
        writePathSet(key, current)
        return added
    }

    private fun addAllToSet(key: String, rawPaths: Collection<String>) {
        val current = readPathSet(key).toMutableSet()
        rawPaths.map { normalizePath(it) }.filter { it.isNotEmpty() }.forEach { current.add(it) }
        writePathSet(key, current)
    }

    private fun folderKeyPrefix(folderPath: String): String {
        val normalized = normalizePath(folderPath)
        return "folder_${normalized.hashCode().toUInt().toString(16)}"
    }

    companion object {
        private const val PREFS_NAME = "explorer_ui_prefs"
        private const val KEY_SHOW_HIDDEN_FILES = "show_hidden_files"
        private const val KEY_APPLY_TO_ALL_FOLDERS = "apply_to_all_folders"
        private const val KEY_GLOBAL_VIEW_MODE = "global_view_mode"
        private const val KEY_GLOBAL_ICON_SIZE = "global_icon_size"
        private const val KEY_GLOBAL_SORT_FIELD = "global_sort_field"
        private const val KEY_GLOBAL_SORT_ASC = "global_sort_asc"
        private const val KEY_FAVORITES = "favorite_paths"
        private const val KEY_PINNED_TOP = "pinned_top_paths"
        private const val KEY_HIDDEN_PATHS = "hidden_list_paths"

        fun normalizePath(rawPath: String): String = QuickMovePreferences.normalizePath(rawPath)

        /**
         * Generic comparator sorting pinned-to-top items first, then directories before files,
         * and finally by [config.sortField] respecting [config.ascending].
         */
        fun <T> sortItems(
            items: List<T>,
            config: ExplorerViewConfig,
            pinnedTopPaths: Set<String>,
            pathSelector: (T) -> String,
            nameSelector: (T) -> String,
            isDirSelector: (T) -> Boolean,
            sizeSelector: (T) -> Long,
            modifiedSelector: (T) -> Long
        ): List<T> {
            val baseComparator = Comparator<T> { a, b ->
                val aPinned = normalizePath(pathSelector(a)) in pinnedTopPaths
                val bPinned = normalizePath(pathSelector(b)) in pinnedTopPaths
                if (aPinned != bPinned) return@Comparator if (aPinned) -1 else 1

                val aDir = isDirSelector(a)
                val bDir = isDirSelector(b)
                if (aDir != bDir) return@Comparator if (aDir) -1 else 1

                val fieldCompare = when (config.sortField) {
                    ExplorerSortField.NAME ->
                        nameSelector(a).lowercase(Locale.ROOT)
                            .compareTo(nameSelector(b).lowercase(Locale.ROOT))

                    ExplorerSortField.TYPE -> {
                        val aExt = File(nameSelector(a)).extension.lowercase(Locale.ROOT)
                        val bExt = File(nameSelector(b)).extension.lowercase(Locale.ROOT)
                        val extCmp = aExt.compareTo(bExt)
                        if (extCmp != 0) extCmp
                        else nameSelector(a).lowercase(Locale.ROOT)
                            .compareTo(nameSelector(b).lowercase(Locale.ROOT))
                    }

                    ExplorerSortField.SIZE -> {
                        val sizeCmp = sizeSelector(a).compareTo(sizeSelector(b))
                        if (sizeCmp != 0) sizeCmp
                        else nameSelector(a).lowercase(Locale.ROOT)
                            .compareTo(nameSelector(b).lowercase(Locale.ROOT))
                    }

                    ExplorerSortField.DATE -> {
                        val dateCmp = modifiedSelector(a).compareTo(modifiedSelector(b))
                        if (dateCmp != 0) dateCmp
                        else nameSelector(a).lowercase(Locale.ROOT)
                            .compareTo(nameSelector(b).lowercase(Locale.ROOT))
                    }
                }
                if (config.ascending) fieldCompare else -fieldCompare
            }
            return items.sortedWith(baseComparator)
        }
    }
}
