package io.github.autostoryposter.share

import android.app.KeyguardManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.autostoryposter.AppContainer
import io.github.autostoryposter.AutoStoryApp
import io.github.autostoryposter.MainActivity
import io.github.autostoryposter.R
import io.github.autostoryposter.container
import io.github.autostoryposter.data.model.InstagramMethod
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.ShareMode
import io.github.autostoryposter.data.model.Target
import io.github.autostoryposter.data.settings.AppSettings
import io.github.autostoryposter.graph.InstagramGraphApiPublisher
import io.github.autostoryposter.ui.targetShortLabelRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * Foreground service that executes one share run. Started by the alarm (scheduled) or by the
 * user ("Share now" / tapping the "ready" notification).
 */
class ShareService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this,
            Notifications.ID_FOREGROUND,
            Notifications.foreground(this, getString(R.string.notification_running)),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else 0,
        )
        val scheduleId = intent?.getLongExtra(EXTRA_SCHEDULE_ID, -1L) ?: -1L
        val userPresent = intent?.action == ACTION_NOW
        scope.launch {
            try {
                // One run at a time. Requests during a run are dropped, not queued: a queued
                // request would post everything again after the current run.
                if (scheduleId > 0 && !gate.runIfIdle { handle(scheduleId, userPresent) }) {
                    Log.i(TAG, "A run is already in progress, request ignored")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Run failed", e)
            } finally {
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun handle(scheduleId: Long, userPresent: Boolean) {
        val c = container
        val settings = c.settings.current()
        val schedule = c.schedules.get(scheduleId) ?: return
        val videos = c.schedules.videosFor(scheduleId).map { c.videos.file(it) }

        var wakeLock: PowerManager.WakeLock? = null
        if (!userPresent) {
            val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
            if (settings.shareMode == ShareMode.NOTIFY || locked) {
                // The user taps the notification and the same flow runs in front of them.
                Notifications.shareReady(this, scheduleId, settings.businessName)
                return
            }
            wakeLock = wakeScreen()
        }
        try {
            val orchestrator = ShareOrchestrator(
                publishers = publishers(c, settings),
                log = { c.db.runLogDao().insert(it) },
                betweenTargets = { delay(BETWEEN_TARGETS_MS) },
            )
            val results = orchestrator.run(scheduleId, schedule.targets, videos, settings.testMode)
            c.db.runLogDao().deleteOlderThan(System.currentTimeMillis() - AutoStoryApp.HISTORY_KEEP_MS)
            notifySummary(results, settings)
            bringAppToFront()
        } finally {
            wakeLock?.takeIf { it.isHeld }?.release()
        }
    }

    private fun publishers(c: AppContainer, settings: AppSettings): Map<Target, StoryPublisher> {
        val uris = VideoUris(this)
        val debugDir = if (settings.dumpTree) File(filesDir, "debug") else null
        return mapOf(
            Target.WHATSAPP_BUSINESS to WhatsAppStatusPublisher(this, Target.WHATSAPP_BUSINESS, uris, debugDir),
            Target.WHATSAPP to WhatsAppStatusPublisher(this, Target.WHATSAPP, uris, debugDir),
            Target.INSTAGRAM to
                if (settings.instagramMethod == InstagramMethod.GRAPH_API && settings.graphConnected) {
                    InstagramGraphApiPublisher(mediaHost = null) // no MediaHost chosen yet (see README)
                } else {
                    InstagramIntentPublisher(this, uris, settings.facebookAppId.trim(), debugDir)
                },
        )
    }

    private fun notifySummary(results: List<Pair<Target, PublishResult>>, settings: AppSettings) {
        if (results.isEmpty()) return
        var text = ShareOrchestrator.summaryText(
            results,
            label = { getString(targetShortLabelRes(it)) },
            outcome = { getString(outcomeRes(it)) },
        )
        if (results.any { it.second.result == RunResult.NEEDS_MANUAL }) {
            text += "\n" + getString(R.string.summary_manual_hint)
        }
        Notifications.summary(this, text, settings.businessName)
    }

    @Suppress("DEPRECATION") // ACQUIRE_CAUSES_WAKEUP has no replacement for services.
    private fun wakeScreen(): PowerManager.WakeLock =
        getSystemService(PowerManager::class.java)
            .newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "AutoStoryPoster:share",
            )
            .apply { acquire(WAKE_LOCK_MS) }

    private fun bringAppToFront() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not bring app to front", e)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ShareService"
        const val ACTION_SCHEDULED = "io.github.autostoryposter.action.SCHEDULED"
        const val ACTION_NOW = "io.github.autostoryposter.action.NOW"
        const val EXTRA_SCHEDULE_ID = "schedule_id"
        private const val BETWEEN_TARGETS_MS = 2_000L
        private const val WAKE_LOCK_MS = 10 * 60 * 1000L
        private val gate = RunGate()

        /** True while a share run is going on (the Home screen disables "Share now"). */
        val running: StateFlow<Boolean> = gate.running

        fun outcomeRes(result: RunResult): Int = when (result) {
            RunResult.SUCCESS -> R.string.outcome_success
            RunResult.NEEDS_MANUAL -> R.string.outcome_manual
            RunResult.FAILED -> R.string.outcome_failed
            RunResult.SKIPPED_TEST -> R.string.outcome_test
            RunResult.MISSED -> R.string.outcome_missed
        }

        /**
         * Starts a scheduled run from the background. If Android refuses the foreground service
         * start (no exemption, e.g. inexact alarm), falls back to the "tap to share" notification.
         */
        fun startScheduled(context: Context, scheduleId: Long, businessName: String) {
            try {
                ContextCompat.startForegroundService(context, intent(context, ACTION_SCHEDULED, scheduleId))
            } catch (e: Exception) {
                Log.w(TAG, "Foreground service start refused, falling back to notification", e)
                Notifications.shareReady(context, scheduleId, businessName)
            }
        }

        /** Starts a run with the user present (app in the foreground). */
        fun startNow(context: Context, scheduleId: Long) {
            ContextCompat.startForegroundService(context, intent(context, ACTION_NOW, scheduleId))
        }

        private fun intent(context: Context, action: String, scheduleId: Long) =
            Intent(context, ShareService::class.java).setAction(action).putExtra(EXTRA_SCHEDULE_ID, scheduleId)
    }
}
