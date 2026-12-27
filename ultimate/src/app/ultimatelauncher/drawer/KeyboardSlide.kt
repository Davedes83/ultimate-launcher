package app.ultimatelauncher.drawer

import android.graphics.Insets
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowInsets
import android.view.WindowInsetsAnimationControlListener
import android.view.WindowInsetsAnimationController
import androidx.annotation.RequiresApi
import androidx.core.view.WindowInsetsCompat
import app.ultimatelauncher.settings.UltimateSettings
import com.android.app.animation.Interpolators
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.LauncherState.ALL_APPS
import com.android.launcher3.LauncherState.NORMAL
import com.android.launcher3.Utilities
import com.android.launcher3.anim.AnimatedFloat
import com.android.launcher3.anim.AnimatorListeners.forEndCallback
import com.android.launcher3.anim.AnimatorListeners.forSuccessCallback
import com.android.launcher3.anim.PendingAnimation
import com.android.launcher3.statemanager.StateManager.StateHandler
import com.android.launcher3.states.StateAnimationConfig

/** Moves the keyboard together with the app drawer, as if it was a part of it. */
class KeyboardSlide(private val launcher: Launcher) : StateHandler<LauncherState> {
    private val settings = UltimateSettings.get(launcher)
    private val field get() = launcher.appsView.searchUiManager.editText

    /** Only for a text field above the apps, because the one in the bar at the bottom opens the search. */
    private fun isWanted(state: LauncherState) = settings.autoShowKeyboardInDrawer.value &&
        settings.drawerSearchPlace.value == DrawerSearchPlace.TOP &&
        launcher.isInState(NORMAL) &&
        state == ALL_APPS

    private fun isKeyboardVisible() = launcher.rootView.rootWindowInsets?.let { WindowInsetsCompat.toWindowInsetsCompat(it).isVisible(WindowInsetsCompat.Type.ime()) } ?: false

    override fun setState(state: LauncherState) {
        if (isWanted(state)) field?.showKeyboard()
    }

    override fun setStateWithAnimation(state: LauncherState, config: StateAnimationConfig, animation: PendingAnimation) {
        val isVisible = isKeyboardVisible()
        val isShowing = !isVisible && isWanted(state)
        val isHiding = isVisible && launcher.isInState(ALL_APPS) && state != ALL_APPS
        when {
            !isShowing && !isHiding -> return
            Utilities.ATLEAST_R -> slide(isShowing, config, animation)
            else -> animation.addListener(forSuccessCallback { if (isShowing) field?.showKeyboard() else field?.hideKeyboard() })
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun slide(isShowing: Boolean, config: StateAnimationConfig, animation: PendingAnimation) {
        if (isShowing) field?.requestFocus()
        val slide = Slide(launcher.allAppsController.shiftRange, isShowing)
        val cancel = CancellationSignal()
        // Under a finger, the keyboard waits until it's clear that the drawer will open
        val pace = when {
            !isShowing -> Interpolators.DECELERATE_1_7
            config.isUserControlled -> Interpolators.clampToProgress(Interpolators.EMPHASIZED_ACCELERATE, 0.35f, 1f)
            else -> Interpolators.LINEAR
        }
        launcher.appsView.windowInsetsController?.controlWindowInsetsAnimation(WindowInsets.Type.ime(), -1, if (isShowing) pace else Interpolators.LINEAR, cancel, slide)
        animation.setFloat(slide.progress, AnimatedFloat.VALUE, 1f, pace)
        animation.addListener(
            forEndCallback(
                Runnable {
                    slide.finish()
                    cancel.cancel()
                },
            ),
        )
    }

    /** Android hands the keyboard over for a while, and then it's always exactly as far up as [progress] says. */
    @RequiresApi(Build.VERSION_CODES.R)
    private class Slide(private val range: Float, private val isShowing: Boolean) : WindowInsetsAnimationControlListener {
        private var controller: WindowInsetsAnimationController? = null
        val progress = AnimatedFloat(::move)

        override fun onReady(controller: WindowInsetsAnimationController, types: Int) {
            this.controller = controller
        }

        override fun onFinished(controller: WindowInsetsAnimationController) {
            this.controller = null
        }

        override fun onCancelled(controller: WindowInsetsAnimationController?) {
            this.controller = null
        }

        private fun move() {
            val controller = controller ?: return
            val lowest = controller.hiddenStateInsets.bottom
            val highest = controller.shownStateInsets.bottom
            val moved = (progress.value * range).toInt()
            val now = (if (isShowing) lowest + moved else highest - moved).coerceAtMost(highest).coerceAtLeast(lowest)
            controller.setInsetsAndAlpha(Insets.of(0, 0, 0, now), 1f, progress.value)
        }

        fun finish() = controller?.finish(isShowing == progress.value >= 0.5f)
    }
}
