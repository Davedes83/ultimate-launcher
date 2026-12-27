package app.ultimatelauncher.home

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import app.ultimatelauncher.settings.pages.openAppInfo
import app.ultimatelauncher.sheets.HomeSheet
import app.ultimatelauncher.sheets.SheetBody
import com.android.launcher3.BuildConfig
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.quickstep.RecentsActivity
import com.android.systemui.shared.system.QuickStepContract

/**
 * Who shows the recent apps. Normally that's the launcher that came with the phone, and Android doesn't allow another one
 * to do it. But on a phone with a changed system it can be this one.
 */
object RecentsProvider {
    /** The most important one of the permissions that it needs. They aren't in the manifest, because a normal phone refuses them. */
    private const val MANAGE_TASKS = "android.permission.MANAGE_ACTIVITY_TASKS"

    /** Whether the system names this launcher for it. */
    private var isNamed = false

    /** Whether this launcher shows the recent apps. */
    @JvmStatic
    var isActive = false
        private set

    /** The home screen starts again with each new theme, for example, and once is enough. */
    private var hasWarned = false

    fun check(context: Context) {
        isNamed = readName(context) == ComponentName(context, RecentsActivity::class.java)
        // It uses parts of Android that change with each version, and that are only there for apps of the system
        isActive = isNamed && Build.VERSION.SDK_INT in BuildConfig.QUICKSTEP_MIN_SDK..BuildConfig.QUICKSTEP_MAX_SDK &&
            context.checkSelfPermission(MANAGE_TASKS) == PackageManager.PERMISSION_GRANTED
        QuickStepContract.sRecentsDisabled = !isActive
    }

    @SuppressLint("DiscouragedApi")
    private fun readName(context: Context): ComponentName? {
        val name = context.resources.getIdentifier("config_recentsComponentName", "string", "android")
        if (name == 0) return null
        return ComponentName.unflattenFromString(context.getString(name)).also { Log.i("RecentsProvider", "Recent apps: $it") }
    }

    /** Tells the user if there are no recent apps because of the version of Android. */
    fun warnIfTooOld(launcher: Launcher) {
        if (!isNamed || isActive || hasWarned) return
        hasWarned = true
        HomeSheet.show(launcher) {
            SheetBody(
                title = stringResource(R.string.quickstep_incompatible),
                text = stringResource(R.string.quickstep_incompatible_description, stringResource(R.string.derived_app_name), Build.VERSION.RELEASE),
                buttons = {
                    OutlinedButton({
                        openAppInfo(launcher)
                        close()
                    }) { Text(stringResource(R.string.app_info_drop_target_label)) }
                    Button(::close) { Text(stringResource(android.R.string.ok)) }
                },
            )
        }
    }
}
