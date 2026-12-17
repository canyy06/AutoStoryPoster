package io.github.autostoryposter.ui.schedule

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.autostoryposter.R
import io.github.autostoryposter.data.InstalledApps
import io.github.autostoryposter.data.VideoFiles
import io.github.autostoryposter.data.db.VideoEntity
import io.github.autostoryposter.data.model.Target
import io.github.autostoryposter.scheduling.DaysOfWeek
import io.github.autostoryposter.ui.appViewModel
import io.github.autostoryposter.ui.components.BigButton
import io.github.autostoryposter.ui.library.VideoThumbnail
import io.github.autostoryposter.ui.library.durationLabel
import io.github.autostoryposter.ui.targetLabel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen() {
    val context = LocalContext.current
    val vm = appViewModel { c ->
        ScheduleViewModel(
            schedules = c.schedules,
            videos = c.videos,
            alarms = c.alarmScheduler,
            availableTargets = Target.entries.filter {
                it != Target.WHATSAPP || InstalledApps.isInstalled(c.appContext, it)
            },
        )
    }
    val draft by vm.draft.collectAsStateWithLifecycle()
    val dirty by vm.dirty.collectAsStateWithLifecycle()
    val library by vm.library.collectAsStateWithLifecycle()
    val saved by vm.savedEvents.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showTime by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    LaunchedEffect(saved) {
        if (saved > 0) snackbar.showSnackbar(context.getString(R.string.plan_saved))
    }

    val d = draft ?: return
    val s = d.schedule
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val f = from.key as? Long
        val t = to.key as? Long
        if (f != null && t != null) vm.moveVideo(f, t)
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { inner ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "title") {
                Text(stringResource(R.string.plan_title), style = MaterialTheme.typography.titleLarge)
            }
            item(key = "time") {
                Section(stringResource(R.string.plan_time)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "%02d:%02d".format(s.hour, s.minute),
                            style = MaterialTheme.typography.displayMedium,
                            modifier = Modifier.weight(1f).clickable { showTime = true },
                        )
                        TextButton(onClick = { showTime = true }) { Text(stringResource(R.string.change)) }
                    }
                }
            }
            item(key = "days") {
                Section(stringResource(R.string.plan_days)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = s.daysOfWeekMask == DaysOfWeek.EVERY_DAY,
                            onClick = { vm.setEveryDay(s.daysOfWeekMask != DaysOfWeek.EVERY_DAY) },
                            label = { Text(stringResource(R.string.every_day)) },
                        )
                        DayOfWeek.entries.forEach { day ->
                            FilterChip(
                                selected = DaysOfWeek.contains(s.daysOfWeekMask, day),
                                onClick = { vm.toggleDay(day) },
                                label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault())) },
                            )
                        }
                    }
                }
            }
            item(key = "videos_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.plan_videos), style = MaterialTheme.typography.titleMedium)
                    if (d.videos.isNotEmpty()) {
                        Text(stringResource(R.string.plan_videos_order_hint), style = MaterialTheme.typography.bodyMedium)
                    }
                    BigButton(
                        text = stringResource(R.string.choose_videos),
                        icon = Icons.Filled.VideoLibrary,
                        outlined = true,
                        enabled = library.isNotEmpty(),
                        onClick = { showPicker = true },
                    )
                    if (library.isEmpty()) Text(stringResource(R.string.plan_no_library))
                }
            }
            items(d.videos, key = { it.id }) { video ->
                ReorderableItem(reorderState, key = video.id) { dragging ->
                    Card(
                        elevation = CardDefaults.cardElevation(if (dragging) 8.dp else 1.dp),
                    ) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${d.videos.indexOf(video) + 1}.", Modifier.padding(horizontal = 8.dp))
                            VideoThumbnail(vm.thumbFile(video.id), Modifier.size(56.dp))
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(video.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(durationLabel(video), style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { vm.removeVideo(video.id) }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_from_plan))
                            }
                            IconButton(modifier = Modifier.draggableHandle(), onClick = {}) {
                                Icon(Icons.Filled.DragHandle, contentDescription = stringResource(R.string.drag_to_reorder))
                            }
                        }
                    }
                }
            }
            item(key = "targets") {
                Section(stringResource(R.string.plan_targets)) {
                    vm.availableTargets.forEach { target ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { vm.toggleTarget(target) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = target in s.targets, onCheckedChange = { vm.toggleTarget(target) })
                            Text(targetLabel(target), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            item(key = "save") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!d.isRunnable) {
                        Text(stringResource(R.string.plan_incomplete), color = MaterialTheme.colorScheme.error)
                    }
                    BigButton(
                        text = stringResource(R.string.save_plan),
                        enabled = dirty && d.isRunnable,
                        onClick = vm::save,
                    )
                }
            }
        }
    }

    if (showTime) {
        TimeDialog(s.hour, s.minute, onDismiss = { showTime = false }) { h, m ->
            vm.setTime(h, m)
            showTime = false
        }
    }
    if (showPicker) {
        VideoPickerDialog(
            library = library,
            initial = d.videos.map { it.id }.toSet(),
            onDismiss = { showPicker = false },
            onConfirm = { vm.setVideos(it); showPicker = false },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(hour: Int, minute: Int, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    val state = rememberTimePickerState(hour, minute, DateFormat.is24HourFormat(LocalContext.current))
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state) },
        confirmButton = { TextButton(onClick = { onConfirm(state.hour, state.minute) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun VideoPickerDialog(
    library: List<VideoEntity>,
    initial: Set<Long>,
    onDismiss: () -> Unit,
    onConfirm: (Set<Long>) -> Unit,
) {
    var selected by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_videos)) },
        text = {
            LazyColumn {
                items(library, key = { it.id }) { v ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable {
                            selected = if (v.id in selected) selected - v.id else selected + v.id
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = v.id in selected, onCheckedChange = null)
                        Text(v.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(selected) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
