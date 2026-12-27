package app.ultimatelauncher.apps

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.core.net.toUri
import app.ultimatelauncher.gestures.Action
import app.ultimatelauncher.gestures.ActionIcons
import app.ultimatelauncher.gestures.OpenApp
import app.ultimatelauncher.gestures.OpenShortcut
import app.ultimatelauncher.gestures.OpenWebsite
import app.ultimatelauncher.gestures.SimpleAction
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.lock.AppLock
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.suggestions.Suggestions
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.util.ComponentKey
import kotlinx.coroutines.CancellationException

/**
 * Does this while another app is in front. What needs the home screen goes back to it first, and so do apps that
 * are locked or open after a pause, because the launcher asks there.
 */
suspend fun Action.runInApp(context: Context) {
    val launcher = HomeActivity.current
    val apps = context.getSystemService(LauncherApps::class.java)
    when {
        this is OpenApp && !app.asksFirst(context) -> {
            apps.startMainActivity(app.componentName, app.user, null, null)
            Suggestions.get(context).onOpened(app)
        }

        this is OpenShortcut && !app.asksFirst(context) -> apps.startShortcut(app.componentName.packageName, id, null, null, app.user)

        this is OpenWebsite -> context.startActivity(Intent(Intent.ACTION_VIEW, address.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

        // Android ignores an app that wants to show the slider without being in front
        this == SimpleAction.VOLUME && context.canOpen(volumePanel) -> context.startActivity(volumePanel)

        this is SimpleAction && !needsHomeScreen && launcher != null -> run(launcher)

        else -> ActionIcons.runOnHomeScreen(context, this)
    }
}

/** The same, but it tells the user if it fails. */
suspend fun Action.tryInApp(context: Context) = try {
    runInApp(context)
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w("RunInApp", "$this failed", e)
    Toast.makeText(context, R.string.action_failed, Toast.LENGTH_SHORT).show()
}

private val volumePanel get() = Intent(Settings.Panel.ACTION_VOLUME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private fun Context.canOpen(intent: Intent) = Utilities.ATLEAST_Q && intent.resolveActivity(packageManager) != null

private fun ComponentKey.asksFirst(context: Context) = AppLock.isLocked(context, componentName.packageName, user) || componentName.packageName in UltimateSettings.get(context).slowApps.value
