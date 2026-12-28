package app.ultimatelauncher.apps

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.android.launcher3.util.ComponentKey

/**
 * Remembers when, and how often, each app was opened from the launcher. It stays on the device and
 * lets recent apps and "most used" work before usage access is turned on.
 */
class LaunchCounts private constructor(private val prefs: SharedPreferences) {

    data class Entry(val lastLaunch: Long, val launchCount: Int)

    fun record(app: ComponentKey, time: Long = System.currentTimeMillis()) {
        val key = app.toString()
        val launchCount = parse(prefs.getString(key, null))?.launchCount ?: 0
        prefs.edit {
            putString(key, "$time$SEPARATOR${launchCount + 1}")
            dropOldest(this)
        }
    }

    /** All entries, by [ComponentKey.toString]. */
    fun getEntries(): Map<String, Entry> = buildMap {
        prefs.all.forEach { (key, value) ->
            parse(value as? String)?.let { put(key, it) }
        }
    }

    private fun dropOldest(editor: SharedPreferences.Editor) {
        if (prefs.all.size <= MAX_ENTRIES) return
        getEntries().entries
            .sortedByDescending { it.value.lastLaunch }
            .drop(MAX_ENTRIES)
            .forEach { editor.remove(it.key) }
    }

    private fun parse(value: String?): Entry? {
        val parts = value?.split(SEPARATOR) ?: return null
        if (parts.size != 2) return null
        return Entry(
            lastLaunch = parts[0].toLongOrNull() ?: return null,
            launchCount = parts[1].toIntOrNull() ?: return null,
        )
    }

    companion object {
        private const val FILE_NAME = "app_launch_log"
        private const val SEPARATOR = ","
        private const val MAX_ENTRIES = 500

        @Volatile
        private var instance: LaunchCounts? = null

        fun getInstance(context: Context): LaunchCounts = instance ?: synchronized(this) {
            instance ?: LaunchCounts(
                context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE),
            ).also { instance = it }
        }
    }
}
