package io.github.autostoryposter.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import io.github.autostoryposter.automation.AutomationController
import io.github.autostoryposter.automation.AutomationScript
import io.github.autostoryposter.automation.Selectors
import io.github.autostoryposter.automation.Step
import io.github.autostoryposter.data.InstalledApps
import io.github.autostoryposter.data.MediaTypes
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.Target
import java.io.File

/**
 * WhatsApp / WhatsApp Business status through the real app: share intent → "My status" →
 * Send (→ Send again in the media editor). No unofficial WhatsApp API is used.
 */
class WhatsAppStatusPublisher(
    private val context: Context,
    override val target: Target,
    private val uris: VideoUris,
    private val debugDir: File?,
) : StoryPublisher {
    init {
        require(target == Target.WHATSAPP || target == Target.WHATSAPP_BUSINESS)
    }

    override suspend fun publish(videos: List<File>, testMode: Boolean): PublishResult {
        if (!InstalledApps.isInstalled(context, target)) {
            return PublishResult(RunResult.FAILED, "${target.packageName} is not installed")
        }
        if (!AutomationController.isServiceEnabled(context)) {
            return PublishResult(RunResult.NEEDS_MANUAL, "accessibility service is off")
        }
        val contentUris = videos.map(uris::uriFor)
        val intent = buildIntent(contentUris, MediaTypes.shareMime(videos.map { it.name }))
        return AutomationController.run(script(target.packageName), testMode, debugDir) {
            context.startActivity(intent)
        }
    }

    private fun buildIntent(contentUris: List<Uri>, mime: String): Intent {
        val intent = if (contentUris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, contentUris.first())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(contentUris))
        }
        intent.type = mime
        intent.setPackage(target.packageName)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        uris.grant(intent, contentUris, target.packageName)
        return intent
    }

    companion object {
        fun script(packageName: String) = AutomationScript(
            packageName = packageName,
            requireNewWindow = true,
            steps = listOf(
                Step.Click(Selectors.WA_MY_STATUS, timeoutMs = 20_000),
                // The media editor can take a moment to open: wait longer before looking again,
                // so the second step does not hit the picker's send button a second time.
                Step.Click(Selectors.WA_SEND, timeoutMs = 15_000, isSend = true, settleMs = 3_000),
                // Usually a media editor with a second send button follows.
                Step.Click(Selectors.WA_SEND, timeoutMs = 10_000, optional = true, isSend = true, settleMs = 2_000),
                // A send button still on screen afterwards means it was not sent.
                Step.WaitGone(Selectors.WA_SEND, timeoutMs = 8_000, onTimeout = RunResult.NEEDS_MANUAL),
            ),
        )
    }
}
