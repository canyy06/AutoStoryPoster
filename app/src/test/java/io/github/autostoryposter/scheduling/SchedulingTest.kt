package io.github.autostoryposter.scheduling

import io.github.autostoryposter.data.db.ScheduleEntity
import io.github.autostoryposter.data.model.Target
import io.github.autostoryposter.scheduling.MissedRunPolicy.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

private val IST: ZoneId = ZoneId.of("Europe/Istanbul")

/** 2026-12-14 is a Monday. */
private fun at(day: Int, hour: Int, minute: Int = 0) = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, IST)

private fun schedule(id: Long, hour: Int, mask: Int = DaysOfWeek.EVERY_DAY, enabled: Boolean = true) =
    ScheduleEntity(id, "s$id", hour, 0, mask, enabled, setOf(Target.WHATSAPP_BUSINESS))

class DaysOfWeekTest {
    @Test fun monday_isBit0() = assertEquals(1, DaysOfWeek.bit(DayOfWeek.MONDAY))
    @Test fun sunday_isBit6() = assertEquals(1 shl 6, DaysOfWeek.bit(DayOfWeek.SUNDAY))

    @Test
    fun everyDay_containsAll() {
        DayOfWeek.entries.forEach { assertTrue(DaysOfWeek.contains(DaysOfWeek.EVERY_DAY, it)) }
        assertEquals(DaysOfWeek.EVERY_DAY, DaysOfWeek.of(DayOfWeek.entries))
    }

    @Test
    fun toggle_addsAndRemoves() {
        val m = DaysOfWeek.toggle(0, DayOfWeek.FRIDAY)
        assertTrue(DaysOfWeek.contains(m, DayOfWeek.FRIDAY))
        assertFalse(DaysOfWeek.contains(m, DayOfWeek.MONDAY))
        assertEquals(0, DaysOfWeek.toggle(m, DayOfWeek.FRIDAY))
    }
}

class NextRunCalculatorTest {
    @Test
    fun beforeSlotToday_returnsToday() =
        assertEquals(at(14, 10), NextRunCalculator.next(at(14, 9), 10, 0, DaysOfWeek.EVERY_DAY))

    @Test
    fun afterSlotToday_returnsTomorrow() =
        assertEquals(at(15, 10), NextRunCalculator.next(at(14, 11), 10, 0, DaysOfWeek.EVERY_DAY))

    @Test
    fun nowExactlyAtSlot_returnsNextDay() =
        assertEquals(at(15, 10), NextRunCalculator.next(at(14, 10), 10, 0, DaysOfWeek.EVERY_DAY))

    @Test
    fun skipsUnselectedDays() {
        val mondayOnly = DaysOfWeek.bit(DayOfWeek.MONDAY)
        // Friday 18th 11:00 -> Monday 21st 10:00
        assertEquals(at(21, 10), NextRunCalculator.next(at(18, 11), 10, 0, mondayOnly))
    }

    @Test
    fun sameDayNextWeek_whenOnlyTodayAndPassed() {
        val mondayOnly = DaysOfWeek.bit(DayOfWeek.MONDAY)
        assertEquals(at(21, 10), NextRunCalculator.next(at(14, 12), 10, 0, mondayOnly))
    }

    @Test
    fun emptyMask_returnsNull() = assertNull(NextRunCalculator.next(at(14, 9), 10, 0, 0))

    @Test
    fun nextAmong_picksEarliestEnabled() {
        val r = NextRunCalculator.nextAmong(at(14, 9), listOf(schedule(1, 18), schedule(2, 12)))
        assertEquals(2L, r?.first?.id)
        assertEquals(at(14, 12), r?.second)
    }

    @Test
    fun nextAmong_ignoresDisabled() {
        val r = NextRunCalculator.nextAmong(at(14, 9), listOf(schedule(1, 12, enabled = false), schedule(2, 18)))
        assertEquals(2L, r?.first?.id)
    }

    @Test
    fun nextAmong_noneRunnable_returnsNull() =
        assertNull(NextRunCalculator.nextAmong(at(14, 9), listOf(schedule(1, 12, mask = 0))))
}

class MissedRunPolicyTest {
    @Test fun sameDayLater_runNow() = assertEquals(Decision.RUN_NOW, MissedRunPolicy.decide(at(14, 10), at(14, 14)))
    @Test fun previousDay_markMissed() = assertEquals(Decision.MARK_MISSED, MissedRunPolicy.decide(at(14, 10), at(15, 9)))
    @Test fun future_notDue() = assertEquals(Decision.NOT_DUE, MissedRunPolicy.decide(at(14, 10), at(14, 9, 59)))
    @Test fun justBeforeMidnight_runNow() = assertEquals(Decision.RUN_NOW, MissedRunPolicy.decide(at(14, 10), at(14, 23, 59)))
}

class ScheduleValidationTest {
    private val base = schedule(1, 10)

    @Test fun noDays_notRunnable() = assertFalse(base.copy(daysOfWeekMask = 0).isRunnable(videoCount = 2))
    @Test fun noTargets_notRunnable() = assertFalse(base.copy(targets = emptySet()).isRunnable(videoCount = 2))
    @Test fun noVideos_notRunnable() = assertFalse(base.isRunnable(videoCount = 0))
    @Test fun complete_runnable() = assertTrue(base.isRunnable(videoCount = 1))
}
