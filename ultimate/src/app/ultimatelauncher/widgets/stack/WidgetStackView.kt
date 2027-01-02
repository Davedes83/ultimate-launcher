package app.ultimatelauncher.widgets.stack

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Rect
import android.os.Bundle
import android.util.AttributeSet
import android.util.SizeF
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.AdapterView
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.children
import androidx.dynamicanimation.animation.FloatPropertyCompat
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.colors.LauncherDrawables
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.widget.LauncherAppWidgetHostView
import com.android.launcher3.widget.RoundedCornerEnforcement
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Shows one of several widgets. A sideways swipe changes to the next one. */
class WidgetStackView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    private var stacks = WidgetStacks.getInstance(context)
    private var stackId = 0
    private var contents = StackContents()
    private var scope: CoroutineScope? = null
    private var isListening = false

    /** What happens when the user holds it. On the home screen, that's what widgets do there. */
    var onHold: (() -> Unit)? = null

    /** The widget at the left edge. It isn't a whole number during a swipe. */
    private var position = 0f
        set(value) {
            field = value
            placePages()
        }
    private val currentPage get() = position.roundToInt().coerceIn(0, maxOf(0, childCount - 1))
    private val animation = SpringAnimation(this, POSITION).apply {
        spring = SpringForce().setStiffness(SpringForce.STIFFNESS_LOW * 1.5f).setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY)
        // Positions are pages, so the default steps in pixels are much too big
        minimumVisibleChange = 0.002f
    }

    private val density = resources.displayMetrics.density
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var dotsAlpha = 0f
        set(value) {
            field = value
            invalidate()
        }
    private val hideDots = Runnable { animateDots(0f) }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val minimumVelocity = MIN_FLING_DP * density
    private var velocityTracker: VelocityTracker? = null
    private var downX = 0f
    private var downY = 0f
    private var downPosition = 0f
    private var gesture = Gesture.NONE
    private val longPress = Runnable(::onLongPress)

    private val visiblePart = Rect()
    private val showNextOnTimer = object : Runnable {
        override fun run() {
            // It can be on another page of the home screen
            if (gesture == Gesture.NONE && childCount > 1 && getGlobalVisibleRect(visiblePart)) showPage((currentPage + 1) % childCount)
            postDelayed(this, ROTATION_INTERVAL_MS)
        }
    }

    private enum class Gesture { NONE, UNDECIDED, SWIPE, LONG_PRESS, OTHER }

    init {
        val radius = RoundedCornerEnforcement.computeEnforcedRadius(context)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius)
        }
        clipToOutline = true
        showEmptyView()
    }

    fun setStackId(id: Int) {
        if (id == stackId) return
        updateListening(false)
        stackId = id
        stacks = WidgetStacks.getInstance(context, id)
        if (isAttachedToWindow) updateListening(windowVisibility == VISIBLE)
        if (isAttachedToWindow) observeContents()
    }

    // The widget host view passes its own long press listener, but long presses are handled here
    override fun setOnLongClickListener(listener: OnLongClickListener?) = Unit

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        observeContents()
        updateListening(windowVisibility == VISIBLE)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope?.cancel()
        scope = null
        updateListening(false)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        val isVisible = visibility == VISIBLE
        if (!isVisible && isListening && contents.rotation == StackRotation.ON_RETURN && childCount > 1) {
            // Changing it now means that the next widget is already there when the user is back
            animation.cancel()
            position = ((currentPage + 1) % childCount).toFloat()
            onPageShown()
        }
        updateListening(isVisible && isAttachedToWindow)
    }

    private fun updateListening(isVisible: Boolean) {
        removeCallbacks(showNextOnTimer)
        if (isVisible && contents.rotation == StackRotation.TIMER && contents.widgetIds.size > 1) postDelayed(showNextOnTimer, ROTATION_INTERVAL_MS)
        if (isVisible == isListening) return
        isListening = isVisible
        if (isVisible) stacks.host.startUpdates(this) else stacks.host.stopUpdates(this)
    }

    private fun observeContents() {
        if (stackId == 0) return
        scope?.cancel()
        stacks.addMissing(stackId)
        scope = MainScope().also {
            it.launch { stacks[stackId].collect(::showContents) }
        }
    }

    private fun showContents(new: StackContents) {
        val isSameWidgets = new.widgetIds == contents.widgetIds && new.widgetIds.isNotEmpty()
        contents = new
        updateListening(isListening)
        if (isSameWidgets) return

        animation.cancel()
        removeAllViews()
        if (new.widgetIds.isEmpty()) {
            showEmptyView()
            return
        }
        new.widgetIds.forEach { id ->
            val info = stacks.host.getInfo(id)
            addView(if (info != null) stacks.host.createView(context, id, info) else createUnavailableView())
        }
        position = stacks.getShownPosition(stackId).coerceIn(0, childCount - 1).toFloat()
        updateWidgetSizes()
        if (childCount > 1) showDots()
    }

    private fun showEmptyView() {
        val view = LayoutInflater.from(context).inflate(R.layout.widget_stack_preview, this, false)
        addView(view)
        if (stackId != 0) {
            view.findViewById<ImageView>(R.id.widget_stack_back).setImageDrawable(LauncherDrawables.ownWidget(context, R.drawable.widget_stack_card))
            view.findViewById<TextView>(R.id.widget_stack_text).apply {
                setText(R.string.widget_stack_empty)
                background = LauncherDrawables.ownWidget(context, R.drawable.widget_stack_card)
                setTextColor(LauncherColors.text(context))
            }
            view.setOnClickListener { openSettings() }
        }
        position = 0f
    }

    private fun createUnavailableView() = TextView(context).apply {
        background = LauncherDrawables.ownWidget(context, R.drawable.widget_stack_card)
        setTextColor(LauncherColors.text(context))
        setText(R.string.widget_not_available)
        gravity = Gravity.CENTER
        setOnClickListener { openSettings() }
    }

    private fun openSettings() {
        context.startActivity(SettingsActivity.createIntent(context, Route.WidgetStack(stackId)))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateWidgetSizes()
        // Children don't have their new size yet
        post(::placePages)
    }

    private fun updateWidgetSizes() {
        if (width == 0 || height == 0) return
        val widthDp = width / density
        val heightDp = height / density
        children.filterIsInstance<AppWidgetHostView>().forEach {
            if (Utilities.ATLEAST_S) {
                it.updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp, heightDp)))
            } else {
                @Suppress("DEPRECATION")
                it.updateAppWidgetSize(null, widthDp.toInt(), heightDp.toInt(), widthDp.toInt(), heightDp.toInt())
            }
        }
    }

    private fun placePages() {
        children.forEachIndexed { i, child ->
            val offset = i - position
            child.translationX = offset * (width + PAGE_GAP_DP * density)
            child.visibility = if (abs(offset) < 1f) VISIBLE else INVISIBLE
        }
        invalidate()
    }

    /** @param velocity in pages per second. */
    private fun showPage(page: Int, velocity: Float = 0f) {
        showDots()
        animation.setStartVelocity(velocity)
        animation.animateToFinalPosition(page.toFloat())
        stacks.setShownPosition(stackId, page)
        announcePage(page)
    }

    private fun onPageShown() = stacks.setShownPosition(stackId, currentPage)

    private fun announcePage(page: Int) {
        if (Utilities.ATLEAST_R) stateDescription = getPositionText(page)
    }

    private fun getPositionText(page: Int) = resources.getString(R.string.widget_stack_position, page + 1, childCount)

    // Touches. Parents may not take over until it's clear what the user does. Without that, the home
    // screen would change its page first.

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                gesture = Gesture.UNDECIDED
                parent.requestDisallowInterceptTouchEvent(true)
                removeCallbacks(longPress)
                postDelayed(longPress, (ViewConfiguration.getLongPressTimeout() * LONG_PRESS_FACTOR).toLong())
            }

            MotionEvent.ACTION_MOVE -> if (gesture == Gesture.UNDECIDED) decideGesture(ev)

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> removeCallbacks(longPress)
        }
        val isHandled = super.dispatchTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
            gesture = Gesture.NONE
        }
        return isHandled
    }

    private fun decideGesture(ev: MotionEvent) {
        val dx = ev.x - downX
        val dy = ev.y - downY
        if (abs(dx) <= touchSlop && abs(dy) <= touchSlop) return
        removeCallbacks(longPress)
        val isSideways = abs(dx) > abs(dy)
        val nextPage = currentPage + if (dx < 0) 1 else -1
        when {
            isSideways && nextPage in 0 until childCount -> {
                gesture = Gesture.SWIPE
                downX = ev.x
                downPosition = position
                animation.cancel()
                showDots()
            }

            // A list in the widget scrolls
            !isSideways && getChildAt(currentPage)?.containsList() == true -> gesture = Gesture.OTHER

            else -> {
                gesture = Gesture.OTHER
                parent.requestDisallowInterceptTouchEvent(false)
            }
        }
    }

    private fun View.containsList(): Boolean = this is AdapterView<*> || (this is ViewGroup && children.any { it.containsList() })

    private fun onLongPress() {
        if (gesture != Gesture.UNDECIDED || !hasWindowFocus()) return
        val hostView = generateSequence(parent) { it.parent }.firstOrNull { it is LauncherAppWidgetHostView } as View?
        gesture = Gesture.LONG_PRESS
        // The home screen takes over to drag the stack
        parent.requestDisallowInterceptTouchEvent(false)
        onHold?.invoke() ?: hostView?.performLongClick()
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        track(ev)
        return gesture == Gesture.SWIPE || gesture == Gesture.LONG_PRESS
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        track(ev)
        if (gesture != Gesture.SWIPE) return true
        val pageWidth = width + PAGE_GAP_DP * density
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                position = (downPosition - (ev.x - downX) / pageWidth).coerceIn(0f, childCount - 1f)
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val velocity = velocityTracker?.run {
                    computeCurrentVelocity(1000)
                    xVelocity
                } ?: 0f
                val page = when {
                    velocity < -minimumVelocity -> floor(position).toInt() + 1
                    velocity > minimumVelocity -> ceil(position).toInt() - 1
                    else -> position.roundToInt()
                }
                showPage(page.coerceIn(0, childCount - 1), -velocity / pageWidth)
                velocityTracker?.recycle()
                velocityTracker = null
            }
        }
        return true
    }

    private fun track(ev: MotionEvent) {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            velocityTracker?.recycle()
            velocityTracker = VelocityTracker.obtain()
        }
        velocityTracker?.addMovement(ev)
    }

    // Dots that show the position

    private fun showDots() {
        if (childCount < 2) return
        removeCallbacks(hideDots)
        animateDots(1f)
        postDelayed(hideDots, DOTS_MS)
    }

    private fun animateDots(alpha: Float) {
        SpringAnimation(this, DOTS_ALPHA, alpha).apply {
            minimumVisibleChange = 1 / 255f
            spring.stiffness = SpringForce.STIFFNESS_MEDIUM
            spring.dampingRatio = SpringForce.DAMPING_RATIO_NO_BOUNCY
        }.start()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (dotsAlpha <= 0f || childCount < 2) return
        val radius = DOT_RADIUS_DP * density
        val distance = radius * 4
        val barWidth = distance * (childCount - 1) + radius * 6
        val centerY = height - radius * 4
        val left = (width - barWidth) / 2
        dotPaint.color = ColorUtils.setAlphaComponent(Color.BLACK, (110 * dotsAlpha).toInt())
        canvas.drawRoundRect(left, centerY - radius * 2.5f, left + barWidth, centerY + radius * 2.5f, radius * 3, radius * 3, dotPaint)
        for (i in 0 until childCount) {
            val closeness = (1 - abs(i - position)).coerceIn(0f, 1f)
            dotPaint.color = ColorUtils.setAlphaComponent(Color.WHITE, ((110 + 145 * closeness) * dotsAlpha).toInt())
            canvas.drawCircle(left + radius * 3 + i * distance, centerY, radius, dotPaint)
        }
    }

    // Swipes aren't possible with a screen reader

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (stackId == 0 || contents.widgetIds.isEmpty()) return
        info.contentDescription = "${resources.getString(R.string.widget_stack_label)}, ${getPositionText(currentPage)}"
        fun addAction(id: Int, label: Int) = info.addAction(AccessibilityNodeInfo.AccessibilityAction(id, resources.getString(label)))
        if (currentPage < childCount - 1) addAction(R.id.widget_stack_next, R.string.widget_stack_next)
        if (currentPage > 0) addAction(R.id.widget_stack_previous, R.string.widget_stack_previous)
        addAction(R.id.widget_stack_edit, R.string.widget_stack_edit)
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        when (action) {
            R.id.widget_stack_next -> showPage((currentPage + 1).coerceAtMost(childCount - 1))
            R.id.widget_stack_previous -> showPage((currentPage - 1).coerceAtLeast(0))
            R.id.widget_stack_edit -> openSettings()
            else -> return super.performAccessibilityAction(action, arguments)
        }
        return true
    }

    companion object {
        private const val PAGE_GAP_DP = 12
        private const val MIN_FLING_DP = 250
        private const val DOT_RADIUS_DP = 3
        private const val DOTS_MS = 1500L
        private const val ROTATION_INTERVAL_MS = 30_000L
        private const val LONG_PRESS_FACTOR = 0.75f

        private val POSITION = object : FloatPropertyCompat<WidgetStackView>("position") {
            override fun getValue(view: WidgetStackView) = view.position
            override fun setValue(view: WidgetStackView, value: Float) {
                view.position = value
            }
        }
        private val DOTS_ALPHA = object : FloatPropertyCompat<WidgetStackView>("dotsAlpha") {
            override fun getValue(view: WidgetStackView) = view.dotsAlpha
            override fun setValue(view: WidgetStackView, value: Float) {
                view.dotsAlpha = value
            }
        }
    }
}
