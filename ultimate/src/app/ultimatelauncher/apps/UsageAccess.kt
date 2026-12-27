package app.ultimatelauncher.apps

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity

/** Checks for, and leads to, the "Usage access" setting that apps need to read app usage. */
object UsageAccess {

    private const val PLAY_STORE = "com.android.vending"

    fun isGranted(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        return appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        ) == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Leads the user to usage access. Android 15 and later block that setting for apps that were
     * installed from a file, so there it opens a screen that explains how to allow it.
     *
     * Start it from an activity, and don't add [Intent.FLAG_ACTIVITY_NEW_TASK]: if settings are still
     * open in the background, that would show the screen that was open there instead.
     */
    fun requestIntent(context: Context): Intent = if (mayBeBlocked(context)) {
        SettingsActivity.createIntent(context, Route.UsageAccess)
    } else {
        settingsIntent(context)
    }

    private fun mayBeBlocked(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return false
        val installer = try {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
        return installer != PLAY_STORE
    }

    /** Opens the setting for this app if the device supports that, or the list of all apps. */
    fun settingsIntent(context: Context): Intent {
        val forThisApp = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
        val intent = if (forThisApp.resolveActivity(context.packageManager) != null) {
            forThisApp
        } else {
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
