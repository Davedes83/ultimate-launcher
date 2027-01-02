package app.ultimatelauncher.widgets.popup

import android.annotation.SuppressLint
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.Size
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.folder.FolderCards
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.widgets.stack.StackRotation
import app.ultimatelauncher.widgets.stack.WidgetStackView
import app.ultimatelauncher.widgets.stack.WidgetStacks
import com.android.launcher3.DeviceProfile
import com.android.launcher3.LauncherAppState
import com.android.launcher3.Utilities
import com.android.launcher3.widget.LauncherAppWidgetProviderInfo
import com.android.launcher3.widget.RoundedCornerEnforcement
import com.android.launcher3.widget.util.WidgetSizes
import kotlin.math.min
import kotlin.math.roundToInt

/** The widget that is shown with an open folder, or a stack of them. Where it goes is up to the folder. */
@SuppressLint("ViewConstructor")
class FolderWidgetView(context: Context, private val grid: DeviceProfile, val stackId: Int) : FrameLayout(context) {

    /** How large a widget can be, in cells of the home screen. */
    private class Limits(val columns: IntRange, val rows: IntRange)

    private val density = resources.displayMetrics.density
    private val cardPadding = (PADDING_DP * density).roundToInt()
    private val radius = RoundedCornerEnforcement.computeEnforcedRadius(context) + cardPadding
    private val infos = WidgetStacks.forFolders(context).run { this[stackId].value.widgetIds.mapNotNull(host::getInfo) }
    private val limits = findLimits()
    private var columns = 0
    private var rows = 0

    private val stack = WidgetStackView(context)

    /** With the space around the widget. */
    val wantedSize: Size
        get() = getSize(columns, rows)

    private fun getSize(columns: Int, rows: Int) = WidgetSizes.getWidgetSizePx(grid, columns, rows).let { Size(it.width + 2 * cardPadding, it.height + 2 * cardPadding) }

