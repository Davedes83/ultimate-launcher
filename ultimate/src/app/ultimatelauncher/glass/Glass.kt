package app.ultimatelauncher.glass

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.colors.Palette
import app.ultimatelauncher.colors.Palettes
import app.ultimatelauncher.dock.DockStyle
import app.ultimatelauncher.ease.SolidBackgrounds
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.wallpaper.WallpaperLook
import com.android.launcher3.R
import com.android.launcher3.Utilities

/** What something on the home screen is made of. */
enum class GlassKind(@param:StringRes val label: Int) {
    /** The usual background. */
    NONE(R.string.glass_none),

    /** One color, for things that have another background of their own. */
    COLOR(R.string.dock_style_color),

    /** The colors of the launcher next to each other, like the dock can have them. */
    THEME(R.string.dock_style_theme),

    /** A pane that only changes the brightness of what is behind it. */
    CLEAR(R.string.glass_clear),
    GLASS(R.string.dock_style_glass),
    FROSTED(R.string.glass_frosted),

    /** A drop that bends what is behind its edge. */
    LIQUID(R.string.glass_liquid),
    ;

    /** Whether it changes the wallpaper behind it, so that the launcher has to see it. */
    val needsWallpaper get() = this == GLASS || this == FROSTED || this == LIQUID

    /** No glass, so it covers the wallpaper unless the user wants something else. */
    val isPlain get() = this == COLOR || this == THEME

    companion object {
        /** What most things on the home screen can be made of. They have their color without glass. */
        val forMost = entries - COLOR
    }
}

enum class GlassTone(@param:StringRes val label: Int) {
    /** Light or dark like the launcher, and so like the phone unless the user chose another theme for the launcher. */
    AUTO(R.string.glass_tone_auto),
    LIGHT(R.string.glass_tone_light),
    DARK(R.string.glass_tone_dark),
    ;

    fun isDark(context: Context) = when (this) {
        LIGHT -> false
        DARK -> true
        AUTO -> Utilities.isDarkTheme(context.applicationContext)
    }

    companion object {
        /** The launcher can have another theme than the phone. */
        fun isPhoneDark(context: Context) = context.applicationContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }
}

/**
 * One way glass can look.
 *
 * @property transparency from 0, which is almost one color, to 1, which has only a hint of a color of its own.
 * @property plainColor only for the kinds that are no glass.
 * @property gradient for [GlassKind.THEME], from the top left to the bottom right.
 */
data class GlassLook(val kind: GlassKind, val isDark: Boolean, val transparency: Float, @param:ColorInt val plainColor: Int = 0, val gradient: List<Int> = emptyList()) {
    val color get() = if (kind.isPlain) {
        plainColor
    } else if (isDark) {
        DARK
    } else {
        LIGHT
    }

    /**
     * How much color of its own the glass has, from 0 to 1. Light glass needs more of it where the wallpaper
     * is dark, and dark glass where it's light, or nobody can read what is on it.
     */
    fun getTint(brightness: Float): Float {
        val missing = (if (isDark) brightness - 0.4f else 0.6f - brightness).coerceAtLeast(0f)
        // Even very transparent glass has to show whether it's light or dark
        val least = if (isDark) 0.24f else 0.07f
        return (least + (1 - least) * (1 - transparency) * (1 + 2.5f * missing)).coerceAtMost(1f)
    }

    /** How strongly the glass covers what is behind it if it can't change that. */
    val clearStrength get() = 0.06f + 0.85f * (1 - transparency)

    /** How strongly this covers what is behind the glass. */
    fun getStrength(brightness: Float) = when (kind) {
        GlassKind.CLEAR -> clearStrength

        GlassKind.COLOR, GlassKind.THEME -> 1 - transparency

        // Frosted glass has more of its own color
        GlassKind.FROSTED -> 0.18f + getTint(brightness) * 0.72f

        else -> getTint(brightness) * 0.85f
    }

    /** About the color that one sees if this [background] is behind the glass. */
    @ColorInt
    fun over(@ColorInt background: Int) = ColorUtils.blendARGB(background, color, getStrength(getBrightness(background)))

    /** If nothing blurs what is behind the glass, small texts need more color behind them. The transparency is [most] at most. */
    fun forManyTexts(context: Context, most: Float = MAX_CLEAR): GlassLook {
        val isBlurred = kind.needsWallpaper && WallpaperLook.get(context).canRead
        return if (isBlurred) this else copy(transparency = transparency.coerceAtMost(most))
    }

