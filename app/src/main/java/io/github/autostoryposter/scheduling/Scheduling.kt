package io.github.autostoryposter.scheduling

import io.github.autostoryposter.data.db.ScheduleEntity
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime

/** Bit mask of weekdays: bit 0 = Monday … bit 6 = Sunday. */
object DaysOfWeek {
    const val EVERY_DAY = 0x7F

    fun bit(day: DayOfWeek): Int = 1 shl (day.value - 1)

    fun contains(mask: Int, day: DayOfWeek): Boolean = mask and bit(day) != 0

    fun toggle(mask: Int, day: DayOfWeek): Int = mask xor bit(day)

    fun of(days: Collection<DayOfWeek>): Int = days.fold(0) { m, d -> m or bit(d) }
}

/** A schedule only arms an alarm when it can actually post something. */
fun ScheduleEntity.isRunnable(videoCount: Int): Boolean =
    daysOfWeekMask and DaysOfWeek.EVERY_DAY != 0 && targets.isNotEmpty() && videoCount > 0

object NextRunCalculator {
    /** First slot at [hour]:[minute] on a selected day strictly after [after]; null if no day is selected. */
    fun next(after: ZonedDateTime, hour: Int, minute: Int, mask: Int): ZonedDateTime? {
        if (mask and DaysOfWeek.EVERY_DAY == 0) return null
        val time = LocalTime.of(hour, minute)
        for (offset in 0L..7L) {
            val date = after.toLocalDate().plusDays(offset)
            if (!DaysOfWeek.contains(mask, date.dayOfWeek)) continue
            // ZonedDateTime.of resolves DST gaps by moving forward, which is what we want.
            val candidate = ZonedDateTime.of(date, time, after.zone)
            if (candidate.isAfter(after)) return candidate
        }
        return null
    }

    /**
     * Earliest next run among enabled schedules. The caller passes only schedules that have
     * targets and videos (see [isRunnable]); disabled ones and ones without days are skipped here.
     */
    fun nextAmong(after: ZonedDateTime, schedules: List<ScheduleEntity>): Pair<ScheduleEntity, ZonedDateTime>? =
        schedules.asSequence()
            .filter { it.enabled }
            .mapNotNull { s -> next(after, s.hour, s.minute, s.daysOfWeekMask)?.let { s to it } }
            .minByOrNull { it.second }
}

/** What to do with an armed run whose time has passed while the app was not running (e.g. phone off). */
object MissedRunPolicy {
    enum class Decision { RUN_NOW, MARK_MISSED, NOT_DUE }

    fun decide(scheduledAt: ZonedDateTime, now: ZonedDateTime): Decision {
        val nowLocal = now.withZoneSameInstant(scheduledAt.zone)
        return when {
            nowLocal.isBefore(scheduledAt) -> Decision.NOT_DUE
            nowLocal.toLocalDate() == scheduledAt.toLocalDate() -> Decision.RUN_NOW
            else -> Decision.MARK_MISSED
        }
    }
}
