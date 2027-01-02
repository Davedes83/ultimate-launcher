package app.ultimatelauncher.gestures

import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.LauncherState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn

/**
 * Takes touches with three or more fingers on the home screen, before anything on it gets them.
 * Costs nothing while it's turned off, or while there are fewer fingers.
 */
class MultiFingerTouch(private val launcher: HomeActivity) {

    private val detector = MultiFingerDetector(launcher.resources.displayMetrics.density)
    private val handler = Handler(Looper.getMainLooper())
    private var actions = emptyMap<String, Action>()
    private var hasVibration = true
    private var isActive = false
    private var waitingTap = 0

    private val tapTimeout = Runnable {
        val fingers = waitingTap
        waitingTap = 0
        run(fingers, MultiFingerMove.TAP)
    }

    init {
        val prefs = UltimateSettings.get(launcher)
        combine(
            prefs.multiFingerGestures.flow,
            prefs.multiFingerActions.flow,
            prefs.multiFingerSensitivity.flow,
            prefs.multiFingerVibration.flow,
        ) { isOn, chosen, sensitivity, vibration ->
            actions = if (isOn) chosen.filterValues { it != SimpleAction.NOTHING } else emptyMap()
            detector.distanceFactor = sensitivity.distance
            hasVibration = vibration
        }.launchIn(launcher.lifecycleScope)
    }

    /**
     * Returns whether the event belongs to one of these gestures. [cancelTouch] gets an event that
     * ends what the first two fingers started.
     */
    fun onTouchEvent(ev: MotionEvent, cancelTouch: (MotionEvent) -> Unit): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> isActive = false

            MotionEvent.ACTION_POINTER_DOWN -> if (!isActive && ev.pointerCount == MultiFingerGestures.FINGERS.first && canStart()) {
                isActive = true
                val cancel = MotionEvent.obtain(ev)
                cancel.action = MotionEvent.ACTION_CANCEL
                cancelTouch(cancel)
                cancel.recycle()
                detector.start(ev)
                return true
            }
        }
        if (!isActive) return false
        detector.onTouchEvent(ev, ::onFound)
        return true
    }

    private fun canStart() = actions.isNotEmpty() &&
        launcher.isInState(LauncherState.NORMAL) &&
        !launcher.dragController.isDragging &&
        AbstractFloatingView.getTopOpenView(launcher) == null

    private fun onFound(fingers: Int, move: MultiFingerMove) {
        val isSecondTap = move == MultiFingerMove.TAP && waitingTap == fingers
        handler.removeCallbacks(tapTimeout)
        waitingTap = 0
        when {
            isSecondTap -> run(fingers, MultiFingerMove.DOUBLE_TAP)

            // Only waits for a second tap if that does something
            move == MultiFingerMove.TAP && MultiFingerMove.DOUBLE_TAP.key(fingers) in actions -> {
                waitingTap = fingers
                handler.postDelayed(tapTimeout, ViewConfiguration.getDoubleTapTimeout().toLong())
            }

            else -> run(fingers, move)
        }
    }

    private fun run(fingers: Int, move: MultiFingerMove) {
        val action = actions[move.key(fingers)] ?: return
        if (hasVibration) launcher.dragLayer.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        if (move == MultiFingerMove.SWIPE_DOWN) launcher.gestures.runDown(action, vibrates = false) else launcher.gestures.run(action)
    }
}
