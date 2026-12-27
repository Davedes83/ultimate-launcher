package app.ultimatelauncher.feed

import android.animation.ValueAnimator
import android.view.animation.PathInterpolator
import app.ultimatelauncher.home.HomeActivity

/**
 * Moves the home screen away for an app that opens in the place of the page before the first one, with the effect that the
 * user chose for the pages. A [StartingPage] comes in next to it.
 */
internal class HomeSlide(private val launcher: HomeActivity) {
    private var page: StartingPage? = null
    private var progress = 0f
    private var animator: ValueAnimator? = null

    /** Opens the app as soon as the way is clear. */
    private var open: (() -> Unit)? = null
    val isLeaving get() = open != null

    /** The app may not start, or in a small window that doesn't cover the home screen. */
    private val comeBackAnyway = Runnable(::comeBack)

    /** @param name of the page that opens next to the home screen, or null if there is none. */
    fun setPage(name: String?) {
        if (name == page?.name) return
        reset()
        page?.remove()
        page = name?.let { StartingPage(launcher, it).apply { show() } }
    }

    /** Stops where it is, because there is a finger on it. */
    fun hold() {
        open = null
        animator?.cancel()
        launcher.dragLayer.removeCallbacks(comeBackAnyway)
    }

    /** @param progress from 0 for its usual place to 1 for one screen away. */
    fun moveTo(progress: Float) {
        this.progress = progress
        // At 1 the launcher would believe that a page is open next to it, which it could close itself
        launcher.workspace.onOverlayScrollChanged(progress * MOST)
        page?.moveTo(progress)
    }

    /** Moves the home screen away, and calls [open] as soon as that is almost done. */
    fun leave(open: () -> Unit) {
        hold()
        this.open = open
        animateTo(1f)
        launcher.dragLayer.postDelayed(comeBackAnyway, MOST_WAIT)
    }

    fun comeBack() {
        hold()
        if (progress > 0f) animateTo(0f)
    }

    /** Call this when nobody sees the home screen, so it's in its place when they come back. */
    fun reset() {
        hold()
        if (progress > 0f) moveTo(0f)
    }

    private fun animateTo(goal: Float) {
        animator = ValueAnimator.ofFloat(progress, goal).apply {
            duration = DURATION
            interpolator = INTERPOLATOR
            addUpdateListener {
                moveTo(it.animatedValue as Float)
                if (it.animatedFraction >= ALMOST) {
                    val open = open
                    this@HomeSlide.open = null
                    open?.invoke()
                }
            }
            start()
        }
    }

    private companion object {
        const val MOST = 0.9999f
        const val DURATION = 300L
        const val MOST_WAIT = 2300L

        /** The part of the way after which nobody notices that the app has begun to open. */
        const val ALMOST = 0.95f

        /** Like page_move, which windows use. */
        val INTERPOLATOR = PathInterpolator(0.2f, 0.6f, 0.2f, 1f)
    }
}
