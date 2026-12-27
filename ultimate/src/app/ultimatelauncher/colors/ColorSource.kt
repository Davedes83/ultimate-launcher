package app.ultimatelauncher.colors

import android.R.attr.colorAccent
import android.content.Context
import android.graphics.Color
import android.view.ContextThemeWrapper
import androidx.annotation.ColorInt
import app.ultimatelauncher.wallpaper.WallpaperLook
import com.android.launcher3.Utilities
import com.android.launcher3.util.Themes
import com.androidinternal.graphics.cam.Cam

/** Where a color comes from. The names are in the settings on the phones, so they have to stay the same. */
sealed interface ColorSource {

    /**
     * Returns the color now, or 0 if the launcher chooses it.
     *
     * @param isDark is true for a color that has to look good on a dark background. Things that are the same
     * with the light and the dark theme leave it out.
     */
    @ColorInt
    fun getColor(context: Context, isDark: Boolean = false): Int

    /** The launcher chooses a color that fits. */
    data object Automatic : ColorSource {
        override fun getColor(context: Context, isDark: Boolean) = 0
        override fun toString() = "default"
    }

    /** The main color of the phone. */
    data object Phone : ColorSource {
        override fun getColor(context: Context, isDark: Boolean) = if (Utilities.ATLEAST_S) {
            context.getColor(if (isDark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
        } else {
            val style = if (isDark) android.R.style.Theme_DeviceDefault else android.R.style.Theme_DeviceDefault_Light
            Themes.getAttrColor(ContextThemeWrapper(context, style), colorAccent)
        }

        override fun toString() = "system_accent"
    }

    /** One of the main colors of the wallpaper. The most important one has the [index] 0. */
    data class Wallpaper(val index: Int = 0) : ColorSource {
        override fun getColor(context: Context, isDark: Boolean): Int {
            val colors = WallpaperLook.get(context).colors
            // The next wallpaper can have fewer colors
            val color = colors.getOrNull(index) ?: colors.firstOrNull() ?: DEFAULT
            return if (isDark) color.lighten() else color
        }

        override fun toString() = if (index == 0) "wallpaper_primary" else "wallpaper|$index"
    }

    /**
     * The user chose exactly this color, so it's the same everywhere.
     *
     * @property dark only for themes: the one while the launcher is dark.
     */
    data class Own(@param:ColorInt val color: Int, val dark: Int? = null) : ColorSource {
        override fun getColor(context: Context, isDark: Boolean) = get(dark != null && Utilities.isDarkTheme(context.applicationContext))

        @ColorInt
        fun get(isDark: Boolean) = if (isDark) dark ?: color else color

        override fun toString() = listOfNotNull(color, dark).joinToString("") { "|#%08x".format(it) }.let { "custom$it" }
    }

    companion object {
        /** The color of the launcher's icon. */
        @ColorInt
        const val DEFAULT = 0xFF2F6BFF.toInt()

        fun parse(text: String): ColorSource? = when {
            text == "$Automatic" -> Automatic
            text == "$Phone" -> Phone
            text == "wallpaper_primary" -> Wallpaper()
            text.startsWith("wallpaper|") -> text.substringAfter('|').toIntOrNull()?.let(::Wallpaper)
            text.startsWith("custom|") -> runCatching { text.split('|').drop(1).map(Color::parseColor).let { Own(it[0], it.getOrNull(1)) } }.getOrNull()
            else -> null
        }

        /** The one that the launcher starts with. */
        fun ofThisPhone(): ColorSource = if (Utilities.ATLEAST_S || !Utilities.ATLEAST_O_MR1) Phone else Wallpaper()

        private fun Int.lighten(): Int {
            val cam = Cam.fromInt(this)
            return Cam.getInt(cam.hue, cam.chroma, 80f)
        }
    }
}
