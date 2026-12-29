package app.ultimatelauncher.fonts

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.SystemClock
import android.util.AttributeSet
import android.util.Log
import android.widget.TextView
import androidx.annotation.StyleRes
import androidx.annotation.UiThread
import androidx.annotation.WorkerThread
import androidx.core.content.withStyledAttributes
import app.ultimatelauncher.findApp
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** Gives texts the fonts that the user has chosen. */
class Fonts private constructor(context: Context) {
    private val settings = UltimateSettings.get(context)
    private val files = FontFiles(context)
    private val loaded = ConcurrentHashMap<LauncherFont, Typeface>()

    /** Google fonts take a while, but several of them can come at the same time. */
    private val downloads = Executors.newFixedThreadPool(4) { Thread(it, "font-download") }

    /** When the last download of a font failed, for example without the internet. Only for the main thread. */
    private val failed = mutableMapOf<LauncherFont, Long>()

    /** What waits for each font that is being loaded. Only for the main thread. */
    private val waiting = mutableMapOf<LauncherFont, MutableList<(Typeface?) -> Unit>>()

    /**
     * The font that a text should get, because it can be reused for something else in the meantime. The app drawer makes
     * its views on another thread, and without the lock two threads at once can end up in an endless loop.
     */
    private val wanted: MutableMap<TextView, LauncherFont> = Collections.synchronizedMap(WeakHashMap())

    init {
        (TextRole.entries.map { it.getOwnSetting(settings) } + settings.mainFont + settings.hasSeveralFonts + settings.boldNames).toSet().forEach { it.onChange(::keepChosen) }
    }

    /** Returns null if the font first has to be downloaded. */
    fun getNow(font: LauncherFont): Typeface? = loaded[font] ?: files.load(font)?.also { loaded[font] = it }

    fun getNow(role: TextRole) = getNow(role.getFont(settings))

    /** Calls [onLoaded] on the main thread, right now if possible. It gets null if the phone can't load the font. */
    @UiThread
    fun load(font: LauncherFont, onLoaded: (Typeface?) -> Unit) {
        val now = getNow(font)
        if (now != null || font !is GoogleFont || hasJustFailed(font)) return onLoaded(now)
        val others = waiting[font]
        if (others != null) {
            others += onLoaded
            return
        }
        waiting[font] = mutableListOf(onLoaded)
        downloads.execute {
            val typeface = download(font)
            MAIN_EXECUTOR.execute {
                if (typeface != null) loaded[font] = typeface else failed[font] = SystemClock.elapsedRealtime()
                waiting.remove(font)?.forEach { it(typeface) }
            }
        }
    }

    /** Hundreds of texts can need the same font, and not all of them should try it again. */
    private fun hasJustFailed(font: LauncherFont) = failed[font].let { it != null && SystemClock.elapsedRealtime() - it < RETRY_AFTER }

    @WorkerThread
    private fun download(font: GoogleFont): Typeface? = try {
        files.download(font)?.let { result ->
            if (font in getGoogleFonts()) files.save(font, result.first())
            files.build(result)
        }
    } catch (e: Exception) { // The Play services can be missing, or too old
        Log.w("Fonts", "Can't download $font", e)
        null
    }

    /** The samples in the settings aren't saved, only the fonts that the user chooses. */
    private fun keepChosen() = downloads.execute {
        val chosen = getGoogleFonts()
        files.deleteOthers(chosen)
        chosen.filterNot(files::isSaved).forEach(::download)
    }

    private fun getGoogleFonts() = TextRole.entries.map { it.getFont(settings) }.filterIsInstance<GoogleFont>().toSet()

    // Fonts of the user

    @WorkerThread
    fun listOwn() = files.listOwn()

    /** Returns null if it isn't a font. */
    @WorkerThread
    fun addOwn(uri: Uri): OwnFont? = files.addOwn(uri)?.also { new -> loaded.keys.removeAll { it is OwnFont && it.fileName == new.fileName } }

    /** Texts that have it get the font of the launcher again. */
    fun deleteOwn(font: OwnFont) {
        val users = TextRole.entries.map { it.getOwnSetting(settings) } + settings.mainFont
        users.filter { (it.value as? OwnFont)?.fileName == font.fileName }.forEach { it.reset() }
        files.deleteOwn(font)
    }

    // Texts

    private fun setFont(view: TextView, font: LauncherFont) {
        wanted[view] = font
        val now = getNow(font)
        if (now != null) {
            view.typeface = now
            return
        }
        MAIN_EXECUTOR.execute {
            load(font) { typeface -> if (typeface != null && wanted[view] == font) view.typeface = typeface }
        }
    }

    /** Finds out with its layout which font a text should have. */
    private fun setFont(view: TextView, attributes: AttributeSet?) {
        val style = Style()
        view.context.withStyledAttributes(attributes, R.styleable.CustomFont) {
            style.role = getResourceId(R.styleable.CustomFont_customFontType, 0)
            style.appearance = getResourceId(R.styleable.CustomFont_android_textAppearance, 0)
        }
        view.context.withStyledAttributes(attributes, FONT_FAMILY) { style.family = getString(0) }
        if (style.appearance != 0) {
            view.context.withStyledAttributes(style.appearance, R.styleable.CustomFont) {
                if (style.role == 0) style.role = getResourceId(R.styleable.CustomFont_customFontType, 0)
            }
            view.context.withStyledAttributes(style.appearance, FONT_FAMILY) {
                if (style.family == null) style.family = getString(0)
            }
        }
        val role = TextRole.find(style.role)
        val font = StyleFont.find(style.family, role, settings) ?: role?.getFont(settings) ?: return
        setFont(view, font)
    }

    private class Style(var role: Int = 0, @StyleRes var appearance: Int = 0, var family: String? = null)

    companion object {
        private const val RETRY_AFTER = 60_000L // ms
        private val FONT_FAMILY = intArrayOf(android.R.attr.fontFamily)

        @SuppressLint("StaticFieldLeak") // It's the context of the app
        @Volatile
        private var instance: Fonts? = null

        @JvmStatic
        fun get(context: Context): Fonts = instance ?: synchronized(this) {
            instance ?: Fonts(context.findApp()).also { instance = it }
        }

        @JvmStatic
        fun apply(view: TextView, role: TextRole) = get(view.context).let { it.setFont(view, role.getFont(it.settings)) }

        /** For a new view that gets its [attributes] from a layout. */
        @JvmStatic
        fun apply(view: TextView, attributes: AttributeSet?) = get(view.context).setFont(view, attributes)
    }
}
