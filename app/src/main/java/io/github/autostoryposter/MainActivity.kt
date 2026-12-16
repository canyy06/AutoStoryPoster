package io.github.autostoryposter

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import io.github.autostoryposter.share.Notifications
import io.github.autostoryposter.share.ShareService
import io.github.autostoryposter.ui.AppNavHost
import io.github.autostoryposter.ui.theme.AutoStoryTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleRunIntent(intent)
        val settings = container.settings
        setContent {
            AutoStoryTheme {
                Surface(Modifier.fillMaxSize()) {
                    // null until DataStore has been read once, so we never flash the wrong start screen.
                    val onboardingDone by produceState<Boolean?>(null) {
                        value = settings.current().onboardingDone
                    }
                    when (val done = onboardingDone) {
                        null -> Box(Modifier.fillMaxSize())
                        else -> AppNavHost(startOnboarding = !done)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleRunIntent(intent)
    }

    /** The "stories are ready" notification opens us with ACTION_RUN: run the flow now, user present. */
    private fun handleRunIntent(intent: Intent?) {
        if (intent?.action != ACTION_RUN) return
        // Reopening from Recents redelivers the old intent: never start a run from that.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val id = intent.getLongExtra(EXTRA_RUN_SCHEDULE_ID, -1L)
        intent.action = null // do not re-run on configuration change / recents
        if (id > 0) {
            Notifications.cancelReady(this)
            ShareService.startNow(this, id)
        }
    }

    companion object {
        const val ACTION_RUN = "io.github.autostoryposter.action.RUN"
        const val EXTRA_RUN_SCHEDULE_ID = "run_schedule_id"
    }
}
