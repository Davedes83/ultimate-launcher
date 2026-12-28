package app.ultimatelauncher

import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.statemanager.StateManager
import com.android.launcher3.uioverrides.states.OverviewState

/**
 * Hides the status bar on the home screen, for users who don't want it there. For all others this isn't even created,
 * because Android shows the bar unless an app asks it not to. The launcher starts again when the setting changes.
 */
class HiddenStatusBar(private val launcher: Launcher) : StateManager.StateListener<LauncherState> {
    private val bars = WindowInsetsControllerCompat(launcher.window!!, launcher.rootView)

    fun start() {
        launcher.stateManager.addStateListener(this)
        bars.hide(WindowInsetsCompat.Type.statusBars())
    }

    override fun onStateTransitionStart(toState: LauncherState) {
        // The recent apps have it
        if (toState is OverviewState) bars.show(WindowInsetsCompat.Type.statusBars())
    }

    override fun onStateTransitionComplete(finalState: LauncherState) {
        if (finalState !is OverviewState) bars.hide(WindowInsetsCompat.Type.statusBars())
    }
}
