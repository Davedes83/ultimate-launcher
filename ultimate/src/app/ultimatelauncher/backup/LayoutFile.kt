package app.ultimatelauncher.backup

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import com.android.launcher3.LauncherSettings.Favorites
import java.io.File
import java.io.IOException

/** A copy of a database with the layout of the home screen, or with the ones of all modes. */
internal object LayoutFile {
    /** The layouts of the modes have a number after the name. */
    private val TABLE_OF_MODE = Regex("${Favorites.TABLE_NAME}_\\d+")

    fun open(file: File): SQLiteDatabase = try {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
    } catch (e: SQLiteException) {
        throw IOException("${file.name} can't be opened", e)
    }

    /** Changes each layout in the [file], or none if something goes wrong. Returns false if there is no layout in it. */
    inline fun changeAll(file: File, change: (db: SQLiteDatabase, table: String) -> Unit): Boolean = open(file).use { db ->
        val tables = db.findTables()
        db.beginTransaction()
        try {
            tables.forEach { change(db, it) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        tables.isNotEmpty()
    }

    fun SQLiteDatabase.findTables(): List<String> {
        val names = rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }
        return names.filter { it == Favorites.TABLE_NAME || TABLE_OF_MODE.matches(it) }
    }
}
