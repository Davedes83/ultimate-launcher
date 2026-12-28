package app.ultimatelauncher.pageeffects

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.os.SystemClock
import app.ultimatelauncher.ease.LessMotion
import com.android.launcher3.util.EdgeEffectCompat
import kotlin.math.abs
import kotlin.math.exp

/**
 * What happens at the end of a row of pages: it can be pulled a bit further, and a spring brings it back. Android has this
 * only since version 12, and only as a picture, not as a number that something else can move with.
 */
open class SpringEdge(context: Context) : EdgeEffectCompat(context) {
    /** From 0 to 1. */
    private var pulled = 0f

    /** How much [pulled] changes in a second. */
    private var speed = 0f
    private var isHeld = false
    private var time = 0L
    private var length = 1f
    private val canMove = ValueAnimator.areAnimatorsEnabled() && !LessMotion.isOn(context)

    /** Like Android, it takes the direction of the pull for the [height]. */
    override fun setSize(width: Int, height: Int) {
        length = height.coerceAtLeast(1).toFloat()
    }

    override fun isFinished() = !isHeld && pulled == 0f && speed == 0f

    override fun finish() {
        pulled = 0f
        speed = 0f
        isHeld = false
    }

    override fun getDistance() = pulled

    override fun onPull(change: Float) = onPull(change, 0.5f)

    override fun onPull(change: Float, place: Float) {
        if (!canMove) return finish()
        pulled = (pulled + change).coerceIn(0f, 1f)
        speed = 0f
        isHeld = pulled > 0f
    }

    /** Returns how much of the [change] was used here. The rest moves the pages. */
    override fun onPullDistance(change: Float, place: Float): Float {
        val used = change.coerceAtLeast(-pulled)
        if (used == 0f || !canMove) return 0f
        onPull(used, place)
        return used
    }

    override fun onRelease() {
        isHeld = false
        time = SystemClock.uptimeMillis()
    }

    /** The pages have arrived here with some [velocity], in pixels per second. */
    override fun onAbsorb(velocity: Int) {
        if (!canMove) return finish()
        speed = velocity * PUSH / length
        onRelease()
    }

    /** Lets the spring work until now. Returns true as long as this has to go on. */
    protected fun update(): Boolean {
        if (isFinished) return false
        if (isHeld) return true
        val now = SystemClock.uptimeMillis()
        val seconds = (now - time) / 1000f
        time = now
        // As stiff as it can be without swinging to the other side
        val pull = speed + STIFFNESS * pulled
        val slowdown = exp(-STIFFNESS * seconds)
        pulled = ((pulled + pull * seconds) * slowdown).coerceIn(0f, 1f)
        speed = (speed - STIFFNESS * pull * seconds) * slowdown
        if (pulled < 0.002f && abs(speed) < 0.05f) finish()
        return true
    }

    /** Makes everything a bit wider that's drawn after it. [fixedX] stays where it is. */
    fun stretch(canvas: Canvas, fixedX: Float): Boolean {
        val goesOn = update()
        if (pulled > 0f) canvas.scale(1f + pulled * MOST_STRETCH, 1f, fixedX, 0f)
        return goesOn
    }

    override fun draw(canvas: Canvas) = false

    private companion object {
        const val STIFFNESS = 24f
        const val PUSH = 13f
        const val MOST_STRETCH = 0.03f
    }
}
