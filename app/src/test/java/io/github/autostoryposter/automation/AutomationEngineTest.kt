package io.github.autostoryposter.automation

import io.github.autostoryposter.automation.Step.Click
import io.github.autostoryposter.automation.Step.WaitGone
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.share.PublishResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationEngineTest {
    private val waScript = AutomationScript(
        packageName = "com.whatsapp.w4b",
        steps = listOf(
            Click(Selectors.WA_MY_STATUS, timeoutMs = 20_000),
            Click(Selectors.WA_SEND, timeoutMs = 15_000, isSend = true),
            Click(Selectors.WA_SEND, timeoutMs = 6_000, optional = true, isSend = true),
            WaitGone(Selectors.WA_SEND, timeoutMs = 8_000),
        ),
    )

    private class Run(val clicks: List<String>, val result: PublishResult)

    /** Ticks every 100 ms (up to 200 s) feeding frame(t), and records what was clicked. */
    private fun run(engine: AutomationEngine, frame: (Long) -> NodeView?): Run {
        val clicks = mutableListOf<String>()
        var t = 0L
        while (t <= 200_000) {
            when (val a = engine.tick(frame(t), t)) {
                EngineAction.Wait -> Unit
                is EngineAction.Click -> clicks += a.node.toString()
                is EngineAction.Done -> return Run(clicks, a.result)
            }
            t += 100
        }
        error("engine never finished")
    }

    private val picker = screen(button("Durumum"), button("Gönder", desc = true))

    @Test
    fun happyPath_clicksStatusThenSend_thenSuccess() {
        val r = run(AutomationEngine(waScript, testMode = false, startMs = 0)) { t ->
            when {
                t < 1_500 -> screen(button("Durumum"))
                t < 3_000 -> screen(button("Gönder", desc = true))
                else -> null // WhatsApp closed after sending
            }
        }
        assertEquals(listOf("Durumum", "Gönder"), r.clicks)
        assertEquals(PublishResult(RunResult.SUCCESS), r.result)
    }

    @Test
    fun editorAfterPicker_clicksBothSends() {
        val r = run(AutomationEngine(waScript, testMode = false, startMs = 0)) { t ->
            when {
                t < 1_500 -> screen(button("Durumum"))
                t < 3_000 -> screen(button("Gönder", desc = true))
                t < 4_500 -> screen(button("Send", desc = true))
                else -> null
            }
        }
        assertEquals(listOf("Durumum", "Gönder", "Send"), r.clicks)
        assertEquals(RunResult.SUCCESS, r.result.result)
    }

    @Test
    fun testMode_stopsBeforeSend_skippedTest() {
        val r = run(AutomationEngine(waScript, testMode = true, startMs = 0)) { picker }
        assertEquals(listOf("Durumum"), r.clicks)
        assertEquals(RunResult.SKIPPED_TEST, r.result.result)
    }

    @Test
    fun requiredSelectorTimeout_needsManual() {
        val r = run(AutomationEngine(waScript, testMode = false, startMs = 0)) { screen(FakeNode(text = "Chats")) }
        assertEquals(emptyList<String>(), r.clicks)
        assertEquals(RunResult.NEEDS_MANUAL, r.result.result)
        assertTrue(r.result.message!!.contains("Durumum"))
    }

    @Test
    fun optionalStepTimeout_isSkipped() {
        val script = AutomationScript("p", listOf(Click(listOf("Missing"), 1_000, optional = true), Click(listOf("A"), 1_000)))
        val r = run(AutomationEngine(script, testMode = false, startMs = 0)) { screen(button("A")) }
        assertEquals(listOf("A"), r.clicks)
        assertEquals(RunResult.SUCCESS, r.result.result)
    }

    @Test
    fun waitGoneTimeout_unverifiedSuccess() {
        val script = AutomationScript("p", listOf(Click(listOf("A"), 5_000), WaitGone(listOf("A"), 8_000)))
        val r = run(AutomationEngine(script, testMode = false, startMs = 0)) { screen(button("A")) }
        assertEquals(listOf("A"), r.clicks)
        assertEquals(PublishResult(RunResult.SUCCESS, AutomationEngine.UNVERIFIED), r.result)
    }

    @Test
    fun noRoot_waits() {
        assertSame(EngineAction.Wait, AutomationEngine(waScript, testMode = false, startMs = 0).tick(null, 0))
    }

    @Test
    fun settleDelay_respected() {
        val e = AutomationEngine(waScript, testMode = false, startMs = 0)
        assertTrue(e.tick(picker, 0) is EngineAction.Click)
        assertSame(EngineAction.Wait, e.tick(picker, 500))
        assertTrue(e.tick(picker, AutomationEngine.SETTLE_MS) is EngineAction.Click)
    }

    @Test
    fun viaSelector_clickedWhenTargetMissing() {
        val script = AutomationScript("p", listOf(Click(listOf("Your story"), 10_000, via = listOf("Next"))))
        val r = run(AutomationEngine(script, testMode = false, startMs = 0)) { t ->
            if (t < 1_500) screen(button("Next")) else screen(button("Your story"))
        }
        assertEquals(listOf("Next", "Your story"), r.clicks)
        assertEquals(RunResult.SUCCESS, r.result.result)
    }

    @Test
    fun viaSelector_limitedToTwoClicks() {
        val script = AutomationScript("p", listOf(Click(listOf("Your story"), 10_000, via = listOf("Next"))))
        val r = run(AutomationEngine(script, testMode = false, startMs = 0)) { screen(button("Next")) }
        assertEquals(listOf("Next", "Next"), r.clicks)
        assertEquals(RunResult.NEEDS_MANUAL, r.result.result)
    }

    @Test
    fun globalTimeout_needsManual() {
        val script = AutomationScript("p", listOf(Click(listOf("A"), 200_000)))
        val r = run(AutomationEngine(script, testMode = false, startMs = 0, totalTimeoutMs = 90_000)) { null }
        assertEquals(RunResult.NEEDS_MANUAL, r.result.result)
    }
}
