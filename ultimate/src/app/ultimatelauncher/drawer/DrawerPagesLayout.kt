package app.ultimatelauncher.drawer

import android.content.Context
import android.graphics.PointF
import android.graphics.Rect
import android.os.Bundle
import android.os.Parcelable
import android.util.SparseIntArray
import android.view.MotionEvent
import android.view.View
import android.view.View.MeasureSpec
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.recyclerview.widget.LinearSmoothScroller
import androidx.recyclerview.widget.RecyclerView
import com.android.app.animation.Interpolators
import com.android.launcher3.R
import com.android.launcher3.allapps.BaseAllAppsAdapter
import com.android.launcher3.util.ScrollableLayoutManager
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Shows the apps of the drawer on pages next to each other, like those of the home screen. A swipe turns one page.
 *
 * It's still a grid, so [getSpanSizeLookup] says how much of a row each item takes.
 */
class DrawerPagesLayout(context: Context, private val onLayoutDone: Runnable) : ScrollableLayoutManager(context) {

    /** Items next to each other, from [first] until [end]. */
    private class Row(val first: Int) {
        var end = first
        var height = 0
    }

    private var list: RecyclerView? = null

    // Where each item is
    private var pageOf = IntArray(0)
    private var columnOf = IntArray(0)
    private var topOf = IntArray(0)

    /** The first item of each page, and after those the number of items. */
    private var pageStarts = intArrayOf(0)

    /** All icons are equally high, so only one of each kind has to be measured. */
    private val iconHeights = SparseIntArray()
    private var measuredFor: List<Int> = emptyList()

    /** How far the pages are scrolled, no matter in which direction the language is written. */
    private var scroll = 0

    /** The pages that have views now. */
    private val filled = sortedSetOf<Int>()

    /** Whether the pages next to the visible one have views too, so that a swipe starts smoothly. */
    private var hasNeighbors = false

    private var requestedPosition = RecyclerView.NO_POSITION

    /** The page that the list moves to by itself, or that it was on before a finger moved it. */
    private var targetPage = 0

    /** Where the pages were when a finger touched them last. */
    private var touchedScroll = 0

    /** While this is true, the list may stop between two pages. */
    private var isJumping = false

    val pageCount get() = pageStarts.size - 1

    /** The page that takes most of the space. */
    val currentPage get() = if (width == 0) 0 else (scroll / width.toFloat()).roundToInt().coerceIn(0, (pageCount - 1).coerceAtLeast(0))

    /** The current page, with a fraction while it's being turned. */
    val progress get() = if (width == 0) 0f else scroll / width.toFloat()

    private val maxScroll get() = (pageCount - 1).coerceAtLeast(0) * width
    private val direction get() = if (isLayoutRTL) -1 else 1
    private val contentWidth get() = width - paddingLeft - paddingRight

    /** How far to the right the page with this item is, compared to the visible area. */
    fun getPageLeft(position: Int) = pageOf.getOrElse(position) { 0 }.let(::getLeftOfPage)

    private fun getLeftOfPage(page: Int) = direction * (page * width - scroll)

    // Which item goes where

    private fun arrange(recycler: RecyclerView.Recycler) {
        val count = itemCount
        val space = listOf(width, height, paddingTop, paddingBottom, contentWidth, spanCount)
        if (space != measuredFor) {
            measuredFor = space
            iconHeights.clear()
        }
        if (pageOf.size != count) {
            pageOf = IntArray(count)
            columnOf = IntArray(count)
            topOf = IntArray(count)
        }

        val pages = mutableListOf<List<Row>>()
        val available = height - paddingTop - paddingBottom
        var rows = mutableListOf<Row>()
        var used = 0
        var position = 0
        while (position < count) {
            val row = Row(position)
            var column = 0
            while (position < count) {
                val span = getSpan(position)
                if (column + span > spanCount) break
                columnOf[position] = column
                row.height = maxOf(row.height, findHeight(recycler, position))
                column += span
                position++
            }
            row.end = position
            if (rows.isNotEmpty() && used + row.height > available) {
                pages += rows
                rows = mutableListOf()
                used = 0
            }
            rows += row
            used += row.height
        }
        if (rows.isNotEmpty()) pages += rows

        pages.forEachIndexed { page, rowsOfPage -> place(page, rowsOfPage, available, isLast = page == pages.lastIndex) }
        pageStarts = IntArray(pages.size + 1) { pages.getOrNull(it)?.first()?.first ?: count }
    }

