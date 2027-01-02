package app.ultimatelauncher.pages

import app.ultimatelauncher.context
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherModel
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.model.BgDataModel
import com.android.launcher3.model.WorkspaceItemSpaceFinder
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import com.android.launcher3.util.IntArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** With many new apps at once, 1.1.6 crashed as soon as the first new page was full. */
class NewPagesTest {
    @Test
    fun moreNewAppsThanFitOnOnePage() {
        val model = LauncherAppState.getInstance(context).model
        val profile = LauncherAppState.getIDP(context)
        val data = LauncherModel::class.java.getDeclaredField("mBgDataModel").apply { isAccessible = true }.get(model) as BgDataModel
        val perPage = profile.numColumns * profile.numRows
        val places = MODEL_EXECUTOR.submit<List<Triple<Int, Int, Int>>> {
            val finder = WorkspaceItemSpaceFinder(data, profile, model)
            val before = model.modelDbController.newScreenId
            val pages = IntArray()
            val newPages = IntArray()
            val added = ArrayList<ItemInfo>()
            repeat(perPage * 5 / 2) {
                val (page, x, y) = finder.findSpaceForItem(pages, newPages, added, 1, 1, context)
                added += WorkspaceItemInfo().apply {
                    container = Favorites.CONTAINER_DESKTOP
                    screenId = page
                    cellX = x
                    cellY = y
                }
            }
            assertEquals("the database doesn't know the new pages yet", before, model.modelDbController.newScreenId)
            assertEquals(3, newPages.size())
            added.map { Triple(it.screenId, it.cellX, it.cellY) }
        }.get()
        assertEquals("every app has its own place", places.size, places.toSet().size)
        assertTrue(places.none { HiddenPages.isHidden(it.first) })
    }
}
