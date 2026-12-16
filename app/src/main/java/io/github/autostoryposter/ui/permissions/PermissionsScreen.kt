package io.github.autostoryposter.ui.permissions

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.autostoryposter.R
import io.github.autostoryposter.permissions.Oem
import io.github.autostoryposter.permissions.OemBatteryHelper
import io.github.autostoryposter.permissions.PermissionChecker

private val Green = Color(0xFF2E7D32)

@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val checker = remember { PermissionChecker(context.applicationContext) }
    var status by remember { mutableStateOf(checker.status()) }
    var oemFailed by remember { mutableStateOf(false) }
    // Users come back from system settings: re-check every time the screen resumes.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { status = checker.status() }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        status = checker.status()
        if (!granted) checker.launchFirst(listOf(checker.notificationSettingsIntent()))
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(stringResource(R.string.permissions_title), style = MaterialTheme.typography.titleLarge)
        }
        Text(stringResource(R.string.permissions_intro), style = MaterialTheme.typography.bodyLarge)

        PermissionItem(
            number = 1,
            title = stringResource(R.string.perm_notifications),
            description = stringResource(R.string.perm_notifications_desc),
            granted = status.notifications,
            onOpen = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    checker.launchFirst(listOf(checker.notificationSettingsIntent()))
                }
            },
        )
        PermissionItem(
            number = 2,
            title = stringResource(R.string.perm_exact_alarm),
            description = stringResource(R.string.perm_exact_alarm_desc),
            granted = status.exactAlarm,
            onOpen = { checker.launchFirst(listOf(checker.exactAlarmIntent(), checker.appDetailsIntent())) },
        )
        PermissionItem(
            number = 3,
            title = stringResource(R.string.perm_battery),
            description = stringResource(R.string.perm_battery_desc),
            granted = status.batteryExempt,
            onOpen = { checker.launchFirst(listOf(checker.batteryIntent(), checker.appDetailsIntent())) },
        )
        PermissionItem(
            number = 4,
            title = stringResource(R.string.perm_accessibility),
            description = stringResource(R.string.perm_accessibility_desc),
            granted = status.accessibility,
            onOpen = { checker.launchFirst(listOf(checker.accessibilityIntent())) },
        )
        if (!status.accessibility && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InfoCard(
                title = stringResource(R.string.perm_restricted_title),
                text = stringResource(R.string.perm_restricted_text),
                buttonText = stringResource(R.string.perm_open_app_info),
                onClick = { checker.launchFirst(listOf(checker.appDetailsIntent())) },
            )
        }
        if (status.oem != Oem.OTHER) {
            val text = stringResource(
                if (status.oem == Oem.XIAOMI) R.string.perm_oem_xiaomi else R.string.perm_oem_samsung
            )
            InfoCard(
                title = stringResource(R.string.perm_oem_title, 5),
                text = if (oemFailed) text + "\n\n" + stringResource(R.string.perm_oem_open_failed) else text,
                buttonText = stringResource(R.string.open),
                onClick = {
                    oemFailed = !checker.launchFirst(OemBatteryHelper.settingsIntents(status.oem))
                },
            )
        }
    }
}

@Composable
private fun PermissionItem(number: Int, title: String, description: String, granted: Boolean, onOpen: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (granted) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                contentDescription = stringResource(if (granted) R.string.perm_ok else R.string.perm_missing),
                tint = if (granted) Green else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(36.dp),
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("$number. $title", style = MaterialTheme.typography.titleMedium)
                Text(description, style = MaterialTheme.typography.bodyMedium)
            }
            if (!granted) Button(onClick = onOpen) { Text(stringResource(R.string.open)) }
        }
    }
}

@Composable
private fun InfoCard(title: String, text: String, buttonText: String, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, contentDescription = null)
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
            }
            Text(text, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onClick) { Text(buttonText) }
        }
    }
}
