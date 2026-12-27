package app.ultimatelauncher.backup

import app.ultimatelauncher.SETTINGS_APP
import app.ultimatelauncher.app
import app.ultimatelauncher.context
import app.ultimatelauncher.homeScreen
import app.ultimatelauncher.smallLayout
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The earlier home screens that the user can go back to. */
class LayoutHistoryTest {
    private val history = LayoutHistory.getInstance(context)
    private val folder = File(context.filesDir, "layout_history")

    @Before
    fun start() {
        folder.deleteRecursively()
        homeScreen = smallLayout
    }

    @Test
    fun aVersionHasEverything() = runBlocking {
        history.saveBefore(LayoutHistory.Reason.PRESET)
        homeScreen = listOf(app(1, SETTINGS_APP))
        val version = history.list().single()
        assertEquals(LayoutHistory.Reason.PRESET, version.reason)
        assertNotNull(version.loadPicture())
        val backup = Backup.open(context, version.source)
        assertEquals(setOf(BackupPart.HOME), backup.info.parts)
        assertEquals(LayoutSummary(pages = 2, apps = 7, folders = 2, widgets = 0, missingApps = emptyList()), backup.layout)
        assertTrue(folder.list().orEmpty().none { it.endsWith(".tmp") })
    }

    @Test
    fun theOldestOnesGo() = runBlocking {
        folder.mkdirs()
        val file = File(folder, "1000-auto-1.zip").apply { writeText("") }
        (1001L..1030L).forEach { file.copyTo(File(folder, "$it-auto-1.zip")) }
        // One from an old version of the launcher, and something else
        file.copyTo(File(folder, "2000-before_delete.zip"))
        File(folder, "notes.txt").writeText("")

        // The oldest one could be the one that is restored now
        history.saveBefore(LayoutHistory.Reason.RESTORE)
        assertEquals(33, history.list().size)
        history.saveBefore(LayoutHistory.Reason.DELETE_PAGE)
        val left = history.list()
        assertEquals(20, left.size)
        assertEquals(left.sortedByDescending { it.time }.map { it.time }, left.map { it.time })
        assertEquals(LayoutHistory.Reason.DELETE_PAGE, left.first().reason)
        assertEquals(null, left.first { it.time == 2000L }.mode)
        assertTrue(File(folder, "notes.txt").exists())
    }
}
