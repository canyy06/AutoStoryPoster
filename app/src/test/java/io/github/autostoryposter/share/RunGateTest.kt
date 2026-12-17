package io.github.autostoryposter.share

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RunGateTest {
    @Test
    fun secondRequestWhileRunning_isDropped() = runTest {
        val gate = RunGate()
        val release = CompletableDeferred<Unit>()
        var runs = 0
        val first = async { gate.runIfIdle { runs++; release.await() } }
        yield()
        assertTrue(gate.running.value)
        assertFalse(gate.runIfIdle { runs++ })
        assertFalse(gate.runIfIdle { runs++ })
        release.complete(Unit)
        assertTrue(first.await())
        assertEquals(1, runs)
    }

    @Test
    fun afterFinish_canRunAgain() = runTest {
        val gate = RunGate()
        assertTrue(gate.runIfIdle {})
        assertFalse(gate.running.value)
        assertTrue(gate.runIfIdle {})
    }

    @Test
    fun failedRun_releasesGate() = runTest {
        val gate = RunGate()
        runCatching { gate.runIfIdle { error("boom") } }
        assertFalse(gate.running.value)
        assertTrue(gate.runIfIdle {})
    }
}
