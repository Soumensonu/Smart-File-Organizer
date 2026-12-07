package com.smartfileorganizer

import com.smartfileorganizer.core.navigation.AppRoute
import com.smartfileorganizer.data.duplicates.DuplicateFinderRepository
import com.smartfileorganizer.data.organizer.FileOrganizerRepository
import com.smartfileorganizer.data.organizer.OrganizationPlanItem
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SmartFileOrganizerUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `foundation routes resolve accurately`() {
        assertEquals("home", AppRoute.HOME)
        assertEquals("category_files/{categoryId}", AppRoute.CATEGORY_FILES)
        assertEquals("category_files/images", AppRoute.categoryFilesRoute("images"))
        assertEquals("organize_preview", AppRoute.ORGANIZE_PREVIEW)
        assertEquals("duplicates", AppRoute.DUPLICATES)
    }

    @Test
    fun `category resolution matches extensions case-insensitively`() {
        assertEquals(FileScannerRepository.CATEGORY_IMAGES, FileScannerRepository.resolveCategoryId("JPG"))
        assertEquals(FileScannerRepository.CATEGORY_IMAGES, FileScannerRepository.resolveCategoryId("heic"))
        assertEquals(FileScannerRepository.CATEGORY_VIDEOS, FileScannerRepository.resolveCategoryId("Mp4"))
        assertEquals(FileScannerRepository.CATEGORY_AUDIO, FileScannerRepository.resolveCategoryId("FLAC"))
        assertEquals(FileScannerRepository.CATEGORY_DOCUMENTS, FileScannerRepository.resolveCategoryId("pdf"))
        assertEquals(FileScannerRepository.CATEGORY_APKS, FileScannerRepository.resolveCategoryId("APK"))
        assertEquals(FileScannerRepository.CATEGORY_ARCHIVES, FileScannerRepository.resolveCategoryId("zip"))
        assertNull(FileScannerRepository.resolveCategoryId("unknown_ext"))
    }

    @Test
    fun `file size formatter formats bytes KB MB GB`() {
        assertEquals("0 B", FileScannerRepository.formatFileSize(0L))
        assertEquals("512 B", FileScannerRepository.formatFileSize(512L))
        assertEquals("2.0 KB", FileScannerRepository.formatFileSize(2048L))
    }

    @Test
    fun `organizer maps category IDs to structured subfolder names`() {
        assertEquals("Images", FileOrganizerRepository.resolveTargetSubfolderName(FileScannerRepository.CATEGORY_IMAGES))
        assertEquals("Videos", FileOrganizerRepository.resolveTargetSubfolderName(FileScannerRepository.CATEGORY_VIDEOS))
        assertEquals("Audio", FileOrganizerRepository.resolveTargetSubfolderName(FileScannerRepository.CATEGORY_AUDIO))
        assertEquals("Documents", FileOrganizerRepository.resolveTargetSubfolderName(FileScannerRepository.CATEGORY_DOCUMENTS))
        assertEquals("APKs", FileOrganizerRepository.resolveTargetSubfolderName(FileScannerRepository.CATEGORY_APKS))
        assertEquals("Archives", FileOrganizerRepository.resolveTargetSubfolderName(FileScannerRepository.CATEGORY_ARCHIVES))
    }

    @Test
    fun `resolveUniqueFileName generates non-overwriting names`() {
        val destDir = tempFolder.newFolder("Documents")
        assertEquals("report.pdf", FileOrganizerRepository.resolveUniqueFileName(destDir, "report.pdf"))

        File(destDir, "report.pdf").writeText("existing1")
        assertEquals("report (1).pdf", FileOrganizerRepository.resolveUniqueFileName(destDir, "report.pdf"))

        File(destDir, "report (1).pdf").writeText("existing2")
        assertEquals("report (2).pdf", FileOrganizerRepository.resolveUniqueFileName(destDir, "report.pdf"))
        assertTrue(File(destDir, "report.pdf").exists())
    }

    @Test
    fun `executeOrganizationPlan moves files and undoLastOrganization restores them safely`() = runTest {
        val downloadFolder = tempFolder.newFolder("Download")
        val targetFolder = tempFolder.newFolder("SmartOrganized_Docs")
        val sourceFile = File(downloadFolder, "invoice.pdf").apply {
            writeText("Invoice Content 2026")
        }

        val scannedFile = ScannedFile(
            id = sourceFile.absolutePath,
            name = sourceFile.name,
            path = sourceFile.absolutePath,
            sizeBytes = sourceFile.length(),
            lastModified = sourceFile.lastModified(),
            extension = "pdf",
            categoryId = FileScannerRepository.CATEGORY_DOCUMENTS
        )

        val planItem = OrganizationPlanItem(
            file = scannedFile,
            targetCategoryName = "Documents",
            destinationFolderPath = targetFolder.absolutePath,
            destinationFileName = "invoice.pdf",
            isSelected = true
        )

        val repo = FileOrganizerRepository()
        val organizeResult = repo.executeOrganizationPlan(context = null, planItems = listOf(planItem))

        assertEquals(1, organizeResult.movedCount)
        assertEquals(0, organizeResult.failedCount)
        assertEquals(1, organizeResult.movedRecords.size)
        assertFalse(sourceFile.exists())
        assertTrue(File(targetFolder, "invoice.pdf").exists())

        val undoResult = repo.undoLastOrganization(context = null, records = organizeResult.movedRecords)
        assertEquals(1, undoResult.movedCount)
        assertTrue(sourceFile.exists())
        assertFalse(File(targetFolder, "invoice.pdf").exists())
    }

    @Test
    fun `DuplicateFinderRepository detects identical SHA-256 files and ignores different content`() = runTest {
        val dirA = tempFolder.newFolder("DirA")
        val dirB = tempFolder.newFolder("DirB")

        val copy1 = File(dirA, "photo.jpg").apply { writeText("IDENTICAL_IMAGE_PAYLOAD_12345") }
        val copy2 = File(dirB, "photo_backup.jpg").apply { writeText("IDENTICAL_IMAGE_PAYLOAD_12345") }
        val sameSizeDiffContent = File(dirB, "different.jpg").apply { writeText("DIFFERENT_IMAGE_PAYLOAD_99999") }

        val hash1 = DuplicateFinderRepository.computeFileSha256(copy1)
        val hash2 = DuplicateFinderRepository.computeFileSha256(copy2)
        val hashDiff = DuplicateFinderRepository.computeFileSha256(sameSizeDiffContent)

        assertNotNull(hash1)
        assertEquals(hash1, hash2)
        assertFalse(hash1 == hashDiff)

        val scannedList = listOf(
            ScannedFile(copy1.absolutePath, copy1.name, copy1.absolutePath, copy1.length(), 1000L, "jpg", "images"),
            ScannedFile(copy2.absolutePath, copy2.name, copy2.absolutePath, copy2.length(), 2000L, "jpg", "images"),
            ScannedFile(sameSizeDiffContent.absolutePath, sameSizeDiffContent.name, sameSizeDiffContent.absolutePath, sameSizeDiffContent.length(), 3000L, "jpg", "images")
        )

        val duplicateRepo = DuplicateFinderRepository()
        val groups = duplicateRepo.findDuplicateGroups(scannedList)

        assertEquals(1, groups.size)
        assertEquals(2, groups.first().files.size)
        assertEquals(copy1.length(), groups.first().wastedSpaceBytes)
    }

    @Test
    fun `FileActionHelper resolves MIME types accurately with fallback`() {
        assertEquals("application/pdf", com.smartfileorganizer.core.utils.FileActionHelper.resolveMimeType("invoice.PDF"))
        assertEquals("image/jpeg", com.smartfileorganizer.core.utils.FileActionHelper.resolveMimeType("/storage/emulated/0/photo.jpg"))
        assertEquals("video/mp4", com.smartfileorganizer.core.utils.FileActionHelper.resolveMimeType("clip.mp4"))
        assertEquals("application/vnd.android.package-archive", com.smartfileorganizer.core.utils.FileActionHelper.resolveMimeType("app.apk"))
        assertEquals("*/*", com.smartfileorganizer.core.utils.FileActionHelper.resolveMimeType("file_without_extension"))
    }

    @Test
    fun `filterAndSortCategoryFiles filters by filename and sorts by all four options`() {
        val sampleFiles = listOf(
            ScannedFile("1", "zebra_report.pdf", "/path/zebra_report.pdf", 500L, 2000L, "pdf", "documents"),
            ScannedFile("2", "alpha_notes.txt", "/path/alpha_notes.txt", 5000L, 1000L, "txt", "documents"),
            ScannedFile("3", "beta_report.pdf", "/path/beta_report.pdf", 1500L, 3000L, "pdf", "documents")
        )

        val newest = com.smartfileorganizer.feature.category.filterAndSortCategoryFiles(
            files = sampleFiles,
            searchQuery = "",
            sortOption = com.smartfileorganizer.feature.category.CategoryFileSortOption.NEWEST_FIRST
        )
        assertEquals(listOf("3", "1", "2"), newest.map { it.id })

        val oldest = com.smartfileorganizer.feature.category.filterAndSortCategoryFiles(
            files = sampleFiles,
            searchQuery = "",
            sortOption = com.smartfileorganizer.feature.category.CategoryFileSortOption.OLDEST_FIRST
        )
        assertEquals(listOf("2", "1", "3"), oldest.map { it.id })

        val largest = com.smartfileorganizer.feature.category.filterAndSortCategoryFiles(
            files = sampleFiles,
            searchQuery = "",
            sortOption = com.smartfileorganizer.feature.category.CategoryFileSortOption.LARGEST_SIZE
        )
        assertEquals(listOf("2", "3", "1"), largest.map { it.id })

        val byName = com.smartfileorganizer.feature.category.filterAndSortCategoryFiles(
            files = sampleFiles,
            searchQuery = "",
            sortOption = com.smartfileorganizer.feature.category.CategoryFileSortOption.NAME_ASC
        )
        assertEquals(listOf("2", "3", "1"), byName.map { it.id })

        val filtered = com.smartfileorganizer.feature.category.filterAndSortCategoryFiles(
            files = sampleFiles,
            searchQuery = "REPORT",
            sortOption = com.smartfileorganizer.feature.category.CategoryFileSortOption.NAME_ASC
        )
        assertEquals(listOf("beta_report.pdf", "zebra_report.pdf"), filtered.map { it.name })
    }

    @Test
    fun `MediaThumbnailLoader calculates power-of-two inSampleSize and formats durations`() {
        assertEquals(1, com.smartfileorganizer.core.utils.MediaThumbnailLoader.calculateInSampleSize(300, 300, 320, 320))
        assertEquals(4, com.smartfileorganizer.core.utils.MediaThumbnailLoader.calculateInSampleSize(4032, 3024, 512, 512))
        assertEquals("01:25", com.smartfileorganizer.core.utils.MediaThumbnailLoader.formatDuration(85_000L))
        assertEquals("1:02:05", com.smartfileorganizer.core.utils.MediaThumbnailLoader.formatDuration(3_725_000L))
    }

    @Test
    fun `defaultViewModeForCategory defaults to GRID for images and videos and LIST for others`() {
        assertEquals(
            com.smartfileorganizer.feature.category.CategoryViewMode.GRID,
            com.smartfileorganizer.feature.category.defaultViewModeForCategory(FileScannerRepository.CATEGORY_IMAGES)
        )
        assertEquals(
            com.smartfileorganizer.feature.category.CategoryViewMode.GRID,
            com.smartfileorganizer.feature.category.defaultViewModeForCategory(FileScannerRepository.CATEGORY_VIDEOS)
        )
        assertEquals(
            com.smartfileorganizer.feature.category.CategoryViewMode.LIST,
            com.smartfileorganizer.feature.category.defaultViewModeForCategory(FileScannerRepository.CATEGORY_DOCUMENTS)
        )
    }

    @Test
    fun `FileOperationsRepository renames, copies, moves, compresses to ZIP, and extracts ZIP safely`() = runTest {
        val repo = com.smartfileorganizer.data.fileops.FileOperationsRepository()
        val srcDir = tempFolder.newFolder("SourceDir")
        val destDir = tempFolder.newFolder("DestDir")
        val unzipDir = tempFolder.newFolder("UnzipDir")

        val noteFile = File(srcDir, "notes.txt").apply { writeText("Hello Smart File Organizer!") }

        // 1. Rename without typing extension preserves .txt
        val renameRes = repo.renameFile(context = null, filePath = noteFile.absolutePath, rawNewName = "renamed_notes")
        assertTrue(renameRes.isSuccess)
        val renamedFile = File(srcDir, "renamed_notes.txt")
        assertTrue(renamedFile.exists())

        // 2. Copy to destDir
        val copyRes = repo.copyFilesToDirectory(
            context = null,
            sourcePaths = listOf(renamedFile.absolutePath),
            targetDirPath = destDir.absolutePath
        )
        assertTrue(copyRes.isSuccess)
        assertEquals(1, copyRes.affectedCount)
        assertTrue(File(destDir, "renamed_notes.txt").exists())

        // 3. Compress to ZIP
        val zipRes = repo.compressToZip(
            context = null,
            sourcePaths = listOf(renamedFile.absolutePath),
            targetDirPath = destDir.absolutePath,
            zipFileName = "backup_bundle"
        )
        assertTrue(zipRes.isSuccess)
        val zipFile = File(destDir, "backup_bundle.zip")
        assertTrue(zipFile.exists())

        // 4. Extract ZIP
        val extractRes = repo.extractZip(
            context = null,
            zipFilePath = zipFile.absolutePath,
            targetDirPath = unzipDir.absolutePath
        )
        assertTrue(extractRes.isSuccess)
        assertEquals(1, extractRes.affectedCount)
        val extractedFile = File(File(unzipDir, "backup_bundle"), "renamed_notes.txt")
        assertTrue(extractedFile.exists())
        assertEquals("Hello Smart File Organizer!", extractedFile.readText())
    }

    @Test
    fun `TrashRepository moves files to recycle bin, serializes index, and restores to original path`() = runTest {
        val trashRoot = tempFolder.newFolder("TrashTestRoot")
        val docsDir = tempFolder.newFolder("UserDocs")
        val sampleDoc = File(docsDir, "budget_2026.xlsx").apply { writeText("SpreadsheetPayload") }

        val trashRepo = com.smartfileorganizer.data.trash.TrashRepository(
            customRootDir = trashRoot
        )

        val trashRes = trashRepo.moveFilesToTrash(context = null, sourcePaths = listOf(sampleDoc.absolutePath))
        assertTrue(trashRes.isSuccess)
        assertEquals(1, trashRes.affectedCount)
        assertFalse(sampleDoc.exists())

        val trashedItems = trashRepo.loadTrashedFiles()
        assertEquals(1, trashedItems.size)
        assertEquals("budget_2026.xlsx", trashedItems.first().fileName)
        assertEquals(30, trashedItems.first().daysRemaining())

        val restoreRes = trashRepo.restoreFromTrash(
            context = null,
            trashedIds = trashedItems.map { it.trashedId }.toSet()
        )
        assertTrue(restoreRes.isSuccess)
        assertEquals(1, restoreRes.affectedCount)
        assertTrue(sampleDoc.exists())
        assertEquals("SpreadsheetPayload", sampleDoc.readText())
        assertTrue(trashRepo.loadTrashedFiles().isEmpty())
    }

    @Test
    fun `FileOperationsRepository creates text files with default extension, avoids overwrite, reads and saves UTF-8 content`() = runTest {
        val repo = com.smartfileorganizer.data.fileops.FileOperationsRepository()
        val workspaceDir = tempFolder.newFolder("TextWorkspace")

        // 1. Default .txt when extension omitted
        val firstCreated = repo.createFile(
            context = null,
            parentDirPath = workspaceDir.absolutePath,
            fileName = "todo_list",
            initialContent = "1. Buy groceries\n2. Clean storage"
        )
        assertNotNull(firstCreated)
        assertEquals("todo_list.txt", firstCreated!!.name)
        assertEquals("1. Buy groceries\n2. Clean storage", repo.readTextFile(firstCreated.absolutePath))

        // 2. Creating same filename again generates conflict-free name "todo_list (1).txt"
        val duplicateCreated = repo.createFile(
            context = null,
            parentDirPath = workspaceDir.absolutePath,
            fileName = "todo_list.txt",
            initialContent = "Second copy"
        )
        assertNotNull(duplicateCreated)
        assertEquals("todo_list (1).txt", duplicateCreated!!.name)

        // 3. Save updated content and read back
        val savedOk = repo.saveTextFile(
            context = null,
            filePath = firstCreated.absolutePath,
            content = "Updated content with UTF-8 ✓"
        )
        assertTrue(savedOk)
        assertEquals("Updated content with UTF-8 ✓", repo.readTextFile(firstCreated.absolutePath))
    }

    @Test
    fun `FileOperationsRepository applyExtensionChip and isEditableTextFile work across code and text extensions`() {
        val companion = com.smartfileorganizer.data.fileops.FileOperationsRepository
        assertEquals("notes.md", companion.applyExtensionChip("notes.txt", ".md"))
        assertEquals("project_plan.json", companion.applyExtensionChip("project_plan", ".json"))
        assertEquals("notes.csv", companion.applyExtensionChip("", ".csv"))

        assertTrue(companion.isEditableTextFile("readme.md"))
        assertTrue(companion.isEditableTextFile("MainActivity.kt"))
        assertTrue(companion.isEditableTextFile("config.json"))
        assertTrue(companion.isEditableTextFile("index.html"))
        assertFalse(companion.isEditableTextFile("movie.mp4"))
        assertFalse(companion.isEditableTextFile("photo.jpg"))

        assertEquals("text_editor?path={path}", AppRoute.TEXT_EDITOR)
        assertTrue(AppRoute.textEditorRoute("/storage/emulated/0/notes.txt").startsWith("text_editor?path="))
    }
}

