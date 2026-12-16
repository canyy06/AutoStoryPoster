package io.github.autostoryposter.permissions

import android.Manifest
import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.autostoryposter.automation.AutomationController

enum class Oem { XIAOMI, SAMSUNG, OTHER }

/** Brands whose battery savers kill background apps unless the user whitelists them. */
object OemBatteryHelper {
    fun detect(manufacturer: String): Oem {
        val m = manufacturer.lowercase()
        return when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> Oem.XIAOMI
            m.contains("samsung") -> Oem.SAMSUNG
            else -> Oem.OTHER
        }
    }

    /** Candidate screens, most specific first. Component names change between OS versions. */
    fun settingsIntents(oem: Oem): List<Intent> = when (oem) {
        Oem.XIAOMI -> listOf(
            component("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            component("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"),
        )
        Oem.SAMSUNG -> listOf(
            component("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
            component("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
            component("com.samsung.android.sm", "com.samsung.android.sm.ui.battery.BatteryActivity"),
        )
        Oem.OTHER -> emptyList()
    }

    private fun component(pkg: String, cls: String) =
        Intent().setComponent(ComponentName(pkg, cls)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

data class PermissionStatus(
    val notifications: Boolean,
    val exactAlarm: Boolean,
    val batteryExempt: Boolean,
    val accessibility: Boolean,
    val oem: Oem,
) {
    /** Required items only; the brand-specific setting cannot be detected, so it is advice. */
    val missingCount: Int get() = listOf(notifications, exactAlarm, batteryExempt, accessibility).count { !it }
}

class PermissionChecker(private val context: Context) {
    fun status() = PermissionStatus(
        notifications = notificationsGranted(),
        exactAlarm = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
        batteryExempt = context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName),
        accessibility = AutomationController.isServiceEnabled(context),
        oem = OemBatteryHelper.detect(Build.MANUFACTURER),
    )

    private fun notificationsGranted(): Boolean {
        val runtime = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return runtime && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private val pkgUri get() = Uri.parse("package:${context.packageName}")

    fun notificationSettingsIntent() = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    fun exactAlarmIntent(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkgUri)
        else appDetailsIntent()

    @android.annotation.SuppressLint("BatteryLife") // the app must run at an exact time; user confirms
    fun batteryIntent() = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri)

    fun accessibilityIntent() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun appDetailsIntent() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)

    /** Starts the first intent that resolves; returns false if none could be opened. */
    fun launchFirst(intents: List<Intent>): Boolean {
        for (intent in intents) {
            try {
                context.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: Exception) {
                // try the next candidate
            }
        }
        return false
    }
}
