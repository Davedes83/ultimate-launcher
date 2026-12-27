package app.ultimatelauncher.dock

import android.content.Context
import android.view.LayoutInflater
import android.view.MotionEvent
import com.android.launcher3.CellLayout
import com.android.launcher3.DeviceProfile
import com.android.launcher3.PagedView
import com.android.launcher3.R
import com.android.launcher3.Workspace
import com.android.launcher3.pageindicators.PageIndicatorDots

/** The pages of the dock, next to each other. With only one page, nothing can be swiped here. */
class DockPages(context: Context) : PagedView<PageIndicatorDots>(context, null) {
    private val hasSeveral get() = childCount > 1

    /** Called when the dock has come to rest on another page. */
    var onPageTurned: Runnable? = null

    init {
        // The icons speak for themselves
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun isPagingEnabled() = hasSeveral

    override fun getPageAt(index: Int) = getChildAt(index) as CellLayout?

    fun getCurrentCellLayout() = getPageAt(nextPage)

    fun setPageIndicator(dots: PageIndicatorDots) {
        mPageIndicator = dots
        showDots(nextPage)
    }

    /** The dots only show while the pages move, like those of the home screen. */
    private fun showDots(page: Int) = mPageIndicator?.run {
        setMarkersCount(this@DockPages.childCount)
        setActiveMarker(page)
        visibility = if (hasSeveral) VISIBLE else GONE
        setShouldAutoHide(hasSeveral)
    }

    /** Makes new, empty pages that fit the settings. At the side of the screen there's only room for one. */
    fun resetPages(isAtSide: Boolean, workspace: Workspace<*>?, profile: DeviceProfile) {
        removeAllViews()
        repeat(if (isAtSide) 1 else profile.numHotseatPages.coerceAtLeast(1)) { number ->
            val page = LayoutInflater.from(context).inflate(R.layout.hotseat_page, this, false) as CellLayout
            page.setHotseatPageIndex(number)
            workspace?.let(page::setCellLayoutContainer)
            page.resetCellSize(profile)
            // The dock itself takes care of holding it
            page.isLongClickable = false
            page.isHapticFeedbackEnabled = false
            if (isAtSide) page.setGridSize(1, profile.numShownHotseatIcons) else page.setGridSize(profile.numShownHotseatIcons, profile.numHotseatRows)
            addView(page, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
        currentPage = 0
        showDots(0)
    }

    /** The page at [x], which counts from the left edge of the first one. */
    fun findPageAt(x: Float): CellLayout? {
        if (width == 0 || childCount == 0) return getCurrentCellLayout()
        val fromLeft = (x / width).toInt().coerceIn(0, childCount - 1)
        return getPageAt(if (mIsRtl) childCount - 1 - fromLeft else fromLeft)
    }

    override fun onPageEndTransition() {
        super.onPageEndTransition()
        onPageTurned?.run()
    }

    override fun onScrollChanged(left: Int, top: Int, oldLeft: Int, oldTop: Int) {
        super.onScrollChanged(left, top, oldLeft, oldTop)
        if (mMaxScroll > 0) mPageIndicator?.setScroll(left, mMaxScroll)
    }

    override fun onInterceptTouchEvent(event: MotionEvent) = hasSeveral && super.onInterceptTouchEvent(event)

    override fun onTouchEvent(event: MotionEvent) = hasSeveral && super.onTouchEvent(event)
}
