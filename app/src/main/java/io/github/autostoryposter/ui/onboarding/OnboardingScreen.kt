package io.github.autostoryposter.ui.onboarding

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.autostoryposter.R

@Composable
fun OnboardingScreen(onFinished: () -> Unit, onOpenPermissions: () -> Unit) {
    Text(
        stringResource(R.string.app_name),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.fillMaxSize().padding(16.dp),
    )
}
