package io.github.autostoryposter.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.autostoryposter.BuildConfig
import io.github.autostoryposter.R
import io.github.autostoryposter.data.model.ShareMode
import io.github.autostoryposter.data.settings.AppSettings
import io.github.autostoryposter.data.settings.SettingsRepository
import io.github.autostoryposter.ui.appViewModel
import io.github.autostoryposter.ui.components.BigButton
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repo: SettingsRepository) : ViewModel() {
    val settings: StateFlow<AppSettings?> =
        repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repo.update(transform) }
    }
}

@Composable
fun SettingsScreen(onOpenPermissions: () -> Unit, extraSections: @Composable () -> Unit = {}) {
    val vm = appViewModel { SettingsViewModel(it.settings) }
    val s by vm.settings.collectAsStateWithLifecycle()
    val settings = s ?: return
    var versionTaps by remember { mutableIntStateOf(0) }
    var showDeveloper by rememberSaveable { mutableStateOf(settings.dumpTree) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)

        BigButton(
            text = stringResource(R.string.permissions_open),
            icon = Icons.Filled.Security,
            onClick = onOpenPermissions,
        )

        SettingsCard(stringResource(R.string.business_name)) {
            var name by remember { mutableStateOf(settings.businessName) }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; vm.update { st -> st.copy(businessName = it.take(60)) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                supportingText = { Text(stringResource(R.string.business_name_hint)) },
            )
        }

        SettingsCard(stringResource(R.string.share_mode)) {
            RadioRow(
                selected = settings.shareMode == ShareMode.NOTIFY,
                title = stringResource(R.string.share_mode_notify),
                description = stringResource(R.string.share_mode_notify_desc),
                onClick = { vm.update { it.copy(shareMode = ShareMode.NOTIFY) } },
            )
            RadioRow(
                selected = settings.shareMode == ShareMode.FULL_AUTO,
                title = stringResource(R.string.share_mode_auto),
                description = stringResource(R.string.share_mode_auto_desc),
                onClick = { vm.update { it.copy(shareMode = ShareMode.FULL_AUTO) } },
            )
        }

        SettingsCard(stringResource(R.string.instagram_settings)) {
            var appId by remember { mutableStateOf(settings.facebookAppId) }
            OutlinedTextField(
                value = appId,
                onValueChange = { v ->
                    appId = v.filter(Char::isDigit).take(20)
                    vm.update { it.copy(facebookAppId = appId) }
                },
                label = { Text(stringResource(R.string.facebook_app_id)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                supportingText = { Text(stringResource(R.string.facebook_app_id_hint)) },
            )
            extraSections()
        }

        SettingsCard(stringResource(R.string.test_mode)) {
            SwitchRow(
                checked = settings.testMode,
                text = stringResource(R.string.test_mode_desc),
                onChange = { on -> vm.update { it.copy(testMode = on) } },
            )
        }

        if (showDeveloper) {
            SettingsCard(stringResource(R.string.developer_options)) {
                SwitchRow(
                    checked = settings.dumpTree,
                    text = stringResource(R.string.dump_tree_desc),
                    onChange = { on -> vm.update { it.copy(dumpTree = on) } },
                )
            }
        }

        Text(
            stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth().clickable {
                // Hidden developer options: tap the version 5 times.
                versionTaps++
                if (versionTaps >= 5) showDeveloper = true
            }.padding(vertical = 12.dp),
        )
    }
}

@Composable
fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
fun RadioRow(
    selected: Boolean,
    title: String,
    description: String?,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
fun SwitchRow(checked: Boolean, text: String, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
