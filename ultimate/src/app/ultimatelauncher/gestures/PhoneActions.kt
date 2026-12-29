package app.ultimatelauncher.gestures

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.annotation.StringRes
import app.ultimatelauncher.Edition
import app.ultimatelauncher.home.HomeActivity
import com.android.launcher3.R
import com.android.launcher3.Utilities
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Things that Android only lets an accessibility service do. */
object AccessibilityActions {
    val isAllowed get() = PhoneService.running != null

    /** Asks for the access first if it's missing. [purpose] completes the sentence "To …, turn on …". */
    fun run(launcher: HomeActivity, action: Int, @StringRes purpose: Int) {
        PhoneService.running?.let { service ->
            service.performGlobalAction(action)
            return
        }
        // A backup from the other version can still have such an action
        if (Edition.isPlay) return Toast.makeText(launcher, R.string.action_not_supported, Toast.LENGTH_SHORT).show()
        PermissionSheet.show(
            launcher,
            title = launcher.getString(R.string.d2ts_recents_a11y_hint_title),
            texts = listOf(
                launcher.getString(R.string.generic_a11y_hint, launcher.getString(purpose)),
                launcher.getString(R.string.generic_a11y_disclaimer),
            ),
            settings = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
        )
    }
}

/** What slides down from the status bar. */
enum class StatusBarPanel(private val method: String, private val action: Int, @param:StringRes private val purpose: Int) {
    NOTIFICATIONS("expandNotificationsPanel", AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, R.string.notifications_fallback_a11y_hint),
    QUICK_SETTINGS("expandSettingsPanel", AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, R.string.quick_settings_a11y_hint),
    ;

    /** Android has a way for launchers that needs no access, but it isn't official. */
    @SuppressLint("WrongConstant")
    fun open(launcher: HomeActivity) = try {
        val statusBar = launcher.getSystemService("statusbar")
        statusBar.javaClass.getMethod(method).invoke(statusBar)
        Unit
    } catch (e: Exception) {
        Log.w("StatusBarPanel", "$method doesn't work", e)
        AccessibilityActions.run(launcher, action, purpose)
    }

    companion object {
        private const val ANDROID_UI = "com.android.systemui"
        private var isVibrating: Boolean? = null

        /** Whether the phone vibrates by itself when one opens. */
        @JvmStatic
        @SuppressLint("DiscouragedApi")
        fun isVibrating(context: Context): Boolean = isVibrating ?: try {
            val resources = context.packageManager.getResourcesForApplication(ANDROID_UI)
            val id = resources.getIdentifier("config_vibrateOnIconAnimation", "bool", ANDROID_UI)
            id != 0 && resources.getBoolean(id)
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }.also { isVibrating = it }
    }
}

suspend fun HomeActivity.takeScreenshot() {
    if (!Utilities.ATLEAST_P) {
        Toast.makeText(this, R.string.action_not_supported, Toast.LENGTH_SHORT).show()
        return
    }
    // The home screen may still move back to its place
    delay(250)
    AccessibilityActions.run(this, AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT, R.string.action_screenshot_hint)
}

/** Wi-Fi and mobile data. */
fun HomeActivity.openInternetPanel() = startActivity(Intent(if (Utilities.ATLEAST_Q) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_WIRELESS_SETTINGS))

object Flashlight {
    /** Turns it on or off, whoever turned it on. */
    suspend fun toggle(context: Context) {
        val cameras = context.getSystemService(CameraManager::class.java)
        try {
            val camera = findCamera(context, cameras)
            if (camera == null) {
                Toast.makeText(context, R.string.action_not_supported, Toast.LENGTH_SHORT).show()
                return
            }
            val isOn = withTimeoutOrNull(500) { cameras.isTorchOn(camera) } ?: false
            cameras.setTorchMode(camera, !isOn)
        } catch (_: CameraAccessException) {
            // Another app uses the camera right now
            Toast.makeText(context, R.string.action_flashlight_busy, Toast.LENGTH_SHORT).show()
        }
    }

    private fun findCamera(context: Context, cameras: CameraManager): String? {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) return null
        return cameras.cameraIdList.firstOrNull { cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
    }

    /** Android tells the state of the flashlight right after registering for it. */
    private suspend fun CameraManager.isTorchOn(camera: String) = suspendCancellableCoroutine { result ->
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId != camera || !result.isActive) return
                unregisterTorchCallback(this)
                result.resume(enabled)
            }
        }
        registerTorchCallback(callback, Handler(Looper.getMainLooper()))
        result.invokeOnCancellation { unregisterTorchCallback(callback) }
    }
}
