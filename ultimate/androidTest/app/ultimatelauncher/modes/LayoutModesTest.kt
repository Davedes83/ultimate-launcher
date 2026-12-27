package app.ultimatelauncher.modes

import app.ultimatelauncher.DOCK
import app.ultimatelauncher.SETTINGS_APP
import app.ultimatelauncher.app
import app.ultimatelauncher.byId
import app.ultimatelauncher.context
import app.ultimatelauncher.describe
import app.ultimatelauncher.homeScreen
import app.ultimatelauncher.smallLayout
import app.ultimatelauncher.widget
import com.android.launcher3.LauncherSettings.Favorites
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Several home screens to switch between. Each one has to be there again exactly as the user left it. */
class LayoutModesTest {
    private val modes = LayoutModes.getInstance(context)
    private val first get() = modes.state.value.modes.first().id
    private val currentId get() = modes.state.value.currentId

    @Before
    fun start() = runBlocking {
        modes.onTriggered(0)
        modes.switchTo(first)
        modes.state.value.modes.drop(1).forEach { modes.delete(it.id) }
        homeScreen = smallLayout
    }

    @After
    fun end() = start()

    @Test
    fun eachOneKeepsItsOwnHomeScreen() = runBlocking {
        val before = homeScreen.describe()
        val second = modes.create("Copy", isCopy = true)
        assertEquals(before, homeScreen.describe())
        modes.switchTo(second)
        assertEquals(second, currentId)
        assertEquals(before, homeScreen.describe())

        homeScreen = listOf(app(50, SETTINGS_APP, x = 1, y = 3, title = "Only here"))
        val changed = homeScreen.describe()
        modes.switchTo(first)
        assertEquals(before, homeScreen.describe())
        modes.switchTo(second)
        assertEquals(changed, homeScreen.describe())
    }

    @Test
    fun anEmptyOneOnlyHasTheDock() = runBlocking {
        homeScreen = smallLayout + listOf(app(20, SETTINGS_APP, container = 21), app(22, SETTINGS_APP, container = 21, rank = 1)) +
            app(21, SETTINGS_APP, container = DOCK, screen = 3, x = 3).apply { put(Favorites.ITEM_TYPE, Favorites.ITEM_TYPE_FOLDER) }
        modes.switchTo(modes.create("Empty", isCopy = false))
        // With what is in the folders of the dock
        assertEquals(listOf(8, 9, 20, 21, 22), homeScreen.map { it.getAsInteger(Favorites._ID) })
    }

    @Test
    fun theOneInUseCanBeDeleted() = runBlocking {
        val before = homeScreen.describe()
        val second = modes.create("Second", isCopy = false)
        modes.switchTo(second)
        modes.delete(second)
        assertEquals(first, currentId)
        assertEquals(before, homeScreen.describe())
        assertNull(modes.state.value.modes.firstOrNull { it.id == second })
        // The last one stays
        modes.delete(first)
        assertEquals(1, modes.state.value.modes.size)
        assertEquals(before, homeScreen.describe())
    }

    @Test
    fun theOthersKeepTheirWidgetsAndNumbers() = runBlocking {
        homeScreen = smallLayout + widget(900, "org.example/.Widget", number = 777, x = 2, y = 3)
        modes.switchTo(modes.create("Empty", isCopy = false))
        assertTrue(LayoutModes.isWidgetInOtherMode(context, 777))
        assertEquals(setOf(2, 5), LayoutModes.getOtherFolderIds(context))
        assertEquals(900, LayoutModes.getMaxItemId(context))
        modes.switchTo(first)
        assertEquals(false, LayoutModes.isWidgetInOtherMode(context, 777))
    }

    @Test
    fun aTriggerBringsTheOldOneBack() = runBlocking {
        val work = modes.create("Work", isCopy = true)
        val evening = modes.create("Evening", isCopy = true)
        modes.switchTo(evening)
        modes.onTriggered(work)
        assertEquals(work, currentId)
        modes.onTriggered(0)
        assertEquals(evening, currentId)

        // One that was chosen by hand in the meantime stays
        modes.onTriggered(work)
        modes.switchTo(first)
        modes.onTriggered(0)
        assertEquals(first, currentId)

        // From one trigger to the next, and back to where it was before the first one
        modes.onTriggered(work)
        modes.onTriggered(evening)
        assertEquals(evening, currentId)
        modes.onTriggered(0)
        assertEquals(first, currentId)
    }

    @Test
    fun aDeletedOneCanNotComeBack() = runBlocking {
        val work = modes.create("Work", isCopy = true)
        val evening = modes.create("Evening", isCopy = true)
        modes.switchTo(evening)
        modes.onTriggered(work)
        modes.delete(evening)
        modes.onTriggered(0)
        assertTrue("$currentId", modes.state.value.current != null)
        // A new one doesn't start with what was left of the old one
        homeScreen = listOf(app(60, SETTINGS_APP, y = 2))
        val new = modes.create("New", isCopy = true)
        modes.switchTo(new)
        assertEquals(1, homeScreen.size)
    }

    @Test
    fun allAppsOnTheHomeScreenAndBack() = runBlocking {
        val before = homeScreen.describe()
        modes.showAllOnHome(isOn = false)
        homeScreen = smallLayout + app(30, SETTINGS_APP, screen = 2, y = 1)
        val all = homeScreen.describe()
        modes.showNormal()
        assertEquals(before, homeScreen.describe())
        modes.showAllOnHome(isOn = false)
        assertEquals(all, homeScreen.describe())
        modes.showNormal()
        assertEquals(before, homeScreen.describe())
    }

    @Test
    fun whatNoLongerFitsMoves() = runBlocking {
        val second = modes.create("Second", isCopy = true)
        homeScreen = smallLayout + app(40, SETTINGS_APP, screen = 1, x = 30, y = 30, title = "Far away")
        modes.switchTo(second)
        modes.switchTo(first)
        val moved = homeScreen.byId(40)!!
        assertTrue(moved.getAsInteger(Favorites.CELLX) < 13 && moved.getAsInteger(Favorites.CELLY) < 13)
        assertEquals("Far away", moved.getAsString(Favorites.TITLE))
    }
}
