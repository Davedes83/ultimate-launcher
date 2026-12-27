package app.ultimatelauncher.colors

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PatternMatcher
import app.ultimatelauncher.findApp
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.wallpaper.WallpaperLook
import com.android.launcher3.Utilities
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Knows the [Palette] of the launcher, and tells when there's another one. */
class Palettes private constructor(private val context: Context) {

    fun interface Listener {
        /** There's another palette, or another color for a thing that has its own one. */
        fun onPaletteChanged()
    }

    private val settings = UltimateSettings.get(context)
    private val listeners = CopyOnWriteArrayList<Listener>()
    private val made = ConcurrentHashMap<Pair<Int, PaletteStyle>, Palette>()

    @Volatile
    private var ofPhone = readPhone()
    private var ofWallpaper = readWallpaper()

    val current get() = get(settings.accentColor.value, settings.colorStyle.value)

    init {
        // They're never closed, because this exists as long as the app
        settings.accentColor.onChange(::notifyListeners)
        settings.colorStyle.onChange(::notifyListeners)
        WallpaperLook.get(context).addListener(::onWallpaperChanged)
        listenToPhone()
    }

    fun get(source: ColorSource, style: PaletteStyle): Palette {
        // The phone has made a palette itself, but only one
        if (source == ColorSource.Phone && style == PaletteStyle.BALANCED) ofPhone?.let { return it }
        val color = source.getColor(context).takeIf { it != 0 } ?: ColorSource.DEFAULT
        if (made.size > MAX_PALETTES) made.clear()
        return made.getOrPut(color to style) { Palette.of(color, style) }
    }

    fun addListener(listener: Listener) {
        listeners += listener
    }

    /** Call this before something starts with the colors, because Android may tell about new ones a bit later. */
    fun refresh() {
        val new = readPhone()
        if (new == ofPhone) return
        ofPhone = new
        if (isUsed { it == ColorSource.Phone }) notifyListeners()
    }

    /** Some phones tell about the wallpaper again and again. That only matters if a color that is in use changes. */
    private fun onWallpaperChanged() {
        val new = readWallpaper()
        if (new == ofWallpaper) return
        ofWallpaper = new
        if (isUsed { it is ColorSource.Wallpaper }) notifyListeners()
    }

    private fun readWallpaper() = WallpaperLook.get(context).colors

    /** The user can also let a single thing follow the phone or the wallpaper. */
    private fun isUsed(isSource: (ColorSource) -> Boolean) = settings.colors.any { isSource(it.value) }

    fun removeListener(listener: Listener) {
        listeners -= listener
    }

    private fun notifyListeners() = listeners.forEach(Listener::onPaletteChanged)

    private fun readPhone() = if (Utilities.ATLEAST_S) Palette.ofPhone(context) else null

    /** Android gives its colors to apps like this, also after the user has chosen another wallpaper. */
    private fun listenToPhone() {
        if (!Utilities.ATLEAST_S) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) = refresh()
        }
        val filter = IntentFilter("android.intent.action.OVERLAY_CHANGED").apply {
            addDataScheme("package")
            addDataSchemeSpecificPart("android", PatternMatcher.PATTERN_LITERAL)
        }
        @SuppressLint("UnspecifiedRegisterReceiverFlag") // Only Android can send this
        context.registerReceiver(receiver, filter)
    }

    companion object {
        /** The settings show a few at the same time. */
        private const val MAX_PALETTES = 60

        @SuppressLint("StaticFieldLeak") // It's the context of the app
        @Volatile
        private var instance: Palettes? = null

        @JvmStatic
        fun get(context: Context): Palettes = instance ?: synchronized(this) {
            instance ?: Palettes(context.findApp()).also { instance = it }
        }
    }
}
