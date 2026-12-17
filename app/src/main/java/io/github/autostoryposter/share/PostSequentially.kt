package io.github.autostoryposter.share

import android.content.Context
import android.content.Intent
import io.github.autostoryposter.MainActivity
import io.github.autostoryposter.automation.AutomationEngine
import io.github.autostoryposter.data.model.RunResult

/**
 * Posts [count] items one at a time. Stops at the first item that is not a success and says
 * which one ("item 2/3: …"); [pause] runs between items only. One item per share keeps every
 * app on its simplest, most predictable screen flow.
 */
suspend fun postSequentially(
    count: Int,
    pause: suspend () -> Unit,
    postOne: suspend (index: Int) -> PublishResult,
): PublishResult {
    if (count == 0) return PublishResult(RunResult.FAILED, "no videos")
    var unverified = false
    for (i in 0 until count) {
        if (i > 0) pause()
        val r = postOne(i)
        if (r.result != RunResult.SUCCESS) {
            val detail = r.message?.let { ": $it" }.orEmpty()
            return r.copy(message = "item ${i + 1}/$count$detail")
        }
        if (r.message == AutomationEngine.UNVERIFIED) unverified = true
    }
    return PublishResult(RunResult.SUCCESS, if (unverified) AutomationEngine.UNVERIFIED else null)
}

/**
 * Puts AutoStoryPoster in front so the target app goes to the background; its next share
 * screen then opens as a fresh window instead of reusing what was left on screen.
 */
fun bringAppToFront(context: Context) {
    try {
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        )
    } catch (_: Exception) {
        // Not fatal: the new-window gate still protects the next item.
    }
}
