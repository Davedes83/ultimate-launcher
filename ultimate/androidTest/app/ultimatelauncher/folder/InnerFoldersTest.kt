package app.ultimatelauncher.folder

import android.content.Intent
import app.ultimatelauncher.SETTINGS_APP
import app.ultimatelauncher.context
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_DESKTOP
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class InnerFoldersTest {
    private val setting = UltimateSettings.get(context).foldersInFolders
    private val outer = createFolder(1)
    private val other = createFolder(2)

    private fun createFolder(newId: Int) = FolderInfo().apply {
        id = newId
        container = CONTAINER_DESKTOP
    }

    private fun createApp(newId: Int) = WorkspaceItemInfo().apply {
        id = newId
        intent = Intent(Intent.ACTION_MAIN).setComponent(SETTINGS_APP)
    }

    private fun FolderInfo.put(item: ItemInfo) {
        item.container = id
        getContents().add(item)
    }

    @Before
    fun turnOn() = setting.set(true)

    @After
    fun turnOff() = setting.reset()

    @Test
    fun aFolderAcceptsAnotherOne() {
        assertTrue(InnerFolders.accepts(context, outer, other))
        assertFalse(InnerFolders.accepts(context, outer, outer))
    }

    @Test
    fun onlyIfItsOn() {
        setting.set(false)
        assertFalse(InnerFolders.accepts(context, outer, other))
        assertTrue(InnerFolders.accepts(context, outer, createApp(3)))
    }

    @Test
    fun onlyOneLevel() {
        outer.put(other)
        val third = createFolder(3)
        assertTrue(other.isInner)
        assertFalse("into an inner one", InnerFolders.accepts(context, other, third))
        assertFalse("with an inner one", InnerFolders.accepts(context, third, outer))
        assertTrue("a second one", InnerFolders.accepts(context, outer, third))
        assertTrue("an app into an inner one", InnerFolders.accepts(context, other, createApp(4)))
    }

    @Test
    fun foldersOfTheAppDrawerStayThere() {
        assertFalse(InnerFolders.accepts(context, FolderInfo(), other))
        assertFalse(InnerFolders.accepts(context, outer, FolderInfo()))
    }

    @Test
    fun appsOfInnerFoldersCount() {
        outer.put(createApp(3))
        outer.put(other)
        other.put(createApp(4))
        other.put(createApp(5))
        assertEquals(listOf(3, 4, 5), outer.getAppContents().map { it.id })
        assertTrue(outer.anyMatch { it.id == 5 })
        assertFalse(outer.anyMatch { it.id == 6 })
    }

    @Test
    fun twoAppsBecomeAFolder() {
        val app = createApp(9)
        outer.put(createApp(3))
        assertFalse("nothing else would be left", InnerFolders.canCreate(context, outer, app))
        outer.put(createApp(4))
        assertTrue(InnerFolders.canCreate(context, outer, app))
        assertFalse("a folder", InnerFolders.canCreate(context, outer, other))
        setting.set(false)
        assertFalse("turned off", InnerFolders.canCreate(context, outer, app))
    }
}
