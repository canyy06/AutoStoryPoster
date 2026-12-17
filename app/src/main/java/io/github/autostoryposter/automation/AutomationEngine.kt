package io.github.autostoryposter.automation

import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.share.PublishResult

sealed interface Step {
    /**
     * Click the first node matching [selectors]. While it is missing, nodes matching [via]
     * (e.g. "Next") may be clicked up to twice to reach it. [isSend] marks the click that
     * publishes: in test mode the run stops right before it. [settleMs] is how long to wait
     * after this click before looking at the screen again (slow transitions need more).
     * [exact]: only an exact label counts, never a longer one that starts the same way.
     * [retries]: if the tap seems lost (this button is still there and the next step's button
     * has not appeared, or the screen a following [Step.WaitGone] waits to close is still open,
     * [retryAfterMs] after the tap), tap it again, at most this often.
     */
    data class Click(
        val selectors: List<String>,
        val timeoutMs: Long,
        val optional: Boolean = false,
        val isSend: Boolean = false,
        val via: List<String> = emptyList(),
        val settleMs: Long = AutomationEngine.SETTLE_MS,
        val exact: Boolean = false,
        val retries: Int = 0,
        val retryAfterMs: Long = AutomationEngine.RETRY_AFTER_MS,
    ) : Step

    /**
     * Succeeds once [selectors] are no longer on screen (e.g. the editor closed after sending).
     * If they are still there after [timeoutMs], the run ends with [onTimeout]: SUCCESS means
     * "probably posted" (the label may legitimately stay visible), NEEDS_MANUAL means "not sent".
     */
    data class WaitGone(
        val selectors: List<String>,
        val timeoutMs: Long,
        val onTimeout: RunResult = RunResult.SUCCESS,
        val exact: Boolean = false,
    ) : Step
}

/**
 * [requireNewWindow]: act only after the target app opened a new screen since the task started.
 * Without it, a screen left over from the previous item (e.g. Instagram's feed, whose story tray
 * also says "Your story") would be clicked before the new share screen appears.
 */
data class AutomationScript(
    val packageName: String,
    val steps: List<Step>,
    val requireNewWindow: Boolean = false,
)

sealed interface EngineAction {
    data object Wait : EngineAction
    data class Click(val node: NodeView) : EngineAction
    data class Done(val result: PublishResult) : EngineAction
}

/**
 * Pure state machine driving one scripted task. The accessibility service feeds it the
 * current tree of the target app (null when another app is in front) and performs the
 * returned click. No Android types here, so it is fully unit-tested.
 */
class AutomationEngine(
    private val script: AutomationScript,
    private val testMode: Boolean,
    private val startMs: Long,
    private val totalTimeoutMs: Long = DEFAULT_TIMEOUT_MS,
) {
    var stepIndex = 0
        private set
    private var stepStartMs = startMs
    private var settleUntilMs: Long = Long.MIN_VALUE
    private var viaClicks = 0
    private var windowChanged = false
    private var lastClickMs = Long.MIN_VALUE
    private var retriesLeft = 0

    /**
     * The accessibility service reports that the target app opened a new screen. Taps made
     * while the screen is still sliding in can be lost, so wait for the animation first.
     */
    fun onWindowChanged(nowMs: Long) {
        windowChanged = true
        settleUntilMs = maxOf(settleUntilMs, nowMs + WINDOW_SETTLE_MS)
    }

    fun tick(root: NodeView?, nowMs: Long): EngineAction {
        if (nowMs - startMs > totalTimeoutMs) {
            return EngineAction.Done(PublishResult(RunResult.NEEDS_MANUAL, "timeout after ${totalTimeoutMs / 1000}s"))
        }
        if (script.requireNewWindow && !windowChanged) return EngineAction.Wait
        if (nowMs < settleUntilMs) return EngineAction.Wait
        if (stepIndex >= script.steps.size) return EngineAction.Done(PublishResult(RunResult.SUCCESS))

        return when (val step = script.steps[stepIndex]) {
            is Step.Click -> click(step, root, nowMs)
            is Step.WaitGone -> {
                val present = root?.let { NodeMatcher.find(it, step.selectors, step.exact) } != null
                if (present) retryPrevious(root, nowMs)?.let { return it }
                when {
                    !present -> EngineAction.Done(PublishResult(RunResult.SUCCESS))
                    nowMs - stepStartMs > step.timeoutMs -> EngineAction.Done(
                        if (step.onTimeout == RunResult.SUCCESS) PublishResult(RunResult.SUCCESS, UNVERIFIED)
                        else PublishResult(step.onTimeout, "still on the send screen")
                    )
                    else -> EngineAction.Wait
                }
            }
        }
    }

    private fun click(step: Step.Click, root: NodeView?, nowMs: Long): EngineAction {
        val node = root?.let { NodeMatcher.find(it, step.selectors, step.exact) }
        if (node != null) {
            if (step.isSend && testMode) {
                return EngineAction.Done(PublishResult(RunResult.SKIPPED_TEST, "test mode: stopped before the final tap"))
            }
            advance(nowMs)
            settleUntilMs = nowMs + step.settleMs
            lastClickMs = nowMs
            retriesLeft = step.retries
            return EngineAction.Click(node)
        }
        retryPrevious(root, nowMs)?.let { return it }
        if (root != null && step.via.isNotEmpty() && viaClicks < MAX_VIA_CLICKS) {
            NodeMatcher.find(root, step.via, step.exact)?.let { via ->
                viaClicks++
                settleUntilMs = nowMs + SETTLE_MS
                return EngineAction.Click(via)
            }
        }
        if (nowMs - stepStartMs > step.timeoutMs) {
            if (step.optional) {
                advance(nowMs)
                return tick(root, nowMs)
            }
            return EngineAction.Done(PublishResult(RunResult.NEEDS_MANUAL, "button not found: ${step.selectors.first()}"))
        }
        return EngineAction.Wait
    }

    /** Taps the previous step's button again when its tap seems to have been lost. */
    private fun retryPrevious(root: NodeView?, nowMs: Long): EngineAction? {
        if (root == null || retriesLeft <= 0) return null
        val prev = script.steps.getOrNull(stepIndex - 1) as? Step.Click ?: return null
        if (nowMs - lastClickMs < prev.retryAfterMs) return null
        val again = NodeMatcher.find(root, prev.selectors, prev.exact) ?: return null
        retriesLeft--
        lastClickMs = nowMs
        settleUntilMs = nowMs + prev.settleMs
        return EngineAction.Click(again)
    }

    private fun advance(nowMs: Long) {
        stepIndex++
        stepStartMs = nowMs
        viaClicks = 0
    }

    companion object {
        const val SETTLE_MS = 1_500L
        const val DEFAULT_TIMEOUT_MS = 90_000L
        const val WINDOW_SETTLE_MS = 800L
        const val RETRY_AFTER_MS = 2_500L
        private const val MAX_VIA_CLICKS = 2
        const val UNVERIFIED = "probably posted (could not verify)"
    }
}
