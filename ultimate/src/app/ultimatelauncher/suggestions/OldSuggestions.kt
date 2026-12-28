package app.ultimatelauncher.suggestions

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.os.UserManager
import androidx.core.content.edit
import app.ultimatelauncher.settings.OldSettingsFile
import com.android.launcher3.util.ComponentKey

/** Until version 0.19.0, the apps that aren't suggested were in a file of their own. This takes them over once. */
internal object OldSuggestions {
    private const val FILE_NAME = "lawnchair-predictions"
    private const val NEVER = "dismissed_apps"

    fun moveTo(context: Context, settings: SharedPreferences, key: String) {
        val file = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        OldSettingsFile(context, FILE_NAME).moveTo(file)
        if (file.all.isEmpty()) return
        val apps = file.getString(NEVER, null).orEmpty().split(';').mapNotNull { parse(context, it)?.toString() }
        if (apps.isNotEmpty()) settings.edit { putStringSet(key, settings.getStringSet(key, null).orEmpty() + apps) }
        file.edit { clear() }
    }

    /** The package, the class and the number of the user. */
    private fun parse(context: Context, text: String): ComponentKey? {
        val (packageName, className, user) = text.split('/').takeIf { it.size == 3 } ?: return null
        val handle = user.toLongOrNull()?.let { context.getSystemService(UserManager::class.java).getUserForSerialNumber(it) } ?: return null
        return ComponentKey(ComponentName(packageName, className), handle)
    }
}
