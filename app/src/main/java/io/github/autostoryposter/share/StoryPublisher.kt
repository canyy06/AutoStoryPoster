package io.github.autostoryposter.share

import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.Target
import java.io.File

data class PublishResult(val result: RunResult, val message: String? = null)

/** Posts a list of videos as a story/status to one [target]. */
interface StoryPublisher {
    val target: Target
    suspend fun publish(videos: List<File>, testMode: Boolean): PublishResult
}
