package app.ultimatelauncher.suggestions

import android.content.Context
import android.util.Log
import androidx.annotation.WorkerThread
import com.android.launcher3.util.ComponentKey
import java.io.File
import java.io.IOException

/** The last suggestions, for the moment when the launcher starts again. */
@WorkerThread
internal class SavedSuggestions(context: Context) {
    private val file = File(context.noBackupFilesDir, "suggestions")

    fun read(): List<Suggestion>? = try {
        if (file.exists()) file.readLines().mapNotNull(ComponentKey::fromString).map { Suggestion(it, Reason.Unknown) } else null
    } catch (e: IOException) {
        Log.w("SavedSuggestions", "Couldn't read them", e)
        null
    }

    fun write(suggestions: List<Suggestion>) = try {
        file.writeText(suggestions.take(MAX).joinToString("\n") { it.app.toString() })
    } catch (e: IOException) {
        Log.w("SavedSuggestions", "Couldn't save them", e)
        Unit
    }

    private companion object {
        /** More than the largest widget shows. */
        const val MAX = 60
    }
}
