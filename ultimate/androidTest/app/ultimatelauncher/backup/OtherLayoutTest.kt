package app.ultimatelauncher.backup

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.util.Log
import app.ultimatelauncher.DOCK
import app.ultimatelauncher.SETTINGS_APP
import app.ultimatelauncher.app
import app.ultimatelauncher.byId
import app.ultimatelauncher.context
import app.ultimatelauncher.createLayoutFile
import app.ultimatelauncher.emptyFolder
import app.ultimatelauncher.folder
import app.ultimatelauncher.item
import app.ultimatelauncher.ownSerial
import app.ultimatelauncher.readLayoutFile
import app.ultimatelauncher.widget
import com.android.launcher3.LauncherSettings.Favorites
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Home screens of other launchers. Their files are made here as those launchers make them. */
class OtherLayoutTest {
    private val folder = emptyFolder("other")
    private val result = File(folder, "result.db")

    private fun open(file: File) = OtherLayout(context, Uri.fromFile(file), File(folder, "files").apply { mkdirs() })

    private fun read(file: File, firstId: Int = 0): List<ContentValues> {
        open(file).write(result, firstId)
        return readLayoutFile(result)
    }

    private fun zip(vararg files: Pair<String, ByteArray>) = File(folder, "backup.zip").also { file ->
        ZipOutputStream(file.outputStream()).use { zip ->
            files.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
            }
        }
    }

    private fun layout(vararg items: ContentValues, table: String = Favorites.TABLE_NAME) = createLayoutFile(File(folder, "source.db"), table to items.toList())

    private fun settings(vararg values: Pair<String, String>) = values.joinToString("", "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>", "</map>") { (name, value) -> "<string name=\"$name\">$value</string>" }.toByteArray()

    @Test
    fun aBackupOfNova() {
        val database = layout(
            app(1, SETTINGS_APP, x = 1, y = 2, title = "Settings"),
            folder(2, "Tools", x = 3, y = 3),
            app(3, SETTINGS_APP, container = 2, rank = 1),
            app(4, SETTINGS_APP, container = 2, rank = 0),
            app(5, SETTINGS_APP, container = DOCK, screen = 0, x = 1),
            // The second page of the dock has no place here
            app(6, SETTINGS_APP, container = DOCK, screen = 1, x = 1),
            widget(7, "com.android.settings/.Widget", number = 5, y = 4),
            // Something that only Nova has
            item(8, 1000, y = 6),
        )
        val file = zip(
            "launcher.db" to database.readBytes(),
            "com.teslacoilsw.launcher_preferences.xml" to settings("desktop_grid" to "7x5", "dock_grid_cols" to "6"),
        )
        val layout = open(file)
        assertEquals("Nova Launcher", layout.launcher)
        assertEquals(BackupGrid(columns = 5, rows = 7, dock = 6), layout.grid)
        assertFalse(layout.coversTop)

        val items = read(file)
        assertEquals(listOf(1, 2, 3, 4, 5, 7), items.map { it.getAsInteger(Favorites._ID) })
        assertEquals("Tools", items.byId(2)!!.getAsString(Favorites.TITLE))
        assertEquals(listOf(1, 0), listOf(3, 4).map { items.byId(it)!!.getAsInteger(Favorites.RANK) })
        assertEquals(1, items.byId(5)!!.getAsInteger(Favorites.SCREEN))
        assertTrue(items.all { it.getAsLong(Favorites.PROFILE_ID) == ownSerial })
    }

    @Test
    fun aFolderOfTheAppDrawerOfNova() {
        val file = layout(
            folder(1, "Drawer", y = 1).apply { put(Favorites.INTENT, "#Intent;action=x;S.id=FOLDER%3A-42;end") },
            app(2, SETTINGS_APP, container = -42),
            app(3, SETTINGS_APP, container = -43),
        )
        val items = read(file)
        assertEquals(listOf(1, 2), items.map { it.getAsInteger(Favorites._ID) })
        assertEquals(1, items.byId(2)!!.getAsInteger(Favorites.CONTAINER))
        assertNull(items.byId(1)!!.getAsString(Favorites.INTENT))
    }

    @Test
    fun onlyADatabaseIsEnough() {
        val layout = open(layout(app(1, SETTINGS_APP, x = 4, y = 5)))
        assertNull(layout.launcher)
        assertEquals(BackupGrid(columns = 5, rows = 6, dock = 3), layout.grid)
    }

    @Test
    fun theNumbersCanStartLater() {
        val items = read(layout(folder(1, "Folder"), app(2, SETTINGS_APP, container = 1), app(3, SETTINGS_APP, container = DOCK)), firstId = 100)
        assertEquals(listOf(101, 102, 103), items.map { it.getAsInteger(Favorites._ID) })
        assertEquals(listOf(-100, 101, -101), items.map { it.getAsInteger(Favorites.CONTAINER) })
    }

    @Test
    fun theTableWithTheMostIsTheOneInUse() {
        val file = createLayoutFile(
            File(folder, "source.db"),
            "favorites_4x4" to listOf(app(1, SETTINGS_APP)),
            "favorites_5x5" to listOf(app(1, SETTINGS_APP), app(2, SETTINGS_APP, x = 1)),
        )
        assertEquals(2, read(file).size)
    }

    @Test
    fun olderLaunchersHaveTheOrderOfThePagesSomewhereElse() {
        val file = layout(app(1, SETTINGS_APP, screen = 12), app(2, SETTINGS_APP, screen = 4))
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("CREATE TABLE workspaceScreens (_id INTEGER, screenRank INTEGER)")
            db.execSQL("INSERT INTO workspaceScreens VALUES (12, 0), (4, 1)")
        }
        val items = read(file)
        assertEquals(listOf(0, 1), items.map { it.getAsInteger(Favorites.SCREEN) })
    }

    @Test
    fun anotherProfileIsNotThereTwice() {
        val items = read(layout(app(1, SETTINGS_APP), app(2, SETTINGS_APP, x = 1), app(3, SETTINGS_APP, x = 2) { put(Favorites.PROFILE_ID, 10) }))
        assertEquals(listOf(1, 2), items.map { it.getAsInteger(Favorites._ID) })
    }

    @Test
    fun whatIsOutsideOfTheGridStillHasAPlace() {
        val database = layout(app(1, SETTINGS_APP, x = 0, y = 0), app(2, SETTINGS_APP, x = 9, y = 9), app(3, SETTINGS_APP, x = 0, y = 0))
        val items = read(zip("a.db" to database.readBytes(), "b.xml" to settings("desktop_grid" to "4x4")))
        val places = items.map { listOf(it.getAsInteger(Favorites.SCREEN), it.getAsInteger(Favorites.CELLX), it.getAsInteger(Favorites.CELLY)) }
        assertEquals(3, places.toSet().size)
        assertTrue("$places", places.all { it[1] in 0..3 && it[2] in 0..3 })
    }

    @Test
    fun aCopyOfAScreenCanBeRead() {
        val database = layout(app(1, SETTINGS_APP))
        val layout = open(zip("layout.db" to database.readBytes(), "settings.xml" to OtherLayout.formatSettings("One & Only <UI>", 4, 6, 5).toByteArray()))
        assertEquals("One & Only <UI>", layout.launcher)
        assertEquals(BackupGrid(4, 6, 5), layout.grid)
    }

    @Test
    fun namesInTheArchiveReachNoOtherFiles() {
        val database = layout(app(1, SETTINGS_APP)).readBytes()
        try {
            read(zip("../../../escaped.db" to database, "a/../../b.xml" to settings()))
        } catch (e: ZipException) {
            // Newer versions of Android don't open such an archive at all
            Log.d("OtherLayoutTest", "Android refused it", e)
        }
        assertFalse(File(folder, "escaped.db").exists() || File(context.filesDir, "escaped.db").exists())
        assertTrue(folder.list().orEmpty().all { it in listOf("files", "source.db", "source.db-journal", "backup.zip", "result.db", "result.db-journal") })
    }

    @Test
    fun everythingElseIsAnError() {
        fun check(name: String, content: ByteArray) {
            File(folder, "files").deleteRecursively()
            assertThrows(name, IOException::class.java) { open(File(folder, "broken").apply { writeBytes(content) }) }
        }
        val database = layout(app(1, SETTINGS_APP)).readBytes()
        check("nothing", ByteArray(0))
        check("text", "Hello".toByteArray())
        check("half a database", database.copyOf(3000))
        check("no home screen", createLayoutFile(File(folder, "source.db"), "other" to emptyList()).readBytes())
        check("an empty one", layout().readBytes())
        check("only a drawer", layout(app(1, SETTINGS_APP, container = 5)).readBytes())
        check("a picture in an archive", zip("picture.png" to byteArrayOf(1, 2, 3)).readBytes())
        check("broken settings", zip("a.xml" to "<map><int".toByteArray()).readBytes())
        check("half an archive", zip("a.db" to database).readBytes().let { it.copyOf(it.size / 2) })
    }
}