    /** Spreads the [rows] over the height of the page. The last page looks as if more apps followed. */
    private fun place(page: Int, rows: List<Row>, available: Int, isLast: Boolean) {
        val free = (available - rows.sumOf { it.height }).coerceAtLeast(0)
        val highest = rows.maxOf { it.height }.coerceAtLeast(1)
        val missing = if (isLast) free / highest else 0
        val gap = ((free - missing * highest) / (rows.size + missing)).coerceAtMost(highest / 2)
        var top = paddingTop + gap / 2
        rows.forEach { row ->
            for (position in row.first until row.end) {
                pageOf[position] = page
                topOf[position] = top
            }
            top += row.height + gap
        }
    }

    private fun getSpan(position: Int) = spanSizeLookup.getSpanSize(position).coerceIn(1, spanCount)

    private fun getEdge(column: Int) = column * contentWidth / spanCount

    private fun getCellWidth(position: Int) = columnOf[position].let { getEdge(it + getSpan(position)) - getEdge(it) }

    private fun findHeight(recycler: RecyclerView.Recycler, position: Int): Int {
        val type = list?.adapter?.getItemViewType(position) ?: return 0
        val isIcon = BaseAllAppsAdapter.isIconViewType(type)
        if (isIcon && iconHeights.indexOfKey(type) >= 0) return iconHeights[type]
        val view = recycler.getViewForPosition(position)
        addView(view)
        measure(view, position)
        val height = getFullHeight(view)
        detachAndScrapView(view, recycler)
        if (isIcon) iconHeights.put(type, height)
        return height
    }

    private val insets = Rect()

    private fun measure(view: View, position: Int) {
        calculateItemDecorationsForChild(view, insets)
        val params = view.layoutParams as RecyclerView.LayoutParams
        val cellWidth = getCellWidth(position) - insets.left - insets.right - params.leftMargin - params.rightMargin
        view.measure(
            MeasureSpec.makeMeasureSpec(cellWidth.coerceAtLeast(0), MeasureSpec.EXACTLY),
            // Views without a size of their own would take the whole page if they knew its height
            if (params.height >= 0) MeasureSpec.makeMeasureSpec(params.height, MeasureSpec.EXACTLY) else MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
        )
    }

    private fun getFullHeight(view: View) = getDecoratedMeasuredHeight(view) + (view.layoutParams as RecyclerView.LayoutParams).let { it.topMargin + it.bottomMargin }

    // Views

    override fun onAttachedToWindow(view: RecyclerView) {
        super.onAttachedToWindow(view)
        list = view
        view.onFlingListener = turner
        view.addOnScrollListener(turner.scrollListener)
        view.addOnItemTouchListener(turner.touchListener)
    }

    override fun onDetachedFromWindow(view: RecyclerView, recycler: RecyclerView.Recycler) {
        super.onDetachedFromWindow(view, recycler)
        view.onFlingListener = null
        view.removeOnScrollListener(turner.scrollListener)
        view.removeOnItemTouchListener(turner.touchListener)
        list = null
    }

    override fun onAdapterChanged(oldAdapter: RecyclerView.Adapter<*>?, newAdapter: RecyclerView.Adapter<*>?) {
        super.onAdapterChanged(oldAdapter, newAdapter)
        iconHeights.clear()
    }

    override fun supportsPredictiveItemAnimations() = false

    override fun onLayoutChildren(recycler: RecyclerView.Recycler, state: RecyclerView.State) {
        filled.clear()
        if (state.itemCount == 0 || width == 0) {
            removeAndRecycleAllViews(recycler)
            pageStarts = intArrayOf(0)
            scroll = 0
            return
        }
        val oldWidth = measuredFor.firstOrNull() ?: width
        val oldPage = if (oldWidth == 0) 0 else (scroll / oldWidth.toFloat()).roundToInt()
        detachAndScrapAttachedViews(recycler)
        arrange(recycler)
        if (oldWidth != width) scroll = oldPage * width
        // A position that doesn't exist means that nothing moves
        if (requestedPosition in pageOf.indices) scroll = pageOf[requestedPosition] * width
        requestedPosition = RecyclerView.NO_POSITION
        scroll = scroll.coerceIn(0, maxScroll)
        fill(recycler, withNeighbors = hasNeighbors)
    }

    override fun onLayoutCompleted(state: RecyclerView.State?) {
        super.onLayoutCompleted(state)
        if (list?.scrollState == RecyclerView.SCROLL_STATE_IDLE) targetPage = currentPage
        updateDescription()
        onLayoutDone.run()
    }

