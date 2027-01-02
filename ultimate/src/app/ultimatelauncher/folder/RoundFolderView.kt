package app.ultimatelauncher.folder

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.animation.doOnEnd
import androidx.core.view.ViewCompat
import androidx.core.view.updateLayoutParams
import app.ultimatelauncher.HomeScreenFade
import app.ultimatelauncher.ease.LessMotion
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.PageDots
import app.ultimatelauncher.widgets.popup.FolderWidgetView
import app.ultimatelauncher.widgets.popup.FolderWidgets
import com.android.app.animation.Interpolators
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.BubbleTextView
import com.android.launcher3.DropTarget
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.apppairs.AppPairIcon
import com.android.launcher3.dragndrop.DragController
import com.android.launcher3.dragndrop.DragOptions
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.model.data.AppPairInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.popup.PopupContainerWithArrow
import com.android.launcher3.touch.ItemClickHandler
import com.android.launcher3.views.BaseDragLayer
import java.util.IdentityHashMap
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
 * An open folder with its apps in a circle, an arc or in rows over the whole screen, right on the wallpaper. If there are too many of them for the
 * screen, the user swipes to the others. What's held can be dragged onto something else, to another place or to the home screen.
 */
class RoundFolderView private constructor(
    private val launcher: Launcher,
    private val icon: FolderIcon,
    private var arrangement: Arrangement,
    private val style: OpenFolderStyle,
    private val cell: Int,
    items: List<ItemInfo>,
    private val widget: FolderWidgetView?,
    /** Finds places for this number of things, next to the widget as it is now. */
    private val arrange: (Int) -> Arrangement?,
    /** The one with the folder around this one, which comes back when this one closes. */
    private val outer: RoundFolderView?,
) : AbstractFloatingView(launcher, null) {

    /** @property widget where the widget is, if there is one. */
    private class Arrangement(val round: RoundPlaces, val widget: Rect?)

    /** @property home where it is while its [page] is the current one. */
    private class Place(val page: Int, val index: Int, val home: PointF)

    /** @property start where the view was put at first. From there on, it's only moved. */
    private class App(val item: ItemInfo, val view: View, val start: PointF, var place: Place) {
        /** Where it comes from while everything moves to new places. */
        var from: PointF? = null
        val center get() = PointF(start.x + view.translationX, start.y + view.translationY)
    }

    /**
     * What the finger holds.
     *
     * @property home where it was.
     * @property center where it is now.
     * @property hasMoved is false as long as the finger is where it was, and only the menu is open.
     */
    private class Carried(val app: App, val downX: Float, val downY: Float) {
        val home = app.center
        val center = app.center
        var hasMoved = false
        var target: App? = null
        var isOnHome = false
        var isAtEdge = false
    }

    private val round get() = arrangement.round

    private val density = resources.displayMetrics.density
    private val fade = HomeScreenFade(launcher)
    private val scrim = ColorDrawable(Color.BLACK)
    private val frame = FrameLayout(launcher)
    private var apps: List<App>
    private val title = TextView(launcher)
    private val dots = PageDots(density, Color.WHITE)
    private val editButton = ImageView(launcher)
    private val folderCenter = icon.findCenter(launcher)
    private var animator: ValueAnimator? = null
    private var progress = 0f

    /** Then the apps only fade in where they are. */
    private val isCalm = LessMotion.isOn(launcher)

    // More than one page

    private val lastPage get() = round.pages.lastIndex

    /** Which page is visible. It's between two pages while they move. */
    private var position = 0f
    private var pageAnimator: ValueAnimator? = null
    private var isDragging = false

    /** A swipe there is for the widget. */
    private var isOnWidget = false

    /** The touch only ended changing the size of the widget. */
    private var isTouchUsed = false
    private var downX = 0f
    private var downY = 0f
    private var downPosition = 0f
    private val touchSlop = ViewConfiguration.get(launcher).scaledTouchSlop
    private var velocity: VelocityTracker? = null

    // Dragging something

    private var carried: Carried? = null
    private var isFingerDown = false
    private var fingerX = 0f
    private var fingerY = 0f

    /** How far everything is on the way to its new place. */
    private var settled = 1f
    private var settleAnimator: ValueAnimator? = null
    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PLATE }
    private val iconBounds = Rect()
    private val turnPage = Runnable { turnPageAtEdge() }

    /** Something from the menu is dragged to the home screen. */
    private val dragListener = object : DragController.DragListener {
        override fun onDragStart(dragObject: DropTarget.DragObject, options: DragOptions) {
            close(false)
            outer?.close(false)
        }

        override fun onDragEnd() = Unit
    }

    init {
        layoutParams = BaseDragLayer.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { ignoreInsets = true }
        background = scrim
        clipChildren = false
        frame.clipChildren = false
        setWillNotDraw(false)
        addView(frame, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        frame.setOnClickListener { close(true) }

        apps = items.zip(round.getPlaces(), ::createApp)
        addTitle()
        addEditButton()
        widget?.let(::addWidget)
        placeAroundApps()
        ViewCompat.setAccessibilityPaneTitle(this, title.text)
        show(0f, isOpening = true)
    }

    private fun RoundPlaces.getPlaces() = pages.flatMapIndexed { page, places -> places.mapIndexed { index, place -> Place(page, index, place) } }

    private fun createApp(item: ItemInfo, place: Place) = App(item, addApp(item, place.home), place.home, place)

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
        view.setOnLongClickListener(::hold)
        place(view, place.x - cell / 2, place.y - cell / 2, cell, cell)
        return view
    }

    private fun addFolder(folder: FolderInfo, place: PointF): View {
        val view = icon.folder.createInnerIcon(folder)
        view.folderName.setTextColor(Color.WHITE)
        view.setOnClickListener(ItemClickHandler.INSTANCE)
        view.setOnLongClickListener(::hold)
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
            text = findName()
            textSize = 20f
            setTextColor(Color.WHITE)
            setShadowLayer(4 * density, 0f, density, 0x80000000.toInt())
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding((16 * density).toInt(), 0, (16 * density).toInt(), 0)
            setOnClickListener { openGrid() }
        }
        // Only as wide as the name, because a tap beside it closes the folder
        frame.addView(title, FrameLayout.LayoutParams(WRAP_CONTENT, (TITLE_HEIGHT * density).toInt(), Gravity.TOP or Gravity.CENTER_HORIZONTAL))
    }

    private fun findName() = icon.mInfo.title?.takeIf { it.isNotBlank() } ?: context.getString(R.string.unnamed_folder)

    private fun addEditButton() {
        editButton.apply {
            setImageResource(R.drawable.ic_edit)
            setColorFilter(Color.WHITE)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = context.getString(R.string.open_folder_edit)
            setOnClickListener { openGrid() }
        }
        val size = (EDIT_SIZE * density).toInt()
        place(editButton, 0f, 0f, size, size)
    }

    /** Puts the title, the button and the widget where they belong. */
    private fun placeAroundApps() {
        val titleTop = dotsY - DOTS_HEIGHT * density / 2 - TITLE_HEIGHT * density
        title.updateLayoutParams<FrameLayout.LayoutParams> { topMargin = titleTop.roundToInt() }
        val button = findEditButton(titleTop)
        editButton.updateLayoutParams<FrameLayout.LayoutParams> {
            leftMargin = button.x.roundToInt()
            topMargin = button.y.roundToInt()
        }
        val place = arrangement.widget ?: return
        widget?.updateLayoutParams<FrameLayout.LayoutParams> {
            width = place.width()
            height = place.height()
            leftMargin = place.left
            topMargin = place.top
        }
    }

    private fun findEditButton(titleTop: Float): PointF {
        val size = EDIT_SIZE * density
        val width = launcher.dragLayer.width
        if (style == OpenFolderStyle.FULL_SCREEN) {
            // At the end of the line with the title
            val side = (8 * density).let { if (Utilities.isRtl(resources)) it else width - size - it }
            return PointF(side, titleTop)
        }
        val x = (round.center.x - size / 2).coerceIn(8 * density, width - size - 8 * density)
        val y = if (round.center.x == width / 2f) round.center.y - size / 2 else round.center.y - size - 8 * density
        return PointF(x, y)
    }

    private fun addWidget(widget: FolderWidgetView) {
        place(widget, 0f, 0f, 0, 0)
        // It's always at the top of the screen
        widget.isAboveFolder = false
        widget.setOnHold { if (mIsOpen) widget.startResizing(::arrangeAgain) }
    }

    /** The widget has another size, and the apps use the space that is left. */
    private fun arrangeAgain() {
        arrangement = arrange(apps.size) ?: return
        apps.zip(round.getPlaces()) { app, place -> app.place = place }
        pageAnimator?.cancel()
        position = position.roundToInt().coerceAtMost(lastPage).toFloat()
        placeAroundApps()
        show(progress, isOpening = true)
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
        widget?.showNext()
        launcher.dragLayer.addView(this)
        launcher.dragController.addDragListener(dragListener)
        animate(1f, OPEN_DURATION)
    }

    override fun handleClose(animate: Boolean) {
        if (!mIsOpen) return
        mIsOpen = false
        widget?.stopResizing()
        pageAnimator?.cancel()
        stopCarrying()
        finishSettling()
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
        widget?.alpha = background
        apps.forEach { app ->
            if (carried?.takeIf { it.hasMoved }?.app === app) return@forEach showCarried(app)
            val home = app.place.home
            val delay = if (isOpening) STAGGER * app.place.index / round.pages[app.place.page].size else 0f
            val own = ((progress - delay) / (1 - if (isOpening) STAGGER else 0f)).coerceIn(0f, 1f)
            val moved = if (isCalm) {
                1f
            } else if (isOpening) {
                OVERSHOOT.getInterpolation(own)
            } else {
                Interpolators.EMPHASIZED_DECELERATE.getInterpolation(own)
            }
            val distance = app.place.page - position
            val place = if (distance == 0f || isCalm) home else home.roll(distance)
            val view = app.view
            view.translationX = place.x + (folderCenter.x - place.x) * (1 - moved) - app.start.x
            view.translationY = place.y + (folderCenter.y - place.y) * (1 - moved) - app.start.y
            view.scaleX = (0.3f + 0.7f * moved) * round.scale
            view.scaleY = view.scaleX
            view.alpha = if (isCalm) own * (1 - abs(distance)).coerceAtLeast(0f) else min(1f, own * 3)
            view.visibility = if (abs(distance) < 1) VISIBLE else INVISIBLE
            val from = app.from
            if (from != null && settled < 1) {
                view.translationX = lerp(from.x - app.start.x, view.translationX, settled)
                view.translationY = lerp(from.y - app.start.y, view.translationY, settled)
            }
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
        if (style == OpenFolderStyle.FULL_SCREEN) return PointF(x + pages * width * if (Utilities.isRtl(resources)) -1 else 1, y)
        val center = round.center
        val angle = Math.toRadians((pages * if (style == OpenFolderStyle.ARC) 90f else ROLL).toDouble())
        val moved = if (style == OpenFolderStyle.ARC) 0f else pages * width
        val dx = x - center.x
        val dy = y - center.y
        return PointF(center.x + moved + (dx * cos(angle) - dy * sin(angle)).toFloat(), center.y + (dx * sin(angle) + dy * cos(angle)).toFloat())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        carried?.target?.let { drawPlate(canvas, it) }
        if (lastPage == 0) return
        val layer = canvas.saveLayerAlpha(null, (title.alpha * frame.alpha * 255).toInt())
        dots.draw(canvas, width / 2f, dotsY, width * 0.8f, round.pages.size, position, isRtl = style == OpenFolderStyle.FULL_SCREEN && Utilities.isRtl(resources))
        canvas.restoreToCount(layer)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (followCarried(ev)) return true
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            isTouchUsed = false
            if (widget?.isResizing == true && arrangement.widget?.contains(ev.x.toInt(), ev.y.toInt()) != true) {
                // The first touch somewhere else only ends it, and doesn't open or close anything
                if (!widget.startsBeside(ev)) widget.stopResizing()
                isTouchUsed = true
                return true
            }
        }
        if (lastPage == 0) return super.onInterceptTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) startTouch(ev)
        if (ev.actionMasked == MotionEvent.ACTION_MOVE) startDragging(ev)
        return isDragging
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (followCarried(ev)) return true
        if (isTouchUsed) {
            widget?.onTouchBeside(ev)
            return true
        }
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
        isOnWidget = arrangement.widget?.contains(ev.x.toInt(), ev.y.toInt()) == true
        downX = ev.x
        downY = ev.y
        velocity?.recycle()
        velocity = VelocityTracker.obtain().also { it.addMovement(ev) }
    }

    private fun startDragging(ev: MotionEvent) {
        if (isDragging || isOnWidget || !mIsOpen || hypot(ev.x - downX, ev.y - downY) < touchSlop) return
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
        if (style == OpenFolderStyle.FULL_SCREEN) return (if (Utilities.isRtl(resources)) x - downX else downX - x) / width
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
            if (style == OpenFolderStyle.ARC && abs(yVelocity) > abs(xVelocity)) (if (round.center.x > 0) -yVelocity else yVelocity) else if (style == OpenFolderStyle.FULL_SCREEN && Utilities.isRtl(resources)) -xVelocity else xVelocity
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

    // Dragging something

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        isFingerDown = ev.actionMasked != MotionEvent.ACTION_UP && ev.actionMasked != MotionEvent.ACTION_CANCEL
        fingerX = ev.x
        fingerY = ev.y
        return super.dispatchTouchEvent(ev)
    }

    /** Shows the menu of a [view]. It closes again if the finger moves on, and then the view goes with it. */
    private fun hold(view: View): Boolean {
        if (!mIsOpen || launcher.isWorkspaceLoading) return true
        val app = apps.find { it.view === view } ?: return true
        if (view is FolderIcon) FolderMenu.show(view) else if (view is BubbleTextView) PopupContainerWithArrow.showForIcon(view)
        // A screen reader only wants the menu
        if (!isFingerDown || UltimateSettings.get(context).lockHomeScreen.value) return true
        finishSettling()
        carried = Carried(app, fingerX, fingerY)
        // From here on, this view gets the touches, and nobody around it
        parent.requestDisallowInterceptTouchEvent(true)
        return true
    }

    /** @return whether the touch is for what's held. */
    private fun followCarried(ev: MotionEvent): Boolean {
        val held = carried ?: return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> carry(held, ev.x, ev.y)
            MotionEvent.ACTION_UP -> drop(held)
            MotionEvent.ACTION_CANCEL -> putBack(held)
        }
        return true
    }

    private fun carry(held: Carried, x: Float, y: Float) {
        if (!held.hasMoved) {
            if (hypot(x - held.downX, y - held.downY) < resources.getDimension(R.dimen.deep_shortcuts_start_drag_threshold)) return
            held.hasMoved = true
            held.app.view.z = 1f
            closeOpenViews(launcher, true, TYPE_ACTION_POPUP or TYPE_OPTIONS_POPUP)
            showHomeTarget(true)
        }
        held.center.set(held.home.x + x - held.downX, held.home.y + y - held.downY)
        held.isOnHome = isOnTitle(x, y)
        held.target = if (held.isOnHome) null else findTarget(held)
        (title.background as? GradientDrawable)?.setColor(if (held.isOnHome) PLATE_ACTIVE else PLATE)
        val isAtEdge = lastPage > 0 && !held.isOnHome && (x < EDGE * density || x > width - EDGE * density)
        if (isAtEdge != held.isAtEdge) {
            held.isAtEdge = isAtEdge
            removeCallbacks(turnPage)
            if (isAtEdge) postDelayed(turnPage, EDGE_TIME)
        }
        showCarried(held.app)
        invalidate()
    }

    private fun showCarried(app: App) = app.view.run {
        val center = carried?.center ?: return
        translationX = center.x - app.start.x
        translationY = center.y - app.start.y
        scaleX = round.scale * CARRIED_SCALE
        scaleY = scaleX
        alpha = 1f
        visibility = VISIBLE
    }

    private fun lerp(from: Float, to: Float, part: Float) = from + (to - from) * part

    private fun turnPageAtEdge() {
        val held = carried ?: return
        val isForward = (fingerX > width / 2f) != (style == OpenFolderStyle.FULL_SCREEN && Utilities.isRtl(resources))
        val page = position.roundToInt() + if (isForward) 1 else -1
        if (page !in 0..lastPage) return
        held.target = null
        moveTo(page)
        // If the finger stays there, it goes on
        postDelayed(turnPage, PAGE_DURATION + EDGE_TIME)
    }

    private fun isOnTitle(x: Float, y: Float): Boolean {
        val space = 12 * density
        return x > title.left - space && x < title.right + space && y > title.top - space && y < title.bottom + space
    }

    /** The folder or app that takes what's [held], if it's dropped now. */
    private fun findTarget(held: Carried): App? {
        if (pageAnimator?.isRunning == true) return null
        val page = position.roundToInt()
        fun distance(app: App) = app.center.let { hypot(it.x - held.center.x, it.y - held.center.y) }
        val closest = apps.filter { it !== held.app && it.place.page == page }.minByOrNull(::distance) ?: return null
        return closest.takeIf { distance(it) < launcher.deviceProfile.iconSizePx * round.scale * REACH && canTake(it.item, held.app.item) }
    }

    private fun canTake(target: ItemInfo, item: ItemInfo) = when (target) {
        is FolderInfo -> InnerFolders.accepts(context, target, item)
        is WorkspaceItemInfo -> InnerFolders.canCreate(context, icon.mInfo, item)
        else -> false
    }

    /** Behind the icon that takes what's held. */
    private fun drawPlate(canvas: Canvas, target: App) {
        val view = target.view
        if (view is FolderIcon) view.getPreviewBounds(iconBounds) else (view as? BubbleTextView ?: return).getIconBounds(iconBounds)
        val x = target.center.x + (iconBounds.exactCenterX() - view.width / 2f) * view.scaleX
        val y = target.center.y + (iconBounds.exactCenterY() - view.height / 2f) * view.scaleY
        canvas.drawCircle(x, y, iconBounds.width() * view.scaleX * 0.72f, platePaint)
    }

    /** While something is held, the place of the title takes it to the home screen. */
    private fun showHomeTarget(isVisible: Boolean) {
        title.text = if (isVisible) context.getString(R.string.action_move_to_workspace) else findName()
        title.background = if (!isVisible) {
            null
        } else {
            GradientDrawable().apply {
                cornerRadius = TITLE_HEIGHT * density / 2
                setColor(PLATE)
            }
        }
        editButton.visibility = if (isVisible) INVISIBLE else VISIBLE
    }

    private fun stopCarrying() {
        removeCallbacks(turnPage)
        if (carried?.hasMoved == true) showHomeTarget(false)
        carried = null
    }

    private fun putBack(held: Carried) {
        stopCarrying()
        if (!held.hasMoved) return
        held.app.from = held.center
        settle()
    }

    private fun drop(held: Carried) {
        val folder = icon.folder
        val item = held.app.item
        val target = held.target
        val rank = if (held.hasMoved && target == null && !held.isOnHome) findRank(held) else null
        if (held.isOnHome && InnerFolders.moveToHome(launcher, folder, item)) {
            stopCarrying()
            close(true)
            outer?.close(true)
            return
        }
        if (target == null && rank == null) return putBack(held)
        stopCarrying()
        held.app.from = held.center
        var created: FolderInfo? = null
        when (val other = target?.item) {
            null -> folder.moveFolderContent(item, folder.info.getContents().indexOf(apps[checkNotNull(rank)].item))
            is FolderInfo -> InnerFolders.put(folder, other, item)
            else -> created = InnerFolders.combine(folder, other, item)
        }
        update()
        if (created != null) InnerFolders.suggestName(folder, created)
    }

    /** The place in the folder that is the closest to what's [held], or null if it can't go there. */
    private fun findRank(held: Carried): Int? {
        if (FolderSorting.isSorted(context, icon.mInfo)) return null
        val rank = round.findClosest(position.roundToInt(), held.center, cell.toFloat()) ?: if (isBehindLast(held.center)) apps.lastIndex else return null
        return rank.takeIf { apps.getOrNull(it) !== held.app && it < apps.size }
    }

    /** In the empty space after the last row, or at its end. */
    private fun isBehindLast(point: PointF) = style == OpenFolderStyle.FULL_SCREEN && position.roundToInt() == lastPage && point.y > round.pages.last().last().y - cell / 2

    /** Shows what's in the folder now. */
    private fun update() {
        val items = if (icon.folder.isDestroyed) emptyList() else findItems(launcher, icon)
        arrangement = (if (items.isEmpty()) null else arrange(items.size)) ?: return close(true)
        pageAnimator?.cancel()
        position = position.roundToInt().coerceAtMost(lastPage).toFloat()
        val old = IdentityHashMap<ItemInfo, App>()
        apps.forEach { old[it.item] = it }
        apps = items.zip(round.getPlaces()) { item, place ->
            val known = old[item]
            val from = known?.from ?: known?.takeIf { it.view.visibility == VISIBLE }?.center
            // A folder has to show what was added
            val app = if (known == null || item is FolderInfo) createApp(item, place) else old.remove(item)!!.also { it.place = place }
            app.also { it.from = from }
        }
        old.values.forEach { frame.removeView(it.view) }
        placeAroundApps()
        settle()
    }

    /** Everything moves to its place. */
    private fun settle() {
        settleAnimator?.cancel()
        settled = 0f
        settleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (isCalm) 1 else SETTLE_DURATION
            interpolator = Interpolators.EMPHASIZED_DECELERATE
            addUpdateListener {
                settled = it.animatedValue as Float
                show(progress, isOpening = true)
            }
            doOnEnd { finishSettling() }
            start()
        }
        show(progress, isOpening = true)
    }

    private fun finishSettling() {
        settled = 1f
        settleAnimator?.apply {
            settleAnimator = null
            removeAllListeners()
            cancel()
        }
        apps.forEach {
            it.from = null
            it.view.z = 0f
        }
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
        stopCarrying()
        finishSettling()
        launcher.dragController.removeDragListener(dragListener)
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
        private const val EDIT_SIZE = 48

        /** Around the widget. */
        private const val SIDE = 12

        /** By how much the widget gets lower until the apps have enough space. */
        private const val STEP = 16
        private const val PAGE_DURATION = 420L

        /** How far a circle turns until the next one is there, in degrees. */
        private const val ROLL = 100f

        private const val SETTLE_DURATION = 320L

        /** How close to the edge of the screen something has to be to get to the next page, in dp, and for how long. */
        private const val EDGE = 24
        private const val EDGE_TIME = 500L
        private const val CARRIED_SCALE = 1.1f

        /** How close two icons have to be to become a folder, as a part of their size. */
        private const val REACH = 0.55f
        private const val PLATE = 0x40FFFFFF
        private const val PLATE_ACTIVE = 0x99FFFFFF.toInt()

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

        /** The widget is at the top of the [area]. The apps get at least half of it, or more if they need it. Null if there isn't enough space. */
        private fun arrangeWith(view: FolderWidgetView, area: Rect, density: Float, arrangeApps: (top: Float) -> RoundPlaces?): Arrangement? {
            val least = (FolderWidgets.MIN_HEIGHT_DP * density).toInt()
            val space = area.height() / 2
            if (space < least) return null
            val width = min(view.wantedSize.width, area.width())
            val left = area.centerX() - width / 2
            var height = min(view.wantedSize.height, space)
            while (true) {
                val place = Rect(left, area.top, left + width, area.top + height)
                arrangeApps(place.bottom + (SIDE + TITLE_HEIGHT) * density)?.let { return Arrangement(it, place) }
                if (height <= least) return null
                height = max(least, height - (STEP * density).toInt())
            }
        }

        private fun findItems(launcher: Launcher, icon: FolderIcon) = FolderSorting.sort(launcher, icon.mInfo).filter { it is WorkspaceItemInfo || it is AppPairInfo || it is FolderInfo }

        /** @return whether the folder is open now. If not, it has to open as a grid. */
        @JvmStatic
        fun open(icon: FolderIcon): Boolean {
            val launcher = icon.getActivity() as? Launcher ?: return false
            val style = UltimateSettings.get(launcher).openFolderStyle.value
            if (style == OpenFolderStyle.GRID || !launcher.isInState(LauncherState.NORMAL)) return false
            val apps = findItems(launcher, icon)
            if (apps.isEmpty()) return false
            // It opens like the folder around it
            val outer = if (icon.outerFolder == null) null else getOpenView<RoundFolderView>(launcher, TYPE_COMPOSE_VIEW) ?: return false

            val grid = launcher.deviceProfile
            val density = launcher.resources.displayMetrics.density
            val cell = max(grid.iconSizePx + grid.iconDrawablePaddingPx + grid.iconTextSizePx * 1.6f, grid.iconSizePx * 1.35f)
            val width = launcher.dragLayer.width.toFloat()
            val top = grid.insets.top + TITLE_HEIGHT * density
            val bottom = launcher.dragLayer.height - grid.insets.bottom - 8 * density
            val center = icon.findCenter(launcher)
            fun arrange(count: Int, top: Float, bottom: Float): RoundPlaces? {
                fun find(top: Float) = when (style) {
                    OpenFolderStyle.CIRCLE -> RoundPlacement.circle(count, width, top, bottom, cell, center.y)

                    OpenFolderStyle.ARC -> RoundPlacement.arc(count, width, top, bottom, cell, isRight = center.x >= width / 2)

                    else -> {
                        val side = SIDE * density
                        // As many as on the home screen. Sideways, there's room for more.
                        val columns = if (width > launcher.dragLayer.height) ((width - 2 * side) / (cell * 1.3f)).toInt() else grid.inv.numColumns
                        RoundPlacement.rows(count, side, top, width - side, bottom, cell, columns.coerceAtLeast(1), Utilities.isRtl(launcher.resources))
                    }
                }
                // The dots for the pages need some room too
                return find(top)?.let { if (it.pages.size > 1) find(top + DOTS_HEIGHT * density) else it }
            }

            val view = (launcher as? HomeActivity)?.let { FolderWidgets.createView(it, icon.mInfo.id) }
            val area = Rect((SIDE * density).toInt(), grid.insets.top + (SIDE * density).toInt(), (width - SIDE * density).toInt(), (bottom - SIDE * density).toInt())
            val arrangeAll = { count: Int ->
                if (view == null) arrange(count, top, bottom)?.let { Arrangement(it, null) } else arrangeWith(view, area, density) { arrange(count, it, bottom) }
            }
            val arrangement = arrangeAll(apps.size) ?: return false
            if (outer == null) closeAllOpenViews(launcher)
            RoundFolderView(launcher, icon, arrangement, style, cell.roundToInt(), apps, view, arrangeAll, outer).open()
            return true
        }
    }
}
