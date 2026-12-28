package app.ultimatelauncher.gestures

import android.view.MotionEvent
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Finds out what three or more fingers do. It gets every event from the moment on that the third
 * finger touches the screen, until all fingers are gone.
 */
class MultiFingerDetector(private val density: Float) {

    /** How much further than usual the fingers have to move. */
    var distanceFactor = 1f

    private var fingers = 0
    private var startTime = 0L
    private var startX = 0f
    private var startY = 0f
    private var startSpan = 0f
    private var isMoving = false
    private var isDone = false

    fun start(ev: MotionEvent) {
        startTime = ev.downTime
        isMoving = false
        isDone = false
        fingers = 0
        addFinger(ev)
    }

    /** Calls [onFound] with the number of fingers and what they did, at most once per touch. */
    inline fun onTouchEvent(ev: MotionEvent, onFound: (Int, MultiFingerMove) -> Unit) {
        val move = findMove(ev) ?: return
        onFound(fingerCount, move)
    }

    val fingerCount get() = fingers.coerceAtMost(MultiFingerGestures.FINGERS.last)

    fun findMove(ev: MotionEvent): MultiFingerMove? {
        if (isDone) return null
        when (ev.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> if (ev.pointerCount > fingers) addFinger(ev)

            MotionEvent.ACTION_MOVE -> if (ev.pointerCount == fingers) return findMovement(ev)

            // The first finger that leaves ends the gesture, since the others move from now on
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> {
                isDone = true
                if (!isMoving && ev.eventTime - startTime < TAP_TIME) return MultiFingerMove.TAP
            }

            MotionEvent.ACTION_CANCEL -> isDone = true
        }
        return null
    }

    /** The fingers never land at the same moment, so each one starts the measuring again. */
    private fun addFinger(ev: MotionEvent) {
        fingers = ev.pointerCount
        startX = ev.centerX()
        startY = ev.centerY()
        startSpan = ev.span(startX, startY)
    }

    private fun findMovement(ev: MotionEvent): MultiFingerMove? {
        val x = ev.centerX()
        val y = ev.centerY()
        val moveX = x - startX
        val moveY = y - startY
        val spread = ev.span(x, y) - startSpan
        val moved = hypot(moveX, moveY)
        if (moved > TAP_SLOP * density || abs(spread) > TAP_SLOP * density) isMoving = true

        // In a pinch the middle of the hand moves a bit too, and in a swipe the fingers spread a bit
        if (abs(spread) > PINCH_DISTANCE * density * distanceFactor && abs(spread) > moved * 0.8f) {
            isDone = true
            return if (spread < 0) MultiFingerMove.PINCH_IN else MultiFingerMove.PINCH_OUT
        }
        if (moved > SWIPE_DISTANCE * density * distanceFactor && moved > abs(spread) * 1.25f) {
            isDone = true
            return when {
                abs(moveY) >= abs(moveX) -> if (moveY < 0) MultiFingerMove.SWIPE_UP else MultiFingerMove.SWIPE_DOWN
                else -> if (moveX < 0) MultiFingerMove.SWIPE_LEFT else MultiFingerMove.SWIPE_RIGHT
            }
        }
        return null
    }

    private fun MotionEvent.centerX(): Float {
        var sum = 0f
        for (i in 0 until pointerCount) sum += getX(i)
        return sum / pointerCount
    }

    private fun MotionEvent.centerY(): Float {
        var sum = 0f
        for (i in 0 until pointerCount) sum += getY(i)
        return sum / pointerCount
    }

    /** How far the fingers are from their middle on average. */
    private fun MotionEvent.span(centerX: Float, centerY: Float): Float {
        var sum = 0f
        for (i in 0 until pointerCount) sum += hypot(getX(i) - centerX, getY(i) - centerY)
        return sum / pointerCount
    }

    private companion object {
        const val TAP_TIME = 350L
        const val TAP_SLOP = 14f
        const val SWIPE_DISTANCE = 64f
        const val PINCH_DISTANCE = 32f
    }
}
