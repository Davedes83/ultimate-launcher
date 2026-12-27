package app.ultimatelauncher.gestures

import android.animation.ValueAnimator
import android.view.MotionEvent
import android.widget.Toast
import app.ultimatelauncher.HomeScreenFade
import app.ultimatelauncher.home.HomeActivity
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.statemanager.StateManager

/** Fades out everything on the home screen, so that only the wallpaper is left. The next touch brings it back. */
class WallpaperView(private val launcher: HomeActivity) : StateManager.StateListener<LauncherState> {

    private val fade by lazy { HomeScreenFade(launcher) }
    private var isShown = false
    private var isTakingTouch = false
    private var animator: ValueAnimator? = null

    fun show() {
        if (!Utilities.ATLEAST_Q) {
            Toast.makeText(launcher, R.string.action_not_supported, Toast.LENGTH_SHORT).show()
            return
        }
        if (isShown || !launcher.isInState(LauncherState.NORMAL)) return
        isShown = true
        launcher.stateManager.addStateListener(this)
        fadeTo(0f)
    }

    /** Returns whether only the wallpaper was there until now. */
    fun hide(isAnimated: Boolean = true): Boolean {
        if (!isShown) return false
        isShown = false
        launcher.stateManager.removeStateListener(this)
        fadeTo(1f)
        if (!isAnimated) animator?.end()
        return true
    }

    /** The touch that brings everything back does nothing else. */
    fun onTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) isTakingTouch = hide()
        return isTakingTouch
    }

    private fun fadeTo(alpha: Float) {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(fade.alpha, alpha).apply {
            duration = DURATION
            addUpdateListener { fade.alpha = it.animatedValue as Float }
            start()
        }
    }

    override fun onStateTransitionStart(toState: LauncherState) {
        if (toState != LauncherState.NORMAL) hide()
    }

    private companion object {
        const val DURATION = 300L
    }
}
