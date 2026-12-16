package io.github.autostoryposter.ui.home

import io.github.autostoryposter.data.db.RunLogEntity
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.Target
import io.github.autostoryposter.permissions.Oem
import io.github.autostoryposter.permissions.OemBatteryHelper
import io.github.autostoryposter.ui.home.HomeStatus.DayLabel
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class HomeStatusTest {
    private val zone = ZoneId.of("Europe/Istanbul")
    private fun at(day: Int, hour: Int) = ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, zone)

    private fun log(id: Long, target: Target, result: RunResult, startedAt: Long) =
        RunLogEntity(id, 1, startedAt, startedAt + 1, target, 1, result, null)

    @Test
    fun noLogs_allPending() {
        val s = HomeStatus.todayStatus(setOf(Target.WHATSAPP_BUSINESS, Target.INSTAGRAM), emptyList())
        assertEquals(mapOf(Target.WHATSAPP_BUSINESS to null, Target.INSTAGRAM to null), s)
    }

    @Test
    fun latestLogWins() {
        val logs = listOf(
            log(1, Target.INSTAGRAM, RunResult.NEEDS_MANUAL, 100),
            log(2, Target.INSTAGRAM, RunResult.SUCCESS, 200),
        )
        assertEquals(RunResult.SUCCESS, HomeStatus.todayStatus(setOf(Target.INSTAGRAM), logs)[Target.INSTAGRAM])
    }

    @Test
    fun logsForUnselectedTargetsIgnored() {
        val logs = listOf(log(1, Target.WHATSAPP, RunResult.SUCCESS, 100))
        assertEquals(mapOf(Target.INSTAGRAM to null), HomeStatus.todayStatus(setOf(Target.INSTAGRAM), logs))
    }

    @Test
    fun keepsPostingOrder() {
        val s = HomeStatus.todayStatus(setOf(Target.INSTAGRAM, Target.WHATSAPP_BUSINESS), emptyList())
        assertEquals(listOf(Target.WHATSAPP_BUSINESS, Target.INSTAGRAM), s.keys.toList())
    }

    @Test fun todayLabel() = assertEquals(DayLabel.TODAY, HomeStatus.dayLabel(at(14, 10), at(14, 8)))
    @Test fun tomorrowLabel() = assertEquals(DayLabel.TOMORROW, HomeStatus.dayLabel(at(15, 10), at(14, 23)))
    @Test fun laterThisWeek_weekdayLabel() = assertEquals(DayLabel.WEEKDAY, HomeStatus.dayLabel(at(18, 10), at(14, 8)))
}

class OemBatteryHelperTest {
    @Test fun xiaomi() = assertEquals(Oem.XIAOMI, OemBatteryHelper.detect("Xiaomi"))
    @Test fun redmi() = assertEquals(Oem.XIAOMI, OemBatteryHelper.detect("Redmi"))
    @Test fun poco() = assertEquals(Oem.XIAOMI, OemBatteryHelper.detect("POCO"))
    @Test fun samsung() = assertEquals(Oem.SAMSUNG, OemBatteryHelper.detect("samsung"))
    @Test fun other() = assertEquals(Oem.OTHER, OemBatteryHelper.detect("Google"))
}
