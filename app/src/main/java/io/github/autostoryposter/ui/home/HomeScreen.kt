package io.github.autostoryposter.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.autostoryposter.R
import io.github.autostoryposter.container
import io.github.autostoryposter.data.ScheduleWithVideos
import io.github.autostoryposter.permissions.PermissionChecker
import io.github.autostoryposter.scheduling.NextRunCalculator
import io.github.autostoryposter.scheduling.isRunnable
import io.github.autostoryposter.share.ShareService
import io.github.autostoryposter.ui.appViewModel
import io.github.autostoryposter.ui.components.BigButton
import io.github.autostoryposter.ui.resultIcon
import io.github.autostoryposter.ui.resultLabelRes
import io.github.autostoryposter.ui.targetLabel
import io.github.autostoryposter.ui.targetShortLabelRes
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(onOpenPermissions: () -> Unit, onOpenSchedule: () -> Unit) {
    val context = LocalContext.current
    val vm = appViewModel {
        HomeViewModel(it.schedules, it.db.runLogDao(), it.alarmScheduler, PermissionChecker(it.appContext))
    }
    val active by vm.active.collectAsStateWithLifecycle()
    val todayLogs by vm.todayLogs.collectAsStateWithLifecycle()
    val permissions by vm.permissionStatus.collectAsStateWithLifecycle()
    val businessName by produceState("") { context.container.settings.settings.collect { value = it.businessName } }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            businessName.ifBlank { stringResource(R.string.app_name) },
            style = MaterialTheme.typography.titleLarge,
        )

        if (permissions.missingCount > 0) {
            Card(
                Modifier.fillMaxWidth().clickable(onClick = onOpenPermissions),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Warning, contentDescription = null)
                    Text(
                        pluralStringResource(R.plurals.permissions_missing, permissions.missingCount, permissions.missingCount),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }

        NextShareCard(active, onOpenSchedule)

        val a = active
        if (a != null && a.schedule.targets.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.today_title), style = MaterialTheme.typography.titleMedium)
                    HomeStatus.todayStatus(a.schedule.targets, todayLogs).forEach { (target, result) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(result?.let(::resultIcon) ?: "⏳", fontSize = 24.sp)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(targetLabel(target), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(result?.let(::resultLabelRes) ?: R.string.result_pending),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
        }

        val canShare = a != null && a.schedule.isRunnable(a.videos.size)
        val running by ShareService.running.collectAsStateWithLifecycle()
        BigButton(
            text = stringResource(if (running) R.string.share_running else R.string.share_now),
            icon = Icons.Filled.Send,
            enabled = canShare && !running,
            onClick = { a?.let { ShareService.startNow(context, it.schedule.id) } },
        )
        if (!canShare) Text(stringResource(R.string.share_now_disabled), style = MaterialTheme.typography.bodyMedium)

        if (a != null) {
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(if (a.schedule.enabled) R.string.plan_active else R.string.plan_paused),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            stringResource(if (a.schedule.enabled) R.string.plan_pause_hint else R.string.plan_resume_hint),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Switch(checked = a.schedule.enabled, onCheckedChange = { vm.setPaused(!it) })
                }
            }
        }
    }
}

@Composable
private fun NextShareCard(active: ScheduleWithVideos?, onOpenSchedule: () -> Unit) {
    val now = ZonedDateTime.now()
    val s = active?.schedule
    val next = s?.takeIf { it.enabled && it.isRunnable(active.videos.size) }
        ?.let { NextRunCalculator.next(now, it.hour, it.minute, it.daysOfWeekMask) }
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onOpenSchedule),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.next_share), style = MaterialTheme.typography.titleMedium)
            if (next == null || active == null) {
                Text(
                    stringResource(if (s != null && !s.enabled) R.string.next_share_paused else R.string.next_share_none),
                    style = MaterialTheme.typography.bodyLarge,
                )
            } else {
                val day = when (HomeStatus.dayLabel(next, now)) {
                    HomeStatus.DayLabel.TODAY -> stringResource(R.string.day_today)
                    HomeStatus.DayLabel.TOMORROW -> stringResource(R.string.day_tomorrow)
                    HomeStatus.DayLabel.WEEKDAY -> next.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
                }
                Text("$day %02d:%02d".format(next.hour, next.minute), style = MaterialTheme.typography.headlineMedium)
                Text(
                    pluralStringResource(R.plurals.video_count, active.videos.size, active.videos.size) + " · " +
                        active.schedule.targets.sortedBy { it.ordinal }
                            .map { stringResource(targetShortLabelRes(it)) }.joinToString(" + "),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}
