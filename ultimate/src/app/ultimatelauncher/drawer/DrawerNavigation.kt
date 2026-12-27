package app.ultimatelauncher.drawer

import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.RelativeLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.ultimatelauncher.home.launcher
import app.ultimatelauncher.search.views.SearchBox
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.allapps.ActivityAllAppsContainerView
import com.android.launcher3.allapps.AllAppsRecyclerView
import kotlin.math.abs
import kotlin.math.roundToInt

/** Adds the tabs and the letters to the app drawer, and connects them with the list of apps. */
class DrawerNavigation(
    private val container: ActivityAllAppsContainerView<*>,
    private val appsList: DrawerList<*>,
) {
    private val context = container.context
    private val density = context.resources.displayMetrics.density
    private val prefs = UltimateSettings.get(context)
    private val tabs = DrawerTabsView(context)
    private val letters = AlphabetStripView(context)
    private val pulse = LetterPulse()
    private val search = if (container.searchPlace == DrawerSearchPlace.BOTTOM) {
        DrawerSearchPill(context) { container.searchUiManager as SearchBox }
    } else {
        null
    }
    private var bottomInset = 0
    private var list: AllAppsRecyclerView? = null
    var isInSearch = false
        private set

    /** How much space the tabs need below the list. */
    val bottomSpace get() = if (hasTabs) (TABS_HEIGHT_DP * density).roundToInt() else 0

    /** How much space the search bar needs below the list and the tabs. */
    val searchSpace = if (search != null) dp(DrawerSearchPill.HEIGHT_DP + 2 * DrawerSearchPill.MARGIN_DP) else 0

    private val hasPages get() = appsList.hasPages()

    /** How much space the dots for the pages need, right below the apps. */
    val dotsSpace get() = if (hasPages) dp(DrawerPageDots.HEIGHT_DP) else 0

    private val hasTabs get() = appsList.tabs.isNotEmpty()

    init {
        container.addView(
            letters,
            RelativeLayout.LayoutParams(dp(AlphabetStripView.WIDTH_DP), dp(1)).apply {
                addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                addRule(RelativeLayout.ALIGN_PARENT_END)
            },
        )
        container.addView(
            tabs,
            RelativeLayout.LayoutParams(MATCH_PARENT, dp(TABS_HEIGHT_DP)).apply { addRule(RelativeLayout.ALIGN_PARENT_BOTTOM) },
        )
        search?.let {
            container.addView(
                it,
                RelativeLayout.LayoutParams(0, dp(DrawerSearchPill.HEIGHT_DP)).apply {
                    addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                    addRule(RelativeLayout.CENTER_HORIZONTAL)
                },
            )
        }
        tabs.onSelect = { select(it) }
        letters.onLetter = ::scrollTo
        letters.onRelease = pulse::onRelease
        container.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            // Changing the layout isn't possible during a layout pass
            if (bottom - top != oldBottom - oldTop || right - left != oldRight - oldLeft) container.post(::updateLayout)
        }
        appsList.onItemsChanged = ::update
        update()
    }

    private fun update() {
        val hadTabs = tabs.isVisible
        tabs.setTabs(appsList.tabs, appsList.tabs.firstOrNull { it.key == appsList.selectedTab })
        letters.letters = if (prefs.drawerAlphabetStrip.value && appsList.hasLetterSections()) {
            appsList.fastScrollerSections
                .filter { it.sectionName.isNotBlank() }
                .distinctBy { it.sectionName.toString() }
                .map { AlphabetStripView.Letter(it.sectionName.toString(), it.position) }
                .takeIf { it.size >= MIN_LETTERS }
                .orEmpty()
        } else {
            emptyList()
        }
        updateVisibility()
        if (hadTabs != tabs.isVisible) container.post(::updateLayout)
    }

    fun setBottomInset(inset: Int) {
        if (inset == bottomInset) return
        bottomInset = inset
        container.post(::updateLayout)
    }

    /** Call this when search starts or ends, or when the personal or work apps are shown. */
    fun updateVisibility(isInSearch: Boolean = this.isInSearch) {
        this.isInSearch = isInSearch
        val isListShown = !isInSearch && container.currentPage != ActivityAllAppsContainerView.AdapterHolder.WORK
        tabs.isVisible = hasTabs && isListShown
        letters.isVisible = isListShown && letters.letters.isNotEmpty()
        search?.setShown(!isInSearch, animate = container.isInAllApps)
        container.updateScrollBar(isInSearch)
    }

    /** The letters replace the normal scroll bar, and pages don't need one. */
    fun replacesScrollBar() = letters.isVisible || hasPages && !isInSearch

    /** Whether the touch on the screen is meant for the letters. */
    fun isOverLetters(ev: MotionEvent): Boolean {
        if (!letters.isVisible) return false
        val location = IntArray(2).also(letters::getLocationInWindow)
        return letters.isOverLetters(ev.x - location[0], ev.y - location[1])
    }

    fun isOverSearch(ev: MotionEvent) = search?.isVisible == true && context.launcher.dragLayer.isEventOverView(search, ev)

    /** How far up the apps are partly transparent. The tabs hide what's below them, and need no fading. */
    fun getFadeHeight(isMainList: Boolean) = if (search == null || hasPages || isMainList && hasTabs) 0 else bottomInset + searchSpace

    private fun updateLayout() {
        (tabs.layoutParams as RelativeLayout.LayoutParams).bottomMargin = bottomInset + searchSpace
        search?.updateLayoutParams<RelativeLayout.LayoutParams> {
            bottomMargin = bottomInset + dp(DrawerSearchPill.MARGIN_DP)
            width = (container.width * DrawerSearchPill.WIDTH).roundToInt().coerceAtMost(dp(DrawerSearchPill.MAX_WIDTH_DP))
        }
        (letters.layoutParams as RelativeLayout.LayoutParams).apply {
            // The search bar is narrow enough to be next to them
            bottomMargin = bottomInset + dp(8) + if (hasTabs) searchSpace + bottomSpace else 0
            height = ((container.height - bottomMargin) * LETTERS_HEIGHT).roundToInt()
        }
        tabs.requestLayout()
        letters.requestLayout()
        container.updateListPadding()
        clipList()
    }

    /** Keeps the apps from showing through the tabs. */
    private fun clipList() {
        val list = list ?: return
        container.floatingHeaderView.setMainListBottom(if (hasTabs) list.height - bottomInset - searchSpace - bottomSpace else Int.MAX_VALUE)
    }

    private fun select(tab: DrawerTab, direction: Int = 0) {
        if (tab.key == appsList.selectedTab) {
            container.activeRecyclerView?.scrollToTop()
            return
        }
        val oldIndex = tabs.tabs.indexOf(tabs.selected)
        val movement = if (direction != 0) direction else tabs.tabs.indexOf(tab).compareTo(oldIndex)
        appsList.selectTab(tab.key)
        val list = container.activeRecyclerView ?: return
        if (hasPages) {
            // Swiping back leads to the last page of the tab before
            list.scrollToPosition(if (direction < 0) appsList.adapterItems.lastIndex else 0)
        } else {
            list.scrollToTop()
        }
        list.animate().cancel()
        val isRtl = container.layoutDirection == View.LAYOUT_DIRECTION_RTL
        list.translationX = (if (isRtl) -movement else movement) * dp(SLIDE_DP).toFloat()
        list.alpha = 0f
        list.animate().translationX(0f).alpha(1f).setDuration(SLIDE_MS).start()
    }

    private fun scrollTo(letter: AlphabetStripView.Letter) {
        val list = container.activeRecyclerView ?: return
        list.stopScroll()
        (list.layoutManager as? LinearLayoutManager)?.scrollToPositionWithOffset(letter.position, 0)
        pulse.onLetter(list, letter.position)
    }

    /** Lets a sideways swipe over the [list] change the tab. */
    fun addSwipes(list: AllAppsRecyclerView) {
        this.list = list
        list.addOnItemTouchListener(TabSwipeListener())
        list.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> clipList() }
    }

    private inner class TabSwipeListener : RecyclerView.SimpleOnItemTouchListener() {
        private var isSwiping = false
        private var isDecided = false
        private var downX = 0f
        private var downY = 0f
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private val detector = GestureDetector(
            context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                    if (!isSwiping || abs(velocityX) < abs(velocityY)) return false
                    val isRtl = container.layoutDirection == View.LAYOUT_DIRECTION_RTL
                    val direction = if (velocityX < 0 != isRtl) 1 else -1
                    val next = tabs.tabs.getOrNull(tabs.tabs.indexOf(tabs.selected) + direction) ?: return false
                    select(next, direction)
                    return true
                }
            },
        )

        override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
            if (!tabs.isVisible) return false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.x
                    downY = e.y
                    isSwiping = false
                    isDecided = false
                }

                MotionEvent.ACTION_MOVE -> if (!isDecided) {
                    val dx = abs(e.x - downX)
                    val dy = abs(e.y - downY)
                    if (dx > slop || dy > slop) {
                        isDecided = true
                        // The pages of this tab come first
                        isSwiping = dx > dy * 1.5f && !rv.canScrollHorizontally(if (e.x < downX) 1 else -1)
                    }
                }
            }
            detector.onTouchEvent(e)
            return isSwiping
        }

        override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {
            detector.onTouchEvent(e)
        }
    }

    private fun dp(value: Int) = (value * density).roundToInt()

    companion object {
        private const val TABS_HEIGHT_DP = 52
        private const val LETTERS_HEIGHT = 0.62f
        private const val MIN_LETTERS = 4
        private const val SLIDE_DP = 48
        private const val SLIDE_MS = 200L
    }
}
