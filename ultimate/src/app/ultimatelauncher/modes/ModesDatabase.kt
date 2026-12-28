package app.ultimatelauncher.modes

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.android.launcher3.LauncherSettings.Favorites
import java.net.URISyntaxException

/** Holds the layouts of the modes that aren't in use. Every mode has a table like the launcher's own. */
class ModesDatabase(context: Context, private val userSerial: Long) : SQLiteOpenHelper(context, FILE_NAME, null, 1) {

    override fun onCreate(db: SQLiteDatabase) = Unit

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun save(modeId: Int, items: List<ContentValues>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("DROP TABLE IF EXISTS ${tableName(modeId)}")
            Favorites.addTableToDb(db, userSerial, false, tableName(modeId))
            items.forEach { db.insertOrThrow(tableName(modeId), null, it) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Returns `null` if nothing was saved for the mode. */
    fun load(modeId: Int): List<ContentValues>? {
        if (modeId !in getModeIds()) return null
        return readableDatabase.query(tableName(modeId), null, null, null, null, null, Favorites._ID).use { it.readItems() }
    }

    fun delete(modeId: Int) = writableDatabase.execSQL("DROP TABLE IF EXISTS ${tableName(modeId)}")

    fun getModeIds(): Set<Int> = readableDatabase
        .rawQuery("SELECT name FROM sqlite_master WHERE type = 'table' AND name LIKE '$TABLE_PREFIX%'", null)
        .use { cursor ->
            buildSet {
                while (cursor.moveToNext()) cursor.getString(0).removePrefix(TABLE_PREFIX).toIntOrNull()?.let(::add)
            }
        }

    companion object {
        const val FILE_NAME = "modes.db"
        private const val TABLE_PREFIX = "favorites_"

        private fun tableName(modeId: Int) = TABLE_PREFIX + modeId

        fun Cursor.readItems(): List<ContentValues> = buildList {
            while (moveToNext()) add(ContentValues().also { DatabaseUtils.cursorRowToContentValues(this@readItems, it) })
        }
    }
}

/** What belongs to the modes that aren't in use, so that it isn't cleaned up. */
class UnusedModeItems(items: List<ContentValues>) {
    val maxItemId = items.maxOfOrNull { it.getAsInteger(Favorites._ID) ?: 0 } ?: 0

    val folderIds = items.filter { it.isType(Favorites.ITEM_TYPE_FOLDER) }.mapTo(mutableSetOf()) { it.getAsInteger(Favorites._ID) }

    val widgetIds = items.filter { it.isType(Favorites.ITEM_TYPE_APPWIDGET) }
        .mapTo(mutableSetOf()) { it.getAsInteger(Favorites.APPWIDGET_ID) ?: -1 }

    /** The ids of pinned shortcuts by the serial number of their user, and by package. */
    val shortcuts: Map<Long, List<Intent>> = items.filter { it.isType(Favorites.ITEM_TYPE_DEEP_SHORTCUT) }
        .mapNotNull { item ->
            val intent = try {
                Intent.parseUri(item.getAsString(Favorites.INTENT) ?: return@mapNotNull null, 0)
            } catch (_: URISyntaxException) {
                return@mapNotNull null
            }
            (item.getAsLong(Favorites.PROFILE_ID) ?: 0L) to intent
        }
        .groupBy({ it.first }, { it.second })

    private fun ContentValues.isType(type: Int) = getAsInteger(Favorites.ITEM_TYPE) == type
}
