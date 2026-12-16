package io.github.autostoryposter.automation

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.share.PublishResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/** A scripted task the accessibility service is allowed to perform right now. */
class ActiveTask(
    val script: AutomationScript,
    val engine: AutomationEngine,
    val debugDir: File?,
) {
    val result = CompletableDeferred<PublishResult>()
}

/**
 * Bridge between publishers (which start a task) and the accessibility service (which
 * executes it). The service acts ONLY while a task is active; at all other times it
 * ignores every event, so normal use of WhatsApp/Instagram is never touched.
 */
object AutomationController {
    private val _active = MutableStateFlow<ActiveTask?>(null)
    val active: StateFlow<ActiveTask?> = _active.asStateFlow()

    /**
     * Activates [script], calls [launch] (which opens the target app), and waits for the
     * service to finish the task. Always deactivates, whatever happens.
     */
    suspend fun run(
        script: AutomationScript,
        testMode: Boolean,
        debugDir: File?,
        timeoutMs: Long = AutomationEngine.DEFAULT_TIMEOUT_MS,
        launch: () -> Unit,
    ): PublishResult {
        val task = ActiveTask(
            script,
            AutomationEngine(script, testMode, SystemClock.elapsedRealtime(), timeoutMs),
            debugDir,
        )
        _active.value = task
        return try {
            launch()
            withTimeoutOrNull(timeoutMs + 5_000) { task.result.await() }
                ?: PublishResult(RunResult.NEEDS_MANUAL, "automation did not respond (is the accessibility service running?)")
        } finally {
            _active.value = null
        }
    }

    fun isServiceEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val mine = ComponentName(context, AutomationAccessibilityService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == mine }
    }
}
