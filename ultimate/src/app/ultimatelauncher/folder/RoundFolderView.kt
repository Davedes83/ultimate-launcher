package app.ultimatelauncher.folder

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.animation.doOnEnd
import androidx.core.view.ViewCompat
import app.ultimatelauncher.HomeScreenFade
import app.ultimatelauncher.ease.LessMotion
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.PageDots
import app.ultimatelauncher.widgets.popup.FolderWidgetView
import com.android.app.animation.Interpolators
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.BubbleTextView
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.apppairs.AppPairIcon
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.model.data.AppPairInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.touch.ItemClickHandler
import com.android.launcher3.views.BaseDragLayer
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * An open folder with its apps in a circle or an arc, right on the wallpaper. If there are too many of them for the
 * screen, the user swipes to the others. To move or rename something, the user goes from here to the usual grid.
 */
class RoundFolderView private constructor(
    private val launcher: Launcher,
    private val icon: FolderIcon,
    private val round: RoundPlaces,
    private val style: OpenFolderStyle,
    private val cell: Int,
    apps: List<ItemInfo>,
    /** The one with the folder around this one, which comes back when this one closes. */
    private val outer: RoundFolderView?,
) : AbstractFloatingView(launcher, null) {

    /** @property home where it is while its [page] is the current one. */
    private class App(val view: View, val page: Int, val index: Int, val home: PointF)

    private val density = resources.displayMetrics.density
    private val fade = HomeScreenFade(launcher)
    private val scrim = ColorDrawable(Color.BLACK)
    private val frame = FrameLayout(launcher)
    private val apps: List<App>
    private val title = TextView(launcher)
    private val dots = PageDots(density, Color.WHITE)
    private val editButton = ImageView(launcher)
    private val folderCenter = icon.findCenter(launcher)
    private var animator: ValueAnimator? = null
    private var progress = 0f

    /** Then the apps only fade in where they are. */
    private val isCalm = LessMotion.isOn(launcher)

    // More than one page

    private val lastPage = round.pages.lastIndex

    /** Which page is visible. It's between two pages while they move. */
    private var position = 0f
    private var pageAnimator: ValueAnimator? = null
    private var isDragging = false
    private var downX = 0f
    private var downY = 0f
    private var downPosition = 0f
    private val touchSlop = ViewConfiguration.get(launcher).scaledTouchSlop
    private var velocity: VelocityTracker? = null

    init {
        layoutParams = BaseDragLayer.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { ignoreInsets = true }
        background = scrim
        clipChildren = false
        frame.clipChildren = false
        setWillNotDraw(false)
        addView(frame, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        frame.setOnClickListener { close(true) }

        val places = round.pages.flatMapIndexed { page, places -> places.mapIndexed { index, place -> Triple(page, index, place) } }
        this.apps = apps.zip(places) { app, (page, index, place) -> App(addApp(app, place), page, index, place) }
        addTitle()
        addEditButton()
        ViewCompat.setAccessibilityPaneTitle(this, title.text)
        show(0f, isOpening = true)
    }

    private fun addApp(app: ItemInfo, place: PointF): View {
        if (app is FolderInfo) return addFolder(app, place)
        val view = checkNotNull(launcher.itemInflater.inflateItem(app, frame, Favorites.CONTAINER_DESKTOP))
        val name = if (view is AppPairIcon) view.titleTextView else view as BubbleTextView
        if (view is AppPairIcon) view.verifyHighRes() else name.verifyHighRes()
        // The wallpaper behind the open folder is dark, no matter what the home screen looks like
        name.setTextColor(Color.WHITE)
        view.setOnClickListener {
            ItemClickHandler.INSTANCE.onClick(it)
            // The app grows out of its icon, so that has to stay until the app covers it
            postDelayed({
                close(false)
                outer?.close(false)
            }, APP_OPEN_TIME)
        }
        view.setOnLongClickListener {
            openGrid()
            true
        }
        place(view, place.x - cell / 2, place.y - cell / 2, cell, cell)
        return view
    }

    private fun addFolder(folder: FolderInfo, place: PointF): View {
        val view = icon.folder.createInnerIcon(folder)
        view.folderName.setTextColor(Color.WHITE)
        view.setOnClickListener(ItemClickHandler.INSTANCE)
        view.setOnLongClickListener {
            openGrid()
            true
        }
        place(view, place.x - cell / 2, place.y - cell / 2, cell, cell)
        return view
    }

    /** Between the title and the apps. */
    private val dotsY: Float
        get() {
            val top = round.center.y - round.radius - cell * round.scale / 2
            return if (lastPage > 0) top - DOTS_HEIGHT * density / 2 else top + DOTS_HEIGHT * density / 2
        }

    private fun addTitle() {
        title.apply {
            text = icon.mInfo.title?.takeIf { it.isNotBlank() } ?: context.getString(R.string.unnamed_folder)
            textSize = 20f
            setTextColor(Color.WHITE)
            setShadowLayer(4 * density, 0f, density, 0x80000000.toInt())
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding((16 * density).toInt(), 0, (16 * density).toInt(), 0)
            setOnClickListener { openGrid() }
        }
        val height = TITLE_HEIGHT * density
        place(title, 0f, dotsY - DOTS_HEIGHT * density / 2 - height, MATCH_PARENT, height.toInt())
    }

    private fun addEditButton() {
        val size = 48 * density
        editButton.apply {
            setImageResource(R.drawable.ic_edit)
            setColorFilter(Color.WHITE)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = context.getString(R.string.open_folder_edit)
            setOnClickListener { openGrid() }
        }
        val width = launcher.dragLayer.width
        val x = (round.center.x - size / 2).coerceIn(8 * density, width - size - 8 * density)
        val y = if (round.center.x == width / 2f) round.center.y - size / 2 else round.center.y - size - 8 * density
        place(editButton, x, y, size.toInt(), size.toInt())
    }

    private fun place(view: View, x: Float, y: Float, width: Int, height: Int) {
        val lp = FrameLayout.LayoutParams(width, height, Gravity.TOP or Gravity.LEFT)
        lp.leftMargin = x.roundToInt()
        lp.topMargin = y.roundToInt()
        frame.addView(view, lp)
    }

    private fun openGrid() {
        close(false)
        outer?.close(false)
        val outerFolder = icon.outerFolder
        if (outerFolder == null) icon.folder.animateOpen() else outerFolder.animateOpenWith(icon.mInfo)
    }

    private fun open() {
        mIsOpen = true
        launcher.dragLayer.addView(this)
        animate(1f, OPEN_DURATION)
    }

    override fun handleClose(animate: Boolean) {
        if (!mIsOpen) return
        mIsOpen = false
        pageAnimator?.cancel()
        if (animate) {
            animate(0f, CLOSE_DURATION)
        } else {
            animator?.cancel()
            launcher.dragLayer.removeView(this)
        }
    }

    private fun animate(end: Float, duration: Long) {
        animator?.cancel()
        val isOpening = end == 1f
        val speed = UltimateSettings.get(context).folderAnimationSpeed.value
        animator = ValueAnimator.ofFloat(progress, end).apply {
            this.duration = max(1, duration + speed.extraTime)
            interpolator = Interpolators.LINEAR
            addUpdateListener { show(it.animatedValue as Float, isOpening) }
            if (!isOpening) doOnEnd { launcher.dragLayer.removeView(this@RoundFolderView) }
            start()
        }
    }

    /** The apps fly out of the folder one after the other, and back all at once. */
    private fun show(progress: Float, isOpening: Boolean) {
        this.progress = progress
        val background = Interpolators.EMPHASIZED_DECELERATE.getInterpolation(min(1f, progress * 1.4f))
        if (outer == null) {
            fade.alpha = 1 - background
            scrim.alpha = (background * SCRIM_ALPHA).toInt()
        } else {
            // It's already dark
            scrim.alpha = 0
            outer.setBehind(background)
        }
        title.alpha = background
        editButton.alpha = background
        apps.forEach { app ->
            val delay = if (isOpening) STAGGER * app.index / round.pages[app.page].size else 0f
            val own = ((progress - delay) / (1 - if (isOpening) STAGGER else 0f)).coerceIn(0f, 1f)
            val moved = if (isCalm) {
                1f
            } else if (isOpening) {
                OVERSHOOT.getInterpolation(own)
            } else {
                Interpolators.EMPHASIZED_DECELERATE.getInterpolation(own)
            }
            val distance = app.page - position
            val place = if (distance == 0f || isCalm) app.home else app.home.roll(distance)
            val view = app.view
            view.translationX = place.x + (folderCenter.x - place.x) * (1 - moved) - app.home.x
            view.translationY = place.y + (folderCenter.y - place.y) * (1 - moved) - app.home.y
            view.scaleX = (0.3f + 0.7f * moved) * round.scale
            view.scaleY = view.scaleX
            view.alpha = if (isCalm) own * (1 - abs(distance)).coerceAtLeast(0f) else min(1f, own * 3)
            view.visibility = if (abs(distance) < 1) VISIBLE else INVISIBLE
        }
        invalidate()
    }

    /** Makes room for a folder in this one. */
    private fun setBehind(progress: Float) {
        frame.alpha = 1 - progress
        invalidate()
    }

    // More than one page

    /** Where an app is while its page is this many pages away. An arc turns around its corner, and a circle rolls like a wheel. */
    private fun PointF.roll(pages: Float): PointF {
        val center = round.center
        val angle = Math.toRadians((pages * if (style == OpenFolderStyle.ARC) 90f else ROLL).toDouble())
        val moved = if (style == OpenFolderStyle.ARC) 0f else pages * width
        val dx = x - center.x
        val dy = y - center.y
        return PointF(center.x + moved + (dx * cos(angle) - dy * sin(angle)).toFloat(), center.y + (dx * sin(angle) + dy * cos(angle)).toFloat())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (lastPage == 0) return
        val layer = canvas.saveLayerAlpha(null, (title.alpha * frame.alpha * 255).toInt())
        dots.draw(canvas, title.left + title.width / 2f, dotsY, title.width * 0.8f, round.pages.size, position, isRtl = false)
        canvas.restoreToCount(layer)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (lastPage == 0) return super.onInterceptTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) startTouch(ev)
        if (ev.actionMasked == MotionEvent.ACTION_MOVE) startDragging(ev)
        return isDragging
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (lastPage == 0) return super.onTouchEvent(ev)
        velocity?.addMovement(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> startTouch(ev)

            MotionEvent.ACTION_MOVE -> {
                startDragging(ev)
                if (isDragging) follow(ev)
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (isDragging) stopDragging()
        }
        return true
    }

    private fun startTouch(ev: MotionEvent) {
        isDragging = false
        downX = ev.x
        downY = ev.y
        velocity?.recycle()
        velocity = VelocityTracker.obtain().also { it.addMovement(ev) }
    }

    private fun startDragging(ev: MotionEvent) {
        if (isDragging || !mIsOpen || hypot(ev.x - downX, ev.y - downY) < touchSlop) return
        isDragging = true
        pageAnimator?.cancel()
        // It moves from here on and doesn't jump
        downX = ev.x
        downY = ev.y
        downPosition = position
        frame.parent.requestDisallowInterceptTouchEvent(true)
    }

    /** How many pages it is from the place where the finger came down to this one. */
    private fun findPages(x: Float, y: Float): Float {
        if (style != OpenFolderStyle.ARC) return (downX - x) / (width * 0.7f)
        fun angle(x: Float, y: Float) = atan2(y - round.center.y, x - round.center.x)
        // At the corner itself, there's no angle
        val turn = Math.toDegrees((angle(downX, downY) - angle(x, y)).toDouble()).let {
            if (it > 180) {
                it - 360
            } else if (it < -180) {
                it + 360
            } else {
                it
            }
        }
        return (turn / 70).toFloat()
    }

    private fun follow(ev: MotionEvent) {
        val wanted = downPosition + findPages(ev.x, ev.y)
        val inside = wanted.coerceIn(0f, lastPage.toFloat())
        move(inside + (wanted - inside).coerceIn(-1f, 1f) * 0.2f)
    }

    private fun stopDragging() {
        isDragging = false
        val speed = velocity?.run {
            computeCurrentVelocity(1000)
            // On an arc, up is as good as to the side
            if (style == OpenFolderStyle.ARC && abs(yVelocity) > abs(xVelocity)) (if (round.center.x > 0) -yVelocity else yVelocity) else xVelocity
        } ?: 0f
        val isFast = abs(speed) > FAST * density
        moveTo(
            if (!isFast) {
                position.roundToInt()
            } else if (speed < 0) {
                floor(position).toInt() + 1
            } else {
                ceil(position).toInt() - 1
            },
        )
    }

    private fun move(position: Float) {
        this.position = position
        show(progress, isOpening = true)
    }

    private fun moveTo(page: Int) {
        val target = page.coerceIn(0, lastPage)
        pageAnimator?.cancel()
        pageAnimator = ValueAnimator.ofFloat(position, target.toFloat()).apply {
            duration = PAGE_DURATION
            interpolator = Interpolators.EMPHASIZED_DECELERATE
            addUpdateListener { move(it.animatedValue as Float) }
            start()
        }
        @Suppress("DEPRECATION") // There's no other way to say something that isn't visible
        announceForAccessibility(resources.getString(R.string.default_scroll_format, target + 1, lastPage + 1))
    }

    override fun getAccessibilityClassName(): CharSequence = "androidx.viewpager.widget.ViewPager"

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (lastPage == 0) return
        val page = position.roundToInt()
        info.isScrollable = true
        if (page < lastPage) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
        if (page > 0) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val change = when (action) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> 1
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> -1
            else -> return super.performAccessibilityAction(action, arguments)
        }
        val page = position.roundToInt() + change
        if (page !in 0..lastPage) return false
        moveTo(page)
        return true
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        mIsOpen = false
        animator?.cancel()
        pageAnimator?.cancel()
        velocity?.recycle()
        velocity = null
        if (outer == null) fade.alpha = 1f else outer.setBehind(0f)
    }

    override fun isOfType(type: Int) = type and TYPE_COMPOSE_VIEW != 0

    override fun onControllerInterceptTouchEvent(ev: MotionEvent) = false

    companion object {
        private const val OPEN_DURATION = 460L
        private const val CLOSE_DURATION = 220L
        private const val APP_OPEN_TIME = 600L
        private const val STAGGER = 0.35f
        private const val SCRIM_ALPHA = 0x73
        private const val TITLE_HEIGHT = 48
        private const val DOTS_HEIGHT = 20
        private const val PAGE_DURATION = 420L

        /** How far a circle turns until the next one is there, in degrees. */
        private const val ROLL = 100f

        /** In dp per second. */
        private const val FAST = 350
        private val OVERSHOOT = OvershootInterpolator(1.1f)

        private fun FolderIcon.findCenter(launcher: Launcher): PointF {
            val preview = Rect()
            getPreviewBounds(preview)
            val position = Rect()
            val scale = launcher.dragLayer.getDescendantRectRelativeToSelf(this, position)
            return PointF(position.left + preview.exactCenterX() * scale, position.top + preview.exactCenterY() * scale)
        }

        /** @return whether the folder is open now. If not, it has to open as a grid. */
        @JvmStatic
        fun open(icon: FolderIcon): Boolean {
            val launcher = icon.getActivity() as? Launcher ?: return false
            val style = UltimateSettings.get(launcher).openFolderStyle.value
            if (style == OpenFolderStyle.GRID || !launcher.isInState(LauncherState.NORMAL)) return false
            val apps = FolderSorting.sort(launcher, icon.mInfo).filter { it is WorkspaceItemInfo || it is AppPairInfo || it is FolderInfo }
            if (apps.isEmpty()) return false
            // It opens like the folder around it
            val outer = if (icon.outerFolder == null) null else getOpenView<RoundFolderView>(launcher, TYPE_COMPOSE_VIEW) ?: return false

            // The widget of a folder is only in the grid
            if (FolderWidgetView.getWidget(launcher, icon.mInfo.id) != null) return false

            val grid = launcher.deviceProfile
            val density = launcher.resources.displayMetrics.density
            val cell = max(grid.iconSizePx + grid.iconDrawablePaddingPx + grid.iconTextSizePx * 1.6f, grid.iconSizePx * 1.35f)
            val width = launcher.dragLayer.width.toFloat()
            val top = grid.insets.top + TITLE_HEIGHT * density
            val bottom = launcher.dragLayer.height - grid.insets.bottom - 8 * density
            val center = icon.findCenter(launcher)
            fun arrange(top: Float) = if (style == OpenFolderStyle.CIRCLE) {
                RoundPlacement.circle(apps.size, width, top, bottom, cell, center.y)
            } else {
                RoundPlacement.arc(apps.size, width, top, bottom, cell, isRight = center.x >= width / 2)
            }
            // The dots for the pages need some room too
            val round = arrange(top)?.let { if (it.pages.size > 1) arrange(top + DOTS_HEIGHT * density) else it } ?: return false
            if (outer == null) closeAllOpenViews(launcher)
            RoundFolderView(launcher, icon, round, style, cell.roundToInt(), apps, outer).open()
            return true
        }
    }
}
