package io.github.autostoryposter.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.autostoryposter.R
import io.github.autostoryposter.data.db.RunLogDao
import io.github.autostoryposter.data.db.RunLogEntity
import io.github.autostoryposter.ui.appViewModel
import io.github.autostoryposter.ui.components.EmptyState
import io.github.autostoryposter.ui.resultIcon
import io.github.autostoryposter.ui.resultLabelRes
import io.github.autostoryposter.ui.targetLabel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class HistoryViewModel(dao: RunLogDao) : ViewModel() {
    val logs: StateFlow<List<RunLogEntity>> =
        dao.observeRecent().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

private val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

@Composable
fun HistoryScreen() {
    val vm = appViewModel { HistoryViewModel(it.db.runLogDao()) }
    val logs by vm.logs.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.history_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.history_subtitle), style = MaterialTheme.typography.bodyMedium)
        if (logs.isEmpty()) {
            EmptyState(stringResource(R.string.history_empty))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(logs, key = { it.id }) { LogRow(it) }
            }
        }
    }
}

@Composable
private fun LogRow(log: RunLogEntity) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(resultIcon(log.result), fontSize = 28.sp, modifier = Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text(targetLabel(log.target), style = MaterialTheme.typography.titleMedium)
                Text(
                    formatter.format(Instant.ofEpochMilli(log.startedAt).atZone(ZoneId.systemDefault())) +
                        " · " + pluralStringResource(R.plurals.video_count, log.videoCount, log.videoCount),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(stringResource(resultLabelRes(log.result)), style = MaterialTheme.typography.bodyMedium)
                log.message?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
