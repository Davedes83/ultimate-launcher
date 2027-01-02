package app.ultimatelauncher.folder

import android.graphics.PointF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where something goes that is dropped in an open folder. */
class FolderPlacesTest {
    private val places = RoundPlaces(PointF(), 0f, 1f, listOf(listOf(PointF(50f, 50f), PointF(150f, 50f)), listOf(PointF(50f, 50f))))

    @Test
    fun theClosestOneOnThePage() {
        assertEquals(1, places.findClosest(0, PointF(120f, 60f), 100f))
        assertEquals("other pages come first", 2, places.findClosest(1, PointF(120f, 60f), 100f))
    }

    @Test
    fun notFromFarAway() {
        assertNull(places.findClosest(0, PointF(150f, 500f), 100f))
        assertNull("no such page", places.findClosest(2, PointF(50f, 50f), 100f))
    }
}
