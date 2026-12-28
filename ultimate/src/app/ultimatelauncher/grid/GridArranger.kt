package app.ultimatelauncher.grid

import app.ultimatelauncher.pages.HiddenPages
import com.android.launcher3.Workspace.FIRST_SCREEN_ID
import com.android.launcher3.util.GridOccupancy
import kotlin.math.abs

/**
 * An app, a folder or a widget.
 *
 * @property page of the dock if it's in there, else of the home screen.
 * @property minWidth a widget looks broken if it gets smaller than that.
 */
data class GridItem(
    val id: Int,
    val page: Int,
    val x: Int,
    val y: Int,
    val width: Int = 1,
    val height: Int = 1,
    val minWidth: Int = 1,
    val minHeight: Int = 1,
    val isInDock: Boolean = false,
)

/** How many icons fit in the dock. */
data class DockShape(val columns: Int, val rows: Int, val pages: Int) {
    val slotsPerPage get() = columns * rows
}

/**
 * Finds a place for everything in a new grid.
 *
 * What still fits stays where it is, the rest moves to a free place close by, or to another page. Nothing gets lost: what
 * doesn't fit in the dock any more goes to the home screen, and that gets as many new pages as it needs.
 *
 * @param glanceWidth how many cells at the top of the first page belong to At a Glance.
 */
class GridArranger(private val columns: Int, private val rows: Int, private val glanceWidth: Int, private val dock: DockShape = DockShape(0, 0, 0)) {
    private val arranged = mutableListOf<GridItem>()

    fun arrange(items: List<GridItem>): List<GridItem> {
        arranged.clear()
        val (dockItems, homeItems) = items.partition { it.isInDock }
        val (hidden, visible) = homeItems.partition { HiddenPages.isHidden(it.page) }
        val leftOver = arrangeDock(dockItems).map { it.copy(isInDock = false) }
        arrangePages(visible, leftOver, firstPage = FIRST_SCREEN_ID)
        // What is on a hidden page has to stay hidden
        arrangePages(hidden, emptyList(), firstPage = HiddenPages.FIRST_ID)
        return arranged.toList()
    }

    /** @return what has no place in the dock. */
    private fun arrangeDock(items: List<GridItem>): List<GridItem> {
        if (dock.pages == 0) return items
        val pages = items.groupBy { it.page.coerceAtMost(dock.pages - 1) }
        var waiting = emptyList<GridItem>()
        for (page in 0 until dock.pages) {
            val own = pages[page].orEmpty().sortedWith(readingOrder)
            val area = GridOccupancy(dock.columns, dock.rows)
            if (waiting.isEmpty() && own.all { area.take(it) }) {
                arranged += own.map { it.copy(page = page) }
                continue
            }
            // Close all gaps, but keep the order
            area.clear()
            waiting = (waiting + own).filterNot { item ->
                val size = item.copy(width = item.width.coerceAtMost(dock.columns), height = item.height.coerceAtMost(dock.rows))
                area.place(size.copy(page = page, x = 0, y = 0), listOf(size.width to size.height))
            }
        }
        return waiting
    }

    private fun arrangePages(items: List<GridItem>, others: List<GridItem>, firstPage: Int) {
        var waiting = others
        val pages = items.groupBy { it.page }.toSortedMap()
        for ((page, own) in pages) {
            val area = createPage(page)
            val (staying, moving) = own.sortedWith(readingOrder).partition { area.take(it) }
            arranged += staying
            // What was on this page before comes first
            val rest = moving.sortedByDescending { it.width * it.height }.filterNot { area.place(it, getSizes(it)) }
            waiting = waiting.filterNot { area.placeFrom(page, it) } + rest
        }
        var newPage = if (pages.isEmpty()) firstPage else pages.lastKey() + 1
        while (waiting.isNotEmpty()) {
            val area = createPage(newPage)
            waiting = waiting.sortedByDescending { it.width * it.height }.filterNot { area.placeFrom(newPage, it) }
            newPage++
        }
    }

    private fun createPage(page: Int) = GridOccupancy(columns, rows).apply {
        if (page == FIRST_SCREEN_ID && glanceWidth > 0) markCells(0, 0, glanceWidth, 1, true)
    }

    /** Rather another page than less than half of the size. */
    private fun getSizes(item: GridItem): List<Pair<Int, Int>> {
        val widths = getLengths(item.width.coerceAtMost(columns), item.minWidth)
        val heights = getLengths(item.height.coerceAtMost(rows), item.minHeight)
        return widths.flatMap { width -> heights.map { width to it } }.sortedByDescending { (width, height) -> width * height }
    }

    private fun getLengths(longest: Int, shortest: Int) = longest downTo maxOf(shortest, (longest + 1) / 2).coerceAtMost(longest)

    /** Fills the [page] from the top with something from another one. */
    private fun GridOccupancy.placeFrom(page: Int, item: GridItem) = place(item.copy(page = page, x = 0, y = 0), getSizes(item))

    /** Puts the [item] into the free place that is closest to it. */
    private fun GridOccupancy.place(item: GridItem, sizes: List<Pair<Int, Int>>): Boolean {
        for ((width, height) in sizes) {
            val free = (0..cells[0].size - height).flatMap { y -> (0..cells.size - width).map { x -> item.copy(x = x, y = y, width = width, height = height) } }
                .filter { isRegionVacant(it.x, it.y, width, height) }
            val closest = free.minByOrNull { abs(it.y - item.y) * cells.size + abs(it.x - item.x) } ?: continue
            take(closest)
            arranged += closest
            return true
        }
        return false
    }

    companion object {
        private val readingOrder = compareBy<GridItem>({ it.page }, { it.y }, { it.x })

        /** @return false if the [item] isn't inside of the grid, or if something else is there. */
        private fun GridOccupancy.take(item: GridItem): Boolean {
            val isInside = item.x >= 0 && item.y >= 0 && item.x + item.width <= cells.size && item.y + item.height <= cells[0].size
            if (!isInside || !isRegionVacant(item.x, item.y, item.width, item.height)) return false
            markCells(item.x, item.y, item.width, item.height, true)
            return true
        }
    }
}
