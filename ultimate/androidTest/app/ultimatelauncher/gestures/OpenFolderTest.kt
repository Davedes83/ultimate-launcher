package app.ultimatelauncher.gestures

import app.ultimatelauncher.settings.SettingsFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The folder that a gesture opens. */
class OpenFolderTest {

    private fun OpenFolder.find(vararg folders: Pair<Int, String>) = findIn(folders.toList(), { it.first }, { it.second })?.first

    @Test
    fun itFindsTheSameFolder() {
        val games = OpenFolder(5, "Games")
        assertEquals("the same one", 5, games.find(3 to "Games", 5 to "Games", 7 to "Work"))
        assertEquals("with a new name", 5, games.find(3 to "Work", 5 to "Fun"))
        assertEquals("in another mode, or after moving from another launcher", 12, games.find(11 to "Work", 12 to "Games"))
        assertEquals("another folder got its number", 12, games.find(5 to "Work", 12 to "Games"))
        assertNull("gone", games.find(3 to "Work"))
        assertNull("no folders", games.find())
    }

    @Test
    fun foldersWithoutANameHaveOnlyTheirNumber() {
        val folder = OpenFolder(5, "")
        assertEquals(5, folder.find(3 to "", 5 to ""))
        assertNull(folder.find(3 to ""))
    }

    @Test
    fun itSurvivesABackup() {
        for (action in listOf(OpenFolder(5, "Games \u2764 \"x\""), OpenFolder(6, "", isInDrawer = true))) {
            val text = SettingsFile.JSON.encodeToString<Action>(action)
            assertEquals(action, SettingsFile.JSON.decodeFromString<Action>(text))
        }
    }
}
