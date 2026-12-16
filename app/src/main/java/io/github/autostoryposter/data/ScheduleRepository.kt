package io.github.autostoryposter.data

import io.github.autostoryposter.data.db.ScheduleDao
import io.github.autostoryposter.data.db.ScheduleEntity
import io.github.autostoryposter.data.db.VideoEntity
import io.github.autostoryposter.data.model.Target
import io.github.autostoryposter.scheduling.DaysOfWeek
import io.github.autostoryposter.scheduling.isRunnable
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

data class ScheduleWithVideos(val schedule: ScheduleEntity, val videos: List<VideoEntity>)

/**
 * The UI edits a single active plan (the first schedule), but the data model and the
 * alarm logic support any number of schedules.
 */
class ScheduleRepository(
    private val dao: ScheduleDao,
    private val isInstalled: (Target) -> Boolean,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeActive(): Flow<ScheduleWithVideos?> = dao.observeAll().flatMapLatest { list ->
        val s = list.firstOrNull() ?: return@flatMapLatest flowOf(null)
        dao.observeVideosFor(s.id).map { ScheduleWithVideos(s, it) }
    }

    suspend fun get(id: Long): ScheduleEntity? = dao.get(id)

    suspend fun videosFor(id: Long): List<VideoEntity> = dao.videosFor(id)

    /** Creates the default plan (10:00, every day, installed apps) on first use. */
    suspend fun ensureDefault(): ScheduleEntity {
        dao.getAll().firstOrNull()?.let { return it }
        val targets = Target.entries.filter(isInstalled).toSet()
        val s = ScheduleEntity(
            name = "Default",
            hour = 10,
            minute = 0,
            daysOfWeekMask = DaysOfWeek.EVERY_DAY,
            enabled = true,
            targets = targets,
        )
        return s.copy(id = dao.upsert(s))
    }

    suspend fun save(schedule: ScheduleEntity, videoIds: List<Long>): Long {
        val id = dao.upsert(schedule).let { if (it > 0) it else schedule.id }
        dao.replaceVideos(id, videoIds.distinct())
        return id
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) = dao.setEnabled(id, enabled)

    /** Schedules that would actually post something (days, targets and videos set). */
    suspend fun runnableSchedules(): List<ScheduleEntity> =
        dao.getAll().filter { it.isRunnable(dao.videosFor(it.id).size) }
}
