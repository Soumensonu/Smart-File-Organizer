package com.smartfileorganizer.core.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

/**
 * Result wrapper returned by [FileActionHelper.openFile], [FileActionHelper.openFileAs], and [FileActionHelper.shareFile].
 */
data class FileActionResult(
    val isSuccess: Boolean,
    val errorMessage: String? = null
)

/**
 * Supported explicit MIME categories for "Open As".
 */
enum class OpenAsMimeCategory(val label: String, val mimeType: String, val subtitle: String) {
    TEXT("Text", "text/plain", "Open in text or code viewer"),
    IMAGE("Image", "image/*", "Open in photo gallery or image viewer"),
    AUDIO("Audio", "audio/*", "Open in music or audio player"),
    VIDEO("Video", "video/*", "Open in video player"),
    OTHER("Other App", "*/*", "Choose from any installed app")
}

/**
 * Utility object for opening and sharing device files safely using Android's [FileProvider].
 */
object FileActionHelper {

    private val fallbackMimeTypes = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "heic" to "image/heic",
        "bmp" to "image/bmp",
        "mp4" to "video/mp4",
        "mkv" to "video/x-matroska",
        "avi" to "video/x-msvideo",
        "mov" to "video/quicktime",
        "webm" to "video/webm",
        "3gp" to "video/3gpp",
        "mp3" to "audio/mpeg",
        "wav" to "audio/wav",
        "flac" to "audio/flac",
        "aac" to "audio/aac",
        "ogg" to "audio/ogg",
        "m4a" to "audio/mp4",
        "opus" to "audio/ogg",
        "pdf" to "application/pdf",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "txt" to "text/plain",
        "csv" to "text/csv",
        "json" to "application/json",
        "xml" to "text/xml",
        "rtf" to "application/rtf",
        "apk" to "application/vnd.android.package-archive",
        "zip" to "application/zip",
        "rar" to "application/vnd.rar",
        "7z" to "application/x-7z-compressed",
        "tar" to "application/x-tar",
        "gz" to "application/gzip"
    )

    /**
     * Resolves the MIME type for a filename or path using [MimeTypeMap] with a reliable fallback table
     * and generic wildcard default.
     */
    fun resolveMimeType(fileNameOrPath: String): String {
        val extension = fileNameOrPath
            .substringAfterLast('.', missingDelimiterValue = "")
            .lowercase(Locale.ROOT)
            .trim()

        if (extension.isEmpty()) return "*/*"

        val systemMime = runCatching {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        }.getOrNull()

        return systemMime
            ?: fallbackMimeTypes[extension]
            ?: "*/*"
    }

    /**
     * Opens a file at [filePath] with an external viewer app via [Intent.ACTION_VIEW] and [FileProvider].
     */
    fun openFile(context: Context, filePath: String): FileActionResult {
        val file = File(filePath)
        val mimeType = resolveMimeType(file.name)
        return openFileInternal(context, file, mimeType, useChooser = false)
    }

    /**
     * Opens a file at [filePath] forcing a specific [explicitMimeType] and presenting an app chooser.
     */
    fun openFileAs(context: Context, filePath: String, explicitMimeType: String): FileActionResult {
        val file = File(filePath)
        return openFileInternal(context, file, explicitMimeType, useChooser = true)
    }

    private fun openFileInternal(
        context: Context,
        file: File,
        mimeType: String,
        useChooser: Boolean
    ): FileActionResult {
        if (!file.exists() || !file.isFile) {
            return FileActionResult(
                isSuccess = false,
                errorMessage = "File no longer exists on storage."
            )
        }

        return try {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, file)

            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            if (useChooser) {
                val chooser = Intent.createChooser(viewIntent, "Open \"${file.name}\" with").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            } else {
                context.startActivity(viewIntent)
            }
            FileActionResult(isSuccess = true)
        } catch (e: ActivityNotFoundException) {
            FileActionResult(
                isSuccess = false,
                errorMessage = "No installed app can open \"${file.name}\"."
            )
        } catch (e: IllegalArgumentException) {
            FileActionResult(
                isSuccess = false,
                errorMessage = "Unable to generate a secure URI for \"${file.name}\"."
            )
        } catch (e: SecurityException) {
            FileActionResult(
                isSuccess = false,
                errorMessage = "Permission denied while opening \"${file.name}\"."
            )
        } catch (e: Exception) {
            FileActionResult(
                isSuccess = false,
                errorMessage = "Could not open \"${file.name}\"."
            )
        }
    }

    /**
     * Shares a file at [filePath] with other apps via [Intent.ACTION_SEND] chooser and [FileProvider].
     */
    fun shareFile(context: Context, filePath: String): FileActionResult {
        val file = File(filePath)
        if (!file.exists() || !file.isFile) {
            return FileActionResult(
                isSuccess = false,
                errorMessage = "File no longer exists on storage."
            )
        }

        return try {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, file)
            val mimeType = resolveMimeType(file.name)

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooserIntent = Intent.createChooser(sendIntent, "Share File").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(chooserIntent)
            FileActionResult(isSuccess = true)
        } catch (e: ActivityNotFoundException) {
            FileActionResult(
                isSuccess = false,
                errorMessage = "No installed app is available to share \"${file.name}\"."
            )
        } catch (e: IllegalArgumentException) {
            FileActionResult(
                isSuccess = false,
                errorMessage = "Unable to generate a secure URI for \"${file.name}\"."
            )
        } catch (e: SecurityException) {
            FileActionResult(
                isSuccess = false,
                errorMessage = "Permission denied while sharing \"${file.name}\"."
            )
        } catch (e: Exception) {
            FileActionResult(
                isSuccess = false,
                errorMessage = "Could not share \"${file.name}\"."
            )
        }
    }

    /**
     * Shares multiple files at [filePaths] in a single batch using [Intent.ACTION_SEND_MULTIPLE] and [FileProvider].
     */
    fun shareMultipleFiles(context: Context, filePaths: List<String>): FileActionResult {
        val existingFiles = filePaths.map { File(it) }.filter { it.exists() && it.isFile }
        if (existingFiles.isEmpty()) {
            return FileActionResult(
                isSuccess = false,
                errorMessage = "None of the selected files exist on storage."
            )
        }

        if (existingFiles.size == 1) {
            return shareFile(context, existingFiles.first().absolutePath)
        }

        return try {
            val authority = "${context.packageName}.fileprovider"
            val uris = ArrayList<android.net.Uri>(existingFiles.size)
            val mimePrefixes = mutableSetOf<String>()

            for (file in existingFiles) {
                uris.add(FileProvider.getUriForFile(context, authority, file))
                val mime = resolveMimeType(file.name)
                mimePrefixes.add(mime.substringBefore('/', missingDelimiterValue = "*"))
            }

            val batchMimeType = if (mimePrefixes.size == 1 && mimePrefixes.first() != "*") {
                "${mimePrefixes.first()}/*"
            } else {
                "*/*"
            }

            val sendMultipleIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = batchMimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooserIntent = Intent.createChooser(
                sendMultipleIntent,
                "Share ${uris.size} Files"
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(chooserIntent)
            FileActionResult(isSuccess = true)
        } catch (e: ActivityNotFoundException) {
            FileActionResult(
                isSuccess = false,
                errorMessage = "No installed app is available to share the selected files."
            )
        } catch (e: Exception) {
            FileActionResult(
                isSuccess = false,
                errorMessage = "Could not share selected files."
            )
        }
    }
}
