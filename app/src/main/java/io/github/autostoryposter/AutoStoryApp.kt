package io.github.autostoryposter

import android.app.Application
import android.util.Log
import io.github.autostoryposter.share.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class AutoStoryApp : Application() {
    lateinit var container: AppContainer
        private set

    /** Process-wide scope for fire-and-forget work (alarm reconcile, log pruning). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannels(this)
        appScope.launch {
            try {
                container.db.runLogDao().deleteOlderThan(System.currentTimeMillis() - HISTORY_KEEP_MS)
                container.alarmScheduler.reconcile()
            } catch (e: Exception) {
                Log.e("AutoStoryApp", "Startup reconcile failed", e)
            }
        }
    }

    companion object {
        val HISTORY_KEEP_MS = TimeUnit.DAYS.toMillis(60)
    }
}
