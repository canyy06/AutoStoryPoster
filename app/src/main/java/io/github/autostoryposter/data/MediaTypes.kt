package io.github.autostoryposter.data

/**
 * Photos and videos share one library. The kind is known from the file extension, which is
 * chosen from the MIME type at import time, so no database column is needed.
 */
object MediaTypes {
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp")

    fun isImage(fileName: String): Boolean =
        fileName.substringAfterLast('.', "").lowercase() in imageExtensions

    fun mimeFor(fileName: String): String = if (isImage(fileName)) "image/*" else "video/*"

    /** MIME type for sharing several files at once; mixed photo + video needs a wildcard. */
    fun shareMime(fileNames: List<String>): String = when {
        fileNames.isNotEmpty() && fileNames.all(::isImage) -> "image/*"
        fileNames.none(::isImage) -> "video/*"
        else -> "*/*"
    }
}
