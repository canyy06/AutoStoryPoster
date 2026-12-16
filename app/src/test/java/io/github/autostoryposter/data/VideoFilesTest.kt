package io.github.autostoryposter.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VideoFilesTest {
    private val files = VideoFiles(File("build/tmp/videofilestest"))

    @Test
    fun newFileName_isUniqueMp4() {
        val a = files.newFileName("mp4")
        val b = files.newFileName("mp4")
        assertTrue(a.endsWith(".mp4"))
        assertNotEquals(a, b)
    }

    @Test
    fun newFileName_blankExtensionDefaultsToMp4() {
        assertTrue(files.newFileName("").endsWith(".mp4"))
    }

    @Test
    fun displayNameFrom_stripsExtension() {
        assertEquals("promo", VideoFiles.displayNameFrom("promo.mp4", 1))
    }

    @Test
    fun displayNameFrom_nullUsesIndex() {
        assertEquals("Video 3", VideoFiles.displayNameFrom(null, 3))
    }

    @Test
    fun videoFile_isInsideVideosDir() {
        assertEquals(File(files.videosDir, "x.mp4"), files.videoFile("x.mp4"))
        assertEquals("videos", files.videosDir.name)
    }

    @Test
    fun isLongForWhatsApp_thresholdIs60s() {
        assertFalse(VideoFiles.isLongForWhatsApp(60_000))
        assertTrue(VideoFiles.isLongForWhatsApp(60_001))
    }

    @Test
    fun formatDuration_minutesSeconds() {
        assertEquals("1:05", VideoFiles.formatDuration(65_000))
        assertEquals("0:00", VideoFiles.formatDuration(0))
    }
}
