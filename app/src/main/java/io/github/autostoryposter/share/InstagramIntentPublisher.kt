package io.github.autostoryposter.share

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import io.github.autostoryposter.automation.AutomationController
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

    /**
     * Tap "Your story" (reaching it through the share chooser's "Story" and "Next" if they show up),
     * then check that the editor closed. Instagram ignores a tap made while the media is still
     * loading: if the editor is still open 5 s later, tap once more; if it still does not close,
     * report "needs manual" instead of a success. Labels match exactly: "Hikaye" must not hit
     * "Hikayen", and the feed's "Hikayeye ekle" must not count.
     */
    fun script(route: Route) = AutomationScript(
        packageName = Target.INSTAGRAM.packageName,
        requireNewWindow = true,
        steps = listOf(
            Step.Click(
                Selectors.IG_YOUR_STORY,
                timeoutMs = 25_000,
                isSend = true,
                via = if (route == Route.SEND_FALLBACK) Selectors.IG_STORY_TARGET + Selectors.IG_NEXT else Selectors.IG_NEXT,
                exact = true,
                retries = 1,
                retryAfterMs = 5_000,
            ),
            Step.WaitGone(Selectors.IG_EDITOR_OPEN, timeoutMs = 12_000, onTimeout = RunResult.NEEDS_MANUAL, exact = true),
        ),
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
        return postSequentially(
            videos.size,
            // Leave Instagram's feed so the next share screen opens as a fresh window.
            pause = { bringAppToFront(context); delay(BETWEEN_VIDEOS_MS) },
        ) { i ->
            val file = videos[i]
            val uri = uris.uriFor(file)
            val mime = MediaTypes.mimeFor(file.name)
            val intent = if (route == InstagramIntents.Route.ADD_TO_STORY) addToStoryIntent(uri, mime) else sendIntent(uri, mime)
            uris.grant(intent, listOf(uri), target.packageName)
            AutomationController.run(InstagramIntents.script(route), testMode, debugDir) {
                context.startActivity(intent)
            }
        }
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

    private fun resolvable(intent: Intent): Boolean =
        context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null

    private companion object {
        const val BETWEEN_VIDEOS_MS = 4_000L
    }
}
