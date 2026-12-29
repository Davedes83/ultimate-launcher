package app.ultimatelauncher.gestures

import android.accessibilityservice.AccessibilityService
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import app.ultimatelauncher.Edition
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.Utilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How the launcher turns the screen off. */
enum class SleepMode(@param:StringRes val label: Int) {
    AUTO(R.string.sleep_mode_auto),
    ROOT(R.string.sleep_mode_root),
    ACCESSIBILITY(R.string.sleep_mode_accessibility),
    DEVICE_ADMIN(R.string.sleep_mode_device_admin),
}

object Sleep {
    private val canUseAccessibility = Utilities.ATLEAST_P && !Edition.isPlay

    val modes = SleepMode.entries.filter { it != SleepMode.ACCESSIBILITY || !Edition.isPlay }

    suspend fun start(launcher: HomeActivity) {
        when (UltimateSettings.get(launcher).sleepMode.value) {
            SleepMode.ACCESSIBILITY -> if (canUseAccessibility) withAccessibility(launcher) else withAdmin(launcher)
            SleepMode.DEVICE_ADMIN -> withAdmin(launcher)
            SleepMode.ROOT -> if (hasRoot()) withRoot() else withAnything(launcher)
            SleepMode.AUTO -> withAnything(launcher)
        }
    }

    /** Takes what the user has already allowed, and otherwise asks for the best way. */
    private suspend fun withAnything(launcher: HomeActivity) = when {
        canUseAccessibility && AccessibilityActions.isAllowed -> withAccessibility(launcher)
        isAdmin(launcher) -> withAdmin(launcher)
        hasRoot() -> withRoot()
        canUseAccessibility -> withAccessibility(launcher)
        else -> withAdmin(launcher)
    }

    private fun withAccessibility(launcher: HomeActivity) = AccessibilityActions.run(launcher, AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN, R.string.sleep_a11y_hint)

    /** The first time, this can take a while. */
    private suspend fun hasRoot() = withContext(Dispatchers.IO) { Root.isAvailable() }

    private suspend fun withRoot() = withContext(Dispatchers.IO) {
        Root.run("input keyevent 26")
        Unit
    }

    private fun isAdmin(context: Context) = context.getSystemService(DevicePolicyManager::class.java).isAdminActive(getAdmin(context))

    private fun getAdmin(context: Context) = ComponentName(context, SleepAdmin::class.java)

    private fun withAdmin(launcher: HomeActivity) {
        if (isAdmin(launcher)) {
            launcher.getSystemService(DevicePolicyManager::class.java).lockNow()
            return
        }
        PermissionSheet.show(
            launcher,
            title = launcher.getString(R.string.dt2s_admin_hint_title),
            texts = listOf(launcher.getString(R.string.dt2s_admin_hint)),
            settings = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, getAdmin(launcher))
                .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, launcher.getString(R.string.dt2s_admin_hint)),
        )
    }
}

/** Android knows from it that the user lets the launcher lock the phone. */
class SleepAdmin : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence = context.getString(R.string.dt2s_admin_warning)
}
