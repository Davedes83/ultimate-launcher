package app.ultimatelauncher.grid

import app.ultimatelauncher.pages.HiddenPages
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A change of the grid must not lose anything, whatever is on the home screen. */
class GridArrangerTest {
    private val random = Random(42)

    @Test
    fun whatFitsStaysWhereItIs() {
        val items = listOf(GridItem(1, 0, 0, 2), GridItem(2, 0, 1, 2, 2, 2), GridItem(3, 1, 3, 4), GridItem(4, HiddenPages.FIRST_ID, 0, 0))
        assertEquals(items.toSet(), GridArranger(4, 5, glanceWidth = 4).arrange(items).toSet())
    }

    @Test
    fun anEmptyHomeScreen() = assertEquals(emptyList<GridItem>(), GridArranger(4, 5, 4).arrange(emptyList()))

    /** Tries many home screens in many grids. Some of them are broken, with things on top of each other or outside. */
    @Test
    fun nothingGetsLost() = repeat(1500) { round ->
        val columns = random.nextInt(3, 13)
        val rows = random.nextInt(3, 13)
        val glance = if (random.nextBoolean()) random.nextInt(1, columns + 1) else 0
        val dock = if (random.nextBoolean()) DockShape(random.nextInt(3, 9), random.nextInt(1, 3), random.nextInt(1, 4)) else DockShape(0, 0, 0)
        val items = List(random.nextInt(0, 60)) { id -> createItem(id, dock) }
        val result = GridArranger(columns, rows, glance, dock).arrange(items)
        val description = "round $round: $columns x $rows, glance $glance, $dock\n$items\n$result"

        assertEquals(description, items.map { it.id }.sorted(), result.map { it.id }.sorted())
        val taken = mutableSetOf<List<Any>>()
        for (item in result) {
            val (width, height) = if (item.isInDock) dock.columns to dock.rows else columns to rows
            assertTrue(description, item.x >= 0 && item.y >= 0 && item.x + item.width <= width && item.y + item.height <= height)
            for (x in item.x until item.x + item.width) {
                for (y in item.y until item.y + item.height) assertTrue("$item is on top of another one. $description", taken.add(listOf(item.isInDock, item.page, x, y)))
            }
            if (!item.isInDock && item.page == 0 && item.y == 0) assertTrue("$item covers At a Glance. $description", item.x >= glance)
            if (item.isInDock) assertTrue(description, item.page < dock.pages)
            // What is hidden stays hidden, and the other way round
            val old = items.first { it.id == item.id }
            if (!old.isInDock) assertEquals(description, HiddenPages.isHidden(old.page), HiddenPages.isHidden(item.page))
        }
    }

    private fun createItem(id: Int, dock: DockShape): GridItem {
        val isInDock = dock.pages > 0 && random.nextInt(4) == 0
        val isLarge = random.nextInt(3) == 0
        fun size() = if (isLarge && !isInDock) random.nextInt(1, 7) else 1
        val width = size()
        val height = size()
        return GridItem(
            id = id,
            page = if (random.nextInt(8) == 0 && !isInDock) HiddenPages.FIRST_ID + random.nextInt(2) else random.nextInt(0, 4),
            x = random.nextInt(0, 9), y = random.nextInt(0, 9), width = width, height = height,
            minWidth = random.nextInt(1, width + 1), minHeight = random.nextInt(1, height + 1), isInDock = isInDock,
        )
    }
}
