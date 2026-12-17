package io.github.autostoryposter.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTypesTest {
    @Test
    fun imageExtensions_areImages() {
        listOf("a.jpg", "a.JPEG", "a.png", "a.webp", "a.heic", "a.gif").forEach { assertTrue(it, MediaTypes.isImage(it)) }
    }

    @Test
    fun videoExtensions_areNotImages() {
        listOf("a.mp4", "a.3gp", "a.webm", "noext").forEach { assertFalse(it, MediaTypes.isImage(it)) }
    }

    @Test
    fun mimeFor_singleFile() {
        assertEquals("image/*", MediaTypes.mimeFor("x.jpg"))
        assertEquals("video/*", MediaTypes.mimeFor("x.mp4"))
    }

    @Test
    fun shareMime_allVideos() = assertEquals("video/*", MediaTypes.shareMime(listOf("a.mp4", "b.mp4")))

    @Test
    fun shareMime_allImages() = assertEquals("image/*", MediaTypes.shareMime(listOf("a.jpg", "b.png")))

    @Test
    fun shareMime_mixed() = assertEquals("*/*", MediaTypes.shareMime(listOf("a.jpg", "b.mp4")))

    @Test
    fun photoNeverLongForWhatsApp() = assertFalse(VideoFiles.isLongForWhatsApp(0))
}
