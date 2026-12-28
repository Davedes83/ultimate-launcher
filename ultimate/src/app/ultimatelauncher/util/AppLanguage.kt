package app.ultimatelauncher.util

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.edit
import java.util.Locale

/** The language of the launcher, if it's another one than that of the phone. Android can do this since version 13. */
object AppLanguage {
    /** The languages with all texts, also in res/xml/languages.xml. */
    val tags = listOf("en", "de", "es", "fr", "id", "it", "nl", "nb", "pt-BR", "ru", "hi", "bn", "zh-CN", "ja", "ko")

    val canChange = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private const val TAG = "AppLanguage"
    private const val FILE = "language"
    private const val WISH = "wish"

    /** The name of a language in the language itself. */
    fun getName(tag: String): String {
        val locale = Locale.forLanguageTag(if (tag == "zh-CN") "zh-Hans" else tag)
        return locale.getDisplayName(locale).replaceFirstChar { it.titlecase(locale) }
    }

    /** One of the [tags], or null for the language of the phone. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun get(context: Context): String? {
        val chosen = context.getSystemService(LocaleManager::class.java).applicationLocales[0]?.language ?: return null
        return tags.firstOrNull { Locale.forLanguageTag(it).language == chosen }
    }

    /**
     * If the settings and the home screen were both open, Android 16 can't change the language until the launcher has ended.
     * Its own page for the language even crashes then.
     */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun set(context: Context, tag: String?) {
        if (apply(context, tag.orEmpty())) return
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit(commit = true) { putString(WISH, tag.orEmpty()) }
        Restart.start(context)
    }

    /** Must run before the first screen opens. */
    @JvmStatic
    fun onStart(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val file = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val wish = file.getString(WISH, null) ?: return
        file.edit(commit = true) { remove(WISH) }
        apply(context, wish)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun apply(context: Context, tags: String) = try {
        context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tags)
        true
    } catch (e: IllegalStateException) {
        Log.w(TAG, "Android can't change the language now", e)
        false
    }
}
