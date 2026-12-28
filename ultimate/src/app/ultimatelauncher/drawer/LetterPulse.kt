package app.ultimatelauncher.drawer

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.recyclerview.widget.RecyclerView
import app.ultimatelauncher.ease.LessMotion
import kotlin.math.PI
import kotlin.math.sin

/**
 * Lets the first app of a letter jump as soon as the finger rests on the letter. The app isn't always at the top of
 * the screen, and it can be anywhere in a row.
 */
class LetterPulse {
    private var list: RecyclerView? = null
    private var position = RecyclerView.NO_POSITION
    private var animator: ValueAnimator? = null
    private var isHeld = false

    private val start = Runnable { start() }

    fun onLetter(list: RecyclerView, position: Int) {
        stop()
        this.list = list
        this.position = position
        isHeld = true
        // Not for the letters that the finger only passes. The list also needs this time to get there
        list.postDelayed(start, REST_MS)
    }

    /** It still jumps after a short tap on a letter. */
    fun onRelease() {
        isHeld = false
    }

    private fun stop() {
        list?.removeCallbacks(start)
        animator?.cancel()
    }

    private fun start() {
        val list = list ?: return
        val app = list.findViewHolderForAdapterPosition(position)?.itemView ?: return
        val height = JUMP_DP * app.resources.displayMetrics.density
        var jumps = 1
        // The name stays where it is, and the icon grows upwards
        app.pivotY = app.height * 0.9f
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = JUMP_MS + PAUSE_MS
            interpolator = LinearInterpolator()
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                // The list uses the view for another app when this one scrolls away
                if (list.getChildAdapterPosition(app) != position) cancel() else app.jump(it.animatedValue as Float, height)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationRepeat(animation: Animator) {
                    if (jumps++ >= MIN_JUMPS && !isHeld) cancel()
                }

                override fun onAnimationEnd(animation: Animator) {
                    app.jump(1f, 0f)
                    app.pivotY = app.height / 2f
                }
            })
            start()
        }
    }

    private fun View.jump(progress: Float, height: Float) {
        val time = progress * (JUMP_MS + PAUSE_MS) / JUMP_MS
        val strength = if (time < 1) sin(time * PI).toFloat() else 0f
        if (LessMotion.isOn(context)) {
            // It blinks slowly instead
            alpha = 1 - FADING * strength
            return
        }
        scaleX = 1 + GROWTH * strength
        scaleY = scaleX
        translationY = -height * strength
    }

    private companion object {
        const val REST_MS = 130L
        const val JUMP_MS = 380L
        const val PAUSE_MS = 420L
        const val MIN_JUMPS = 2
        const val JUMP_DP = 9
        const val GROWTH = 0.2f
        const val FADING = 0.7f
    }
}
