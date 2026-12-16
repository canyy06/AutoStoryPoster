package io.github.autostoryposter.ui.home

import io.github.autostoryposter.data.db.RunLogEntity
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.Target
import java.time.ZonedDateTime

/** Pure helpers behind the Home status card (unit-tested). */
object HomeStatus {
    enum class DayLabel { TODAY, TOMORROW, WEEKDAY }

    /** Latest result today per selected target, in posting order; null means "pending". */
    fun todayStatus(targets: Set<Target>, todayLogs: List<RunLogEntity>): Map<Target, RunResult?> =
        Target.entries.filter { it in targets }.associateWith { t ->
            todayLogs.filter { it.target == t }
                .maxWithOrNull(compareBy<RunLogEntity> { it.startedAt }.thenBy { it.id })
                ?.result
        }

    fun dayLabel(next: ZonedDateTime, now: ZonedDateTime): DayLabel {
        val today = now.withZoneSameInstant(next.zone).toLocalDate()
        return when (next.toLocalDate()) {
            today -> DayLabel.TODAY
            today.plusDays(1) -> DayLabel.TOMORROW
            else -> DayLabel.WEEKDAY
        }
    }
}
