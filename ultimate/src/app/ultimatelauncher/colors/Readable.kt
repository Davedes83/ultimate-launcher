package app.ultimatelauncher.colors

import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.glass.GlassLook
import kotlin.math.ln
import kotlin.math.max

/** Finds colors for texts and symbols that can be read on what is behind them. */
object Readable {
    @ColorInt
    const val DARK = 0xFF17191C.toInt()

    @ColorInt
    const val LIGHT = Color.WHITE

    /** The contrast that is recommended for texts. */
    private const val EASY = 4.5

    /** Light text can still be read with less, and most phones have it on nearly every wallpaper. */
    private const val HARD = 2.2

    /** With less than this, a text looks better with something bright or dark around it. */
    private const val CLEAR = 3.0

    /** Nobody can read a text with less than this, not even with a shadow. */
    private const val IMPOSSIBLE = 1.7

    /** Light texts have a shadow. So they're easy to read with less contrast than dark ones. */
    private const val ENOUGH_FOR_LIGHT = 2.6
    private const val ENOUGH_FOR_DARK = 3.0

    /** How important one kind of glass is, compared to everything that is right on the wallpaper. */
    private const val GLASS_SHARE = 0.4

    /** Something with an opacity below this one isn't there to be read. */
    private const val HIDDEN = 40
    private const val LEAST_OPACITY = 178

    /** Parts of a color that differ less than this look like gray. */
    private const val GRAY = 40

    /** The luminance that is as far from black as from white for the eyes. */
    private const val MIDDLE = 0.18

    /**
     * Whether all texts on something with these colors have to be dark, with and without the [glass] on it. It's the choice
     * that is hard to read in fewer places, or light if both are fine.
     */
    fun needsDarkText(backgrounds: List<Int>, glass: List<GlassLook>): Boolean {
        fun getTrouble(color: Int, enough: Double): Double {
            fun on(background: Int) = (1 - ln(getContrast(color, background)) / ln(enough)).coerceIn(0.0, 1.0)
            return backgrounds.sumOf { behind -> on(behind) + GLASS_SHARE * glass.sumOf { on(it.over(behind)) } }
        }
        return getTrouble(DARK, ENOUGH_FOR_DARK) < getTrouble(LIGHT, ENOUGH_FOR_LIGHT)
    }

    /** Whether text on something with this color has to be dark. If both can be read, it's light. */
    fun needsDarkText(@ColorInt background: Int) = getContrast(LIGHT, background) < HARD

    /** Whether dark or light text on something with this color is easy to read without any help. */
    fun isClear(hasDarkText: Boolean, @ColorInt background: Int) = getContrast(colorOf(hasDarkText), background) >= CLEAR

    /** Like the texts everywhere else, as long as anybody can read that on the [background]. */
    fun fitTone(hasDarkText: Boolean, @ColorInt background: Int) = if (getContrast(colorOf(hasDarkText), background) >= IMPOSSIBLE) hasDarkText else !hasDarkText

    /**
     * Like [fitTone], but for symbols that can't have a shadow. They're on all of these [backgrounds], so the worst place
     * counts.
     */
    fun fitSymbols(areDark: Boolean, backgrounds: List<Int>): Boolean {
        fun getWorst(areDark: Boolean) = backgrounds.minOf { getContrast(colorOf(areDark), it) }
        val worst = getWorst(areDark)
        return if (worst >= (if (areDark) ENOUGH_FOR_DARK else ENOUGH_FOR_LIGHT) || worst >= getWorst(!areDark)) areDark else !areDark
    }

    private fun colorOf(hasDarkText: Boolean) = if (hasDarkText) DARK else LIGHT

    /**
     * Returns the [color] of a text or a symbol that has to look like all the others. Only one that is gray, black or
     * white becomes dark or light. The others only change if they can't be seen.
     */
    @ColorInt
    fun fit(@ColorInt color: Int, @ColorInt background: Int, hasDarkText: Boolean): Int {
        val opacity = Color.alpha(color)
        if (opacity < HIDDEN) return color
        if (!isGray(color)) return if (getContrast(color, background) >= HARD) color else changeLightness(color, background, hasDarkText, CLEAR)
        val isDark = ColorUtils.calculateLuminance(color or Color.BLACK) < MIDDLE
        if (isDark == hasDarkText && getContrast(color, background) >= HARD) return color
        val new = ColorUtils.setAlphaComponent(colorOf(hasDarkText), max(opacity, LEAST_OPACITY))
        return if (getContrast(new, background) >= EASY) new else colorOf(hasDarkText)
    }

    private fun getContrast(@ColorInt color: Int, @ColorInt background: Int) = ColorUtils.calculateContrast(color, ColorUtils.setAlphaComponent(background, 255))

    /**
     * Returns the [color] itself if it can be seen on the [background]. Otherwise it's another one that looks as
     * much like it as possible.
     */
    @ColorInt
    fun fit(@ColorInt color: Int, @ColorInt background: Int): Int {
        val opacity = Color.alpha(color)
        if (opacity < HIDDEN || getContrast(color, background) >= HARD) return color
        val becomesDark = getContrast(DARK, background) >= getContrast(LIGHT, background)
        val opaque = if (isGray(color)) (if (becomesDark) DARK else LIGHT) else changeLightness(color, background, becomesDark, EASY)
        val new = ColorUtils.setAlphaComponent(opaque, max(opacity, LEAST_OPACITY))
        return if (getContrast(new, background) >= EASY) new else opaque
    }

    private fun isGray(color: Int): Boolean {
        val parts = listOf(Color.red(color), Color.green(color), Color.blue(color))
        return parts.max() - parts.min() < GRAY
    }

    /** Red stays red, only darker or lighter. */
    private fun changeLightness(color: Int, background: Int, becomesDark: Boolean, enough: Double): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        val end = if (becomesDark) 0f else 1f
        return generateSequence(hsl[2]) { it + (end - it) * 0.15f }.take(24).map { ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1], it)) }.let { colors ->
            colors.firstOrNull { getContrast(it, background) >= enough } ?: if (becomesDark) DARK else LIGHT
        }
    }
}