    /** For text and icons on the glass. */
    val textColor get() = if (isDark) Color.WHITE else DARK_TEXT

    companion object {
        const val DEFAULT_TRANSPARENCY = 80
        private const val MAX_CLEAR = 0.5f

        /** One [color] without glass. */
        fun ofColor(@ColorInt color: Int, transparency: Float) = GlassLook(GlassKind.COLOR, isDark = getBrightness(color) < 0.55f, transparency, color or Color.BLACK)

        /** The main colors of the [palette]. */
        fun ofTheme(palette: Palette, isDark: Boolean, transparency: Float): GlassLook {
            val colors = DockStyle.THEME.getColors(palette, isDark).toList()
            return GlassLook(GlassKind.THEME, isDark, transparency, plainColor = colors[colors.size / 2], gradient = colors)
        }

        /** From 0 to 1. */
        fun getBrightness(@ColorInt color: Int) = (0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color)) / 255
        private const val DARK_TEXT = 0xFF17191C.toInt()
        private const val LIGHT = Color.WHITE
        private const val DARK = 0xFF14161A.toInt()
    }
}

/** The color of the glass in one place, for example in the dock. */
open class GlassTint(val tone: Setting<GlassTone>, val transparency: Setting<Int>) {
    open val settings get() = listOf<Setting<*>>(tone, transparency)

    /** What it looks like on the home screen. */
    fun getLook(context: Context, kind: GlassKind): GlassLook {
        val chosen = getChosenLook(context, kind)
        return when {
            !SolidBackgrounds.isOn(context) -> chosen
            kind.isPlain -> chosen.copy(transparency = 0f)
            else -> GlassLook.ofColor(LauncherColors.plain(context, chosen.isDark), 0f)
        }
    }

    /** What the user chose, also while [SolidBackgrounds] are on. */
    open fun getChosenLook(context: Context, kind: GlassKind): GlassLook {
        val isDark = tone.value.isDark(context)
        return if (kind == GlassKind.THEME) GlassLook.ofTheme(Palettes.get(context).current, isDark, transparency.value / 100f) else GlassLook(kind, isDark, transparency.value / 100f)
    }

    /** Colors are only a bit transparent, and glass a lot. */
    fun fitTransparency(old: GlassKind?, new: GlassKind) {
        if (new.isPlain == (old?.isPlain == true)) return
        if (new.isPlain && transparency.value > 40) transparency.set(if (new == GlassKind.THEME) 0 else 10)
        if (!new.isPlain && transparency.value < 40) transparency.reset()
    }

    fun copyFrom(other: GlassTint) {
        tone.set(other.tone.value)
        transparency.set(other.transparency.value)
    }
}

/** All settings for the glass of one kind of thing, for example of all widgets. */
class GlassSettings(
    val kind: Setting<GlassKind>,
    tone: Setting<GlassTone>,
    transparency: Setting<Int>,
    /** For [GlassKind.COLOR], where that's possible. */
    val color: Setting<ColorSource>? = null,
) : GlassTint(tone, transparency) {

    override val settings get() = super.settings + kind

    val isOn get() = kind.value != GlassKind.NONE

    override fun getChosenLook(context: Context, kind: GlassKind): GlassLook {
        if (kind != GlassKind.COLOR) return super.getChosenLook(context, kind)
        val isDark = GlassTone.AUTO.isDark(context)
        val plain = color?.value?.getColor(context, isDark)?.takeIf { it != 0 } ?: LauncherColors.plain(context, isDark)
        return GlassLook.ofColor(plain, transparency.value / 100f)
    }

    /** Returns null if the user doesn't want glass here. */
    fun getLook(context: Context): GlassLook? = if (isOn) getLook(context, kind.value) else null

    /** Changes the kind, and the transparency if the last one wouldn't look good with it. */
    fun choose(new: GlassKind) {
        if (new != GlassKind.NONE) fitTransparency(kind.value, new)
        kind.set(new)
    }
}

/** Makes the texts and buttons on the glass readable. */
internal fun View.applyTextColor(@ColorInt color: Int) {
    when (this) {
        is TextView -> {
            setTextColor(color)
            setHintTextColor(ColorUtils.setAlphaComponent(color, 0x99))
        }

        is ImageButton -> imageTintList = ColorStateList.valueOf(color)

        is ViewGroup -> repeat(childCount) { getChildAt(it).applyTextColor(color) }
    }
}
