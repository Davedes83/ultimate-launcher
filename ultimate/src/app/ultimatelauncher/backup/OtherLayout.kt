package app.ultimatelauncher.backup

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.os.Process
import android.text.TextUtils
import android.util.Log
import android.util.Xml
import androidx.core.database.getBlobOrNull
import androidx.core.database.getStringOrNull
import app.ultimatelauncher.modes.LayoutFitter
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.model.DatabaseHelper
import com.android.launcher3.model.DeviceGridState
import com.android.launcher3.pm.UserCache
import com.android.launcher3.util.ApplicationInfoWrapper
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlin.math.floor
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

/**
 * The home screen in a backup of another launcher.
 *
 * Nova Launcher and many others still have the kind of table that the first launcher of Android had, in a database
 * with any name. Their backup is a zip archive with that database and files with settings, or only the database.
 *
 * @param folder is an empty one for the files.
 */
internal class OtherLayout(private val context: Context, source: Uri, private val folder: File) {

    /** Something on the home screen, in the dock or in a folder. */
    private class Item(
        val id: Int,
        val type: Int,
        var container: Int,
        val page: Int,
        val x: Int,
        val y: Int,
        val spanX: Int,
        val spanY: Int,
        val title: String?,
        val intent: String?,
        val widget: String?,
        val icon: ByteArray?,
    ) {
        var rank = 0
    }

    init {
        extract(source)
    }

    private val settings = readSettings()

    /** Null if it isn't known. */
    val launcher = settings[LAUNCHER] ?: if (folder.list().orEmpty().any { NOVA.containsMatchIn(it) }) "Nova Launcher" else null
    private val items = readItems()
    val grid = findGrid()

    /** Null if there was none, or if it isn't on this phone. */
    val iconPack: String? = settings[ICON_PACK]?.split(':')?.getOrNull(2)
        ?.takeIf { ApplicationInfoWrapper(context, it, Process.myUserHandle()).getInfo() != null }

    /** Something is where this launcher shows the date and the weather. */
    val coversTop = items.any { it.container == Favorites.CONTAINER_DESKTOP && it.page == 0 && it.y == 0 }

