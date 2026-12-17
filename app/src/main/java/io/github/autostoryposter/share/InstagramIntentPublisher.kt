package io.github.autostoryposter.share

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import io.github.autostoryposter.MainActivity
import io.github.autostoryposter.automation.AutomationController
import io.github.autostoryposter.automation.AutomationEngine
import io.github.autostoryposter.automation.AutomationScript
import io.github.autostoryposter.automation.Selectors
import io.github.autostoryposter.automation.Step
import io.github.autostoryposter.data.InstalledApps
import io.github.autostoryposter.data.MediaTypes
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.Target
import kotlinx.coroutines.delay
import java.io.File

/** Pure decisions for the Instagram intent path (unit-tested). */
object InstagramIntents {
    const val ACTION_ADD_TO_STORY = "com.instagram.share.ADD_TO_STORY"
    const val EXTRA_SOURCE_APPLICATION = "source_application"

    enum class Route { ADD_TO_STORY, SEND_FALLBACK, MANUAL }

    /** "Add to story" needs a Facebook App ID; without it (or if Instagram can't take it) use a plain share. */
    fun chooseRoute(facebookAppId: String, addToStoryResolvable: Boolean, sendResolvable: Boolean): Route = when {
        facebookAppId.isNotBlank() && addToStoryResolvable -> Route.ADD_TO_STORY
        sendResolvable -> Route.SEND_FALLBACK
        else -> Route.MANUAL
    }

    private val editorSteps = listOf(
        Step.Click(Selectors.IG_YOUR_STORY, timeoutMs = 25_000, isSend = true, via = Selectors.IG_NEXT),
        Step.WaitGone(Selectors.IG_YOUR_STORY, timeoutMs = 6_000),
    )

    fun script(route: Route) = AutomationScript(
        packageName = Target.INSTAGRAM.packageName,
        requireNewWindow = true,
        steps = when (route) {
            Route.SEND_FALLBACK -> listOf(Step.Click(Selectors.IG_STORY_TARGET, timeoutMs = 15_000)) + editorSteps
            else -> editorSteps
        },
    )
}

/**
 * Instagram story through the real app. The "Add to story" intent takes one photo or video,
 * so each item is posted separately, waiting for Instagram to finish in between.
 */
class InstagramIntentPublisher(
    private val context: Context,
    private val uris: VideoUris,
    private val facebookAppId: String,
    private val debugDir: File?,
) : StoryPublisher {
    override val target = Target.INSTAGRAM

    override suspend fun publish(videos: List<File>, testMode: Boolean): PublishResult {
        if (!InstalledApps.isInstalled(context, target)) {
            return PublishResult(RunResult.FAILED, "${target.packageName} is not installed")
        }
        if (!AutomationController.isServiceEnabled(context)) {
            return PublishResult(RunResult.NEEDS_MANUAL, "accessibility service is off")
        }
        val first = videos.firstOrNull() ?: return PublishResult(RunResult.FAILED, "no videos")
        val probe = uris.uriFor(first)
        val probeMime = MediaTypes.mimeFor(first.name)
        val route = InstagramIntents.chooseRoute(
            facebookAppId,
            addToStoryResolvable = resolvable(addToStoryIntent(probe, probeMime)),
            sendResolvable = resolvable(sendIntent(probe, probeMime)),
        )
        if (route == InstagramIntents.Route.MANUAL) {
            return PublishResult(RunResult.NEEDS_MANUAL, "Instagram cannot receive shared videos")
        }
        var unverified = false
        videos.forEachIndexed { i, file ->
            if (i > 0) {
                // Leave Instagram's feed so the next share screen opens as a fresh window.
                bringAppToFront()
                delay(BETWEEN_VIDEOS_MS)
            }
            val uri = uris.uriFor(file)
            val mime = MediaTypes.mimeFor(file.name)
            val intent = if (route == InstagramIntents.Route.ADD_TO_STORY) addToStoryIntent(uri, mime) else sendIntent(uri, mime)
            uris.grant(intent, listOf(uri), target.packageName)
            val r = AutomationController.run(InstagramIntents.script(route), testMode, debugDir) {
                context.startActivity(intent)
            }
            if (r.result != RunResult.SUCCESS) {
                return r.copy(message = "video ${i + 1}/${videos.size}: ${r.message.orEmpty()}".trimEnd(' ', ':'))
            }
            if (r.message == AutomationEngine.UNVERIFIED) unverified = true
        }
        return PublishResult(RunResult.SUCCESS, if (unverified) AutomationEngine.UNVERIFIED else null)
    }

    private fun addToStoryIntent(uri: Uri, mime: String) = Intent(InstagramIntents.ACTION_ADD_TO_STORY).apply {
        setDataAndType(uri, mime)
        putExtra(InstagramIntents.EXTRA_SOURCE_APPLICATION, facebookAppId)
        setPackage(target.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun sendIntent(uri: Uri, mime: String) = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        setPackage(target.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun bringAppToFront() {
        try {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            )
        } catch (_: Exception) {
            // Not fatal: the new-window gate still protects the next item.
        }
    }

    private fun resolvable(intent: Intent): Boolean =
        context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null

    private companion object {
        const val BETWEEN_VIDEOS_MS = 4_000L
    }
}
