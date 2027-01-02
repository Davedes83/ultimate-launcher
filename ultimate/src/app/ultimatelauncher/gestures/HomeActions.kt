package app.ultimatelauncher.gestures

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.ViewTreeObserver.OnWindowFocusChangeListener
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.search.RecentApps
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.ExtendedEditText
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.anim.AnimatorListeners.forEndCallback
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

// What actions do with the launcher itself and with apps

/** Opens the search instead while there's no app drawer. */
suspend fun HomeActivity.openAppDrawer() = if (UltimateSettings.get(this).deckLayout.value) openSearch() else slideUpDrawer()

/** The search with the recent apps, and with the keyboard. */
suspend fun HomeActivity.openSearch() {
    isSearchOpenedFromHome = isInState(LauncherState.NORMAL)
    allAppsController.setFromTop(isSearchOpenedFromHome && gestures.isSwipingDown)
    val search = appsView.searchUiManager
    search.setDirectFocus(true)
    search.editText?.let { field ->
        field.showKeyboard()
        // After a swipe from the bottom edge, Android takes a moment to give the window the focus back
        if (!hasWindowFocus()) field.showKeyboardOnceFocused()
        lifecycleScope.launch { showMissingKeyboard(field) }
    }
    slideUpDrawer()
}

private fun ExtendedEditText.showKeyboardOnceFocused() {
    val window = viewTreeObserver
    window.addOnWindowFocusChangeListener(
        object : OnWindowFocusChangeListener {
            override fun onWindowFocusChanged(hasFocus: Boolean) {
                if (!hasFocus) return
                if (window.isAlive) window.removeOnWindowFocusChangeListener(this)
                post { if (hasFocus()) showKeyboard() }
            }
        },
    )
}

/** Some phones ignore the first request, because it comes while the search still moves. */
private suspend fun HomeActivity.showMissingKeyboard(field: ExtendedEditText) {
    delay(KEYBOARD_TIME)
    val insets = ViewCompat.getRootWindowInsets(field) ?: return
    if (!insets.isVisible(WindowInsetsCompat.Type.ime()) && field.hasFocus() && isInState(LauncherState.ALL_APPS)) field.showKeyboard()
}

fun HomeActivity.openSettings() = startActivity(
    Intent(Intent.ACTION_APPLICATION_PREFERENCES)
        .setPackage(packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
)

/** The app that was open before the home screen. */
suspend fun HomeActivity.openPreviousApp() {
    val apps = appsView.appsStore.apps.toList()
    val app = withContext(Dispatchers.IO) { RecentApps.find(this@openPreviousApp, apps, 1) }.firstOrNull()
    if (app == null) {
        Toast.makeText(this, R.string.action_previous_app_none, Toast.LENGTH_SHORT).show()
    } else {
        startActivitySafely(null, app.intent, app)
    }
}

/** The assistant that is chosen in the settings of the phone. */
fun HomeActivity.openAssistant() {
    val chosen = Settings.Secure.getString(contentResolver, "assistant")?.let(ComponentName::unflattenFromString)
    val candidates = sequence {
        if (chosen == null) {
            yield(Intent(Intent.ACTION_ASSIST))
        } else {
            yield(Intent(Intent.ACTION_ASSIST).setComponent(chosen))
            // Most assistants are a service, which Android starts
            if (isService(chosen)) yield(Intent(Intent.ACTION_VOICE_COMMAND))
            packageManager.getLaunchIntentForPackage(chosen.packageName)?.let { yield(it) }
        }
        yield(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
    }
    candidates.any { intent ->
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}

private fun HomeActivity.isService(component: ComponentName) = try {
    packageManager.getServiceInfo(component, 0)
    true
} catch (_: PackageManager.NameNotFoundException) {
    false
}

private const val KEYBOARD_TIME = 350L

/** Goes on when the app drawer is open. */
suspend fun Launcher.slideUpDrawer() = suspendCancellableCoroutine { waiting ->
    stateManager.goToState(LauncherState.ALL_APPS, true, forEndCallback(Runnable { if (waiting.isActive) waiting.resume(Unit) }))
}
