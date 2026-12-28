package app.ultimatelauncher.closing

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.annotation.StringRes
import androidx.core.animation.doOnEnd
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.ease.LessMotion
import app.ultimatelauncher.settings.UltimateSettings
import com.android.app.animation.Interpolators
import com.android.launcher3.CellLayout
import com.android.launcher3.GestureNavContract
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherAnimUtils.SCALE_PROPERTY
import com.android.launcher3.R
import com.android.launcher3.views.BaseDragLayer
import com.android.launcher3.views.FloatingSurfaceView
import kotlin.math.max

/** What covers the app while it closes. The [id] is saved in the settings. */
enum class ClosingEffect(val id: String, @param:StringRes val label: Int) {
    NONE("none", R.string.overlay_none),
    FADE("fade_in", R.string.overlay_fade_in),
    SHRINK("suck_in", R.string.overlay_suck_in),
    ;

    companion object {
        fun find(id: String) = entries.find { it.id == id }
    }
}

/** Brings the home screen back when the user leaves an app, on phones that tell the launcher where they'd like its icon. */
object AppClosing {
    private const val ZOOM_TIME = 1000L
    private const val COVER_TIME = 500L

    fun show(launcher: Launcher, contract: GestureNavContract) {
        FloatingSurfaceView.show(launcher, contract)
        val isCalm = LessMotion.isOn(launcher)
        if (!isCalm) zoomIn(launcher)
        val effect = UltimateSettings.get(launcher).closingAppOverlay.value.let { if (isCalm && it == ClosingEffect.SHRINK) ClosingEffect.FADE else it }
        val icon = launcher.getFirstHomeElementForAppClose(null, contract.componentName.packageName, contract.user)
        if (effect != ClosingEffect.NONE && icon != null) Cover(launcher, icon, effect).show()
    }

    /** The icons come a bit closer. */
    private fun zoomIn(launcher: Launcher) {
        val views = buildList<View> {
            launcher.workspace.forEachVisiblePage { add((it as CellLayout).shortcutsAndWidgets) }
            add(launcher.hotseat)
        }
        launcher.pauseExpensiveViewUpdates()
        AnimatorSet().apply {
            playTogether(views.map { ObjectAnimator.ofFloat(it, SCALE_PROPERTY, launcher.deviceProfile.workspaceContentScale, 1f) as Animator })
            duration = ZOOM_TIME
            interpolator = Interpolators.DECELERATE_1_5
            doOnEnd {
                views.forEach { SCALE_PROPERTY.set(it, 1f) }
                launcher.resumeExpensiveViewUpdates()
            }
            start()
        }
    }

    /** One color over the whole screen, which goes away or into the [icon]. */
    @SuppressLint("ViewConstructor")
    private class Cover(private val launcher: Launcher, private val icon: View, private val effect: ClosingEffect) : View(launcher) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LauncherColors.background(launcher) }
        private val area = RectF()
        private val goal = RectF()
        private var progress = 0f

        fun show() {
            launcher.dragLayer.getDescendantRectRelativeToSelf(icon, goal)
            launcher.dragLayer.addView(this, BaseDragLayer.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { ignoreInsets = true })
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = COVER_TIME
                interpolator = if (effect == ClosingEffect.SHRINK) Interpolators.EMPHASIZED_DECELERATE else Interpolators.ACCELERATE
                addUpdateListener {
                    progress = it.animatedFraction
                    invalidate()
                }
                doOnEnd { launcher.dragLayer.removeView(this@Cover) }
                start()
            }
        }

        override fun onDraw(canvas: Canvas) {
            if (effect == ClosingEffect.FADE) {
                paint.alpha = (255 * (1 - progress)).toInt()
                canvas.drawPaint(paint)
                return
            }
            area.set(goal.left * progress, goal.top * progress, width + (goal.right - width) * progress, height + (goal.bottom - height) * progress)
            // It only becomes transparent when it's almost there
            paint.alpha = (255 * ((1 - progress) * 4).coerceAtMost(1f)).toInt()
            val corners = max(goal.width(), goal.height()) / 2 * progress
            canvas.drawRoundRect(area, corners, corners, paint)
        }

        private fun BaseDragLayer<*>.getDescendantRectRelativeToSelf(view: View, place: RectF) {
            val corners = floatArrayOf(0f, 0f, view.width.toFloat(), view.height.toFloat())
            getDescendantCoordRelativeToSelf(view, corners)
            place.set(corners[0], corners[1], corners[2], corners[3])
        }
    }
}
