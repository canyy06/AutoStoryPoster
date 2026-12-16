package io.github.autostoryposter.share

import io.github.autostoryposter.automation.Selectors
import io.github.autostoryposter.automation.Step
import io.github.autostoryposter.share.InstagramIntents.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InstagramIntentsTest {
    @Test
    fun blankAppId_usesSendFallback() =
        assertEquals(Route.SEND_FALLBACK, InstagramIntents.chooseRoute(" ", addToStoryResolvable = true, sendResolvable = true))

    @Test
    fun appIdButUnresolvable_usesSendFallback() =
        assertEquals(Route.SEND_FALLBACK, InstagramIntents.chooseRoute("123", addToStoryResolvable = false, sendResolvable = true))

    @Test
    fun appIdResolvable_usesAddToStory() =
        assertEquals(Route.ADD_TO_STORY, InstagramIntents.chooseRoute("123", addToStoryResolvable = true, sendResolvable = true))

    @Test
    fun nothingResolvable_manual() =
        assertEquals(Route.MANUAL, InstagramIntents.chooseRoute("", addToStoryResolvable = false, sendResolvable = false))

    @Test
    fun fallbackScript_startsWithStoryTarget() {
        val first = InstagramIntents.script(Route.SEND_FALLBACK).steps.first() as Step.Click
        assertEquals(Selectors.IG_STORY_TARGET, first.selectors)
    }

    @Test
    fun addToStoryScript_yourStoryIsTheSendTap() {
        val first = InstagramIntents.script(Route.ADD_TO_STORY).steps.first() as Step.Click
        assertEquals(Selectors.IG_YOUR_STORY, first.selectors)
        assertTrue(first.isSend)
    }
}
