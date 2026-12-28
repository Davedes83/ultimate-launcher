package app.ultimatelauncher.search

import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.annotation.WorkerThread
import androidx.core.content.edit
import org.json.JSONArray

/** What the user searched for, newest first. It stays on the phone, and only if the setting for it is on. */
class RecentSearches private constructor(private val context: Context) {

    private val file by lazy {
        context.getSharedPreferences("recent_searches", Context.MODE_PRIVATE).also { file -> importOld { file.save(it) } }
    }

    @WorkerThread
    @Synchronized
    fun getAll(): List<String> = file.load()

    @WorkerThread
    @Synchronized
    fun add(query: String) {
        val text = query.trim()
        if (text.isEmpty()) return
        file.save(listOf(text) + file.load().filterNot { it.equals(text, ignoreCase = true) })
    }

    @WorkerThread
    @Synchronized
    fun remove(query: String) = file.save(file.load() - query)

    @WorkerThread
    @Synchronized
    fun clear() = file.save(emptyList())

    private fun SharedPreferences.load(): List<String> {
        val list = JSONArray(getString(KEY, null) ?: return emptyList())
        return (0 until list.length()).map(list::getString)
    }

    private fun SharedPreferences.save(searches: List<String>) = edit { putString(KEY, JSONArray(searches.take(MAX_COUNT)).toString()) }

    /** Up to version 0.8 they were in a database. */
    private fun importOld(save: (List<String>) -> Unit) {
        val database = context.getDatabasePath("suggestions.db")
        if (!database.exists()) return
        try {
            SQLiteDatabase.openDatabase(database.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery("SELECT query FROM suggestions ORDER BY date DESC LIMIT $MAX_COUNT", null).use { cursor ->
                    save(buildList { while (cursor.moveToNext()) cursor.getString(0)?.trim()?.ifEmpty { null }?.let(::add) }.distinct())
                }
            }
        } catch (e: SQLiteException) {
            Log.w("RecentSearches", "Couldn't read the old searches", e)
        }
        context.deleteDatabase(database.name)
    }

    companion object {
        private const val KEY = "searches"
        private const val MAX_COUNT = 50

        @Volatile
        private var instance: RecentSearches? = null

        fun getInstance(context: Context) = instance ?: synchronized(this) {
            instance ?: RecentSearches(context.applicationContext).also { instance = it }
        }
    }
}
