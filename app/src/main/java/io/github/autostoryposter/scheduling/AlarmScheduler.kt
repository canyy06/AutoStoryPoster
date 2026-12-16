package io.github.autostoryposter.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import io.github.autostoryposter.data.ScheduleRepository
import io.github.autostoryposter.data.db.RunLogDao
import io.github.autostoryposter.data.db.RunLogEntity
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.settings.SettingsRepository
import io.github.autostoryposter.share.ShareService
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZonedDateTime

/**
 * Keeps exactly one alarm armed: the next run among all runnable schedules.
 * [reconcile] is safe to call any time (app start, boot, time change, after saving a plan).
 */
class AlarmScheduler(
    private val context: Context,
    private val schedules: ScheduleRepository,
    private val settings: SettingsRepository,
    private val runLogs: RunLogDao,
) {
    private val mutex = Mutex()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    suspend fun reconcile(now: ZonedDateTime = ZonedDateTime.now()) = mutex.withLock {
        handleOverduePending(now)
        val next = NextRunCalculator.nextAmong(now, schedules.runnableSchedules())
        if (next == null) {
            alarmManager.cancel(pendingIntent(0L, 0L))
            settings.update { it.copy(pendingRunAt = null, pendingScheduleId = null) }
            Log.i(TAG, "No runnable schedule, alarm cancelled")
            return@withLock
        }
        val (schedule, at) = next
        val millis = at.toInstant().toEpochMilli()
        arm(millis, schedule.id)
        settings.update { it.copy(pendingRunAt = millis, pendingScheduleId = schedule.id) }
        Log.i(TAG, "Next run armed for schedule ${schedule.id} at $at")
    }

    /** Applies [MissedRunPolicy] to an armed run whose time passed without the alarm being handled. */
    private suspend fun handleOverduePending(now: ZonedDateTime) {
        val s = settings.current()
        val pendingAt = s.pendingRunAt ?: return
        val scheduleId = s.pendingScheduleId ?: return
        val slot = Instant.ofEpochMilli(pendingAt).atZone(now.zone)
        when (MissedRunPolicy.decide(slot, now)) {
            MissedRunPolicy.Decision.NOT_DUE -> return
            MissedRunPolicy.Decision.RUN_NOW -> {
                if (settings.claimSlot(pendingAt)) ShareService.startScheduled(context, scheduleId, s.businessName)
            }
            MissedRunPolicy.Decision.MARK_MISSED -> {
                if (settings.claimSlot(pendingAt)) {
                    val schedule = schedules.get(scheduleId)
                    val count = schedules.videosFor(scheduleId).size
                    val ts = System.currentTimeMillis()
                    schedule?.targets?.sortedBy { it.ordinal }?.forEach { target ->
                        runLogs.insert(RunLogEntity(0, scheduleId, pendingAt, ts, target, count, RunResult.MISSED, null))
                    }
                }
            }
        }
        settings.update { it.copy(pendingRunAt = null, pendingScheduleId = null) }
    }

    /** Called by [AlarmReceiver] when the armed alarm fires. */
    suspend fun onAlarm(scheduleId: Long, slotMillis: Long) {
        val s = settings.current()
        if (settings.claimSlot(slotMillis)) {
            ShareService.startScheduled(context, scheduleId, s.businessName)
        } else {
            Log.i(TAG, "Slot $slotMillis already handled, skipping")
        }
        settings.update { it.copy(pendingRunAt = null, pendingScheduleId = null) }
        reconcile()
    }

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun arm(triggerAt: Long, scheduleId: Long) {
        val pi = pendingIntent(scheduleId, triggerAt)
        try {
            if (canScheduleExact()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm refused, using inexact", e)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    private fun pendingIntent(scheduleId: Long, slotMillis: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .putExtra(AlarmReceiver.EXTRA_SCHEDULE_ID, scheduleId)
            .putExtra(AlarmReceiver.EXTRA_SLOT, slotMillis)
        return PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private companion object {
        const val TAG = "AlarmScheduler"
    }
}
