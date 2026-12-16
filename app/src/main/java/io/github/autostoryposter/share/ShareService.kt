package io.github.autostoryposter.share

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.autostoryposter.R
import io.github.autostoryposter.container
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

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
                if (scheduleId > 0) handle(scheduleId, userPresent)
            } catch (e: Exception) {
                Log.e(TAG, "Run failed", e)
            } finally {
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun handle(scheduleId: Long, userPresent: Boolean) {
        val settings = container.settings.current()
        // Stage 3: only announce that it is time to share.
        if (!userPresent) Notifications.shareReady(this, scheduleId, settings.businessName)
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
