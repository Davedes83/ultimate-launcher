package app.ultimatelauncher

import androidx.core.view.WindowInsetsCompat.Type
import androidx.core.view.WindowInsetsControllerCompat
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.statemanager.StateManager
import com.android.launcher3.uioverrides.states.OverviewState

/**
 * Hides the status bar or the navigation bar on the home screen, for users who don't want them there. For all others
 * this isn't even created, because Android shows the bars unless an app asks it not to. The launcher starts again when
 * a setting changes.
 */
class HiddenBars private constructor(private val launcher: Launcher, private val types: Int) : StateManager.StateListener<LauncherState> {
    private val bars = WindowInsetsControllerCompat(launcher.window!!, launcher.rootView)

    private fun start() {
        launcher.stateManager.addStateListener(this)
        // A swipe from the edge shows it for a moment, or there would be no way to use the buttons
        if (types and Type.navigationBars() != 0) bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(types)
    }

    override fun onStateTransitionStart(toState: LauncherState) {
        // The recent apps have them
        if (toState is OverviewState) bars.show(types)
    }

    override fun onStateTransitionComplete(finalState: LauncherState) {
        if (finalState !is OverviewState) bars.hide(types)
    }

    companion object {
        fun startIfNeeded(launcher: Launcher) {
            val settings = UltimateSettings.get(launcher)
            var types = 0
            if (!settings.showStatusBar.value) types = types or Type.statusBars()
            if (!settings.showNavigationBar.value) types = types or Type.navigationBars()
            if (types != 0) HiddenBars(launcher, types).start()
        }
    }
}