    init {
        val card = FolderCards.getOfStack(context, stackId)
        val usual = infos.firstOrNull()?.let { LauncherAppWidgetProviderInfo.fromProviderInfo(context, it) }
        // An empty stack only has a message
        columns = (card.columns.takeIf { it > 0 } ?: usual?.spanX ?: grid.inv.numColumns).coerceIn(limits.columns)
        rows = (card.rows.takeIf { it > 0 } ?: usual?.spanY ?: 1).coerceIn(limits.rows)
        // The home screen would show through a widget without its own background
        background = GradientDrawable().apply {
            setColor(LauncherColors.folder(context))
            cornerRadius = radius
        }
        setPadding(cardPadding, cardPadding, cardPadding, cardPadding)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius)
        }
        clipToOutline = true
        stack.setStackId(stackId)
        addView(stack)
    }

    /** Nothing is beside a widget here, so it can be as wide as the screen, no matter what its app says. */
    private fun findLimits(): Limits {
        val grid = LauncherAppState.getIDP(context)
        // In a stack, the widgets take the size that there is, like on the home screen
        val info = infos.singleOrNull()?.takeUnless { UltimateSettings.get(context).widgetUnlimitedSize.value }
            ?.let { LauncherAppWidgetProviderInfo.fromProviderInfo(context, it) } ?: return Limits(1..grid.numColumns, 1..grid.numRows)
        fun find(canShrink: Boolean, usual: Int, least: Int, most: Int) = (if (canShrink) least.coerceIn(1, usual) else usual)..most
        return Limits(
            columns = find(info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0, info.spanX, info.minSpanX, grid.numColumns),
            rows = find(info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0, info.spanY, info.minSpanY, grid.numRows),
        )
    }

    fun setOnHold(onHold: () -> Unit) {
        stack.onHold = onHold
    }

    // Opening and closing

    /** Call this before it's visible. It only changes stacks for which the user wants that. */
    fun showNext() {
        val stacks = WidgetStacks.forFolders(context)
        val contents = stacks[stackId].value
        if (contents.rotation != StackRotation.ON_RETURN || contents.widgetIds.size < 2) return
        stacks.setShownPosition(stackId, (stacks.getShownPosition(stackId) + 1) % contents.widgetIds.size)
    }

    fun open() {
        alpha = 0f
        scaleX = START_SCALE
        scaleY = START_SCALE
        animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(OPEN_DELAY_MS).setDuration(OPEN_MS).start()
    }

    fun close(animate: Boolean, onEnd: () -> Unit) {
        if (animate) {
            animate().alpha(0f).scaleX(START_SCALE).scaleY(START_SCALE).setStartDelay(0).setDuration(CLOSE_MS).withEndAction(onEnd).start()
        } else {
            animate().cancel()
            onEnd()
        }
    }

    // Another size

    /** Whether the top edge can be moved. Otherwise it's the bottom edge, because the folder is on the other side. */
    var isAboveFolder = true

    private var onNewSize: (() -> Unit)? = null
    val isResizing get() = onNewSize != null

    /** What the finger moves: one of the sides, the edge away from the folder, or both at a corner. */
    private class Grip(val isLeft: Boolean, val isRight: Boolean, val isOuter: Boolean) {
        /** How far the finger went away from the widget. */
        fun getOutward(dx: Float) = if (isLeft) -dx else if (isRight) dx else 0f
    }

    private var grip: Grip? = null
    private val canWiden get() = limits.columns.first < limits.columns.last
    private val canHeighten get() = limits.rows.first < limits.rows.last
    private val frame = ResizeFrame(context, radius)

    /** The finger that held the widget is still there at first. Lifting it changes nothing. */
    private var isNewTouch = false
    private var downX = 0f
    private var downY = 0f
    private var downColumns = 0
    private var downRows = 0

    /** What the size would be if it didn't go in steps. */
    private var frameWidth = 0f
    private var frameHeight = 0f

    /** Shows handles until [stopResizing]. */
    fun startResizing(onNewSize: () -> Unit) {
        if (!canWiden && !canHeighten || isResizing) return
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        this.onNewSize = onNewSize
        isNewTouch = false
        keepBackAway()
        (parent as ViewGroup).overlay.add(frame)
        updateFrame()
    }

    fun stopResizing() {
        if (!isResizing) return
        onNewSize = null
        grip = null
        keepBackAway()
        (parent as? ViewGroup)?.overlay?.remove(frame)
    }

    /** The frame follows the finger, while the widget itself only has whole cells. */
    private fun updateFrame() {
        val grip = grip
        val step = getSize(2, 2).let { two -> getSize(1, 1).let { Size(two.width - it.width, two.height - it.height) } }
        fun follow(wanted: Float, now: Int, step: Int) = wanted.coerceIn(now - step.toFloat(), now + step.toFloat())
        val newWidth = if (grip?.isLeft == true || grip?.isRight == true) follow(frameWidth, width, step.width).coerceAtMost((parent as View).width.toFloat()) else width.toFloat()
        val newHeight = if (grip?.isOuter == true) follow(frameHeight, height, step.height) else height.toFloat()
        val center = (left + right) / 2f
        val frameTop = if (isAboveFolder) bottom - newHeight else top.toFloat()
        frame.show(
            RectF(center - newWidth / 2, frameTop, center + newWidth / 2, frameTop + newHeight),
            left = canWiden && grip?.isLeft != false,
            right = canWiden && grip?.isRight != false,
            top = canHeighten && isAboveFolder && grip?.isOuter != false,
            bottom = canHeighten && !isAboveFolder && grip?.isOuter != false,
        )
    }

    /** The handles can be at the edge of the screen, where a swipe goes back otherwise. */
    private fun keepBackAway() {
        if (!Utilities.ATLEAST_Q) return
        // Android only allows 200 dp, so they have to be around the handles
        val half = min(height / 2f, EXCLUSION_DP * density / 2).roundToInt()
        systemGestureExclusionRects = if (isResizing) listOf(Rect(-left, height / 2 - half, (parent as View).width - left, height / 2 + half)) else emptyList()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (!isResizing) return
        keepBackAway()
        updateFrame()
    }

    override fun onInterceptTouchEvent(ev: MotionEvent) = isResizing

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!isResizing) return super.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isNewTouch = true
                grip = findGrip(ev.x, ev.y)
                downX = ev.rawX
                downY = ev.rawY
                // There may not have been enough space for what the user wanted
                downColumns = limits.columns.lastOrNull { it <= columns && getSize(it, 1).width <= width } ?: limits.columns.first
                downRows = limits.rows.lastOrNull { it <= rows && getSize(1, it).height <= height } ?: limits.rows.first
                frameWidth = width.toFloat()
                frameHeight = height.toFloat()
                updateFrame()
                parent.requestDisallowInterceptTouchEvent(true)
            }

            MotionEvent.ACTION_MOVE -> grip?.let { resize(it, ev.rawX - downX, ev.rawY - downY) }

            MotionEvent.ACTION_UP -> if (grip == null && isNewTouch) stopResizing() else letGo()

            MotionEvent.ACTION_CANCEL -> letGo()
        }
        return true
    }

    private fun letGo() {
        grip = null
        updateFrame()
    }

    /** Whether the finger took an edge from right beside the widget. */
    private var isTouchBeside = false

    /** Whether a touch in the view around this one is for an edge, while the size is being changed. Then [onTouchBeside] gets it. */
    fun startsBeside(ev: MotionEvent): Boolean {
        val x = ev.x - left
        val y = ev.y - top
        val reach = OUTSIDE_DP * density
        val isNear = x >= -reach && x <= width + reach && y >= (if (isAboveFolder) -reach else 0f) && y <= height + if (isAboveFolder) 0f else reach
        isTouchBeside = isResizing && isNear && findGrip(x, y) != null
        return isTouchBeside
    }

    fun onTouchBeside(ev: MotionEvent): Boolean {
        if (!isTouchBeside) return false
        val inside = MotionEvent.obtain(ev)
        inside.offsetLocation(-left.toFloat(), -top.toFloat())
        onTouchEvent(inside)
        inside.recycle()
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) isTouchBeside = false
        return true
    }

    /** Like on the home screen, every part of an edge can be taken. */
    private fun findGrip(x: Float, y: Float): Grip? {
        val reach = INSIDE_DP * density
        val isLeft = canWiden && x < reach
        val isRight = canWiden && !isLeft && x > width - reach
        val isOuter = canHeighten && if (isAboveFolder) y < reach else y > height - reach
        return if (isLeft || isRight || isOuter) Grip(isLeft, isRight, isOuter) else null
    }

    private fun resize(grip: Grip, dx: Float, dy: Float) {
        val one = WidgetSizes.getWidgetSizePx(grid, 1, 1)
        val two = WidgetSizes.getWidgetSizePx(grid, 2, 2)
        // It stays in the middle, so both sides move
        val wider = 2 * grip.getOutward(dx)
        val higher = if (!grip.isOuter) 0f else if (isAboveFolder) -dy else dy
        val newColumns = (downColumns + (wider / (two.width - one.width)).roundToInt()).coerceIn(limits.columns)
        val newRows = (downRows + (higher / (two.height - one.height)).roundToInt()).coerceIn(limits.rows)
        frameWidth = getSize(downColumns, 1).width + wider
        frameHeight = getSize(1, downRows).height + higher
        // What the finger doesn't move keeps the size that the user wanted
        val isNew = (grip.isLeft || grip.isRight) && newColumns != columns || grip.isOuter && newRows != rows
        if (isNew) {
            if (grip.isLeft || grip.isRight) columns = newColumns
            if (grip.isOuter) rows = newRows
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            FolderCards.setSize(context, stackId, columns, rows)
            onNewSize?.invoke()
        }
        updateFrame()
    }

    companion object {
        private const val PADDING_DP = 8
        private const val START_SCALE = 0.9f
        private const val OPEN_DELAY_MS = 100L
        private const val OPEN_MS = 220L
        private const val CLOSE_MS = 120L

        /** How far from an edge the finger can be. Outside it's as much as on the home screen. */
        private const val INSIDE_DP = 32
        private const val OUTSIDE_DP = 24
        private const val EXCLUSION_DP = 200
    }
}

