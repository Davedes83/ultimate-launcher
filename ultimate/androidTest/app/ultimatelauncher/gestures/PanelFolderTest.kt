package app.ultimatelauncher.gestures

import app.ultimatelauncher.SETTINGS_APP
import app.ultimatelauncher.context
import app.ultimatelauncher.icons.PackIcon
import app.ultimatelauncher.settings.SettingsFile
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.sidedock.SideDockIcons
import com.android.launcher3.util.ComponentKey
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** What only the dynamic panel has. */
class PanelFolderTest {
    private val s = UltimateSettings.get(context)
    private val app = OpenApp(ComponentKey(SETTINGS_APP, android.os.Process.myUserHandle()), "Settings")
    private val folder = PanelFolder(1, "Tools \u2764", listOf(app))
    private val itemsBefore = s.sideDockItems.value
    private val iconsBefore = s.sideDockIcons.value

    @Before
    fun start() {
        s.sideDockItems.set(listOf(folder, app, SimpleAction.APP_DRAWER))
        s.sideDockIcons.set(emptyMap())
    }

    @After
    fun goBack() {
        s.sideDockItems.set(itemsBefore)
        s.sideDockIcons.set(iconsBefore)
    }

    @Test
    fun itSurvivesABackup() {
        val items = listOf<Action>(folder, PanelFolder(2, "", emptyList()))
        val text = SettingsFile.JSON.encodeToString(items)
        assertEquals(items, SettingsFile.JSON.decodeFromString<List<Action>>(text))
    }

    @Test
    fun aFolderKeepsItsIconWhenItChanges() {
        val icon = PackIcon("pack", "tools")
        SideDockIcons.set(context, SideDockIcons.getKey(folder), icon)
        assertEquals(icon, SideDockIcons[context, folder.copy(name = "Work", apps = emptyList())])
        assertNull(SideDockIcons[context, app])
    }

    @Test
    fun iconsOfWhatIsGoneAreForgotten() {
        SideDockIcons.set(context, SideDockIcons.getKey(folder), PackIcon("pack", "tools"))
        s.sideDockItems.set(listOf(app))
        SideDockIcons.set(context, SideDockIcons.getKey(app), PackIcon("pack", "app"))
        assertEquals(setOf(SideDockIcons.getKey(app)), s.sideDockIcons.value.keys)
    }
}
