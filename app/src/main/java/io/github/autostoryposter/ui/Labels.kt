package io.github.autostoryposter.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.autostoryposter.R
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.Target

fun targetLabelRes(target: Target): Int = when (target) {
    Target.WHATSAPP_BUSINESS -> R.string.target_whatsapp_business
    Target.WHATSAPP -> R.string.target_whatsapp
    Target.INSTAGRAM -> R.string.target_instagram
}

fun targetShortLabelRes(target: Target): Int = when (target) {
    Target.WHATSAPP_BUSINESS -> R.string.target_short_whatsapp_business
    Target.WHATSAPP -> R.string.target_short_whatsapp
    Target.INSTAGRAM -> R.string.target_short_instagram
}

fun resultLabelRes(result: RunResult): Int = when (result) {
    RunResult.SUCCESS -> R.string.result_success
    RunResult.NEEDS_MANUAL -> R.string.result_manual
    RunResult.FAILED -> R.string.result_failed
    RunResult.SKIPPED_TEST -> R.string.result_test
    RunResult.MISSED -> R.string.result_missed
}

fun resultIcon(result: RunResult): String = when (result) {
    RunResult.SUCCESS -> "✅"
    RunResult.NEEDS_MANUAL -> "⚠️"
    RunResult.FAILED -> "❌"
    RunResult.SKIPPED_TEST -> "🧪"
    RunResult.MISSED -> "⏭️"
}

@Composable
fun targetLabel(target: Target): String = stringResource(targetLabelRes(target))
