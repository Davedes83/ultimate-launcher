package app.ultimatelauncher.gestures

import android.view.MotionEvent
import android.view.ViewConfiguration
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.LauncherState
import com.android.launcher3.Utilities
import com.android.launcher3.util.TouchController
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Swipes up and down with one or two fingers on the home screen, and pinches.
 *
 * It takes over a touch once the fingers clearly do something that has an action. The action starts after a longer
 * way, so that a second finger can still join. The app drawer and the notifications follow the finger, so swipes with
 * one finger that open them are left to the launcher.
 */
class HomeSwipes(private val launcher: HomeActivity) : TouchController {

    private enum class Move { UP, DOWN, UP_WITH_TWO, DOWN_WITH_TWO, PINCH_IN, PINCH_OUT }

    private val settings = UltimateSettings.get(launcher)
    private val slop = ViewConfiguration.get(launcher).scaledTouchSlop
    private val density = launcher.resources.displayMetrics.density

    private var isPossible = false
    private var isOnSwipedIcon = false
    private var isOnPagedDock = false
    private var isDone = false

    private var fingers = 0
    private var startX = 0f
    private var startY = 0f
    private var startSpan = 0f

    override fun onControllerInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) start(ev)
        // After a long press the finger moves something, or chooses from a menu
        if (launcher.dragController.isDragging) isPossible = false
        if (!isPossible) return false
        followFingers(ev)
        return ev.actionMasked == MotionEvent.ACTION_MOVE && findMove(ev, slop.toFloat()) != null
    }

    override fun onControllerTouchEvent(ev: MotionEvent): Boolean {
        if (!isPossible || isDone) return true
        followFingers(ev)
        if (ev.actionMasked != MotionEvent.ACTION_MOVE) return true
        val move = findMove(ev, DISTANCE_DP * density * settings.swipeSensitivity.value.distance) ?: return true
        isDone = true
        val setting = getSetting(move)
        if (move == Move.DOWN || move == Move.DOWN_WITH_TWO) launcher.gestures.runDown(setting.value) else launcher.gestures.run(setting)
        return true
    }

    private fun start(ev: MotionEvent) {
        fingers = 0
        isDone = false
        isPossible = ev.edgeFlags and Utilities.EDGE_NAV_BAR == 0 &&
            launcher.isInState(LauncherState.NORMAL) &&
            AbstractFloatingView.getTopOpenView(launcher) == null
        if (!isPossible) return
        isOnSwipedIcon = isOnSwipedIcon(ev)
        isOnPagedDock = launcher.hotseat?.let { it.pagedView.isPagingEnabled() && launcher.dragLayer.isEventOverView(it, ev) } == true
    }

    /** The icon has its own actions for swipes. */
    private fun isOnSwipedIcon(ev: MotionEvent): Boolean {
        val point = floatArrayOf(ev.x, ev.y)
        launcher.dragLayer.mapCoordInSelfToDescendant(launcher.workspace, point)
        return launcher.workspace.isTouchOnIconWithSwipeGesture(point[0], point[1], true) ||
            launcher.hotseat?.isTouchOnIconWithSwipeGesture(ev.x, ev.y, true) == true
    }

    /** The fingers never land at the same moment, so the second one starts the measuring again. */
    private fun followFingers(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> if (fingers < 2) {
                fingers = ev.pointerCount.coerceAtMost(2)
                startX = ev.middleX
                startY = ev.middleY
                startSpan = ev.span
            }

            // The other fingers would seem to jump
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> isPossible = false
        }
    }

    /** What the fingers did for at least this [distance], if that has an action. */
    private fun findMove(ev: MotionEvent, distance: Float): Move? {
        val sideways = abs(ev.middleX - startX)
        val down = ev.middleY - startY
        val spread = ev.span - startSpan
        val move = when {
            // In a swipe, the distance between the fingers stays about the same
            abs(spread) >= distance && abs(spread) >= abs(down) -> if (spread < 0) Move.PINCH_IN else Move.PINCH_OUT

            abs(down) >= distance && abs(down) > sideways * minSteepness -> when {
                fingers == 2 -> if (down < 0) Move.UP_WITH_TWO else Move.DOWN_WITH_TWO
                else -> if (down < 0) Move.UP else Move.DOWN
            }

            else -> {
                // This one switches pages
                if (fingers == 1 && sideways >= slop) isPossible = false
                return null
            }
        }
        return move.takeIf(::hasAction)
    }

    /** Thumbs rarely swipe straight, so a dock with pages gets every swipe that isn't clearly up or down. */
    private val minSteepness get() = if (fingers == 1 && isOnPagedDock) 2f else 1f

    private fun hasAction(move: Move): Boolean {
        val action = getSetting(move).value
        return when (move) {
            Move.UP -> !isOnSwipedIcon && (action != SimpleAction.APP_DRAWER || settings.deckLayout.value)
            Move.DOWN -> !isOnSwipedIcon && action != SimpleAction.NOTIFICATIONS
            Move.UP_WITH_TWO, Move.DOWN_WITH_TWO -> !isOnSwipedIcon && action != SimpleAction.NOTHING
            Move.PINCH_IN, Move.PINCH_OUT -> action != SimpleAction.NOTHING
        }
    }

    private fun getSetting(move: Move): Setting<Action> = when (move) {
        Move.UP -> settings.swipeUpAction
        Move.DOWN -> settings.swipeDownAction
        Move.UP_WITH_TWO -> settings.twoFingerSwipeUpAction
        Move.DOWN_WITH_TWO -> settings.twoFingerSwipeDownAction
        Move.PINCH_IN -> settings.pinchInAction
        Move.PINCH_OUT -> settings.pinchOutAction
    }

    private val MotionEvent.middleX get() = if (pointerCount > 1) (getX(0) + getX(1)) / 2 else x
    private val MotionEvent.middleY get() = if (pointerCount > 1) (getY(0) + getY(1)) / 2 else y
    private val MotionEvent.span get() = if (pointerCount > 1) hypot(getX(0) - getX(1), getY(0) - getY(1)) else 0f

    private companion object {
        const val DISTANCE_DP = 48
    }
}