    /** Adds the views of all pages that can be seen, and removes those that are far away. */
    private fun fill(recycler: RecyclerView.Recycler, withNeighbors: Boolean) {
        val first = scroll / width
        val last = (scroll + width - 1) / width
        for (index in childCount - 1 downTo 0) {
            val child = getChildAt(index) ?: continue
            if (pageOf.getOrElse(getPosition(child)) { -1 } !in first - 1..last + 1) removeAndRecycleViewAt(index, recycler)
        }
        filled.removeAll { it < first - 1 || it > last + 1 }
        val wanted = if (withNeighbors) first - 1..last + 1 else first..last
        wanted.filter { it in 0 until pageCount && it !in filled }.forEach { addPage(recycler, it) }
    }

    private fun addPage(recycler: RecyclerView.Recycler, page: Int) {
        // The views are in the order of the apps, for screen readers and the keyboard
        var index = (0 until childCount).count { getPosition(getChildAt(it)!!) < pageStarts[page] }
        val pageLeft = getLeftOfPage(page)
        for (position in pageStarts[page] until pageStarts[page + 1]) {
            val view = recycler.getViewForPosition(position)
            addView(view, index++)
            measure(view, position)
            val start = getEdge(columnOf[position])
            val cellWidth = getCellWidth(position)
            val left = pageLeft + if (isLayoutRTL) width - paddingRight - start - cellWidth else paddingLeft + start
            layoutDecoratedWithMargins(view, left, topOf[position], left + cellWidth, topOf[position] + getFullHeight(view))
        }
        filled += page
    }

    /** Lets the list prepare the next page between two frames, before it can be seen. */
    override fun collectAdjacentPrefetchPositions(dx: Int, dy: Int, state: RecyclerView.State, layoutPrefetchRegistry: LayoutPrefetchRegistry) {
        if (dx == 0 || filled.isEmpty() || width == 0) return
        val isForward = dx * direction > 0
        val page = if (isForward) filled.last() + 1 else filled.first() - 1
        if (page !in 0 until pageCount) return
        val distance = if (isForward) page * width - scroll - width else scroll - (page + 1) * width
        for (position in pageStarts[page] until pageStarts[page + 1]) layoutPrefetchRegistry.addPosition(position, distance.coerceAtLeast(0))
    }

    // Scrolling

    override fun canScrollHorizontally() = pageCount > 1
    override fun canScrollVertically() = false

    override fun scrollHorizontallyBy(dx: Int, recycler: RecyclerView.Recycler, state: RecyclerView.State): Int {
        val moved = (scroll + direction * dx).coerceIn(0, maxScroll) - scroll
        if (moved == 0 || childCount == 0) return 0
        scroll += moved
        offsetChildrenHorizontal(-direction * moved)
        fill(recycler, withNeighbors = false)
        return direction * moved
    }

    override fun computeHorizontalScrollOffset(state: RecyclerView.State) = if (isLayoutRTL) maxScroll - scroll else scroll
    override fun computeHorizontalScrollExtent(state: RecyclerView.State) = width
    override fun computeHorizontalScrollRange(state: RecyclerView.State) = pageCount * width

    // The drawer closes with a swipe down on every page, and what is above the apps stays there
    override fun computeVerticalScrollOffset(state: RecyclerView.State) = 0
    override fun computeVerticalScrollExtent(state: RecyclerView.State) = height
    override fun computeVerticalScrollRange(state: RecyclerView.State) = height - paddingTop - paddingBottom

    override fun scrollToPosition(position: Int) {
        stopTurning()
        requestedPosition = position
        requestLayout()
    }

    override fun scrollToPositionWithOffset(position: Int, offset: Int) = scrollToPosition(position)

    override fun startSmoothScroll(smoothScroller: RecyclerView.SmoothScroller) = super.startSmoothScroll(if (smoothScroller is PageScroller) smoothScroller else PageScroller(smoothScroller.targetPosition))

    override fun computeScrollVectorForPosition(targetPosition: Int) = PointF((direction * (pageOf.getOrElse(targetPosition) { 0 } - currentPage)).toFloat(), 0f)

    /** Stops when the whole page of the item can be seen. */
    private inner class PageScroller(position: Int) : LinearSmoothScroller(list!!.context) {
        init {
            targetPosition = position
        }

        override fun onTargetFound(targetView: View, state: RecyclerView.State, action: Action) {
            val page = pageOf.getOrElse(targetPosition) { currentPage }
            targetPage = page
            val dx = getLeftOfPage(page)
            if (dx != 0) action.update(dx, 0, calculateTimeForDeceleration(abs(dx)).coerceAtLeast(1), mDecelerateInterpolator)
        }
    }

    override fun onSaveInstanceState(): Parcelable? = null
    override fun onRestoreInstanceState(state: Parcelable?) = Unit

