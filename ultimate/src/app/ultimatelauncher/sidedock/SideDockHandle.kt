package app.ultimatelauncher.sidedock

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import kotlin.math.abs
import kotlin.math.roundToInt

/** The strip at the edge of the screen. A swipe from there pulls the dynamic panel out, and so does a tap. */
@SuppressLint("ViewConstructor")
class SideDockHandle(context: Context, private val owner: Owner) : View(context) {

    interface Owner {
        /** Returns the dock, which is still outside of the screen, or null if it can't come out now. */
        fun prepare(): SideDockPanel?

        /** Shows the strip somewhere else while the user moves it. */
        fun moveHandle(edge: SideDockEdge, place: Float)

        /** Returns the part of the height of the screen where [y] is. */
        fun findPlace(y: Float): Float
    }

    private val s = UltimateSettings.get(context)
    private val density = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val vibration = MSDLPlayerWrapper.INSTANCE.get(context)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = density
    }

    /** The strip gets thicker while it's touched. */
    private var pressure = 0f
        set(value) {
            field = value
            invalidate()
        }

    private var pressing: ValueAnimator? = null

    var edge = s.sideDockEdge.value
        set(value) {
            field = value
            invalidate()
        }

    init {
        contentDescription = context.getString(R.string.side_dock_open)
        isClickable = true
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        // Otherwise Android goes back when the user swipes here
        if (Utilities.ATLEAST_Q) systemGestureExclusionRects = listOf(Rect(0, 0, width, height))
    }

    override fun onDraw(canvas: Canvas) {
        if (!s.sideDockHandle.value && move != Move.MOVING) return
        val thickness = (4 + 3 * pressure) * density
        val length = (s.sideDockHandleLength.value + 10 * pressure) * density
        // The user has to see what the finger holds, even if the strip hides most of the time
        val opacity = 1 - s.sideDockHandleTransparency.value / 100f
        val strength = opacity + (maxOf(opacity, 0.8f) - opacity) * pressure
        fill.color = ColorUtils.setAlphaComponent(Color.WHITE, (strength * 255).roundToInt())
        rim.color = ColorUtils.setAlphaComponent(Color.BLACK, (strength * 0.3f * 255).roundToInt())
        val x = if (edge == SideDockEdge.LEFT) GAP_DP * density else width - GAP_DP * density - thickness
        val y = (height - length) / 2
        canvas.drawRoundRect(x, y, x + thickness, y + length, thickness / 2, thickness / 2, rim)
        canvas.drawRoundRect(x, y, x + thickness, y + length, thickness / 2, thickness / 2, fill)
    }

    // Touches

    private enum class Move { NONE, WAITING, PULLING, MOVING }

    private var move = Move.NONE
    private var panel: SideDockPanel? = null
    private var downX = 0f
    private var downY = 0f
    private var pullX = 0f
    private var velocities: VelocityTracker? = null

    private val startMoving = Runnable {
        move = Move.MOVING
        parent?.requestDisallowInterceptTouchEvent(true)
        vibration.playToken(MSDLToken.LONG_PRESS)
        invalidate()
    }

    /** How far the finger moved into the screen. */
    private fun findPull(x: Float, from: Float) = if (edge == SideDockEdge.LEFT) x - from else from - x

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        // The view itself moves, so only places on the screen can be compared
        val x = ev.rawX
        val y = ev.rawY
        velocities?.let { tracker ->
            val onScreen = MotionEvent.obtain(ev).apply { setLocation(x, y) }
            tracker.addMovement(onScreen)
            onScreen.recycle()
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                move = Move.WAITING
                downX = x
                downY = y
                velocities = VelocityTracker.obtain()
                postDelayed(startMoving, ViewConfiguration.getLongPressTimeout().toLong())
                press(true)
            }

            MotionEvent.ACTION_MOVE -> when (move) {
                Move.WAITING -> startPulling(x, y)
                Move.PULLING -> panel?.pull(findPull(x, pullX), x, y)
                Move.MOVING -> moveTo(x, y)
                Move.NONE -> Unit
            }

            MotionEvent.ACTION_UP -> {
                when (move) {
                    Move.WAITING -> performClick()
                    Move.PULLING -> panel?.release(findVelocity())
                    Move.MOVING -> save(y)
                    Move.NONE -> Unit
                }
                reset()
            }

            MotionEvent.ACTION_CANCEL -> {
                if (move == Move.PULLING) panel?.release(0f)
                if (move == Move.MOVING) save(y)
                reset()
            }
        }
        return true
    }

    private fun startPulling(x: Float, y: Float) {
        val pulled = findPull(x, downX)
        if (abs(x - downX) < slop && abs(y - downY) < slop) return
        removeCallbacks(startMoving)
        if (pulled < slop || pulled < abs(y - downY) * 0.6f) {
            // It can still turn into a pull unless it's clearly something else
            if (abs(y - downY) > 3 * slop) move = Move.NONE
            return
        }
        panel = owner.prepare()
        move = if (panel == null) Move.NONE else Move.PULLING
        parent?.requestDisallowInterceptTouchEvent(true)
        pullX = x
    }

    private fun findVelocity() = velocities?.run {
        computeCurrentVelocity(1000)
        if (edge == SideDockEdge.LEFT) xVelocity else -xVelocity
    } ?: 0f

    private fun reset() {
        removeCallbacks(startMoving)
        velocities?.recycle()
        velocities = null
        panel = null
        move = Move.NONE
        press(false)
    }

    private fun press(isPressed: Boolean) {
        pressing?.cancel()
        pressing = ValueAnimator.ofFloat(pressure, if (isPressed) 1f else 0f).apply {
            duration = 120
            addUpdateListener { pressure = it.animatedValue as Float }
            start()
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        owner.prepare()?.show()
        return true
    }

    // Moving the strip

    private fun moveTo(x: Float, y: Float) {
        val middle = resources.displayMetrics.widthPixels / 2
        val newEdge = if (x < middle) SideDockEdge.LEFT else SideDockEdge.RIGHT
        if (newEdge != edge) vibration.playToken(MSDLToken.DRAG_INDICATOR_DISCRETE)
        edge = newEdge
        owner.moveHandle(edge, owner.findPlace(y).coerceIn(PLACES))
    }

    private fun save(y: Float) {
        // The strip goes to the saved place after each of the two
        val newEdge = edge
        val newPlace = owner.findPlace(y).coerceIn(PLACES)
        s.sideDockEdge.set(newEdge)
        s.sideDockPlace.set(newPlace)
    }

    companion object {
        /** The touch area is larger than what is visible. */
        private const val WIDTH_DP = 20
        private const val HEIGHT_DP = 112
        private const val GAP_DP = 2

        /** How long the strip takes to go away when the dock comes out, in milliseconds. */
        const val FADE = 90L

        /** The middle of the strip in the height of the screen. */
        val PLACES = 0.05f..0.95f

        fun findCenter(context: Context, height: Int) = UltimateSettings.get(context).sideDockPlace.value.coerceIn(PLACES) * height

        internal fun findStrip(context: Context, height: Int) = UltimateSettings.get(context).run {
            SideDockNotch.Strip(findCenter(context, height), sideDockHandleLength.value * context.resources.displayMetrics.density)
        }

        fun widthOf(context: Context) = (WIDTH_DP * context.resources.displayMetrics.density).roundToInt()
        fun heightOf(context: Context) = (maxOf(HEIGHT_DP, UltimateSettings.get(context).sideDockHandleLength.value + 40) * context.resources.displayMetrics.density).roundToInt()
    }
}
