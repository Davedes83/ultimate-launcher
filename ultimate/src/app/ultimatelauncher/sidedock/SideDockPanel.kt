package app.ultimatelauncher.sidedock

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import app.ultimatelauncher.ease.LessMotion
import app.ultimatelauncher.gestures.Action
import app.ultimatelauncher.glass.GlassLayer
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The dynamic panel on its way in and out of the screen. It's as large as the screen, because a touch next to the dock
 * closes it.
 */
@SuppressLint("ViewConstructor")
class SideDockPanel(context: Context, private val look: SideDockLook, private val owner: Owner) : FrameLayout(context) {

    /** Where the dock is shown: on the home screen, or in front of another app. */
    interface Owner {
        fun open(item: SideDockItem, icon: View)
        fun openSettings()

        /** The dock is outside of the screen again. */
        fun onHidden()
    }

    private val s = UltimateSettings.get(context)
    private val density = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val vibration = MSDLPlayerWrapper.INSTANCE.get(context)
    private val isLeft = s.sideDockEdge.value == SideDockEdge.LEFT
    private val radius = 28 * density
    private val margin = 8 * density
    private val notch = if (look.isAtEdge) SideDockNotch(density, isLeft, look.color) else null

    /** The space next to the dock, and the one above and below it. */
    private val sideMargin = if (notch != null) 0f else margin
    private val endMargin = if (notch != null) margin + SideDockNotch.FLARE_DP * density else margin
    private val padding = (6 * density).roundToInt()

