package io.github.autostoryposter.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.autostoryposter.R
import io.github.autostoryposter.container
import io.github.autostoryposter.ui.components.BigButton
import kotlinx.coroutines.launch

/** First launch: optional business name and a pointer to the permission wizard. */
@Composable
fun OnboardingScreen(onFinished: () -> Unit, onOpenPermissions: () -> Unit) {
    val settings = LocalContext.current.container.settings
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }

    fun saveName() = scope.launch { settings.update { it.copy(businessName = name.trim().take(60)) } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.welcome_text), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.welcome_steps), style = MaterialTheme.typography.bodyLarge)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.business_name)) },
            supportingText = { Text(stringResource(R.string.business_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        BigButton(
            text = stringResource(R.string.welcome_permissions),
            icon = Icons.Filled.Security,
            outlined = true,
            onClick = { saveName(); onOpenPermissions() },
        )
        BigButton(
            text = stringResource(R.string.welcome_start),
            onClick = {
                scope.launch {
                    settings.update { it.copy(businessName = name.trim().take(60), onboardingDone = true) }
                    onFinished()
                }
            },
        )
    }
}
