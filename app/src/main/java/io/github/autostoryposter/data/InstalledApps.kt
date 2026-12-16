package io.github.autostoryposter.data

import android.content.Context
import android.content.pm.PackageManager
import io.github.autostoryposter.data.model.Target

/** Package visibility for these apps is declared in the manifest's <queries>. */
object InstalledApps {
    fun isInstalled(context: Context, target: Target): Boolean = try {
        context.packageManager.getPackageInfo(target.packageName, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
