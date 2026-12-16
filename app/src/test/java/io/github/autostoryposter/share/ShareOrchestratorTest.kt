package io.github.autostoryposter.share

import io.github.autostoryposter.data.db.RunLogEntity
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.Target
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ShareOrchestratorTest {
    private class FakePublisher(
        override val target: Target,
        private val calls: MutableList<Target>,
        private val behavior: () -> PublishResult = { PublishResult(RunResult.SUCCESS) },
    ) : StoryPublisher {
        override suspend fun publish(videos: List<File>, testMode: Boolean): PublishResult {
            calls += target
            return behavior()
        }
    }

    private val video = File.createTempFile("asp", ".mp4").apply { deleteOnExit() }
    private val calls = mutableListOf<Target>()
    private val logs = mutableListOf<RunLogEntity>()

    private fun orchestrator(vararg publishers: StoryPublisher) =
        ShareOrchestrator(publishers.associateBy { it.target }, log = { logs += it }, clock = { 1_000L })

    @Test
    fun runsTargetsInOrder_whatsAppBeforeInstagram() = runTest {
        val o = orchestrator(
            FakePublisher(Target.INSTAGRAM, calls),
            FakePublisher(Target.WHATSAPP_BUSINESS, calls),
        )
        o.run(1, setOf(Target.INSTAGRAM, Target.WHATSAPP_BUSINESS), listOf(video), testMode = false)
        assertEquals(listOf(Target.WHATSAPP_BUSINESS, Target.INSTAGRAM), calls)
    }

    @Test
    fun failureInOne_continuesOthers() = runTest {
        val o = orchestrator(
            FakePublisher(Target.WHATSAPP_BUSINESS, calls) { PublishResult(RunResult.NEEDS_MANUAL, "x") },
            FakePublisher(Target.INSTAGRAM, calls),
        )
        val r = o.run(1, setOf(Target.INSTAGRAM, Target.WHATSAPP_BUSINESS), listOf(video), false)
        assertEquals(listOf(RunResult.NEEDS_MANUAL, RunResult.SUCCESS), r.map { it.second.result })
    }

    @Test
    fun exceptionBecomesFailed() = runTest {
        val o = orchestrator(FakePublisher(Target.WHATSAPP, calls) { error("boom") })
        val r = o.run(1, setOf(Target.WHATSAPP), listOf(video), false)
        assertEquals(PublishResult(RunResult.FAILED, "boom"), r.single().second)
    }

    @Test
    fun noVideos_logsFailedAndPublishesNothing() = runTest {
        val o = orchestrator(FakePublisher(Target.WHATSAPP, calls), FakePublisher(Target.INSTAGRAM, calls))
        val missing = File("does-not-exist.mp4")
        val r = o.run(1, setOf(Target.WHATSAPP, Target.INSTAGRAM), listOf(missing), false)
        assertEquals(emptyList<Target>(), calls)
        assertEquals(listOf(RunResult.FAILED, RunResult.FAILED), r.map { it.second.result })
        assertEquals(2, logs.size)
    }

    @Test
    fun missingFilesAreDropped() = runTest {
        var received: List<File>? = null
        val p = object : StoryPublisher {
            override val target = Target.WHATSAPP
            override suspend fun publish(videos: List<File>, testMode: Boolean): PublishResult {
                received = videos
                return PublishResult(RunResult.SUCCESS)
            }
        }
        orchestrator(p).run(1, setOf(Target.WHATSAPP), listOf(File("nope.mp4"), video), false)
        assertEquals(listOf(video), received)
    }

    @Test
    fun logsOneEntryPerTarget() = runTest {
        val o = orchestrator(FakePublisher(Target.WHATSAPP_BUSINESS, calls), FakePublisher(Target.INSTAGRAM, calls))
        o.run(7, setOf(Target.WHATSAPP_BUSINESS, Target.INSTAGRAM), listOf(video), true)
        assertEquals(listOf(Target.WHATSAPP_BUSINESS, Target.INSTAGRAM), logs.map { it.target })
        assertEquals(listOf(7L, 7L), logs.map { it.scheduleId })
        assertEquals(listOf(1, 1), logs.map { it.videoCount })
    }

    @Test
    fun summaryText_format() {
        val text = ShareOrchestrator.summaryText(
            listOf(
                Target.WHATSAPP to PublishResult(RunResult.SUCCESS),
                Target.INSTAGRAM to PublishResult(RunResult.NEEDS_MANUAL),
            ),
            label = { if (it == Target.WHATSAPP) "WhatsApp" else "Instagram" },
            outcome = { if (it == RunResult.SUCCESS) "✅" else "⚠️ manual" },
        )
        assertEquals("WhatsApp ✅, Instagram ⚠️ manual", text)
    }
}
