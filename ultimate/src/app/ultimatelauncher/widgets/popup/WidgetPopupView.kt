package app.ultimatelauncher.widgets.popup

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Rect
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewOutlineProvider
import androidx.core.graphics.ColorUtils
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import app.ultimatelauncher.ease.LessMotion
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.home.launcher
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.views.BaseDragLayer
import com.android.launcher3.widget.LauncherAppWidgetProviderInfo
import com.android.launcher3.widget.RoundedCornerEnforcement
import com.android.launcher3.widget.util.WidgetSizes
import kotlin.math.roundToInt

/** Shows one widget over the home screen, next to the icon that it came from. */
class WidgetPopupView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AbstractFloatingView(context, attrs) {

    private val launcher = context.launcher
    private var widgetView: AppWidgetHostView? = null
    private var springs = emptyList<SpringAnimation>()
    private val anchorBounds = Rect()
    private val startScale = if (LessMotion.isOn(context)) 1f else START_SCALE

    init {
        orientation = HORIZONTAL
        gravity = Gravity.TOP or Gravity.LEFT
        // The widget is moved to its place here, so it shouldn't switch sides in right-to-left languages.
        layoutDirection = LAYOUT_DIRECTION_LTR
        setBackgroundColor(ColorUtils.setAlphaComponent(Color.BLACK, SCRIM_ALPHA))
    }

    private fun show(widgetId: Int, info: AppWidgetProviderInfo, anchor: View?) {
        val dragLayer = launcher.dragLayer
        val spans = LauncherAppWidgetProviderInfo.fromProviderInfo(launcher, info)
        val size = WidgetSizes.getWidgetSizePx(launcher.deviceProfile, spans.spanX, spans.spanY)

        val margin = (MARGIN_DP * resources.displayMetrics.density).roundToInt()
        val area = Rect(0, 0, dragLayer.width, dragLayer.height).apply {
            left += dragLayer.insets.left + margin
            top += dragLayer.insets.top + margin
            right -= dragLayer.insets.right + margin
            bottom -= dragLayer.insets.bottom + margin
        }
        val width = size.width.coerceIn(1, area.width())
        val height = size.height.coerceIn(1, area.height())

        if (anchor != null) {
            dragLayer.getDescendantRectRelativeToSelf(anchor, anchorBounds)
        } else {
            anchorBounds.set(area.centerX(), area.centerY(), area.centerX(), area.centerY())
        }
        val left = (anchorBounds.centerX() - width / 2).coerceIn(area.left, area.right - width)
        val top = when {
            anchor == null -> area.centerY() - height / 2
            anchorBounds.top - margin - height >= area.top -> anchorBounds.top - margin - height
            anchorBounds.bottom + margin + height <= area.bottom -> anchorBounds.bottom + margin
            else -> area.centerY() - height / 2
        }

        val host = PopupWidgets.getInstance(launcher).host
        host.startUpdates(this)
        val view = host.createView(launcher, widgetId, info)
        WidgetSizes.updateWidgetSizeRanges(view, launcher, spans.spanX, spans.spanY)
        widgetView = view
        view.clipToRoundedCorners()
        addView(
            view,
            LayoutParams(width, height).apply {
                leftMargin = left
                topMargin = top
            },
        )

        // Grow out of the icon
        view.pivotX = (anchorBounds.centerX() - left).toFloat()
        view.pivotY = (anchorBounds.centerY() - top).toFloat()
        view.scaleX = startScale
        view.scaleY = startScale
        alpha = 0f

        dragLayer.addView(this, BaseDragLayer.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { ignoreInsets = true })
        mIsOpen = true
        animate().alpha(1f).setDuration(FADE_MS).start()
        springs = listOf(DynamicAnimation.SCALE_X, DynamicAnimation.SCALE_Y).map { scale ->
            SpringAnimation(view, scale, 1f).apply {
                spring.setStiffness(SpringForce.STIFFNESS_MEDIUM).setDampingRatio(SpringForce.DAMPING_RATIO_LOW_BOUNCY)
                start()
            }
        }
    }

    /** Widgets on the home screen get rounded corners too, if they have none of their own. */
    private fun View.clipToRoundedCorners() {
        val radius = RoundedCornerEnforcement.computeEnforcedRadius(context)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius)
        }
        clipToOutline = true
    }

    override fun handleClose(animate: Boolean) {
        if (!mIsOpen) return
        if (!animate) {
            remove()
            return
        }
        widgetView?.let {
            springs.forEach(SpringAnimation::cancel)
            it.animate().scaleX(startScale).scaleY(startScale).setDuration(FADE_MS).start()
        }
        animate().alpha(0f).setDuration(FADE_MS).withEndAction(::remove).start()
    }

    private fun remove() {
        launcher.dragLayer.removeView(this)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        PopupWidgets.getInstance(context).host.stopUpdates(this)
    }

    override fun isOfType(type: Int) = type and TYPE_COMPOSE_VIEW != 0

    override fun onControllerInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked != MotionEvent.ACTION_DOWN) return false
        val view = widgetView ?: return false
        if (launcher.dragLayer.isEventOverView(view, ev)) return false
        close(true)
        return true
    }

    companion object {
        private const val SCRIM_ALPHA = 128
        private const val MARGIN_DP = 12
        private const val START_SCALE = 0.6f
        private const val FADE_MS = 180L

        /** @param anchor the icon to show the widget next to, or `null` for the middle of the screen. */
        fun show(launcher: HomeActivity, widgetId: Int, info: AppWidgetProviderInfo, anchor: View?) {
            closeAllOpenViews(launcher, false)
            WidgetPopupView(launcher).show(widgetId, info, anchor)
        }
    }
}
