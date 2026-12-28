package app.ultimatelauncher.glance.view

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.widget.FrameLayout
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import app.ultimatelauncher.glance.Glance
import app.ultimatelauncher.glance.GlanceContents
import app.ultimatelauncher.glance.GlanceNews
import app.ultimatelauncher.glance.GlanceRank
import app.ultimatelauncher.glance.GlanceStyle
import app.ultimatelauncher.glance.everyMinute
import app.ultimatelauncher.glance.listenTo
import app.ultimatelauncher.settings.UltimateSettings
import java.util.Date
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/** The date, the weather and what happens right now. The user can swipe through it if there's more than one thing. */
class GlanceView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
    private val settings = UltimateSettings.get(context)
    private val glance = Glance.get(context)
    private var style = settings.glanceStyle.value
    private var contents = GlanceContents(context, settings, style)
    private var board = createBoard(style)
    private var needsHalo = false

    /** Runs while someone can see this. */
    private var updates: CoroutineScope? = null

    /** The page that the user has swiped to. Otherwise the first one is always in view. */
    private var chosen: String? = null

    /** News wait until the pages stand still. */
    private var hasNews = false
    private var movement: ValueAnimator? = null

    /** For the settings, where the tips would be in the way. */
    var isPreview = false
        set(value) {
            field = value
            update()
        }

    init {
        clipChildren = false
        // Pictures of the home screen are taken right after this
        update()
        with(settings) {
            listOf(glanceStyle, smartspacePosition, smartspaceSize, easeSize, smartspaceCalendar, smartspaceShowDate, smartspaceShowTime, smartspaceTimeFormat)
        }.forEach { it.onChange(this, ::rebuild) }
    }

    fun setNeedsHalo(needsHalo: Boolean) {
        this.needsHalo = needsHalo
        board.setNeedsHalo(needsHalo)
    }

    // News

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        updates?.cancel()
        updates = null
        if (!isVisible) return
        // What was important before doesn't have to be the most important thing now
        chosen = null
        updates = MainScope().also { scope ->
            scope.launch(Dispatchers.Main.immediate) {
                merge(glance.news, everyMinute(), context.listenTo(Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)).collect { update() }
            }
        }
    }

    private fun createBoard(style: GlanceStyle) = GlanceBoard(context, GlanceSizes.of(style), settings.smartspacePosition.value).also { addView(it) }

    private fun rebuild() {
        removeAllViews()
        movement?.cancel()
        style = settings.glanceStyle.value
        contents = GlanceContents(context, settings, style)
        board = createBoard(style)
        board.setNeedsHalo(needsHalo)
        update()
    }

    private fun update() {
        if (isDragging || movement != null) {
            hasNews = true
            return
        }
        hasNews = false
        val news = glance.news.value
        val shown = if (isPreview) GlanceNews(news.cards.filter { it.rank != GlanceRank.TIP }, news.weather) else news
        val content = contents.create(Date(), shown)
        val before = board.getId(board.place.roundToInt())
        val ids = content.pages.map { it.id }
        val current = ids.indexOf(before)
        val wanted = if (chosen in ids) ids.indexOf(chosen) else 0
        board.show(content, if (current == -1) wanted else current)
        if (current != -1 && current != wanted) moveTo(wanted)
        // Something else has taken its place
        if (before != null && current == -1) board.apply { alpha = 0f }.animate().alpha(1f).setDuration(FADE_MS)
    }

    private fun moveTo(page: Int) {
        movement?.cancel()
        val target = page.coerceIn(0, max(0, board.count - 1)).toFloat()
        // Nobody sees it move
        if (updates == null || board.place == target) {
            board.place = target
            onStandingStill()
            return
        }
        val animator = ValueAnimator.ofFloat(board.place, target)
        animator.duration = MOVE_MS
        animator.interpolator = FastOutSlowInInterpolator()
        animator.addUpdateListener {
            board.place = it.animatedValue as Float
            if (it.animatedFraction == 1f) onStandingStill()
        }
        // Without animations, it ends before start() is over
        movement = animator
        animator.start()
    }

    private fun onStandingStill() {
        movement = null
        if (hasNews) post(::update)
    }

    // Size

    /** Everything is measured in its usual size, and gets larger or smaller after that as long as it fits. */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val room = width - paddingLeft - paddingRight
        val any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        var scale = settings.easeSize.value.enlarge(settings.smartspaceSize.value, most = MOST_LARGE)
        fun measureBoard() = board.measure(MeasureSpec.makeMeasureSpec((room / scale).roundToInt(), MeasureSpec.EXACTLY), any)
        measureBoard()
        val highest = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) Int.MAX_VALUE else MeasureSpec.getSize(heightMeasureSpec)
        val fitting = highest.toFloat() / max(1, board.measuredHeight)
        if (fitting < scale) {
            scale = fitting
            measureBoard()
        }
        board.scaleX = scale
        board.scaleY = scale
        setMeasuredDimension(width, if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) highest else min(highest, (board.measuredHeight * scale).roundToInt()))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        board.pivotX = 0f
        board.pivotY = 0f
        val y = ((height - board.measuredHeight * board.scaleY) / 2).roundToInt()
        board.layout(paddingLeft, y, paddingLeft + board.measuredWidth, y + board.measuredHeight)
    }

    // Swiping

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val flingSpeed = FLING_DP * resources.displayMetrics.density
    private var velocity: VelocityTracker? = null
    private var isDragging = false
    private var isWatching = false
    private var downX = 0f
    private var downY = 0f
    private var startPlace = 0f

    /** One swipe only goes to the page next to this one. */
    private var startPage = 0

    /** 1 if the next page is on the right. */
    private val direction get() = if (layoutDirection == LAYOUT_DIRECTION_RTL) -1 else 1

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        watch(event)
        return isDragging
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked != MotionEvent.ACTION_DOWN) watch(event)
        return isWatching || isDragging
    }

    private fun watch(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isWatching = board.count > 1
                if (!isWatching) return
                downX = event.x
                downY = event.y
                velocity = VelocityTracker.obtain().also { it.addMovement(event) }
            }

            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(event)
                if (isWatching) decide(event)
                if (isDragging) board.place = (startPlace - (event.x - downX) * direction / (board.pageWidth * board.scaleX)).coerceIn(startPage - 1f, startPage + 1f)
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isDragging) finish(event)
                isWatching = false
                isDragging = false
                velocity?.recycle()
                velocity = null
            }
        }
    }

    private fun decide(event: MotionEvent) {
        val x = event.x - downX
        val y = event.y - downY
        if (max(abs(x), abs(y)) < slop) return
        isWatching = false
        if (abs(x) <= abs(y) || !canScrollHorizontally(if (x < 0) 1 else -1)) return
        movement?.cancel()
        movement = null
        isDragging = true
        // It starts right where the finger is
        downX = event.x
        startPlace = board.place
        startPage = startPlace.roundToInt()
        parent.requestDisallowInterceptTouchEvent(true)
    }

    private fun finish(event: MotionEvent) {
        val speed = velocity?.let {
            it.computeCurrentVelocity(1000)
            it.xVelocity * direction
        } ?: 0f
        val place = board.place
        val target = when {
            event.actionMasked == MotionEvent.ACTION_CANCEL || abs(speed) < flingSpeed -> place.roundToInt()
            speed < 0 -> floor(place).toInt() + 1
            else -> ceil(place).toInt() - 1
        }.coerceIn(startPage - 1, startPage + 1).coerceIn(0, board.count - 1)
        chosen = board.getId(target)
        isDragging = false
        moveTo(target)
    }

    /** The home screen turns its own page if this is false. */
    override fun canScrollHorizontally(direction: Int): Boolean {
        if (isDragging) return true
        val next = board.place + if (direction * this.direction > 0) 1 else -1
        return next > -1 && next < board.count
    }

    // Accessibility

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        val page = board.place.roundToInt()
        info.isScrollable = board.count > 1
        if (page < board.count - 1) info.addAction(AccessibilityAction.ACTION_SCROLL_FORWARD)
        if (page > 0) info.addAction(AccessibilityAction.ACTION_SCROLL_BACKWARD)
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val step = when (action) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> 1
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> -1
            else -> return super.performAccessibilityAction(action, arguments)
        }
        val target = board.place.roundToInt() + step
        if (target !in 0 until board.count) return false
        chosen = board.getId(target)
        moveTo(target)
        return true
    }

    private companion object {
        const val MOVE_MS = 260L
        const val MOST_LARGE = 2f
        const val FADE_MS = 220L

        /** In dp per second. */
        const val FLING_DP = 350f
    }
}
