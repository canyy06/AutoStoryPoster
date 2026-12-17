package io.github.autostoryposter.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import io.github.autostoryposter.data.db.VideoDao
import io.github.autostoryposter.data.db.VideoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ImportResult(val imported: Int, val failed: Int)

/** Copies picked videos into private storage so they survive deletion from the gallery. */
class VideoRepository(
    private val context: Context,
    private val dao: VideoDao,
    val files: VideoFiles = VideoFiles(context.filesDir),
) {
    fun observeVideos(): Flow<List<VideoEntity>> = dao.observeAll()

    fun file(video: VideoEntity): File = files.videoFile(video.fileName)

    /**
     * Imports each uri independently: a failure deletes that item's partial files and the
     * rest continue. [onProgress] gets (finished items, total items, fraction of current copy).
     */
    suspend fun import(
        uris: List<Uri>,
        onProgress: (done: Int, total: Int, fraction: Float) -> Unit,
    ): ImportResult = withContext(Dispatchers.IO) {
        files.videosDir.mkdirs()
        files.thumbsDir.mkdirs()
        var ok = 0
        var failed = 0
        uris.forEachIndexed { index, uri ->
            onProgress(index, uris.size, 0f)
            if (importOne(uri, index + 1) { f -> onProgress(index, uris.size, f) }) ok++ else failed++
        }
        onProgress(uris.size, uris.size, 1f)
        ImportResult(ok, failed)
    }

    private suspend fun importOne(uri: Uri, index: Int, onFraction: (Float) -> Unit): Boolean {
        val resolver = context.contentResolver
        var target: File? = null
        var videoId: Long? = null
        return try {
            val (name, size) = queryNameAndSize(uri)
            val mime = resolver.getType(uri)
            val isImageMime = mime?.startsWith("image/") == true
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime ?: "")
                ?: if (isImageMime) "jpg" else "mp4"
            val dest = files.videoFile(files.newFileName(ext)).also { target = it }
            val input = resolver.openInputStream(uri) ?: error("cannot open $uri")
            input.use { inp ->
                FileOutputStream(dest).use { out ->
                    val buf = ByteArray(256 * 1024)
                    var copied = 0L
                    while (true) {
                        val n = inp.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        copied += n
                        if (size > 0) onFraction((copied.toFloat() / size).coerceAtMost(1f))
                    }
                }
            }
            val durationMs = if (MediaTypes.isImage(dest.name)) 0L else readDuration(dest)
            val id = dao.insert(
                VideoEntity(
                    fileName = dest.name,
                    displayName = VideoFiles.displayNameFrom(name, index),
                    durationMs = durationMs,
                    sizeBytes = dest.length(),
                    addedAt = System.currentTimeMillis(),
                )
            ).also { videoId = it }
            writeThumbnail(dest, files.thumbFile(id))
            true
        } catch (e: Exception) {
            Log.w(TAG, "Import failed for one video", e)
            target?.delete()
            videoId?.let { id -> files.thumbFile(id).delete(); dao.get(id)?.let { dao.delete(it) } }
            false
        }
    }

    suspend fun delete(video: VideoEntity) = withContext(Dispatchers.IO) {
        dao.delete(video) // schedule_videos rows cascade
        files.videoFile(video.fileName).delete()
        files.thumbFile(video.id).delete()
    }

    suspend fun rename(id: Long, name: String) {
        val clean = name.trim()
        if (clean.isNotEmpty()) dao.rename(id, clean)
    }

    private fun queryNameAndSize(uri: Uri): Pair<String?, Long> {
        context.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null
        )?.use { c ->
            if (c.moveToFirst()) {
                val name = c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { c.getString(it) }
                val size = c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }
                    ?.let { c.getLong(it) } ?: -1L
                return name to size
            }
        }
        return null to -1L
    }

    private fun readDuration(file: File): Long {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.absolutePath)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            r.release()
        }
    }

    private fun writeThumbnail(media: File, out: File) {
        if (MediaTypes.isImage(media.name)) return writeImageThumbnail(media, out)
        val video = media
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(video.absolutePath)
            val frame = r.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: r.frameAtTime ?: return
            val scale = 480f / maxOf(frame.width, frame.height)
            val bmp = if (scale < 1f) {
                Bitmap.createScaledBitmap(frame, (frame.width * scale).toInt(), (frame.height * scale).toInt(), true)
            } else frame
            FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        } catch (e: Exception) {
            Log.w(TAG, "Thumbnail failed", e) // not fatal: the grid shows a placeholder
        } finally {
            r.release()
        }
    }

    /** Decodes a downsampled copy of a photo (never the full-size bitmap) and saves it as JPEG. */
    private fun writeImageThumbnail(image: File, out: File) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(image.absolutePath, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 480) sample *= 2
            val bmp = BitmapFactory.decodeFile(image.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return
            FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        } catch (e: Exception) {
            Log.w(TAG, "Image thumbnail failed", e)
        }
    }

    private companion object {
        const val TAG = "VideoRepository"
    }
}
