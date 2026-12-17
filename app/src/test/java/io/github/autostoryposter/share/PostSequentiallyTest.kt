package io.github.autostoryposter.share

import io.github.autostoryposter.automation.AutomationEngine
import io.github.autostoryposter.data.model.RunResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PostSequentiallyTest {
    private val calls = mutableListOf<Int>()
    private var pauses = 0

    @Test
    fun allSuccess_postsEveryItemInOrder() = runTest {
        val r = postSequentially(3, pause = { pauses++ }) { calls += it; PublishResult(RunResult.SUCCESS) }
        assertEquals(listOf(0, 1, 2), calls)
        assertEquals(PublishResult(RunResult.SUCCESS), r)
    }

    @Test
    fun pausesOnlyBetweenItems() = runTest {
        postSequentially(3, pause = { pauses++ }) { PublishResult(RunResult.SUCCESS) }
        assertEquals(2, pauses)
    }

    @Test
    fun stopsAtFirstProblem_andSaysWhichItem() = runTest {
        val r = postSequentially(3, pause = {}) { i ->
            calls += i
            if (i == 1) PublishResult(RunResult.NEEDS_MANUAL, "button not found") else PublishResult(RunResult.SUCCESS)
        }
        assertEquals(listOf(0, 1), calls)
        assertEquals(PublishResult(RunResult.NEEDS_MANUAL, "item 2/3: button not found"), r)
    }

    @Test
    fun anyUnverified_makesWholeRunUnverified() = runTest {
        val r = postSequentially(2, pause = {}) { i ->
            PublishResult(RunResult.SUCCESS, if (i == 0) AutomationEngine.UNVERIFIED else null)
        }
        assertEquals(PublishResult(RunResult.SUCCESS, AutomationEngine.UNVERIFIED), r)
    }

    @Test
    fun noItems_failed() = runTest {
        assertEquals(RunResult.FAILED, postSequentially(0, pause = {}) { PublishResult(RunResult.SUCCESS) }.result)
    }
}
