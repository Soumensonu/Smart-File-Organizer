package com.smartfileorganizer.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.smartfileorganizer.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Metadata describing a newer app release available on GitHub Releases.
 */
data class UpdateInfo(
    val latestVersion: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String = "smart-file-organizer-update.apk"
)

/**
 * Result returned when attempting to hand off a downloaded APK to Android's package installer.
 */
enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_UNKNOWN_SOURCES_PERMISSION,
    FAILED
}

/**
 * Checks GitHub Releases for a newer APK version, downloads the release APK with live progress
 * reporting, and launches the system package installer securely via [FileProvider].
 */
object AppUpdateChecker {

    const val DEFAULT_RELEASES_API_URL =
        "https://api.github.com/repos/Soumensonu/Smart-File-Organizer/releases/latest"

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 12_000
    private const val MAX_REDIRECTS = 5
    private const val UPDATES_SUBDIR = "updates"

    /**
     * Returns the installed app's human-readable version name (e.g., `"1.0"`).
     */
    fun getCurrentAppVersionName(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            pkgInfo.versionName?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME
        }.getOrDefault(BuildConfig.VERSION_NAME)
    }

    /**
     * Strips leading `"v"`/`"V"` prefixes and whitespace from a release tag string.
     */
    fun normalizeVersion(rawVersion: String): String {
        return rawVersion.trim().removePrefix("v").removePrefix("V").trim()
    }

    /**
     * Compares semantic numeric segments (e.g. `"1.2.0"` > `"1.1.9"`, `"1.0.1"` > `"1.0"`).
     * Ignores pre-release suffixes after `-` when comparing numeric parts.
     */
    fun isNewerVersion(currentVersion: String, latestVersion: String): Boolean {
        val currentCore = normalizeVersion(currentVersion).substringBefore('-').substringBefore('+')
        val latestCore = normalizeVersion(latestVersion).substringBefore('-').substringBefore('+')

        if (currentCore.isEmpty() || latestCore.isEmpty()) return false

        val currentParts = currentCore.split('.').map { it.toIntOrNull() ?: 0 }
        val latestParts = latestCore.split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(currentParts.size, latestParts.size)

        for (i in 0 until maxLen) {
            val curr = currentParts.getOrElse(i) { 0 }
            val next = latestParts.getOrElse(i) { 0 }
            if (next > curr) return true
            if (next < curr) return false
        }
        return false
    }

    /**
     * Parses a GitHub Releases `/releases/latest` JSON payload using [JSONObject].
     * Returns an [UpdateInfo] only if the release tag is newer than [currentVersion]
     * and includes an HTTPS `.apk` asset download URL.
     */
    fun parseReleaseJson(jsonString: String, currentVersion: String): UpdateInfo? {
        return try {
            val root = JSONObject(jsonString)
            val tagName = root.optString("tag_name", "").trim()
            if (tagName.isEmpty() || !isNewerVersion(currentVersion, tagName)) {
                return null
            }

            val releaseNotes = root.optString("body", "")
                .trim()
                .ifEmpty { "Bug fixes and performance improvements." }

            val assets = root.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            var apkName = "smart-file-organizer-update.apk"

            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val downloadUrl = asset.optString("browser_download_url", "").trim()
                if (
                    name.lowercase().endsWith(".apk") &&
                    downloadUrl.startsWith("https://", ignoreCase = true)
                ) {
                    apkUrl = downloadUrl
                    apkName = sanitizeApkFileName(name)
                    break
                }
            }

            val resolvedUrl = apkUrl ?: return null
            UpdateInfo(
                latestVersion = normalizeVersion(tagName),
                releaseNotes = releaseNotes,
                apkDownloadUrl = resolvedUrl,
                apkFileName = apkName
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Queries GitHub Releases on [Dispatchers.IO] via [HttpURLConnection].
     * Fails silently and returns `null` when offline, unconfigured, or if no newer APK is found.
     */
    suspend fun checkForUpdate(
        currentVersion: String,
        apiUrl: String = DEFAULT_RELEASES_API_URL
    ): UpdateInfo? = withContext(Dispatchers.IO) {
        if (apiUrl.contains("YOUR_GITHUB_USERNAME") || !apiUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext null
        }

        var connection: HttpURLConnection? = null
        return@withContext try {
            val url = URL(apiUrl)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SmartFileOrganizer-Android")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext null
            }

            val responseBody = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseReleaseJson(responseBody, currentVersion)
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Downloads the release APK from [UpdateInfo.apkDownloadUrl] into `cacheDir/updates/` on [Dispatchers.IO],
     * reporting download progress (`0f` to `1f`) via [onProgress].
     */
    suspend fun downloadApk(
        context: Context,
        updateInfo: UpdateInfo,
        onProgress: (Float) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        if (!updateInfo.apkDownloadUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext null
        }

        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply {
            if (!exists()) mkdirs()
        }
        val targetFile = File(updatesDir, sanitizeApkFileName(updateInfo.apkFileName))
        if (targetFile.exists()) {
            targetFile.delete()
        }

        var connection: HttpURLConnection? = null
        return@withContext try {
            connection = openHttpsConnectionFollowingRedirects(updateInfo.apkDownloadUrl)
                ?: return@withContext null

            val totalBytes = connection.contentLengthLong
            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var downloadedBytes = 0L
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0L) {
                            onProgress((downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }

            if (targetFile.exists() && targetFile.length() > 0L) {
                onProgress(1f)
                targetFile
            } else {
                targetFile.delete()
                null
            }
        } catch (e: Exception) {
            if (targetFile.exists()) targetFile.delete()
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Launches Android's package installer for [apkFile] using [FileProvider] with
     * `application/vnd.android.package-archive` and [Intent.FLAG_GRANT_READ_URI_PERMISSION].
     */
    fun launchApkInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || !apkFile.isFile) {
            return InstallLaunchResult.FAILED
        }

        // On Android 8+, prompt user to enable "Install unknown apps" for this app if not granted.
        if (!context.packageManager.canRequestPackageInstalls()) {
            return runCatching {
                val settingsIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(settingsIntent)
                InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION
            }.getOrDefault(InstallLaunchResult.FAILED)
        }

        return try {
            val authority = "${context.packageName}.fileprovider"
            val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.LAUNCHED
        } catch (e: Exception) {
            InstallLaunchResult.FAILED
        }
    }

    private fun openHttpsConnectionFollowingRedirects(startUrl: String): HttpURLConnection? {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS) {
            if (!currentUrl.startsWith("https://", ignoreCase = true)) {
                return null
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "SmartFileOrganizer-Android")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_OK) {
                return conn
            }
            if (
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 || code == 308
            ) {
                val nextLocation = conn.getHeaderField("Location")
                conn.disconnect()
                if (nextLocation.isNullOrBlank()) return null
                currentUrl = URL(URL(currentUrl), nextLocation).toString()
            } else {
                conn.disconnect()
                return null
            }
        }
        return null
    }

    private fun sanitizeApkFileName(rawName: String): String {
        val base = File(rawName).name
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "smart-file-organizer-update.apk" }
        return if (base.lowercase().endsWith(".apk")) base else "$base.apk"
    }
}
