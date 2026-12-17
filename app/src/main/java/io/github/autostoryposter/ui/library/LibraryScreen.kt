package io.github.autostoryposter.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.autostoryposter.R
import io.github.autostoryposter.data.MediaTypes
import io.github.autostoryposter.data.VideoFiles
import io.github.autostoryposter.data.db.VideoEntity
import io.github.autostoryposter.ui.appViewModel
import io.github.autostoryposter.ui.components.BigButton
import io.github.autostoryposter.ui.components.EmptyState

@Composable
fun LibraryScreen() {
    val vm = appViewModel { LibraryViewModel(it.videos) }
    val videos by vm.videos.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val result by vm.lastResult.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        vm.import(uris)
    }

    LaunchedEffect(result) {
        val r = result ?: return@LaunchedEffect
        val msg = if (r.failed == 0) {
            context.resources.getQuantityString(R.plurals.import_done, r.imported, r.imported)
        } else {
            context.getString(R.string.import_partial, r.imported, r.failed)
        }
        vm.consumeResult()
        snackbar.showSnackbar(msg)
    }

    var renaming by remember { mutableStateOf<VideoEntity?>(null) }
    var deleting by remember { mutableStateOf<VideoEntity?>(null) }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.library_title), style = MaterialTheme.typography.titleLarge)
            BigButton(
                text = stringResource(R.string.add_videos),
                icon = Icons.Filled.Add,
                enabled = progress == null,
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                },
            )
            progress?.let { p ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.copying_progress, minOf(p.done + 1, p.total), p.total))
                    LinearProgressIndicator(progress = { p.overall }, modifier = Modifier.fillMaxWidth())
                }
            }
            if (videos.isEmpty() && progress == null) {
                EmptyState(stringResource(R.string.library_empty))
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(160.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(videos, key = { it.id }) { video ->
                        VideoCard(
                            video = video,
                            thumb = { VideoThumbnail(vm.thumbFile(video), Modifier.fillMaxSize()) },
                            onRename = { renaming = video },
                            onDelete = { deleting = video },
                        )
                    }
                }
            }
        }
    }

    renaming?.let { video ->
        RenameDialog(
            initial = video.displayName,
            onDismiss = { renaming = null },
            onConfirm = { vm.rename(video, it); renaming = null },
        )
    }
    deleting?.let { video ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_video_title)) },
            text = { Text(stringResource(R.string.delete_video_text, video.displayName)) },
            confirmButton = {
                TextButton(onClick = { vm.delete(video); deleting = null }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun VideoCard(
    video: VideoEntity,
    thumb: @Composable () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Card(shape = RoundedCornerShape(12.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f)) {
            thumb()
            Surface(
                color = Color.Black.copy(alpha = 0.6f),
                contentColor = Color.White,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
            ) {
                Text(durationLabel(video), Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
        }
        Row(Modifier.padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                video.displayName,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.rename)) },
                        leadingIcon = { Icon(Icons.Filled.Edit, null) },
                        onClick = { menu = false; onRename() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete)) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
        if (VideoFiles.isLongForWhatsApp(video.durationMs)) {
            Text(
                stringResource(R.string.long_video_warning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
            )
        }
    }
}

/** "0:15" for a video, "Photo" for a picture. */
@Composable
fun durationLabel(video: VideoEntity): String =
    if (MediaTypes.isImage(video.fileName)) stringResource(R.string.media_photo)
    else VideoFiles.formatDuration(video.durationMs)

@Composable
private fun RenameDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename)) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onConfirm(text) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