    /** Makes a database for this launcher. The numbers of the items start with [firstId], so that they don't have settings of others. */
    fun write(target: File, firstId: Int = 0) {
        val serial = UserCache.INSTANCE.get(context).getSerialNumberForUser(Process.myUserHandle())
        val rows = items.map { it.toValues(serial, firstId) }
        LayoutFitter(grid.columns, grid.rows, 0).fit(rows)
        SQLiteDatabase.openOrCreateDatabase(target, null).use { db ->
            db.version = DatabaseHelper.SCHEMA_VERSION
            db.beginTransaction()
            try {
                Favorites.addTableToDb(db, serial, false)
                rows.forEach { db.insertOrThrow(Favorites.TABLE_NAME, null, it) }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    private fun Item.toValues(serial: Long, firstId: Int) = ContentValues().also {
        val isInDock = container == Favorites.CONTAINER_HOTSEAT
        it.put(Favorites._ID, firstId + id)
        it.put(Favorites.ITEM_TYPE, type)
        it.put(Favorites.CONTAINER, if (container < 0) container else firstId + container)
        it.put(Favorites.SCREEN, if (isInDock) x else page)
        it.put(Favorites.CELLX, x)
        it.put(Favorites.CELLY, if (isInDock) 0 else y)
        it.put(Favorites.SPANX, spanX)
        it.put(Favorites.SPANY, spanY)
        it.put(Favorites.RANK, if (isInDock) x else rank)
        it.put(Favorites.TITLE, title)
        // The intent of a folder only means something to the other launcher
        if (type != Favorites.ITEM_TYPE_FOLDER) it.put(Favorites.INTENT, intent)
        it.put(Favorites.APPWIDGET_PROVIDER, widget)
        it.put(Favorites.ICON, icon)
        it.put(Favorites.PROFILE_ID, serial)
    }

    // Reading the backup

    /** Gets the databases and the settings out of the backup. */
    private fun extract(source: Uri) {
        val input = context.contentResolver.openInputStream(source) ?: throw IOException("Can't read $source")
        input.buffered().use { file ->
            file.mark(DATABASE_START.size)
            val isDatabase = file.readStart().contentEquals(DATABASE_START)
            file.reset()
            if (isDatabase) File(folder, "layout.db").save(file) else extract(ZipInputStream(file))
        }
    }

    private fun extract(zip: ZipInputStream) {
        while (true) {
            val entry = zip.nextEntry ?: break
            // Two folders can have a file with the same name
            val file = File(folder, entry.name.replace(Regex("[^\\w.-]"), "_"))
            val start = zip.readStart()
            val isUseful = start.contentEquals(DATABASE_START) || file.name.endsWith(".xml") || file.name.endsWith("-wal")
            if (isUseful) file.save(zip, start)
        }
    }

    private fun InputStream.readStart(): ByteArray {
        val start = ByteArray(DATABASE_START.size)
        var size = 0
        while (size < start.size) size += read(start, size, start.size - size).takeIf { it > 0 } ?: break
        return start.copyOf(size)
    }

    /**
     * A damaged file could have no end. This leaves the [input] open for what comes after this file.
     *
     * @param start what has already been read.
     */
    private fun File.save(input: InputStream, start: ByteArray = ByteArray(0)) = outputStream().use { output ->
        output.write(start)
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var size = 0L
        while (true) {
            val count = input.read(buffer).takeIf { it >= 0 } ?: break
            size += count
            if (size > MAX_FILE_SIZE) throw IOException("$name is too large")
            output.write(buffer, 0, count)
        }
    }

    private fun findGrid(): BackupGrid {
        // Nova has the rows first, others have the columns first
        val (rows, columns) = findNumbers(NOVA_GRID) ?: findNumbers(GRID)?.reversed() ?: listOf(0, 0)
        val onPages = items.filter { it.container == Favorites.CONTAINER_DESKTOP }
        val dock = items.filter { it.container == Favorites.CONTAINER_HOTSEAT }.maxOfOrNull { it.x + 1 } ?: 0
        fun choose(size: Int, needed: Int?) = (if (size > 0) size else needed ?: 0).coerceIn(MIN_SIZE, MAX_SIZE)
        return BackupGrid(
            columns = choose(columns, onPages.maxOfOrNull { it.x + it.spanX }),
            rows = choose(rows, onPages.maxOfOrNull { it.y + it.spanY }),
            dock = choose((settings[NOVA_DOCK_SIZE] ?: settings[DOCK_SIZE])?.toIntOrNull() ?: 0, dock),
        )
    }

    private fun findNumbers(key: String) = settings[key]?.let(Regex("(\\d+)\\D+(\\d+)")::find)?.destructured?.toList()?.map(String::toInt)

    /** The settings are in the format that Android has for them. */
    private fun readSettings(): Map<String, String> {
        val files = folder.listFiles { file -> file.name.endsWith(".xml") }.orEmpty()
        // A new Nova has two files, and only knows for sure what is in this one
        return files.sortedBy { it.name.endsWith("nova.xml") }.fold(emptyMap()) { settings, file ->
            try {
                settings + readSettings(file)
            } catch (e: XmlPullParserException) {
                Log.w(TAG, "${file.name} has no settings", e)
                settings
            }
        }
    }

    private fun readSettings(file: File): Map<String, String> {
        val settings = mutableMapOf<String, String>()
        file.inputStream().use { input ->
            val parser = Xml.newPullParser()
            parser.setInput(input, null)
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType != XmlPullParser.START_TAG) continue
                val name = parser.getAttributeValue(null, "name") ?: continue
                settings[name] = parser.getAttributeValue(null, "value") ?: if (parser.name == "string") parser.nextText() else continue
            }
        }
        return settings
    }

    private fun readItems(): List<Item> {
        val databases = folder.listFiles { file -> !file.name.endsWith(".xml") && !file.name.endsWith("-wal") }.orEmpty()
        // A launcher can have a table for each size of the grid. The one in use has the most in it
        val all = databases.flatMap(::readTables).maxByOrNull { table -> table.count { it.isOnHomeScreen } }
            ?: throw IOException("There's no home screen in this file")

        // Several pages of the dock would be on top of each other
        val dock = all.filter { it.container == Favorites.CONTAINER_HOTSEAT }.sortedBy { it.page }.distinctBy { it.x }
        val onHomeScreen = (dock + all.filter { it.container == Favorites.CONTAINER_DESKTOP }).filter { it.type in TYPES }
        if (onHomeScreen.isEmpty()) throw IOException("The home screen in this file is empty")

        // In Nova, folders of the app drawer can also be on the home screen. What is in them has another number
        val folders = onHomeScreen.filter { it.type == Favorites.ITEM_TYPE_FOLDER }
        val numbers = folders.associate { it.id to it.id } +
            folders.mapNotNull { folder -> DRAWER_FOLDER.find(folder.intent.orEmpty())?.let { it.groupValues[1].toInt() to folder.id } }
        val inFolders = all.filter { it.container in numbers && it.type in TYPES_IN_FOLDERS }
            .groupBy { numbers.getValue(it.container) }
            .flatMap { (folder, content) ->
                content.sortedWith(compareBy({ it.page }, { it.rank }, { it.y }, { it.x })).onEachIndexed { index, item ->
                    item.container = folder
                    item.rank = index
                }
            }
        return onHomeScreen + inFolders
    }

    private val Item.isOnHomeScreen get() = container == Favorites.CONTAINER_DESKTOP || container == Favorites.CONTAINER_HOTSEAT

    /** Finds the tables with a home screen by their columns, because not every launcher has the same names. */
    private fun readTables(file: File): List<List<Item>> = try {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use { db ->
            val tables = db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
            val pages = if (PAGES in tables) readPages(db) else emptyMap()
            tables.mapNotNull { table ->
                db.rawQuery("SELECT * FROM \"${table.replace("\"", "\"\"")}\"", null).use { cursor ->
                    if (COLUMNS.any { cursor.getColumnIndex(it) < 0 }) return@use null
                    val rows = buildList<Pair<Long, Item>> { while (cursor.moveToNext()) add(cursor.getProfile() to cursor.readItem(pages)) }
                    // What is from another profile of the other phone, for example for work, would be there twice
                    val profile = rows.groupingBy { it.first }.eachCount().maxByOrNull { it.value }?.key
                    rows.filter { it.first == profile }.map { it.second }
                }
            }
        }
    } catch (e: SQLiteException) {
        Log.w(TAG, "${file.name} can't be read", e)
        emptyList()
    }

    /** Older launchers have the order of the pages in another table. */
    private fun readPages(db: SQLiteDatabase): Map<Int, Int> = db.rawQuery("SELECT * FROM $PAGES", null).use { cursor ->
        val order = cursor.getColumnIndex("screenRank")
        val id = cursor.getColumnIndex(Favorites._ID)
        if (order < 0 || id < 0) return emptyMap()
        buildMap { while (cursor.moveToNext()) put(cursor.getInt(id), cursor.getInt(order)) }
    }

    private fun Cursor.getProfile() = getColumnIndex(Favorites.PROFILE_ID).let { if (it < 0) 0 else getLong(it) }

    private fun Cursor.readItem(pages: Map<Int, Int>) = Item(
        id = getInt(getColumnIndexOrThrow(Favorites._ID)),
        type = getInt(getColumnIndexOrThrow(Favorites.ITEM_TYPE)),
        container = getInt(getColumnIndexOrThrow(Favorites.CONTAINER)),
        page = getInt(getColumnIndexOrThrow(Favorites.SCREEN)).let { pages[it] ?: it },
        // Nova can have something between two cells
        x = floor(getDouble(getColumnIndexOrThrow(Favorites.CELLX))).toInt(),
        y = floor(getDouble(getColumnIndexOrThrow(Favorites.CELLY))).toInt(),
        spanX = getDouble(getColumnIndexOrThrow(Favorites.SPANX)).toInt().coerceAtLeast(1),
        spanY = getDouble(getColumnIndexOrThrow(Favorites.SPANY)).toInt().coerceAtLeast(1),
        title = getStringOrNull(getColumnIndexOrThrow(Favorites.TITLE)),
        intent = getStringOrNull(getColumnIndexOrThrow(Favorites.INTENT)),
        widget = getColumnIndex(Favorites.APPWIDGET_PROVIDER).takeIf { it >= 0 }?.let(::getStringOrNull),
        icon = getColumnIndex(Favorites.ICON).takeIf { it >= 0 }?.let(::getBlobOrNull),
    ).also { item -> getColumnIndex(Favorites.RANK).takeIf { it >= 0 }?.let { item.rank = getInt(it) } }

    companion object {
        private const val TAG = "OtherLayout"

        /** Every SQLite database starts like this. */
        private val DATABASE_START = "SQLite format 3\u0000".toByteArray()
        private const val MAX_FILE_SIZE = 200L * 1024 * 1024
        private val NOVA = Regex("(^|_)nova\\.|teslacoilsw")

        private const val PAGES = "workspaceScreens"
        private val COLUMNS = listOf(
            Favorites._ID, Favorites.ITEM_TYPE, Favorites.CONTAINER, Favorites.SCREEN, Favorites.CELLX, Favorites.CELLY, Favorites.SPANX, Favorites.SPANY,
            Favorites.TITLE, Favorites.INTENT,
        )

        // Settings of Nova
        private const val NOVA_GRID = "desktop_grid"
        private const val NOVA_DOCK_SIZE = "dock_grid_cols"
        private const val ICON_PACK = "theme_icon_pack"

        // Settings of launchers that are made from the one of Android
        private const val GRID = DeviceGridState.KEY_WORKSPACE_SIZE
        private const val DOCK_SIZE = DeviceGridState.KEY_HOTSEAT_COUNT

        private val DRAWER_FOLDER = Regex("FOLDER%3A(-\\d+)")
        private val TYPES_IN_FOLDERS = listOf(Favorites.ITEM_TYPE_APPLICATION, Favorites.ITEM_TYPE_SHORTCUT, Favorites.ITEM_TYPE_DEEP_SHORTCUT)
        private val TYPES = TYPES_IN_FOLDERS + Favorites.ITEM_TYPE_FOLDER + Favorites.ITEM_TYPE_APPWIDGET

        /** Only in the files from [formatSettings]. */
        private const val LAUNCHER = "copied_from"

        private const val MIN_SIZE = 3
        private const val MAX_SIZE = 12

        /** What [OtherLayout] needs to know about a home screen besides its database. */
        fun formatSettings(launcher: String, columns: Int, rows: Int, dockSize: Int): String {
            val settings = mapOf(LAUNCHER to launcher, GRID to "$columns,$rows", DOCK_SIZE to dockSize.toString())
            return settings.entries.joinToString("\n", "<map>\n", "\n</map>") { (name, value) -> "<string name=\"$name\">${TextUtils.htmlEncode(value)}</string>" }
        }
    }
}