    /** Turns to this [page] with an animation, and returns false if it's there already. */
    private fun turnTo(page: Int): Boolean {
        targetPage = page.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        val dx = getLeftOfPage(targetPage)
        if (dx == 0) return false
        list?.smoothScrollBy(dx, 0, Interpolators.DECELERATE_2, TURN_MS)
        return true
    }

    private fun stopTurning() {
        if (list?.scrollState != RecyclerView.SCROLL_STATE_SETTLING) return
        isJumping = true
        list?.stopScroll()
        isJumping = false
    }

    private val turner = object : RecyclerView.OnFlingListener() {

        override fun onFling(velocityX: Int, velocityY: Int): Boolean {
            if (pageCount < 2 || velocityX == 0) return false
            val place = targetPage * width
            val isForward = velocityX * direction > 0
            val page = when {
                // The finger moved the page the other way before
                isForward && scroll < place || !isForward && scroll > place -> targetPage

                isForward -> targetPage + 1

                else -> targetPage - 1
            }
            // At both ends, the list itself shows that there are no more pages
            return turnTo(page)
        }

        val scrollListener = object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState != RecyclerView.SCROLL_STATE_IDLE || width == 0 || isJumping) return
                if (scroll % width != 0) {
                    // A finger that only touched the list doesn't change which page is next
                    turnTo(if (scroll == touchedScroll) targetPage else currentPage)
                } else {
                    targetPage = currentPage
                    updateDescription()
                    if (hasNeighbors) recyclerView.post(::requestLayout)
                }
            }
        }

        val touchListener = object : RecyclerView.SimpleOnItemTouchListener() {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                if (e.actionMasked != MotionEvent.ACTION_DOWN || pageCount < 2) return false
                if (!hasNeighbors) {
                    hasNeighbors = true
                    rv.post(::requestLayout)
                }
                // A tap right after a swipe opens the app. Otherwise it would only stop the last bit of the movement
                val rest = getLeftOfPage(targetPage)
                if (rv.scrollState == RecyclerView.SCROLL_STATE_SETTLING && abs(rest) < width * ALMOST_THERE) {
                    stopTurning()
                    rv.scrollBy(rest, 0)
                }
                touchedScroll = scroll
                return false
            }
        }
    }

    // What others ask for

    override fun findFirstVisibleItemPosition() = if (pageCount == 0) RecyclerView.NO_POSITION else pageStarts[currentPage]
    override fun findLastVisibleItemPosition() = if (pageCount == 0) RecyclerView.NO_POSITION else pageStarts[currentPage + 1] - 1
    override fun findFirstCompletelyVisibleItemPosition() = findFirstVisibleItemPosition()
    override fun findLastCompletelyVisibleItemPosition() = findLastVisibleItemPosition()

    override fun onFocusSearchFailed(focused: View, focusDirection: Int, recycler: RecyclerView.Recycler, state: RecyclerView.State): View? = null

    override fun requestChildRectangleOnScreen(parent: RecyclerView, child: View, rect: Rect, immediate: Boolean, focusedChildVisible: Boolean): Boolean {
        val page = pageOf.getOrElse(getPosition(child)) { return false }
        if (page == targetPage && scroll == page * width) return false
        if (immediate) scrollToPosition(getPosition(child)) else turnTo(page)
        return true
    }

    override fun performAccessibilityAction(recycler: RecyclerView.Recycler, state: RecyclerView.State, action: Int, args: Bundle?): Boolean {
        val step = when (action) {
            AccessibilityActionCompat.ACTION_SCROLL_FORWARD.id -> 1
            AccessibilityActionCompat.ACTION_SCROLL_BACKWARD.id -> -1
            AccessibilityActionCompat.ACTION_SCROLL_RIGHT.id, AccessibilityActionCompat.ACTION_PAGE_RIGHT.id -> direction
            AccessibilityActionCompat.ACTION_SCROLL_LEFT.id, AccessibilityActionCompat.ACTION_PAGE_LEFT.id -> -direction
            else -> return super.performAccessibilityAction(recycler, state, action, args)
        }
        if (currentPage + step !in 0 until pageCount) return false
        turnTo(currentPage + step)
        return true
    }

    /** Screen readers say this when the page changes. */
    private fun updateDescription() {
        val list = list ?: return
        val text = if (pageCount > 1) list.context.getString(R.string.default_scroll_format, currentPage + 1, pageCount) else null
        if (ViewCompat.getStateDescription(list) != text) ViewCompat.setStateDescription(list, text)
    }

    private companion object {
        const val TURN_MS = 380
        const val ALMOST_THERE = 0.12f
    }
}
