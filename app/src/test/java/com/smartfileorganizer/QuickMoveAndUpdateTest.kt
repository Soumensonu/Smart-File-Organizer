package com.smartfileorganizer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.smartfileorganizer.core.update.AppUpdateChecker
import com.smartfileorganizer.core.update.UpdateCheckResult
import com.smartfileorganizer.data.preferences.QuickMovePreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QuickMoveAndUpdateTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `QuickMovePreferences persists, checks, and removes pinned folders`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = QuickMovePreferences(context)

        // Start clean
        prefs.getPinnedFolders().forEach { prefs.unpinFolder(it) }
        assertTrue(prefs.getPinnedFolders().isEmpty())

        assertTrue(prefs.pinFolder("/storage/emulated/0/Work/"))
        assertFalse(prefs.pinFolder("/storage/emulated/0/Work")) // duplicate after normalization
        assertTrue(prefs.pinFolder("/storage/emulated/0/Archive"))

        assertTrue(prefs.isFolderPinned("/storage/emulated/0/Work"))
        assertTrue(prefs.isFolderPinned("/storage/emulated/0/Archive"))
        assertFalse(prefs.isFolderPinned("/storage/emulated/0/Downloads"))

        assertEquals(
            listOf("/storage/emulated/0/Archive", "/storage/emulated/0/Work"),
            prefs.getPinnedFolders()
        )

        assertTrue(prefs.unpinFolder("/storage/emulated/0/Work"))
        assertFalse(prefs.isFolderPinned("/storage/emulated/0/Work"))
        assertEquals(listOf("/storage/emulated/0/Archive"), prefs.getPinnedFolders())

        // Toggle helper
        assertTrue(prefs.togglePinFolder("/storage/emulated/0/Photos"))
        assertFalse(prefs.togglePinFolder("/storage/emulated/0/Photos"))
    }

    @Test
    fun `resolveQuickMoveDestinations returns pinned parents with direct visible subfolders`() {
        val parent = tempFolder.newFolder("Projects")
        File(parent, "Android").mkdirs()
        File(parent, "Design").mkdirs()
        File(parent, ".hidden").mkdirs()
        File(parent, "readme.txt").writeText("ignore file")

        val resolved = QuickMovePreferences.resolveQuickMoveDestinations(
            pinnedPaths = listOf(parent.absolutePath, "/non/existent/folder"),
            includeMissing = false
        )

        assertEquals(1, resolved.size)
        assertEquals("Projects", resolved.first().name)
        assertEquals(listOf("Android", "Design"), resolved.first().subfolders.map { it.name })
    }

    @Test
    fun `AppUpdateChecker normalizes and compares semantic versions accurately`() {
        assertEquals("1.2.3", AppUpdateChecker.normalizeVersion("  v1.2.3  "))
        assertEquals("2.0.0", AppUpdateChecker.normalizeVersion("V2.0.0"))

        assertTrue(AppUpdateChecker.isNewerVersion("1.0", "1.0.1"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.0.0", "v1.2.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.9.9", "2.0.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.2.0", "1.2.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.0", "1.0.0"))
    }

    @Test
    fun `AppUpdateChecker parseReleaseJson extracts newer APK release and rejects older or non-APK releases`() {
        val validNewerJson = """
            {
              "tag_name": "v1.4.0",
              "body": "- Added Quick Destinations\n- Faster scanning",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://github.com/example/app/releases/download/v1.4.0/checksums.txt"
                },
                {
                  "name": "smart-file-organizer-v1.4.0.apk",
                  "browser_download_url": "https://github.com/example/app/releases/download/v1.4.0/smart-file-organizer-v1.4.0.apk"
                }
              ]
            }
        """.trimIndent()

        val update = AppUpdateChecker.parseReleaseJson(validNewerJson, currentVersion = "1.0")
        assertNotNull(update)
        assertEquals("1.4.0", update!!.latestVersion)
        assertEquals("- Added Quick Destinations\n- Faster scanning", update.releaseNotes)
        assertEquals(
            "https://github.com/example/app/releases/download/v1.4.0/smart-file-organizer-v1.4.0.apk",
            update.apkDownloadUrl
        )
        assertEquals("smart-file-organizer-v1.4.0.apk", update.apkFileName)

        // Same version returns null
        assertNull(AppUpdateChecker.parseReleaseJson(validNewerJson, currentVersion = "1.4.0"))

        // Older version returns null
        assertNull(AppUpdateChecker.parseReleaseJson(validNewerJson, currentVersion = "2.0.0"))

        // Release without HTTPS APK asset returns null
        val noApkJson = """
            {
              "tag_name": "v2.0.0",
              "body": "Source only",
              "assets": [
                {
                  "name": "app.apk",
                  "browser_download_url": "http://insecure.example.com/app.apk"
                }
              ]
            }
        """.trimIndent()
        assertNull(AppUpdateChecker.parseReleaseJson(noApkJson, currentVersion = "1.0"))
        assertNull(AppUpdateChecker.parseReleaseJson("not valid json", currentVersion = "1.0"))
    }

    @Test
    fun `AppUpdateChecker config and detailed parsing cover v1_1_25, first APK, up-to-date, and errors`() {
        assertEquals(
            "https://api.github.com/repos/Soumensonu/Smart-File-Organizer/releases/latest",
            AppUpdateChecker.DEFAULT_RELEASES_API_URL
        )
        assertEquals("SmartFileOrganizer", AppUpdateChecker.USER_AGENT)

        assertTrue(AppUpdateChecker.isNewerVersion("1.0", "v1.1.25"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.1.24", "v1.1.25"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.1.25", "v1.1.25"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.1.26", "v1.1.25"))

        val releaseJson = """
            {
              "tag_name": "v1.1.25",
              "body": "Performance polish",
              "assets": [
                {
                  "name": "SmartFileOrganizer-release.apk",
                  "browser_download_url": "https://github.com/Soumensonu/Smart-File-Organizer/releases/download/v1.1.25/SmartFileOrganizer-release.apk"
                },
                {
                  "name": "SmartFileOrganizer-debug.apk",
                  "browser_download_url": "https://github.com/Soumensonu/Smart-File-Organizer/releases/download/v1.1.25/SmartFileOrganizer-debug.apk"
                }
              ]
            }
        """.trimIndent()

        val available = AppUpdateChecker.parseReleaseJsonDetailed(releaseJson, "1.0")
        assertTrue(available is UpdateCheckResult.UpdateAvailable)
        val info = (available as UpdateCheckResult.UpdateAvailable).info
        assertEquals("1.1.25", info.latestVersion)
        assertEquals("SmartFileOrganizer-release.apk", info.apkFileName)

        val upToDate = AppUpdateChecker.parseReleaseJsonDetailed(releaseJson, "1.1.25")
        assertTrue(upToDate is UpdateCheckResult.UpToDate)

        val malformed = AppUpdateChecker.parseReleaseJsonDetailed("{broken", "1.0")
        assertTrue(malformed is UpdateCheckResult.Error)

        val missingApk = AppUpdateChecker.parseReleaseJsonDetailed(
            """{"tag_name": "v2.0.0", "body": "Notes", "assets": []}""",
            "1.0"
        )
        assertTrue(missingApk is UpdateCheckResult.Error)
    }
}
