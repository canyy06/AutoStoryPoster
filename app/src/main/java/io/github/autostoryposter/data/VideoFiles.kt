package io.github.autostoryposter.data

import java.io.File
import java.util.UUID

/** Where imported videos and their thumbnails live inside the app's private storage. */
class VideoFiles(baseDir: File) {
    val videosDir = File(baseDir, "videos")
    val thumbsDir = File(baseDir, "thumbs")

    fun videoFile(fileName: String) = File(videosDir, fileName)

    fun thumbFile(videoId: Long) = File(thumbsDir, "$videoId.jpg")

    fun newFileName(extension: String): String {
        val ext = extension.trim().trimStart('.').ifBlank { "mp4" }.lowercase()
        return "${UUID.randomUUID()}.$ext"
    }

    companion object {
        /** WhatsApp status videos longer than this get split or need trimming. */
        private const val WHATSAPP_LIMIT_MS = 60_000L

        fun isLongForWhatsApp(durationMs: Long) = durationMs > WHATSAPP_LIMIT_MS

        fun displayNameFrom(original: String?, index: Int): String {
            val name = original?.substringBeforeLast('.')?.trim()
            return if (name.isNullOrEmpty()) "Video $index" else name
        }

        fun formatDuration(ms: Long): String {
            val total = ms / 1000
            return "%d:%02d".format(total / 60, total % 60)
        }
    }
}
