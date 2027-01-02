package app.ultimatelauncher.themes.effect

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.animation.LinearInterpolator
import androidx.core.animation.doOnEnd
import androidx.core.view.children
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.home.HomeRestarts
import com.android.launcher3.Utilities

/** A picture of the last screen in front of the home screen. It falls apart into dust, from the bottom to the top. */
@SuppressLint("ViewConstructor")
internal class DustView(private val home: HomeActivity, private val picture: Bitmap) : View(home) {

    private val paint = Paint().apply { shader = BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
    private val dust = if (Utilities.ATLEAST_Q) Dust(picture.width, picture.height, resources.displayMetrics.density, LauncherColors.accent(home)) else null
    private var progress = 0f
    private var animator: ValueAnimator? = null
    private var waited = 0L

    /** When Android really had the picture on the screen. With a busy phone that's later than [onDraw], and the screen would be black until then. */
    private var shownAt = 0L
    private var isFirstFrame = true

    fun show() {
        val screen = home.window?.decorView as? ViewGroup ?: return
        if (screen.children.any { it is DustView }) return
        // In front of everything, also of what is behind the bars of Android
        screen.addView(this, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        postDelayed(::startWhenReady, LOOK_AGAIN)
    }

    private fun startWhenReady() {
        if (!isAttachedToWindow) return
        waited += LOOK_AGAIN
        // Another home screen takes over then
        val isShown = shownAt > 0 && SystemClock.uptimeMillis() - shownAt >= UNTIL_SEEN
        val isReady = isShown && !home.isWorkspaceLoading && !HomeRestarts.isWaiting
        if (!isReady && waited < LONGEST_WAIT) {
            postDelayed(::startWhenReady, LOOK_AGAIN)
            return
        }
        ThemeEffect.onDone()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = DURATION
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            doOnEnd { remove() }
            start()
        }
    }

    private fun onShown() {
        shownAt = SystemClock.uptimeMillis()
    }

    private fun remove() = post {
        (parent as? ViewGroup)?.removeView(this)
        // The next frame may still draw it
        postDelayed(picture::recycle, 500)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
        animator = null
    }

    /** A touch during the effect is for the home screen, but not before. */
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent) = animator == null

    override fun onDraw(canvas: Canvas) {
        if (picture.isRecycled) return
        if (isFirstFrame) {
            isFirstFrame = false
            if (Utilities.ATLEAST_Q && canvas.isHardwareAccelerated) {
                // Android tells it for the next frame, so there has to be one. It isn't on the main thread.
                viewTreeObserver.registerFrameCommitCallback { post(::onShown) }
                postInvalidateOnAnimation()
            } else {
                onShown()
            }
        }
        if (dust == null) {
            paint.alpha = ((1 - progress) * 255).toInt()
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            return
        }
        dust.move(progress)
        canvas.drawRect(0f, 0f, picture.width.toFloat(), dust.wholeUntil, paint)
        if (dust.count > 0) canvas.drawVertices(Canvas.VertexMode.TRIANGLES, dust.count * 2, dust.places, 0, dust.origins, 0, dust.colors, 0, null, 0, 0, paint)
    }

    private companion object {
        const val DURATION = 1_700L
        const val LOOK_AGAIN = 50L

        /** A few frames, also for the wallpaper behind it. */
        const val UNTIL_SEEN = 150L
        const val LONGEST_WAIT = 3_500L
    }
}
