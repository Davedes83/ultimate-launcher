package app.ultimatelauncher.gestures

import android.graphics.PointF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.LauncherState
import com.android.launcher3.util.DisplayController
import com.android.launcher3.util.NavigationMode
import com.android.launcher3.util.TouchController
import kotlin.math.abs

/**
 * A swipe up from the very bottom of the home screen, which has its own action.
 *
 * With gesture navigation Android takes such a swipe over: it cancels the touch in this window, and sends a
 * home press once the finger is lifted. This only remembers the touch then, so that the launcher knows that the
 * home press comes from the home screen. With navigation buttons Android doesn't care, and the swipe starts
 * right above the buttons.
 *
 * While the navigation bar is hidden, Android only takes over some of the swipes with gesture navigation. The launcher
 * does the others itself.
 */
class BottomEdgeSwipe(private val launcher: HomeActivity) : TouchController {

    private val settings = UltimateSettings.get(launcher)
    private val slop = ViewConfiguration.get(launcher).scaledTouchSlop
    private val density = launcher.resources.displayMetrics.density

    private var isFromEdge = false
    private var takenOverAt = NEVER

    private var downX = 0f
    private var downY = 0f
    private var canStart = false
    private var isDone = false

    /** For a swipe while the navigation bar is hidden. Google's code doesn't give touches at the edge to a controller then. */
    private var isWaiting = false

    /** Whether nobody else may get the rest of the touch. Lifting the finger would close the search again. */
    var isOwnTouch = false
        private set
    private val isBarHidden get() = !settings.showNavigationBar.value
    private val windowDown = PointF()
    private val action = Runnable { launcher.gestures.run(settings.bottomEdgeAction) }

    /** Whether Android took over a swipe from the edge a moment ago. */
    val isRecent get() = takenOverAt != NEVER && SystemClock.uptimeMillis() - takenOverAt < MAX_AGE_MS

    val hasAction get() = settings.bottomEdgeAction.value != SimpleAction.NOTHING

    /** Gets all touches in the window. */
    fun onWindowTouch(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // Behind an app that doesn't cover everything, the home screen gets the swipe that closes the app
                isFromEdge = launcher.isResumed && isAtEdge(ev)
                takenOverAt = NEVER
                windowDown.set(ev.x, ev.y)
                isWaiting = isFromEdge && isBarHidden && canSwipe()
                isOwnTouch = false
            }

            MotionEvent.ACTION_MOVE -> if (isWaiting) followHiddenBar(ev)

            MotionEvent.ACTION_UP -> {
                isFromEdge = false
                isWaiting = false
            }

            MotionEvent.ACTION_CANCEL -> {
                if (isFromEdge) takenOverAt = SystemClock.uptimeMillis()
                isFromEdge = false
                isWaiting = false
                launcher.rootView.removeCallbacks(action)
            }
        }
    }

    private fun followHiddenBar(ev: MotionEvent) {
        val up = windowDown.y - ev.y
        val sideways = abs(ev.x - windowDown.x)
        if (ev.pointerCount > 1 || sideways >= slop && sideways > up) {
            isWaiting = false
        } else if (up >= DISTANCE_DP * density) {
            isWaiting = false
            isOwnTouch = true
            // Android could still take it over, and then the home press comes
            launcher.rootView.postDelayed(action, TAKEOVER_MS)
        }
    }

    /** Forgets the swipe, because it was used or led away from the home screen. */
    fun reset() {
        isFromEdge = false
        takenOverAt = NEVER
    }

    private fun isAtEdge(ev: MotionEvent): Boolean {
        val root = launcher.window?.decorView ?: return false
        val insets = ViewCompat.getRootWindowInsets(root) ?: return false
        val height = if (isGestureNavigation()) {
            // It can be 0 while the navigation bar is hidden
            insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.mandatorySystemGestures()).bottom.toFloat().coerceAtLeast(EDGE_DP * density)
        } else {
            insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom + ABOVE_BUTTONS_DP * density
        }
        return height > 0 && ev.y >= root.height - height
    }

    private fun isGestureNavigation() = DisplayController.getNavigationMode(launcher) == NavigationMode.NO_BUTTON

    override fun onControllerInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            downX = ev.x
            downY = ev.y
            isDone = false
            canStart = isFromEdge && !isGestureNavigation() && !isBarHidden && canSwipe()
        }
        // More fingers are another gesture, and after a long press the finger moves something
        if (ev.pointerCount > 1 || launcher.dragController.isDragging) canStart = false
        if (!canStart) return false
        val up = downY - ev.y
        val sideways = abs(ev.x - downX)
        if (sideways >= slop && sideways > up) canStart = false
        return canStart && up >= slop
    }

    private fun canSwipe(): Boolean {
        return hasAction &&
            launcher.isInState(LauncherState.NORMAL) &&
            AbstractFloatingView.getTopOpenView(launcher) == null &&
            // The app drawer follows the finger if both swipes open it
            settings.bottomEdgeAction.value != settings.swipeUpAction.value
    }

    override fun onControllerTouchEvent(ev: MotionEvent): Boolean {
        if (!isDone && ev.actionMasked != MotionEvent.ACTION_CANCEL && downY - ev.y >= DISTANCE_DP * density) {
            isDone = true
            action.run()
        }
        return true
    }

    companion object {
        private const val NEVER = -1L

        /** The home press only comes after the finger is lifted, so this allows for a slow swipe. */
        private const val MAX_AGE_MS = 3000L

        /** How far above the navigation buttons the swipe can start. */
        private const val ABOVE_BUTTONS_DP = 24

        /** The least height of the edge. */
        private const val EDGE_DP = 24

        private const val DISTANCE_DP = 32
        private const val TAKEOVER_MS = 80L
    }
}
