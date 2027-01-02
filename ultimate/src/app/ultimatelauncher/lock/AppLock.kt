package app.ultimatelauncher.lock

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager.NameNotFoundException
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.Process
import android.os.UserHandle
import android.util.Log
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.ResultActivity
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.util.ComponentKey
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/**
 * Asks for the fingerprint, face or PIN before some apps open from the launcher.
 *
 * Android has no way for a launcher to lock an app itself, so notifications and the overview of
 * recent apps still open it. The settings say so.
 */
object AppLock {
    private const val TAG = "AppLock"

    private data class App(val packageName: String, val user: UserHandle)

    /** What was unlocked since the screen was turned on. */
    private val unlocked = mutableSetOf<App>()
    private var isWatchingScreen = false

    /** The app that opens right after it was unlocked. */
    private var openingNow: App? = null

    /** Without a PIN, pattern or password there is nothing to ask for. */
    @JvmStatic
    fun isPossible(context: Context) = context.getSystemService(KeyguardManager::class.java).isDeviceSecure

    /**
     * Call this before an app opens from an icon, a shortcut or the search.
     *
     * @return true if it is locked. Then [open] runs once the user has unlocked it.
     */
    @JvmStatic
    fun ask(activity: Activity, intent: Intent?, item: ItemInfo?, open: Runnable): Boolean {
        val packageName = intent?.component?.packageName ?: intent?.`package` ?: item?.targetPackage ?: return false
        val app = App(packageName, item?.user ?: Process.myUserHandle())
        if (!needsToAsk(activity, app)) return false
        unlock(activity, app) { open.run() }
        return true
    }

    /** Runs [open] now, or after the user has unlocked the app. */
    fun runUnlocked(activity: Activity, packageName: String, user: UserHandle, open: () -> Unit) {
        val app = App(packageName, user)
        if (needsToAsk(activity, app)) unlock(activity, app, open) else open()
    }

    /** Whether the user has to unlock the app now. */
    fun isLocked(context: Context, packageName: String, user: UserHandle) = needsToAsk(context, App(packageName, user))

    /** Whether the user has chosen to lock the app, also if it's unlocked now. */
    fun isProtected(context: Context, intent: Intent?, item: ItemInfo?): Boolean {
        val packageName = intent?.component?.packageName ?: intent?.`package` ?: item?.targetPackage ?: return false
        return isChosen(context, App(packageName, item?.user ?: Process.myUserHandle()))
    }

    private fun needsToAsk(context: Context, app: App) = app != openingNow && app !in unlocked && isChosen(context, app)

    private fun isChosen(context: Context, app: App): Boolean {
        val prefs = UltimateSettings.get(context)
        val isLocked = prefs.lockedApps.value.contains(app) ||
            prefs.lockHiddenApps.value && prefs.hiddenApps.value.contains(app)
        return isLocked && isPossible(context)
    }

    private fun Set<String>.contains(app: App) = any { text ->
        // A component key starts with the name of the package
        text.startsWith(app.packageName) && ComponentKey.fromString(text)?.let {
            it.componentName.packageName == app.packageName && it.user == app.user
        } == true
    }

    private fun unlock(activity: Activity, app: App, open: () -> Unit) {
        val name = try {
            val packages = activity.packageManager
            packages.getApplicationLabel(packages.getApplicationInfo(app.packageName, 0)).toString()
        } catch (_: NameNotFoundException) {
            app.packageName
        }
        authenticate(activity, activity.getString(R.string.app_lock_open, name)) {
            if (!UltimateSettings.get(activity).lockAppsEveryTime.value) {
                unlocked += app
                forgetWhenScreenTurnsOff(activity.applicationContext)
            }
            openingNow = app
            open()
            openingNow = null
        }
    }

    private fun forgetWhenScreenTurnsOff(context: Context) {
        if (isWatchingScreen) return
        isWatchingScreen = true
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                unlocked.clear()
                isWatchingScreen = false
                context.unregisterReceiver(this)
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    /** Runs [onSuccess] after the user has shown who they are, or never. */
    fun authenticate(activity: Activity, title: String, onSuccess: () -> Unit) {
        if (!isPossible(activity)) {
            onSuccess()
            return
        }
        if (!Utilities.ATLEAST_Q) {
            authenticateWithPin(activity, title, onSuccess)
            return
        }
        val prompt = BiometricPrompt.Builder(activity).setTitle(title).setConfirmationRequired(false).apply {
            if (Utilities.ATLEAST_R) {
                setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
            } else {
                @Suppress("DEPRECATION")
                setDeviceCredentialAllowed(true)
            }
        }.build()
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onSuccess()

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                Log.d(TAG, "Not unlocked: $errString")
            }
        }
        prompt.authenticate(CancellationSignal(), activity.mainExecutor, callback)
    }

    private fun authenticateWithPin(activity: Activity, title: String, onSuccess: () -> Unit) {
        @Suppress("DEPRECATION")
        val intent = activity.getSystemService(KeyguardManager::class.java).createConfirmDeviceCredentialIntent(title, null) ?: return
        MainScope().launch {
            if (ResultActivity.open(activity, intent).resultCode == Activity.RESULT_OK) onSuccess()
        }
    }
}
