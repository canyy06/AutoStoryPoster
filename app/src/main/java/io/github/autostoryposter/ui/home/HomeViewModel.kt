package io.github.autostoryposter.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.autostoryposter.data.ScheduleRepository
import io.github.autostoryposter.data.ScheduleWithVideos
import io.github.autostoryposter.data.db.RunLogDao
import io.github.autostoryposter.data.db.RunLogEntity
import io.github.autostoryposter.permissions.PermissionChecker
import io.github.autostoryposter.permissions.PermissionStatus
import io.github.autostoryposter.scheduling.AlarmScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

class HomeViewModel(
    private val schedules: ScheduleRepository,
    runLogs: RunLogDao,
    private val alarms: AlarmScheduler,
    private val permissions: PermissionChecker,
) : ViewModel() {
    val active: StateFlow<ScheduleWithVideos?> =
        schedules.observeActive().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val dayStart = MutableStateFlow(startOfToday())

    @OptIn(ExperimentalCoroutinesApi::class)
    val todayLogs: StateFlow<List<RunLogEntity>> = dayStart
        .flatMapLatest { runLogs.observeSince(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _permissions = MutableStateFlow(permissions.status())
    val permissionStatus: StateFlow<PermissionStatus> = _permissions.asStateFlow()

    init {
        viewModelScope.launch { schedules.ensureDefault() }
    }

    /** Called on resume: permissions may have changed in system settings, and the day may have rolled over. */
    fun refresh() {
        _permissions.value = permissions.status()
        dayStart.value = startOfToday()
    }

    fun setPaused(paused: Boolean) {
        val id = active.value?.schedule?.id ?: return
        viewModelScope.launch {
            schedules.setEnabled(id, !paused)
            alarms.reconcile()
        }
    }

    private fun startOfToday(): Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
