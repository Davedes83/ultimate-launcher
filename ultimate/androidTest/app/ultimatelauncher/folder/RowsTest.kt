package app.ultimatelauncher.folder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The places of the apps in a folder that is open on the full screen. */
class RowsTest {
    private fun find(count: Int, bottom: Float = 1000f, isRtl: Boolean = false) = RoundPlacement.rows(count, 0f, 0f, 400f, bottom, 100f, 4, isRtl)

    @Test
    fun aFewAppsAreInTheMiddle() {
        val places = checkNotNull(find(6)).pages.single()
        assertEquals(listOf(50f, 150f, 250f, 350f, 50f, 150f), places.map { it.x })
        assertEquals(500f, (places.first().y + places.last().y) / 2, 0.1f)
    }

    @Test
    fun theRestIsOnOtherPages() {
        val pages = checkNotNull(find(50)).pages
        assertEquals(50, pages.sumOf { it.size })
        assertTrue(pages.size > 1)
        assertTrue("the first page is full", pages.first().size > pages.last().size)
        assertTrue(pages.flatten().all { it.y - 50 >= 0 && it.y + 50 <= 1000 })
        assertEquals("they start at the same height", pages.first().first(), pages.last().first())
    }

    @Test
    fun fromTheRight() = assertEquals(350f, checkNotNull(find(1, isRtl = true)).pages.single().single().x)

    @Test
    fun withoutSpace() = assertNull(find(3, bottom = 90f))
}
