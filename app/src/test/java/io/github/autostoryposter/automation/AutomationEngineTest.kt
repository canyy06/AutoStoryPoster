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
    fun waitGoneTimeout_withManualOutcome_needsManual() {
        val script = AutomationScript(
            "p",
            listOf(Click(listOf("A"), 5_000), WaitGone(listOf("A"), 8_000, onTimeout = RunResult.NEEDS_MANUAL)),
        )
        val r = run(AutomationEngine(script, testMode = false, startMs = 0)) { screen(button("A")) }
        assertEquals(RunResult.NEEDS_MANUAL, r.result.result)
    }

    @Test
    fun customSettle_waitsLongerAfterClick() {
        val script = AutomationScript("p", listOf(Click(listOf("A"), 5_000, settleMs = 3_000), Click(listOf("B"), 5_000)))
        val e = AutomationEngine(script, testMode = false, startMs = 0)
        val both = screen(button("A"), button("B"))
        assertTrue(e.tick(both, 0) is EngineAction.Click)
        assertSame(EngineAction.Wait, e.tick(both, 2_000))
        assertTrue(e.tick(both, 3_000) is EngineAction.Click)
    }

    @Test
    fun whatsAppScript_stillOnSendScreen_needsManual() {
        val script = io.github.autostoryposter.share.WhatsAppStatusPublisher.script("com.whatsapp.w4b")
        val engine = AutomationEngine(script, testMode = false, startMs = 0).apply { onWindowChanged(0) }
        val r = run(engine) { picker }
        assertEquals(RunResult.NEEDS_MANUAL, r.result.result)
    }

    @Test
    fun requireNewWindow_ignoresStaleScreenUntilWindowChanges() {
        // Instagram feed left over from the previous video also shows "Hikayen" (the story tray).
        val script = AutomationScript("p", listOf(Click(listOf("Hikayen"), 10_000)), requireNewWindow = true)
        val e = AutomationEngine(script, testMode = false, startMs = 0)
        val feed = screen(button("Hikayen"))
        assertSame(EngineAction.Wait, e.tick(feed, 0))
        assertSame(EngineAction.Wait, e.tick(feed, 2_000))
        e.onWindowChanged(2_000)
        assertTrue(e.tick(feed, 2_000 + AutomationEngine.WINDOW_SETTLE_MS) is EngineAction.Click)
    }

    @Test
    fun requireNewWindow_neverChanges_needsManual() {
        val script = AutomationScript("p", listOf(Click(listOf("A"), 10_000)), requireNewWindow = true)
        val r = run(AutomationEngine(script, testMode = false, startMs = 0, totalTimeoutMs = 30_000)) { screen(button("A")) }
        assertEquals(emptyList<String>(), r.clicks)
        assertEquals(RunResult.NEEDS_MANUAL, r.result.result)
    }

    @Test
    fun realScripts_requireNewWindow() {
        assertTrue(io.github.autostoryposter.share.WhatsAppStatusPublisher.script("x").requireNewWindow)
        assertTrue(io.github.autostoryposter.share.InstagramIntents.script(io.github.autostoryposter.share.InstagramIntents.Route.ADD_TO_STORY).requireNewWindow)
        assertTrue(io.github.autostoryposter.share.InstagramIntents.script(io.github.autostoryposter.share.InstagramIntents.Route.SEND_FALLBACK).requireNewWindow)
    }

    @Test
    fun newWindow_waitsForAnimationBeforeFirstClick() {
        val script = AutomationScript("p", listOf(Click(listOf("Durumum"), 10_000)), requireNewWindow = true)
        val e = AutomationEngine(script, testMode = false, startMs = 0)
        val list = screen(button("Durumum"))
        e.onWindowChanged(1_000)
        assertSame(EngineAction.Wait, e.tick(list, 1_100))
        assertTrue(e.tick(list, 1_000 + AutomationEngine.WINDOW_SETTLE_MS) is EngineAction.Click)
    }

    @Test
    fun exactClick_ignoresLongerLabel() {
        // WhatsApp's share list is titled "Gönder…": it is not the send button.
        val script = AutomationScript("p", listOf(Click(listOf("Gönder"), 2_000, exact = true)))
        val r = run(AutomationEngine(script, testMode = false, startMs = 0)) { screen(button("Gönder…")) }
        assertEquals(emptyList<String>(), r.clicks)
        assertEquals(PublishResult(RunResult.NEEDS_MANUAL, "button not found: Gönder"), r.result)
    }

    @Test
    fun exactWaitGone_ignoresLongerLabel() {
        val script = AutomationScript(
            "p", listOf(WaitGone(listOf("Gönder"), 8_000, onTimeout = RunResult.NEEDS_MANUAL, exact = true)),
        )
        val r = run(AutomationEngine(script, testMode = false, startMs = 0)) { screen(button("Gönder…")) }
        assertEquals(PublishResult(RunResult.SUCCESS), r.result)
    }

    private val retryScript = AutomationScript(
        "p",
        listOf(Click(listOf("A"), 10_000, retries = 2), Click(listOf("B"), 10_000)),
    )

    @Test
    fun missedTap_isRetriedWhenNothingHappens() {
        // The first tap on A is lost; the second one opens B.
        val r = run(AutomationEngine(retryScript, testMode = false, startMs = 0)) { t ->
            if (t < 4_000) screen(button("A")) else screen(button("B"))
        }
        assertEquals(listOf("A", "A", "B"), r.clicks)
        assertEquals(PublishResult(RunResult.SUCCESS), r.result)
    }

    @Test
    fun noRetry_whenNextButtonAppears() {
        val r = run(AutomationEngine(retryScript, testMode = false, startMs = 0)) { t ->
            if (t < 1_500) screen(button("A")) else screen(button("A"), button("B"))
        }
        assertEquals(listOf("A", "B"), r.clicks)
    }

    @Test
    fun retries_areLimited() {
        val r = run(AutomationEngine(retryScript, testMode = false, startMs = 0)) { screen(button("A")) }
        assertEquals(listOf("A", "A", "A"), r.clicks)
        assertEquals(PublishResult(RunResult.NEEDS_MANUAL, "button not found: B"), r.result)
    }

    @Test
    fun whatsAppScript_exactButtons_andRetriesMyStatus() {
        val steps = io.github.autostoryposter.share.WhatsAppStatusPublisher.script("x").steps
        val first = steps[0] as Click
        assertTrue(first.exact && first.retries > 0)
        steps.drop(1).forEach { step ->
            when (step) {
                is Click -> assertTrue(step.exact)
                is WaitGone -> assertTrue(step.exact)
            }
        }
    }

    @Test
    fun waitGone_retriesLostTap_afterStepRetryDelay() {
        // The editor ("M") stays open after the first tap on A: tap A again after 5 s, not sooner.
        val script = AutomationScript(
            "p",
            listOf(
                Click(listOf("A"), 10_000, retries = 1, retryAfterMs = 5_000),
                WaitGone(listOf("M"), 12_000, onTimeout = RunResult.NEEDS_MANUAL),
            ),
        )
        val clickTimes = mutableListOf<Long>()
        val e = AutomationEngine(script, testMode = false, startMs = 0)
        var t = 0L
        var result: PublishResult? = null
        while (result == null && t < 60_000) {
            val frame = if (t < 7_000) screen(button("A"), button("M")) else screen(button("A"))
            when (val a = e.tick(frame, t)) {
                is EngineAction.Click -> clickTimes += t
                is EngineAction.Done -> result = a.result
                EngineAction.Wait -> Unit
            }
            t += 100
        }
        assertEquals(listOf(0L, 5_000L), clickTimes)
        assertEquals(PublishResult(RunResult.SUCCESS), result)
    }

    @Test
    fun waitGone_editorNeverCloses_needsManual() {
        val script = AutomationScript(
            "p",
            listOf(
                Click(listOf("A"), 10_000, retries = 1, retryAfterMs = 5_000),
                WaitGone(listOf("M"), 12_000, onTimeout = RunResult.NEEDS_MANUAL),
            ),
        )
        val r = run(AutomationEngine(script, testMode = false, startMs = 0)) { screen(button("A"), button("M")) }
        assertEquals(listOf("A", "A"), r.clicks)
        assertEquals(RunResult.NEEDS_MANUAL, r.result.result)
    }

    private val igScript = io.github.autostoryposter.share.InstagramIntents.script(
        io.github.autostoryposter.share.InstagramIntents.Route.SEND_FALLBACK,
    )
    private val igEditor = screen(
        button("Hikayen", desc = true), button("Yakın Arkadaşlar", desc = true), button("Şu Kişilerle Paylaş:", desc = true),
    )
    // After posting: the feed, whose story tray also says "Hikayen" and "Hikayeye ekle".
    private val igFeed = screen(button("Hikayeye ekle", desc = true), button("Hikayen"))

    private fun igEngine() = AutomationEngine(igScript, testMode = false, startMs = 0).apply { onWindowChanged(0) }

    @Test
    fun instagram_editorOpensDirectly_tapsYourStoryOnce() {
        val r = run(igEngine()) { t -> if (t < 2_000) igEditor else igFeed }
        assertEquals(listOf("Hikayen"), r.clicks)
        assertEquals(PublishResult(RunResult.SUCCESS), r.result)
    }

    @Test
    fun instagram_chooserFirst_picksStoryThenYourStory() {
        val chooser = screen(button("Akış"), button("Hikaye"), button("Mesaj"))
        val r = run(igEngine()) { t ->
            when {
                t < 2_000 -> chooser
                t < 5_000 -> igEditor
                else -> igFeed
            }
        }
        assertEquals(listOf("Hikaye", "Hikayen"), r.clicks)
        assertEquals(PublishResult(RunResult.SUCCESS), r.result)
    }

    @Test
    fun instagram_tapIgnored_retriesThenReportsManual() {
        // On the owner's phone Instagram sometimes ignored the tap: the editor stayed open.
        val r = run(igEngine()) { igEditor }
        assertEquals(listOf("Hikayen", "Hikayen"), r.clicks)
        assertEquals(RunResult.NEEDS_MANUAL, r.result.result)
    }

    @Test
    fun instagram_firstTapIgnored_secondPosts() {
        val r = run(igEngine()) { t -> if (t < 7_000) igEditor else igFeed }
        assertEquals(listOf("Hikayen", "Hikayen"), r.clicks)
        assertEquals(PublishResult(RunResult.SUCCESS), r.result)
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
