package io.github.autostoryposter.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Turns private video files into content:// URIs another app may read. */
class VideoUris(private val context: Context) {
    private val authority = "${context.packageName}.fileprovider"

    fun uriFor(file: File): Uri = FileProvider.getUriForFile(context, authority, file)

    /** Adds ClipData + read grant so every URI is readable by [packageName]. */
    fun grant(intent: Intent, uris: List<Uri>, packageName: String) {
        if (uris.isNotEmpty()) {
            val clip = ClipData.newUri(context.contentResolver, "video", uris.first())
            uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            intent.clipData = clip
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        uris.forEach { context.grantUriPermission(packageName, it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }
}