    private val glass = look.glass?.let { GlassLayer(this, it, look.isOnWallpaper, ::invalidate) }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (glass == null) look.color else ColorUtils.setAlphaComponent(look.color, 180)
        setShadowLayer(10 * density, 0f, 3 * density, 0x4D000000)
    }

    /** Where the dock is once it's out, and where it's drawn now. */
    private val place = RectF()
    private val area = RectF()

    /** From the edge of the screen to the end of the dock. */
    private val reach = RectF()

    private val grid = SideDockGrid(context, look, GridListener())
    private val scroller = object : ScrollView(context) {
        init {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(padding, padding, padding, padding)
            overScrollMode = OVER_SCROLL_IF_CONTENT_SCROLLS
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
            addView(grid, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
    }

    private val scope = MainScope()

    private var items = SideDockItem.last
    private var openFolder: Action? = null

    init {
        setWillNotDraw(false)
        addView(scroller, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        isFocusableInTouchMode = true
        contentDescription = context.getString(R.string.side_dock_label)
        showItems()
        scope.launch {
            items = SideDockItem.loadAll(context)
            showItems()
        }
    }

    // Folders

    private fun showItems() {
        val contents = openFolder?.let { folder -> items.firstOrNull { it.action == folder }?.contents }
        if (contents == null) openFolder = null
        grid.show(contents ?: items, isFolder = contents != null)
        requestLayout()
    }

    private fun setOpenFolder(folder: Action?) {
        openFolder = folder
        showItems()
        scroller.scrollTo(0, 0)
        grid.alpha = 0f
        grid.animate().alpha(1f).duration = FADE_MS
    }

    /** Closes the open folder, or the dock if there's none. */
    fun goBack() = if (openFolder != null && !isClosing) setOpenFolder(null) else hide()

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        spring.cancel()
        scope.cancel()
    }

    // Place

    /** How far the dock is out, from 0 to 1. More means that the spring overshoots. */
    private var progress = 0f
        set(value) {
            field = value
            grid.grow(value)
            moveDock()
        }

    /** How far the finger moves until the dock is out. */
    private val distance get() = (if (notch != null) reach.width() else place.width() + margin).coerceAtLeast(1f)

    private fun findInsets(): Insets = ViewCompat.getRootWindowInsets(this)
        ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        ?: Insets.NONE

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val insets = findInsets()
        val free = measuredHeight - insets.top - insets.bottom - 2 * endMargin
        scroller.measure(
            MeasureSpec.makeMeasureSpec(measuredWidth, MeasureSpec.AT_MOST),
            MeasureSpec.makeMeasureSpec(free.toInt().coerceAtLeast(0), MeasureSpec.AT_MOST),
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val insets = findInsets()
        val height = scroller.measuredHeight
        val lowest = b - t - insets.bottom - endMargin - height
        val top = (SideDockHandle.findCenter(context, b - t) - height / 2f).coerceAtMost(lowest).coerceAtLeast(insets.top + endMargin)
        val left = if (isLeft) insets.left + sideMargin else r - l - insets.right - sideMargin - scroller.measuredWidth
        place.set(left, top, left + scroller.measuredWidth, top + height)
        reach.set(if (isLeft) 0f else place.left, place.top, if (isLeft) place.right else (r - l).toFloat(), place.bottom)
        scroller.layout(left.roundToInt(), top.roundToInt(), left.roundToInt() + scroller.measuredWidth, top.roundToInt() + height)
        floating?.let { it.layout(0, 0, it.measuredWidth, it.measuredHeight) }
        moveDock()
    }

    private fun moveDock() {
        if (notch != null) return notch.grow()
        // The shadow has to be outside too
        val hidden = (1 - progress) * (distance + SHADOW_DP * density + if (isLeft) place.left - margin else width - place.right - margin)
        val x = if (isLeft) -hidden else hidden
        scroller.translationX = x
        area.set(place)
        area.offset(x, 0f)
        invalidate()
    }

    /** The icons are already below the screen when it's pulled back, and only move a little. */
    private fun SideDockNotch.grow() {
        val way = (1 - progress) * place.width() * 0.3f
        scroller.translationX = if (isLeft) -way else way
        scroller.alpha = findContentAlpha(progress)
        update(reach, SideDockHandle.findStrip(context, height), progress, width)
        area.set(body)
        invalidate()
    }

    override fun drawChild(canvas: Canvas, child: View, drawingTime: Long): Boolean {
        if (notch == null || child !== scroller || progress >= 1f) return super.drawChild(canvas, child, drawingTime)
        val saved = canvas.save()
        canvas.clipPath(notch.outline)
        return super.drawChild(canvas, child, drawingTime).also { canvas.restoreToCount(saved) }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(ColorUtils.setAlphaComponent(Color.BLACK, (DIM * progress.coerceIn(0f, 1f) * 255).toInt()))
        if (progress <= 0f) return
        if (notch != null) return notch.draw(canvas)
        // Glass alone would show too much of the text of another app
        if (glass == null || !look.isOnWallpaper) canvas.drawRoundRect(area, radius, radius, paint)
        glass?.draw(canvas, area, radius, hasShadow = look.isOnWallpaper)
    }

    // Movement

    /** It has to stay the same one: the animation would never end with another one that it gets while it runs. */
    private val force = SpringForce(0f)

    private val spring = SpringAnimation(FloatValueHolder()).apply {
        spring = force
        minimumVisibleChange = 0.002f
        addUpdateListener { _, value, _ -> progress = value }
        addEndListener { _, isCanceled, value, _ -> if (!isCanceled && value <= 0.01f && isClosing) owner.onHidden() }
    }

    var isClosing = false
        private set

    private fun moveTo(target: Float, velocity: Float = 0f, follows: Boolean = false) {
        if (isCalm && !follows) return fadeTo(target)
        if (!ValueAnimator.areAnimatorsEnabled()) {
            spring.cancel()
            progress = target
            if (target == 0f && isClosing) post(owner::onHidden)
            return
        }
        if (!spring.isRunning) spring.setStartValue(progress).setStartVelocity(velocity / distance)
        force.setStiffness(if (follows) 2500f else 420f).setDampingRatio(if (follows || target == 0f) 1f else 0.72f)
        spring.animateToFinalPosition(target)
    }

    private val isCalm = LessMotion.isOn(context)

    /** It appears and disappears in its place. */
    private fun fadeTo(target: Float) {
        spring.cancel()
        if (target > 0f) {
            if (progress == 0f) alpha = 0f
            progress = target
            animate().alpha(1f).setDuration(FADE_MS).withEndAction(null)
        } else {
            animate().alpha(0f).setDuration(FADE_MS).withEndAction { if (isClosing) owner.onHidden() }
        }
    }

    fun show() {
        isClosing = false
        isOut = true
        // The place is only known after the layout
        post { moveTo(1f) }
    }

    fun hide(velocity: Float = 0f) {
        if (isClosing) return
        isClosing = true
        grid.chooseNothing()
        moveTo(0f, velocity)
    }

    // The finger that pulls the dock out can also choose an icon

    private var isOut = false
    private var outY = 0f
    private var isChoosing = false

    /** @param pulled how far the finger moved from the edge. [x] and [y] are where it is on the screen. */
    fun pull(pulled: Float, x: Float, y: Float) {
        if (isOut && findDistanceToEdge(x) < BACK_DP * density) {
            isOut = false
            isChoosing = false
            grid.chooseNothing()
        } else if (!isOut && pulled >= distance * OUT) {
            isOut = true
            outY = y
            vibration.playToken(MSDLToken.SWIPE_THRESHOLD_INDICATOR)
            moveTo(1f)
        }
        if (!isOut) return moveTo((pulled / distance).coerceIn(0f, 1f), follows = true)
        if (abs(y - outY) > grid.cellHeight * 0.45f) isChoosing = true
        if (isChoosing) choose(x, y)
    }

    private fun findDistanceToEdge(x: Float): Float {
        val left = IntArray(2).also(::getLocationOnScreen).first()
        return if (isLeft) x - left else left + width - x
    }

    private fun choose(x: Float, y: Float) {
        val screen = IntArray(2).also(::getLocationOnScreen)
        val isNear = x - screen[0] in place.left - NEAR_DP * density..place.right + NEAR_DP * density
        if (!isNear) return grid.chooseNothing()
        val column = (x - screen[0] - place.left - padding).coerceIn(0f, grid.width - 1f)
        val isNew = grid.choose(column, y - screen[1] - place.top - padding + scroller.scrollY)
        if (isNew) vibration.playToken(MSDLToken.DRAG_INDICATOR_DISCRETE)
    }

    /** @param velocity in the direction in which the dock comes out, in pixels per second. */
    fun release(velocity: Float) {
        if (grid.openChosen()) return
        val isShown = when {
            isOut -> true
            abs(velocity) > FLING_DP * density -> velocity > 0
            else -> progress > 0.4f
        }
        if (isShown) {
            isOut = true
            moveTo(1f, velocity)
        } else {
            hide(velocity)
        }
    }

    // Touches while the dock is out

    private var downX = 0f
    private var downY = 0f
    private var isPushing = false
    private var velocities: VelocityTracker? = null

    /** How far the finger pushed the dock back to the edge. */
    private fun findPush(ev: MotionEvent) = if (isLeft) downX - ev.rawX else ev.rawX - downX

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> startTouch(ev)
            MotionEvent.ACTION_MOVE -> if (!isPushing && findPush(ev) > slop && findPush(ev) > abs(ev.rawY - downY)) isPushing = true
        }
        return isPushing || !area.contains(ev.x, ev.y) && ev.actionMasked == MotionEvent.ACTION_DOWN
    }

    private fun startTouch(ev: MotionEvent) {
        downX = ev.rawX
        downY = ev.rawY
        isPushing = false
        velocities?.recycle()
        velocities = VelocityTracker.obtain()
    }

    @SuppressLint("ClickableViewAccessibility") // Back closes it as well
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        velocities?.addMovement(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> hide()

            MotionEvent.ACTION_MOVE -> {
                if (!isPushing && findPush(ev) > slop) isPushing = true
                if (isPushing && !isClosing) moveTo((1 - findPush(ev) / distance).coerceIn(0f, 1f), follows = true)
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (isPushing && !isClosing) {
                isPushing = false
                val velocity = velocities?.run {
                    computeCurrentVelocity(1000)
                    if (isLeft) xVelocity else -xVelocity
                } ?: 0f
                val isFling = abs(velocity) > FLING_DP * density
                if (if (isFling) velocity < 0 else progress < 0.7f) hide(velocity) else moveTo(1f, velocity)
            }
        }
        return true
    }

    // Moving icons

    private var floating: View? = null
    private var isOutside = false

    /** The [cell] itself is invisible as long as its place in the grid is empty. */
    private inner class LiftedCell(private val cell: View) : View(cell.context) {
        private val plate = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(look.color, 255) }

        override fun onDraw(canvas: Canvas) {
            // The color of the icon fits to the dock, and not to everything else
            if (isOutside) canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, plate)
            cell.draw(canvas)
        }
    }

    private inner class GridListener : SideDockGrid.Listener {
        override fun onOpen(item: SideDockItem, icon: View) = if (item.contents != null) setOpenFolder(item.action) else owner.open(item, icon)

        override fun onCloseFolder() = setOpenFolder(null)

        override fun onEdit() = owner.openSettings()

        override fun onLift(cell: View, x: Float, y: Float) {
            vibration.playToken(MSDLToken.LONG_PRESS)
            isOutside = false
            floating = LiftedCell(cell).apply {
                scaleX = 1.15f
                scaleY = 1.15f
            }.also { addView(it, LayoutParams(cell.width, cell.height)) }
            floating?.run {
                measure(MeasureSpec.makeMeasureSpec(cell.width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(cell.height, MeasureSpec.EXACTLY))
                layout(0, 0, cell.width, cell.height)
            }
            onMove(x, y)
        }

        override fun onMove(x: Float, y: Float) {
            val picture = floating ?: return
            val screen = IntArray(2).also(::getLocationOnScreen)
            picture.translationX = x - screen[0] - picture.width / 2f
            picture.translationY = y - screen[1] - picture.height / 2f
            val space = REMOVE_DP * density
            val isOutsideNow = x - screen[0] !in place.left - space..place.right + space || y - screen[1] !in place.top - space..place.bottom + space
            if (isOutsideNow == isOutside) return
            isOutside = isOutsideNow
            vibration.playToken(MSDLToken.DRAG_INDICATOR_DISCRETE)
            picture.invalidate()
            picture.animate().alpha(if (isOutside) 0.7f else 1f).scaleX(if (isOutside) 0.85f else 1.15f).scaleY(if (isOutside) 0.85f else 1.15f).setDuration(150)
        }

        override fun onDrop(): Boolean {
            floating?.let(::removeView)
            floating = null
            return isOutside
        }

        override fun onChange(old: List<SideDockItem>, new: List<SideDockItem>) {
            val left = new.map { it.action }.toSet()
            old.filter { it.action !in left }.forEach { Toast.makeText(context, context.getString(R.string.side_dock_removed, it.name), Toast.LENGTH_SHORT).show() }
            // The settings also have the ones that can't be shown now, for example because the app isn't installed
            val hidden = s.sideDockItems.value - old.map { it.action }.toSet()
            s.sideDockItems.set(new.map { it.action } + hidden)
            items = new
        }
    }

    private companion object {
        const val SHADOW_DP = 20

        /** How dark everything next to the dock gets. */
        const val DIM = 0.22f

        /** The part of the way after which the dock comes out on its own. */
        const val OUT = 0.5f

        /** So close to the edge the finger pushes the dock back. It has to get to the icons before. */
        const val BACK_DP = 10

        /** How far next to the icons the finger can be to choose one. */
        const val NEAR_DP = 36

        /** How far away from the dock an icon has to be dropped to remove it. */
        const val REMOVE_DP = 40
        const val FLING_DP = 400
        const val FADE_MS = 160L
    }
}
