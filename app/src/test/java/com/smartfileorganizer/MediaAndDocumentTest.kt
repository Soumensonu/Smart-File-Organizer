package com.smartfileorganizer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.smartfileorganizer.core.navigation.AppRoute
import com.smartfileorganizer.data.fileops.FileOperationsRepository
import com.smartfileorganizer.feature.media.AudioPlaybackService
import com.smartfileorganizer.feature.media.AudioRepeatMode
import com.smartfileorganizer.feature.media.SleepTimerOption
import com.smartfileorganizer.feature.media.VideoPlaybackPreferences
import com.smartfileorganizer.feature.media.formatMediaTimeMs
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MediaAndDocumentTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun fileTypeHelpers_recognizePdfDocVideoAudio() {
        assertTrue(FileOperationsRepository.isPdfFile("report.PDF"))
        assertTrue(FileOperationsRepository.isPdfFile("/storage/emulated/0/Download/invoice.pdf"))
        assertFalse(FileOperationsRepository.isPdfFile("notes.txt"))

        assertTrue(FileOperationsRepository.isVideoFile("movie.mp4"))
        assertTrue(FileOperationsRepository.isVideoFile("clip.MKV"))
        assertFalse(FileOperationsRepository.isVideoFile("song.mp3"))

        assertTrue(FileOperationsRepository.isAudioFile("track.mp3"))
        assertTrue(FileOperationsRepository.isAudioFile("voice.m4a"))
        assertFalse(FileOperationsRepository.isAudioFile("photo.jpg"))

        assertTrue(FileOperationsRepository.isEditableTextFile("draft.doc"))
        assertTrue(FileOperationsRepository.QUICK_CREATE_EXTENSIONS.contains(".pdf"))
        assertTrue(FileOperationsRepository.QUICK_CREATE_EXTENSIONS.contains(".doc"))
    }

    @Test
    fun createPdfFile_and_createFileWithPdfExt_produceNonEmptyPdf() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = FileOperationsRepository()
        val parentDir = tempFolder.newFolder("docs")

        val sampleContent = buildString {
            repeat(80) { i ->
                append("Line ${i + 1}: Smart File Organizer native PDF generator test paragraph.\n")
            }
        }

        val pdfFile = repo.createFile(
            context = context,
            parentDirPath = parentDir.absolutePath,
            fileName = "summary.pdf",
            initialContent = sampleContent
        )

        val pdfSupported = runCatching {
            val doc = android.graphics.pdf.PdfDocument()
            val info = android.graphics.pdf.PdfDocument.PageInfo.Builder(100, 100, 1).create()
            val page = doc.startPage(info)
            page.canvas.drawColor(android.graphics.Color.WHITE)
            doc.finishPage(page)
            val baos = java.io.ByteArrayOutputStream()
            doc.writeTo(baos)
            doc.close()
            baos.size() > 0
        }.getOrDefault(false)

        if (pdfSupported) {
            assertNotNull(pdfFile)
            assertTrue(pdfFile!!.exists())
            assertTrue(pdfFile.name.endsWith(".pdf"))
            assertTrue("Expected non-empty PDF output", pdfFile.length() > 0L)

            val header = pdfFile.inputStream().use { stream ->
                val buf = ByteArray(5)
                stream.read(buf)
                String(buf, Charsets.US_ASCII)
            }
            assertEquals("%PDF-", header)

            val secondPdf = repo.createPdfFile(
                context = context,
                parentDirPath = parentDir.absolutePath,
                fileName = "summary.pdf",
                content = "Second doc"
            )
            assertNotNull(secondPdf)
            assertTrue(secondPdf!!.exists())
            assertFalse(secondPdf.name == pdfFile.name)
        } else {
            // Confirm createPdfFile rejects invalid names safely on JVM without crashing
            val bad = repo.createPdfFile(
                context = context,
                parentDirPath = parentDir.absolutePath,
                fileName = "../bad/name.pdf",
                content = "test"
            )
            assertTrue(bad == null)
        }
    }

    @Test
    fun createFile_withDocExtension_writesEditableUtf8Content() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = FileOperationsRepository()
        val parentDir = tempFolder.newFolder("doc_notes")

        val docFile = repo.createFile(
            context = context,
            parentDirPath = parentDir.absolutePath,
            fileName = "meeting.doc",
            initialContent = "Agenda items"
        )

        assertNotNull(docFile)
        assertEquals("Agenda items", File(docFile!!.absolutePath).readText(Charsets.UTF_8))
    }

    @Test
    fun formatMediaTimeMs_formatsMinutesAndHoursCorrectly() {
        assertEquals("00:00", formatMediaTimeMs(0))
        assertEquals("00:00", formatMediaTimeMs(-5000))
        assertEquals("01:05", formatMediaTimeMs(65_000))
        assertEquals("1:01:05", formatMediaTimeMs(3_665_000))
    }

    @Test
    fun audioRepeatMode_cyclesOffAllOneOff() {
        assertEquals(AudioRepeatMode.ALL, AudioRepeatMode.OFF.next())
        assertEquals(AudioRepeatMode.ONE, AudioRepeatMode.ALL.next())
        assertEquals(AudioRepeatMode.OFF, AudioRepeatMode.ONE.next())
    }

    @Test
    fun sleepTimer_and_timerFormatting_areConsistent() {
        assertEquals(0, SleepTimerOption.OFF.durationMinutes)
        assertEquals(15, SleepTimerOption.MIN_15.durationMinutes)
        assertEquals(30, SleepTimerOption.MIN_30.durationMinutes)
        assertEquals(60, SleepTimerOption.MIN_60.durationMinutes)
        assertEquals("05:09", AudioPlaybackService.formatRemainingTimer(309))
    }

    @Test
    fun videoPlaybackPreferences_savesAndClearsPosition() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val path = "/storage/emulated/0/Movies/demo.mp4"

        VideoPlaybackPreferences.clearPosition(context, path)
        assertEquals(0, VideoPlaybackPreferences.getLastPosition(context, path))

        VideoPlaybackPreferences.savePosition(context, path, 42_500)
        assertEquals(42_500, VideoPlaybackPreferences.getLastPosition(context, path))

        VideoPlaybackPreferences.clearPosition(context, path)
        assertEquals(0, VideoPlaybackPreferences.getLastPosition(context, path))
    }

    @Test
    fun mediaAndDocumentRoutes_urlEncodeFilePaths() {
        val path = "/storage/emulated/0/My Folder/clip 1.mp4"
        val videoRoute = AppRoute.videoPlayerRoute(path)
        val audioRoute = AppRoute.audioPlayerRoute("/storage/emulated/0/Music/a b.mp3")
        val pdfRoute = AppRoute.pdfViewerRoute("/storage/emulated/0/Docs/file 1.pdf")

        assertTrue(videoRoute.startsWith("video_player?path="))
        assertTrue(videoRoute.contains("%2F"))
        assertTrue(audioRoute.startsWith("audio_player?path="))
        assertTrue(pdfRoute.startsWith("pdf_viewer?path="))
    }
}
