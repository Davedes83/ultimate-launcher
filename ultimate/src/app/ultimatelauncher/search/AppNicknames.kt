package app.ultimatelauncher.search

import android.content.Context
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.util.ComponentKey

/** Extra names that search finds an app by. */
object AppNicknames {

    private const val SEPARATOR = ","

    /** What was typed for the app: one nickname, or several with commas in between. */
    fun getText(context: Context, app: ComponentKey): String = UltimateSettings.get(context).appNicknames[app].orEmpty()

    fun setText(context: Context, app: ComponentKey, text: String) {
        val nicknames = parse(text).joinToString("$SEPARATOR ")
        if (nicknames == getText(context, app)) return
        UltimateSettings.get(context).appNicknames[app] = nicknames.ifEmpty { null }
    }

    fun get(context: Context, app: ComponentKey): List<String> = parse(getText(context, app))

    private fun parse(text: String) = text.split(SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }
}
