package app.ultimatelauncher.settings

import android.content.Context
import android.os.Handler
import android.os.Looper
import app.ultimatelauncher.home.HomeActivity
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.LauncherAppState
import com.android.launcher3.icons.LauncherIcons
import com.android.launcher3.util.Executors
import com.android.quickstep.RecentsModel
import com.android.quickstep.TouchInteractionService
import com.android.quickstep.util.TISBindHelper
import java.util.EnumSet

/** What has to be built again after a setting changed, because it doesn't look at the setting itself. */
enum class Reload {
    /** Draw all icons again. */
    ICONS,

    /** Measure everything again, and load the home screen. */
    GRID,
    TASKBAR,

    /** Start the home screen again. */
    LAUNCHER,
}

/** Does it once if several settings change at the same time. */
internal class Reloader(private val context: Context) {

    private val handler = Handler(Looper.getMainLooper())
    private val waiting = EnumSet.noneOf(Reload::class.java)

    private var taskbar: TouchInteractionService.TISBinder? = null
    private val taskbarBinder by lazy { TISBindHelper(context) { taskbar = it } }

    fun request(what: Array<out Reload>) {
        if (what.isEmpty()) return
        val isFirst = synchronized(waiting) { waiting.isEmpty().also { waiting.addAll(what) } }
        if (isFirst) handler.post(::reload)
    }

    private fun reload() {
        val what = synchronized(waiting) { EnumSet.copyOf(waiting).also { waiting.clear() } }
        val profile = InvariantDeviceProfile.INSTANCE.get(context)
        if (Reload.ICONS in what) reloadIcons(profile)
        if (Reload.GRID in what) profile.onPreferencesChanged(context)
        if (Reload.TASKBAR in what) taskbarBinder.runOnBindToTouchInteractionService { taskbar?.taskbarManager?.recreateTaskbars() }
        if (Reload.LAUNCHER in what) HomeActivity.current?.recreate()
    }

    private fun reloadIcons(profile: InvariantDeviceProfile) {
        RecentsModel.INSTANCE.get(context).onThemeChanged()
        val launcher = LauncherAppState.INSTANCE.get(context)
        Executors.MODEL_EXECUTOR.execute {
            LauncherIcons.clearPool(context)
            launcher.iconCache.clearMemoryCache()
            launcher.iconCache.updateIconParams(profile.fillResIconDpi, profile.iconBitmapSize)
            launcher.model.forceReload()
        }
    }
}
