package io.github.autostoryposter.share

import android.content.Context
import android.content.Intent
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
        // One item per share: a multi-file share to status was not reliably posting every file.
        return postSequentially(
            videos.size,
            pause = { bringAppToFront(context); delay(BETWEEN_ITEMS_MS) },
        ) { i ->
            val file = videos[i]
            val uri = uris.uriFor(file)
            val intent = Intent(Intent.ACTION_SEND)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .setType(MediaTypes.mimeFor(file.name))
                .setPackage(target.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            uris.grant(intent, listOf(uri), target.packageName)
            AutomationController.run(script(target.packageName), testMode, debugDir) {
                context.startActivity(intent)
            }
        }
    }

    companion object {
        private const val BETWEEN_ITEMS_MS = 3_000L

        fun script(packageName: String) = AutomationScript(
            packageName = packageName,
            requireNewWindow = true,
            steps = listOf(
                // "My status" is not clickable itself, so it gets a screen tap, which is sometimes
                // lost: tap again if neither the editor nor a send button shows up. Exact labels
                // only: the share list's title "Gönder…" and the editor's "Durum (…)" must not match.
                Step.Click(Selectors.WA_MY_STATUS, timeoutMs = 20_000, exact = true, retries = 2),
                // The media editor can take a moment to open: wait longer before looking again,
                // so the second step does not hit the picker's send button a second time.
                Step.Click(Selectors.WA_SEND, timeoutMs = 15_000, isSend = true, settleMs = 3_000, exact = true),
                // Usually a media editor with a second send button follows.
                Step.Click(
                    Selectors.WA_SEND, timeoutMs = 10_000, optional = true, isSend = true, settleMs = 2_000, exact = true,
                ),
                // A send button still on screen afterwards means it was not sent.
                Step.WaitGone(Selectors.WA_SEND, timeoutMs = 8_000, onTimeout = RunResult.NEEDS_MANUAL, exact = true),
            ),
        )
    }
}
