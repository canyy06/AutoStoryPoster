package io.github.autostoryposter.share

import io.github.autostoryposter.data.db.RunLogEntity
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.Target
import kotlinx.coroutines.CancellationException
import java.io.File

/**
 * Runs one share: every selected target in a fixed order (WhatsApp before Instagram),
 * one log entry per target. A failing target never stops the others.
 */
class ShareOrchestrator(
    private val publishers: Map<Target, StoryPublisher>,
    private val log: suspend (RunLogEntity) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
    private val betweenTargets: suspend () -> Unit = {},
) {
    suspend fun run(
        scheduleId: Long?,
        targets: Set<Target>,
        videos: List<File>,
        testMode: Boolean,
    ): List<Pair<Target, PublishResult>> {
        val existing = videos.filter { it.exists() }
        val ordered = Target.entries.filter { it in targets }
        return ordered.mapIndexed { i, target ->
            if (i > 0 && existing.isNotEmpty()) betweenTargets()
            val started = clock()
            val result = when {
                existing.isEmpty() -> PublishResult(RunResult.FAILED, "no videos")
                else -> publishSafely(target, existing, testMode)
            }
            log(RunLogEntity(0, scheduleId, started, clock(), target, existing.size, result.result, result.message))
            target to result
        }
    }

    private suspend fun publishSafely(target: Target, videos: List<File>, testMode: Boolean): PublishResult {
        val publisher = publishers[target] ?: return PublishResult(RunResult.FAILED, "no publisher for $target")
        return try {
            publisher.publish(videos, testMode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PublishResult(RunResult.FAILED, e.message ?: e.javaClass.simpleName)
        }
    }

    companion object {
        /** "WhatsApp ✅, Instagram ⚠️ needs manual sharing". */
        fun summaryText(
            results: List<Pair<Target, PublishResult>>,
            label: (Target) -> String,
            outcome: (RunResult) -> String,
        ): String = results.joinToString(", ") { (t, r) -> "${label(t)} ${outcome(r.result)}" }
    }
}
