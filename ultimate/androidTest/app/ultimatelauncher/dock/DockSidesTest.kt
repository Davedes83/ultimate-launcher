package app.ultimatelauncher.dock

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class DockSidesTest {
    private fun change(more: Int, side: Int = 20, icons: Int = 5): Rect = Rect(side, 7, side, 9).also { DockSides.change(it, more, WIDTH, icons, ICON) }

    /** Where the first icon begins. */
    private fun findFirst(padding: Rect, icons: Int = 5) = padding.left + (WIDTH - padding.left - padding.right) / icons / 2 - ICON / 2

    @Test
    fun nothingChangesAtZero() = assertEquals(Rect(20, 7, 20, 9), change(0))

    @Test
    fun moreAndLess() {
        assertEquals(Rect(50, 7, 50, 9), change(30))
        assertEquals(Rect(-10, 7, -10, 9), change(-30))
    }

    @Test
    fun iconsStayOnTheScreen() = listOf(2, 4, 5, 7).forEach { assertEquals("$it icons", 0f, findFirst(change(-1000, icons = it), it).toFloat(), 1f) }

    @Test
    fun iconsNeverCoverEachOther() {
        val padding = change(1000)
        assertEquals(ICON, (WIDTH - padding.left - padding.right) / 5)
    }

    private companion object {
        const val WIDTH = 1000
        const val ICON = 100
    }
}
