package app.ultimatelauncher.backup

import android.graphics.Bitmap
import android.net.Uri
import app.ultimatelauncher.GONE_APP
import app.ultimatelauncher.SETTINGS_APP
import app.ultimatelauncher.app
import app.ultimatelauncher.context
import app.ultimatelauncher.describe
import app.ultimatelauncher.emptyFolder
import app.ultimatelauncher.homeScreen
import app.ultimatelauncher.modes.LayoutModes
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.smallLayout
import com.android.launcher3.LauncherSettings.Favorites
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * Makes a real backup and restores it. The launcher has to start again in between, so `ultimate/test/tests.sh` runs each
 * step by itself, in this order.
 */
@RunWith(JUnit4::class)
class RestartTest {
    private val folder = File(context.filesDir, "test/restart")
    private val file = File(folder, "home.launcherbackup")
    private val expected = File(folder, "expected")
    private val expectedMode = File(folder, "expected_mode")
    private val settings = UltimateSettings.get(context)
    private val modes = LayoutModes.getInstance(context)
    private val ownFont = File(context.filesDir, "customFonts/test.ttf")

    private val home get() = homeScreen.map { it.apply { put(Favorites.RESTORED, 0) } }.describe()

    /** Makes everything look like another launcher that somebody has used for a while. */
    private fun changeEverything() = runBlocking {
        modes.state.value.modes.drop(1).forEach { modes.delete(it.id) }
        homeScreen = listOf(app(1, SETTINGS_APP, x = 2, y = 2, title = "Something else"))
        settings.allowRotation.set(false)
        settings.showStatusBar.set(true)
        settings.darkStatusBar.set(false)
        ownFont.delete()
        settings.flush()
    }

    private fun checkIsBack() = runBlocking {
        assertFalse("The folder is still there", File(context.filesDir, "restore").exists())
        assertEquals(expected.readText(), home)
        assertEquals(true, settings.allowRotation.value)
        assertEquals(false, settings.showStatusBar.value)
        assertEquals(true, settings.darkStatusBar.value)
        assertEquals("font", ownFont.readText())
        val names = modes.state.value.modes.map { it.name }
        assertEquals("$names", 2, names.size)
        assertEquals("Second", names[1])
        modes.switchTo(modes.state.value.modes[1].id)
        assertEquals(expectedMode.readText(), home)
        modes.switchTo(modes.state.value.modes[0].id)
        assertEquals(expected.readText(), home)
    }

    private fun prepareRestore(source: File = file, keepsMissingApps: Boolean = true) = runBlocking {
        val backup = Backup.open(context, Uri.fromFile(source))
        Restorer.prepare(context, backup, setOf(BackupPart.HOME), keepsMissingApps)
        backup
    }

    @Test
    fun step1_backUp() = runBlocking {
        emptyFolder("restart")
        modes.switchTo(modes.state.value.modes.first().id)
        modes.state.value.modes.drop(1).forEach { modes.delete(it.id) }
        homeScreen = listOf(app(70, SETTINGS_APP, x = 3, y = 3, title = "In the second mode"))
        expectedMode.writeText(home)
        modes.create("Second", isCopy = true)
        homeScreen = smallLayout + app(80, GONE_APP, screen = 1, y = 4, title = "Gone")
        expected.writeText(home)
        settings.allowRotation.set(true)
        settings.showStatusBar.set(false)
        settings.darkStatusBar.set(true)
        ownFont.apply { parentFile?.mkdirs() }.writeText("font")
        BackupWriter.write(context, Uri.fromFile(file), setOf(BackupPart.HOME), Bitmap.createBitmap(9, 16, Bitmap.Config.ARGB_8888))

        changeEverything()
        val backup = prepareRestore()
        assertEquals(LayoutSummary(pages = 2, apps = 8, folders = 2, widgets = 0, missingApps = listOf("Gone")), backup.layout)
        assertFalse(backup.isFromOther)
    }

    /** After that, Android stops the launcher in the middle of the next restore: only the databases are in their place. */
    @Test
    fun step2_isBack() {
        checkIsBack()
        changeEverything()
        prepareRestore()
        val new = File(context.filesDir, "restore")
        val databases = BackupFiles.getDatabasesFolder(context)
        databases.listFiles().orEmpty().forEach { it.delete() }
        File(new, "cleared").createNewFile()
        File(new, "databases").listFiles().orEmpty().forEach { assertTrue(it.renameTo(File(databases, it.name))) }
    }

    /** After that, it's stopped before the new files are complete, so nothing may change. */
    @Test
    fun step3_isBackAfterAnInterruption() {
        checkIsBack()
        changeEverything()
        prepareRestore()
        assertTrue(File(context.filesDir, "restore/ready").delete())
    }

    @Test
    fun step4_nothingHasChanged() {
        assertEquals("Something else", homeScreen.single().getAsString(Favorites.TITLE))
        assertEquals(false, settings.allowRotation.value)
        assertFalse(File(context.filesDir, "restore").exists())
        // Only the home screen, without the app that isn't there. The modes and most settings stay
        prepareRestore(keepsMissingApps = false)
    }

    /** After that, half of a backup and something else can't be restored. */
    @Test
    fun step5_isBackWithoutMissingApps() {
        assertEquals(expected.readText().lines().filterNot { "org.example.gone" in it }.joinToString("\n"), home)
        val before = home
        val broken = File(folder, "broken").apply { writeBytes(file.readBytes().let { it.copyOf(it.size / 2) }) }
        assertThrows(IOException::class.java) { prepareRestore(broken) }
        assertFalse("Half of a backup would be used", File(context.filesDir, "restore/ready").exists())
        assertEquals(before, home)
    }

    @Test
    fun step6_stillThere() {
        assumeTrue(expected.exists())
        assertEquals(expected.readText().lines().filterNot { "org.example.gone" in it }.joinToString("\n"), home)
    }
}