/** Looks like the frame around a widget on the home screen. It's drawn over the widget, because the handles are partly outside. */
private class ResizeFrame(context: Context, private val radius: Float) : Drawable() {
    private val density = context.resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = LauncherColors.accent(context)
        strokeWidth = LINE_DP * density
    }
    private val place = RectF()
    private var handles = emptyList<PointF>()

    fun show(place: RectF, left: Boolean, right: Boolean, top: Boolean, bottom: Boolean) {
        this.place.set(place)
        handles = listOfNotNull(
            PointF(place.left, place.centerY()).takeIf { left },
            PointF(place.right, place.centerY()).takeIf { right },
            PointF(place.centerX(), place.top).takeIf { top },
            PointF(place.centerX(), place.bottom).takeIf { bottom },
        )
        val around = RectF(place).apply { inset(-HANDLE_DP * density, -HANDLE_DP * density) }
        // The old place has to be drawn again too
        invalidateSelf()
        setBounds(around.left.toInt(), around.top.toInt(), around.right.toInt(), around.bottom.toInt())
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        paint.style = Paint.Style.STROKE
        canvas.drawRoundRect(place, radius, radius, paint)
        paint.style = Paint.Style.FILL
        handles.forEach { canvas.drawCircle(it.x, it.y, HANDLE_DP * density / 2, paint) }
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Android doesn't use it anymore")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        const val LINE_DP = 2
        const val HANDLE_DP = 17
    }
}
