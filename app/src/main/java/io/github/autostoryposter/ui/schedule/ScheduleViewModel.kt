package io.github.autostoryposter.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.autostoryposter.data.ScheduleRepository
import io.github.autostoryposter.data.VideoRepository
import io.github.autostoryposter.data.db.ScheduleEntity
import io.github.autostoryposter.data.db.VideoEntity
import io.github.autostoryposter.data.model.Target
import io.github.autostoryposter.scheduling.AlarmScheduler
import io.github.autostoryposter.scheduling.DaysOfWeek
import io.github.autostoryposter.scheduling.isRunnable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek

/** Editable copy of the active plan; written to the database only on Save. */
data class ScheduleDraft(
    val schedule: ScheduleEntity,
    val videos: List<VideoEntity>,
) {
    val isRunnable: Boolean get() = schedule.isRunnable(videos.size)
}

class ScheduleViewModel(
    private val schedules: ScheduleRepository,
    private val videos: VideoRepository,
    private val alarms: AlarmScheduler,
    /** Targets to offer. WhatsApp (personal) is hidden when not installed. */
    val availableTargets: List<Target>,
) : ViewModel() {
    val library: StateFlow<List<VideoEntity>> =
        videos.observeVideos().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _draft = MutableStateFlow<ScheduleDraft?>(null)
    val draft: StateFlow<ScheduleDraft?> = _draft.asStateFlow()

    private val _dirty = MutableStateFlow(false)
    val dirty: StateFlow<Boolean> = _dirty.asStateFlow()

    private val _savedEvents = MutableStateFlow(0)
    val savedEvents: StateFlow<Int> = _savedEvents.asStateFlow()

    init {
        viewModelScope.launch {
            schedules.ensureDefault()
            val active = schedules.observeActive().filterNotNull().first()
            _draft.value = ScheduleDraft(active.schedule, active.videos)
        }
        // Drop videos that were deleted from the library while this screen was open.
        viewModelScope.launch {
            videos.observeVideos().collect { lib -> // real DB emissions only, never the empty placeholder
                val ids = lib.map { it.id }.toSet()
                _draft.update { d -> d?.copy(videos = d.videos.filter { it.id in ids }) }
            }
        }
    }

    fun thumbFile(videoId: Long) = videos.files.thumbFile(videoId)

    private fun edit(block: (ScheduleDraft) -> ScheduleDraft) {
        _draft.update { it?.let(block) }
        _dirty.value = true
    }

    private fun editSchedule(block: (ScheduleEntity) -> ScheduleEntity) = edit { it.copy(schedule = block(it.schedule)) }

    fun setTime(hour: Int, minute: Int) = editSchedule { it.copy(hour = hour, minute = minute) }

    fun toggleDay(day: DayOfWeek) = editSchedule { it.copy(daysOfWeekMask = DaysOfWeek.toggle(it.daysOfWeekMask, day)) }

    fun setEveryDay(on: Boolean) = editSchedule { it.copy(daysOfWeekMask = if (on) DaysOfWeek.EVERY_DAY else 0) }

    fun toggleTarget(target: Target) = editSchedule {
        it.copy(targets = if (target in it.targets) it.targets - target else it.targets + target)
    }

    fun setVideos(ids: Set<Long>) = edit { d ->
        val kept = d.videos.filter { it.id in ids }
        val added = library.value.filter { it.id in ids && kept.none { k -> k.id == it.id } }
        d.copy(videos = kept + added)
    }

    fun removeVideo(id: Long) = edit { d -> d.copy(videos = d.videos.filterNot { it.id == id }) }

    fun moveVideo(fromId: Long, toId: Long) = edit { d ->
        val list = d.videos.toMutableList()
        val from = list.indexOfFirst { it.id == fromId }
        val to = list.indexOfFirst { it.id == toId }
        if (from < 0 || to < 0) d else d.copy(videos = list.apply { add(to, removeAt(from)) })
    }

    fun save() {
        val d = _draft.value ?: return
        viewModelScope.launch {
            val libraryIds = library.value.map { it.id }.toSet()
            schedules.save(d.schedule, d.videos.map { it.id }.filter { it in libraryIds })
            alarms.reconcile()
            _dirty.value = false
            _savedEvents.update { it + 1 }
        }
    }
}
