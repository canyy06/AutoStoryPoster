package io.github.autostoryposter.automation

import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.share.PublishResult

sealed interface Step {
    /**
     * Click the first node matching [selectors]. While it is missing, nodes matching [via]
     * (e.g. "Next") may be clicked up to twice to reach it. [isSend] marks the click that
     * publishes: in test mode the run stops right before it.
     */
    data class Click(
        val selectors: List<String>,
        val timeoutMs: Long,
        val optional: Boolean = false,
        val isSend: Boolean = false,
        val via: List<String> = emptyList(),
    ) : Step

    /** Succeeds once [selectors] are no longer on screen (e.g. the editor closed after sending). */
    data class WaitGone(val selectors: List<String>, val timeoutMs: Long) : Step
}

data class AutomationScript(val packageName: String, val steps: List<Step>)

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
    private var lastClickMs: Long? = null
    private var viaClicks = 0

    fun tick(root: NodeView?, nowMs: Long): EngineAction {
        if (nowMs - startMs > totalTimeoutMs) {
            return EngineAction.Done(PublishResult(RunResult.NEEDS_MANUAL, "timeout after ${totalTimeoutMs / 1000}s"))
        }
        lastClickMs?.let { if (nowMs - it < SETTLE_MS) return EngineAction.Wait }
        if (stepIndex >= script.steps.size) return EngineAction.Done(PublishResult(RunResult.SUCCESS))

        return when (val step = script.steps[stepIndex]) {
            is Step.Click -> click(step, root, nowMs)
            is Step.WaitGone -> {
                val present = root?.let { NodeMatcher.find(it, step.selectors) } != null
                when {
                    !present -> EngineAction.Done(PublishResult(RunResult.SUCCESS))
                    nowMs - stepStartMs > step.timeoutMs -> EngineAction.Done(PublishResult(RunResult.SUCCESS, UNVERIFIED))
                    else -> EngineAction.Wait
                }
            }
        }
    }

    private fun click(step: Step.Click, root: NodeView?, nowMs: Long): EngineAction {
        val node = root?.let { NodeMatcher.find(it, step.selectors) }
        if (node != null) {
            if (step.isSend && testMode) {
                return EngineAction.Done(PublishResult(RunResult.SKIPPED_TEST, "test mode: stopped before the final tap"))
            }
            advance(nowMs)
            lastClickMs = nowMs
            return EngineAction.Click(node)
        }
        if (root != null && step.via.isNotEmpty() && viaClicks < MAX_VIA_CLICKS) {
            NodeMatcher.find(root, step.via)?.let { via ->
                viaClicks++
                lastClickMs = nowMs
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

    private fun advance(nowMs: Long) {
        stepIndex++
        stepStartMs = nowMs
        viaClicks = 0
    }

    companion object {
        const val SETTLE_MS = 1_500L
        const val DEFAULT_TIMEOUT_MS = 90_000L
        private const val MAX_VIA_CLICKS = 2
        const val UNVERIFIED = "probably posted (could not verify)"
    }
}
