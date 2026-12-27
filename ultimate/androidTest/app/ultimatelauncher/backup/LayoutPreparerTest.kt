package app.ultimatelauncher.backup

import app.ultimatelauncher.DOCK
import app.ultimatelauncher.GONE_APP
import app.ultimatelauncher.SETTINGS_APP
import app.ultimatelauncher.app
import app.ultimatelauncher.byId
import app.ultimatelauncher.context
import app.ultimatelauncher.createLayoutFile
import app.ultimatelauncher.describe
import app.ultimatelauncher.emptyFolder
import app.ultimatelauncher.folder
import app.ultimatelauncher.item
import app.ultimatelauncher.ownSerial
import app.ultimatelauncher.readLayoutFile
import app.ultimatelauncher.smallLayout
import app.ultimatelauncher.widget
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.model.data.LauncherAppWidgetInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import java.io.File
import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** A saved home screen has to fit to the phone where it's restored. */
class LayoutPreparerTest {
    private val folder = emptyFolder("preparer")
    private val file = File(folder, "launcher.db")
    private val picture = byteArrayOf(1, 2, 3)

    private fun prepare(keepsMissingApps: Boolean = true) = LayoutPreparer(context, keepsMissingApps).prepare(file)

    private fun Int.isRestoredAs(state: Int) = assertEquals(state, readLayoutFile(file).byId(this)?.getAsInteger(Favorites.RESTORED))

    @Test
    fun whatIsOnThePhoneStaysAsItIs() {
        createLayoutFile(file, Favorites.TABLE_NAME to smallLayout)
        assertTrue(prepare())
        assertEquals(smallLayout.describe(), readLayoutFile(file).describe())
    }

    @Test
    fun aMissingAppKeepsItsPictureAndName() {
        createLayoutFile(file, Favorites.TABLE_NAME to listOf(app(1, GONE_APP, title = "Gone") { put(Favorites.ICON, picture) }))
        prepare()
        1.isRestoredAs(WorkspaceItemInfo.FLAG_RESTORED_ICON or WorkspaceItemInfo.FLAG_RESTORE_STARTED)
        val row = readLayoutFile(file).byId(1)!!
        assertEquals("Gone", row.getAsString(Favorites.TITLE))
        assertArrayEquals(picture, row.getAsByteArray(Favorites.ICON))
    }

    @Test
    fun missingAppsCanBeLeftOut() {
        createLayoutFile(file, Favorites.TABLE_NAME to listOf(app(1, GONE_APP), app(2, SETTINGS_APP, x = 1)))
        prepare(keepsMissingApps = false)
        assertNull(readLayoutFile(file).byId(1))
        assertNotNull(readLayoutFile(file).byId(2))
    }

    @Test
    fun anInstalledAppIsDrawnFromTheApp() {
        createLayoutFile(
            file,
            Favorites.TABLE_NAME to listOf(
                app(1, SETTINGS_APP) {
                    put(Favorites.ICON, picture)
                    put(Favorites.RESTORED, WorkspaceItemInfo.FLAG_RESTORED_ICON or WorkspaceItemInfo.FLAG_RESTORE_STARTED)
                },
            ),
        )
        prepare()
        1.isRestoredAs(0)
        assertNull(readLayoutFile(file).byId(1)!!.getAsByteArray(Favorites.ICON))
    }

    @Test
    fun theUserHasAnotherNumberOnAnotherPhone() {
        val other = ownSerial + 7
        createLayoutFile(file, Favorites.TABLE_NAME to listOf(app(1, SETTINGS_APP) { put(Favorites.PROFILE_ID, other) }), serial = other)
        prepare()
        assertEquals(ownSerial, readLayoutFile(file).byId(1)!!.getAsLong(Favorites.PROFILE_ID))
    }

    @Test
    fun appsOfAProfileThatIsNotHereAreLeftOut() {
        createLayoutFile(file, Favorites.TABLE_NAME to listOf(app(1, SETTINGS_APP), app(2, SETTINGS_APP, x = 1) { put(Favorites.PROFILE_ID, ownSerial + 999) }))
        prepare()
        assertNotNull(readLayoutFile(file).byId(1))
        assertNull(readLayoutFile(file).byId(2))
    }

    @Test
    fun widgetsAreAddedAgain() {
        createLayoutFile(
            file,
            Favorites.TABLE_NAME to listOf(
                widget(1, "com.android.settings/.NoSuchWidget", number = 123_456),
                widget(2, "org.example.gone/.Widget", number = 123_457, y = 2),
                item(3, Favorites.ITEM_TYPE_CUSTOM_APPWIDGET, x = 2) { put(Favorites.APPWIDGET_ID, LauncherAppWidgetInfo.CUSTOM_WIDGET_ID) },
            ),
        )
        val preparer = LayoutPreparer(context, keepsMissingApps = true)
        preparer.prepare(file)
        val new = LauncherAppWidgetInfo.FLAG_ID_NOT_VALID or LauncherAppWidgetInfo.FLAG_PROVIDER_NOT_READY or LauncherAppWidgetInfo.FLAG_UI_NOT_READY
        1.isRestoredAs(new)
        2.isRestoredAs(new or LauncherAppWidgetInfo.FLAG_RESTORE_STARTED)
        assertTrue(preparer.keptWidgets.isEmpty())
    }

    @Test
    fun theHomeScreensOfAllModesArePrepared() {
        createLayoutFile(file, "favorites_1" to listOf(app(1, GONE_APP)), "favorites_20001" to listOf(app(1, GONE_APP)), "other" to listOf(app(1, GONE_APP)))
        assertTrue(prepare(keepsMissingApps = false))
        assertTrue(readLayoutFile(file, "favorites_1").isEmpty())
        assertTrue(readLayoutFile(file, "favorites_20001").isEmpty())
        assertEquals(1, readLayoutFile(file, "other").size)
    }

    @Test
    fun theSummaryHasTheNamesOfMissingApps() {
        createLayoutFile(
            file,
            Favorites.TABLE_NAME to listOf(
                app(1, SETTINGS_APP),
                app(2, GONE_APP, screen = 3, title = "zebra"),
                app(3, GONE_APP, container = DOCK, title = "zebra"),
                app(4, GONE_APP.copyTo("org.example.other"), container = 5, title = "Apple"),
                folder(5, "Folder", x = 2),
                widget(6, "org.example.widget/.Widget", number = 9, y = 2),
            ),
        )
        val summary = LayoutPreparer(context, keepsMissingApps = true).summarize(file)
        assertEquals(LayoutSummary(pages = 2, apps = 4, folders = 1, widgets = 1, missingApps = listOf("Apple", "org.example.widget", "zebra")), summary)
        // Only looking at it changes nothing
        2.isRestoredAs(0)
    }

    @Test
    fun aFileWithoutAHomeScreenIsRecognized() {
        createLayoutFile(file, "other" to emptyList())
        assertFalse(prepare())
        file.writeText("This isn't a database, but it's long enough to look like one at first")
        assertThrows(IOException::class.java) { prepare() }
    }

    private fun android.content.ComponentName.copyTo(other: String) = android.content.ComponentName(other, className)
}
