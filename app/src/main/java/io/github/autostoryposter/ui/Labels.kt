package io.github.autostoryposter.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.autostoryposter.R
import io.github.autostoryposter.data.model.Target

fun targetLabelRes(target: Target): Int = when (target) {
    Target.WHATSAPP_BUSINESS -> R.string.target_whatsapp_business
    Target.WHATSAPP -> R.string.target_whatsapp
    Target.INSTAGRAM -> R.string.target_instagram
}

@Composable
fun targetLabel(target: Target): String = stringResource(targetLabelRes(target))
