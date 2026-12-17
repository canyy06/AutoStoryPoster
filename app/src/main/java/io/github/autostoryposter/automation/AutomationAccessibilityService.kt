package io.github.autostoryposter.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import io.github.autostoryposter.data.model.RunResult
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Clicks through WhatsApp/Instagram share screens, but only while [AutomationController]
 * has an active task. Listens to com.whatsapp, com.whatsapp.w4b and com.instagram.android only
 * (see res/xml/accessibility_service_config.xml).
 */
class AutomationAccessibilityService : AccessibilityService() {
    private val scope = MainScope()
    private var lastDumpedStep = -1

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Poll while a task is active: some screens change without sending events.
        scope.launch {
            AutomationController.active.collectLatest { task ->
                lastDumpedStep = -1
                while (task != null && isActive && !task.result.isCompleted) {
                    tick(task)
                    delay(POLL_MS)
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val task = AutomationController.active.value ?: return // idle: never act
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.packageName?.toString() == task.script.packageName
        ) {
            task.engine.onWindowChanged(SystemClock.elapsedRealtime())
        }
        tick(task)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun tick(task: ActiveTask) {
        if (task.result.isCompleted) return
        val root = try {
            rootInActiveWindow
        } catch (e: Exception) {
            null
        }
        val appRoot = root?.takeIf { it.packageName?.toString() == task.script.packageName }
        val view = appRoot?.let { AccessibilityNodeView(it, null) }
        if (view != null && task.engine.stepIndex != lastDumpedStep) {
            lastDumpedStep = task.engine.stepIndex
            dump(task, view, "step${task.engine.stepIndex}")
        }
        when (val action = task.engine.tick(view, SystemClock.elapsedRealtime())) {
            EngineAction.Wait -> Unit
            is EngineAction.Click -> click(action.node)
            is EngineAction.Done -> {
                if (action.result.result == RunResult.NEEDS_MANUAL && view != null) dump(task, view, "failed")
                task.result.complete(action.result)
            }
        }
    }

    private fun click(node: NodeView) {
        val target = NodeMatcher.clickTarget(node) as? AccessibilityNodeView
        val clicked = target?.info?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        if (!clicked) tap(node.bounds)
    }

    /** Last resort: a real tap at the node's center. */
    private fun tap(bounds: IntRect) {
        if (bounds.isEmpty) return
        val path = Path().apply { moveTo(bounds.centerX.toFloat(), bounds.centerY.toFloat()) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 50))
            .build()
        dispatchGesture(gesture, null, null)
    }

    private fun dump(task: ActiveTask, root: NodeView, label: String) {
        val dir = task.debugDir ?: return
        try {
            dir.mkdirs()
            File(dir, "${System.currentTimeMillis()}-${task.script.packageName}-$label.txt")
                .writeText(TreeDumper.render(root))
        } catch (e: Exception) {
            Log.w(TAG, "Tree dump failed", e)
        }
    }

    private companion object {
        const val TAG = "AutomationService"
        const val POLL_MS = 500L
    }
}

/** [NodeView] over a live AccessibilityNodeInfo; children are read lazily. */
class AccessibilityNodeView(
    val info: AccessibilityNodeInfo,
    override val parent: NodeView?,
) : NodeView {
    override val text: String? get() = info.text?.toString()
    override val contentDescription: String? get() = info.contentDescription?.toString()
    override val isClickable: Boolean get() = info.isClickable
    override val isEnabled: Boolean get() = info.isEnabled
    override val bounds: IntRect
        get() = Rect().also { info.getBoundsInScreen(it) }.let { IntRect(it.left, it.top, it.right, it.bottom) }
    override val children: List<NodeView> by lazy {
        (0 until info.childCount).mapNotNull { i -> info.getChild(i)?.let { AccessibilityNodeView(it, this) } }
    }
}
