package io.github.autostoryposter.data

import io.github.autostoryposter.data.db.Converters
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.Target
import org.junit.Assert.assertEquals
import org.junit.Test

class ConvertersTest {
    private val c = Converters()

    @Test
    fun targetsRoundTrip() {
        val set = setOf(Target.WHATSAPP_BUSINESS, Target.INSTAGRAM)
        assertEquals(set, c.toTargets(c.fromTargets(set)))
    }

    @Test
    fun emptyTargets_roundTrip() {
        assertEquals(emptySet<Target>(), c.toTargets(c.fromTargets(emptySet())))
    }

    @Test
    fun unknownName_isIgnored() {
        assertEquals(setOf(Target.WHATSAPP), c.toTargets("WHATSAPP,TELEGRAM"))
    }

    @Test
    fun resultRoundTrip() {
        RunResult.entries.forEach { assertEquals(it, c.toResult(c.fromResult(it))) }
    }
}
