package app.ultimatelauncher.folder

import android.content.ComponentName
import android.content.Intent
import app.ultimatelauncher.context
import app.ultimatelauncher.drawer.DrawerSortKeys
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_DESKTOP
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderSortingTest {
    private val setting = UltimateSettings.get(context).folderOrder
    private val folder = FolderInfo().apply {
        id = 1
        container = CONTAINER_DESKTOP
        put("Music")
        put("Calendar")
        put("Weather")
    }

    private fun FolderInfo.put(name: String) {
        val app = WorkspaceItemInfo()
        app.title = name
        app.intent = Intent(Intent.ACTION_MAIN).setComponent(ComponentName("test.${name.lowercase()}", "Main"))
        app.container = id
        app.rank = getContents().size
        getContents().add(app)
    }

    private fun shown() = names(FolderSorting.sort(context, folder))

    private fun names(items: List<ItemInfo>) = items.map { "${it.title}" }

    @After
    fun turnOff() = setting.reset()

    @Test
    fun myOrderIsTheFirstOne() {
        assertFalse(FolderSorting.isSorted(context, folder))
        assertEquals(listOf("Music", "Calendar", "Weather"), shown())
    }

    @Test
    fun onlyTheViewIsSorted() {
        setting.set(FolderOrder.NAME)
        assertEquals(listOf("Calendar", "Music", "Weather"), shown())
        assertEquals(listOf("Music", "Calendar", "Weather"), names(folder.getContents()))
        assertEquals(listOf(0, 1, 2), folder.getContents().map { it.rank })
        setting.reset()
        assertEquals(listOf("Music", "Calendar", "Weather"), shown())
    }

    @Test
    fun newAppsGoToTheirPlace() {
        setting.set(FolderOrder.NAME)
        folder.put("Maps")
        assertEquals(listOf("Calendar", "Maps", "Music", "Weather"), shown())
    }

    @Test
    fun aFolderCanHaveItsOwnOrder() {
        setting.set(FolderOrder.NAME)
        FolderOrder.entries.forEach {
            FolderOrder.set(folder, it, null)
            assertEquals(it, FolderOrder.of(folder))
        }
        FolderOrder.set(folder, FolderOrder.MY_ORDER, null)
        assertFalse(FolderSorting.isSorted(context, folder))
        FolderOrder.set(folder, null, null)
        assertNull(FolderOrder.of(folder))
        assertTrue(FolderSorting.isSorted(context, folder))
    }

    @Test
    fun otherOptionsOfTheFolderStay() {
        val others = FolderInfo.FLAG_COVER_MODE or FolderInfo.FLAG_MANUAL_FOLDER_NAME or FolderInfo.FLAG_MULTI_PAGE_ANIMATION
        folder.options = others
        FolderOrder.set(folder, FolderOrder.MOST_USED, null)
        assertTrue(folder.hasOption(FolderInfo.FLAG_COVER_MODE))
        FolderOrder.set(folder, null, null)
        assertEquals(others, folder.options)
    }

    @Test
    fun foldersInTheDrawerAreSortedThere() {
        setting.set(FolderOrder.NAME)
        folder.container = ItemInfo.NO_ID
        assertFalse(FolderSorting.isSorted(context, folder))
    }

    @Test
    fun usageIsFoundForAppsOnTheHomeScreen() {
        val app = folder.getContents().first()
        assertEquals(5L, DrawerSortKeys(mapOf("test.music" to 5L))[app])
        assertEquals(7L, DrawerSortKeys(mapOf("${app.componentKey}" to 7L, "test.music" to 5L))[app])
    }
}
