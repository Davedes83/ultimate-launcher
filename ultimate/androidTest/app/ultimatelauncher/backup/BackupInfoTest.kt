package app.ultimatelauncher.backup

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** The description of a backup, and the names of the files in it. */
class BackupInfoTest {
    private fun read(text: String) = BackupInfo.read(text.byteInputStream())

    @Test
    fun itCanBeReadAgain() {
        val info = BackupInfo(
            app = "1.0.0",
            phone = "Phone",
            time = 1234567890123,
            parts = setOf(BackupPart.HOME, BackupPart.WALLPAPER),
            grid = BackupGrid(5, 7, 4),
            needsDarkText = true,
            widgets = mapOf(12 to SavedWidget(hasGlass = false, stack = SavedStack("OFF", listOf("a/b", "c/d")))),
        )
        assertEquals(info, read(info.write()))
    }

    @Test
    fun aNewerVersionMayAddSomething() = assertEquals("Phone", read("""{"version":2,"phone":"Phone","something":{"new":[1,2]}}""").phone)

    @Test
    fun aMuchNewerOneIsNotTouched() {
        assertThrows(BackupInfo.TooNewException::class.java) { read("""{"version":3,"grid":"in another form"}""") }
    }

    @Test
    fun aBrokenOneIsAnError() {
        listOf("", "{", "[]", "null", """{"version":"x"}""", """{"grid":5}""").forEach { text -> assertThrows("\"$text\"", IOException::class.java) { read(text) } }
    }

    @Test
    fun backupsFromBeforeCanBeRead() {
        // 3: time {1: seconds}, 4: parts, 7: grid {1: "5,6", 2: dock}, 8: dark text
        val bytes = byteArrayOf(0x1A, 0x02, 0x08, 100, 0x20, 0x03, 0x3A, 0x07, 0x0A, 0x03, '5'.code.toByte(), ','.code.toByte(), '6'.code.toByte(), 0x10, 0x04, 0x40, 0x01)
        val info = BackupInfo.readOld(bytes.inputStream())
        assertEquals(BackupInfo(version = 1, time = 100_000, parts = setOf(BackupPart.HOME, BackupPart.WALLPAPER), grid = BackupGrid(5, 6, 4), needsDarkText = true), info)
        assertThrows(IOException::class.java) { BackupInfo.readOld(bytes.copyOf(8).inputStream()) }
    }

    @Test
    fun aBackupOfSomebodyElseReachesNoOtherFiles() {
        assertEquals("icons/a.png", BackupFiles.findOwnPath("files/icons/a.png"))
        assertEquals("dock_picture", BackupFiles.findOwnPath("files/dock_picture"))
        listOf("files/", "files/icons", "files/icons/", "files/icons/..", "files/icons/../x", "files/../shared_prefs/x", "files//icons/x", "icons/a.png", "files/other/x", "/files/icons/x", "files/icons/a/b")
            .forEach { assertNull(it, BackupFiles.findOwnPath(it)) }
    }
}
