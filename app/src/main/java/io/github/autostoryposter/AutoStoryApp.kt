package io.github.autostoryposter

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AutoStoryApp : Application() {
    lateinit var container: AppContainer
        private set

    /** Process-wide scope for fire-and-forget work (alarm reconcile, log pruning). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
