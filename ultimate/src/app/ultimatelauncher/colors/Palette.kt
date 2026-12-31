package app.ultimatelauncher.colors

import android.content.Context
import android.graphics.Color
import android.util.SparseIntArray
import androidx.annotation.ColorInt
import androidx.annotation.FloatRange
import androidx.annotation.RequiresApi
import com.android.systemui.monet.ColorScheme
import com.android.systemui.monet.TonalPalette
import com.androidinternal.graphics.cam.Cam
import java.util.EnumMap
import java.util.concurrent.ConcurrentHashMap

/** One color of a [Palette] in all its shades. */
enum class Family(internal val resources: () -> IntArray) {
    /** For backgrounds and the text on them. */
    NEUTRAL({
        intArrayOf(
            android.R.color.system_neutral1_0, android.R.color.system_neutral1_10, android.R.color.system_neutral1_50,
            android.R.color.system_neutral1_100, android.R.color.system_neutral1_200, android.R.color.system_neutral1_300,
            android.R.color.system_neutral1_400, android.R.color.system_neutral1_500, android.R.color.system_neutral1_600,
            android.R.color.system_neutral1_700, android.R.color.system_neutral1_800, android.R.color.system_neutral1_900,
            android.R.color.system_neutral1_1000,
        )
    }),

    /** With a bit more color than [NEUTRAL], for popups and outlines. */
    NEUTRAL_VARIANT({
        intArrayOf(
            android.R.color.system_neutral2_0, android.R.color.system_neutral2_10, android.R.color.system_neutral2_50,
            android.R.color.system_neutral2_100, android.R.color.system_neutral2_200, android.R.color.system_neutral2_300,
            android.R.color.system_neutral2_400, android.R.color.system_neutral2_500, android.R.color.system_neutral2_600,
            android.R.color.system_neutral2_700, android.R.color.system_neutral2_800, android.R.color.system_neutral2_900,
            android.R.color.system_neutral2_1000,
        )
    }),
    PRIMARY({
        intArrayOf(
            android.R.color.system_accent1_0, android.R.color.system_accent1_10, android.R.color.system_accent1_50,
            android.R.color.system_accent1_100, android.R.color.system_accent1_200, android.R.color.system_accent1_300,
            android.R.color.system_accent1_400, android.R.color.system_accent1_500, android.R.color.system_accent1_600,
            android.R.color.system_accent1_700, android.R.color.system_accent1_800, android.R.color.system_accent1_900,
            android.R.color.system_accent1_1000,
        )
    }),
    SECONDARY({
        intArrayOf(
            android.R.color.system_accent2_0, android.R.color.system_accent2_10, android.R.color.system_accent2_50,
            android.R.color.system_accent2_100, android.R.color.system_accent2_200, android.R.color.system_accent2_300,
            android.R.color.system_accent2_400, android.R.color.system_accent2_500, android.R.color.system_accent2_600,
            android.R.color.system_accent2_700, android.R.color.system_accent2_800, android.R.color.system_accent2_900,
            android.R.color.system_accent2_1000,
        )
    }),
    TERTIARY({
        intArrayOf(
            android.R.color.system_accent3_0, android.R.color.system_accent3_10, android.R.color.system_accent3_50,
            android.R.color.system_accent3_100, android.R.color.system_accent3_200, android.R.color.system_accent3_300,
            android.R.color.system_accent3_400, android.R.color.system_accent3_500, android.R.color.system_accent3_600,
            android.R.color.system_accent3_700, android.R.color.system_accent3_800, android.R.color.system_accent3_900,
            android.R.color.system_accent3_1000,
        )
    }),
}

/**
 * Colors that go well with each other. Each [Family] has shades from 0, which is white, to 1000, which is
 * black.
 */
class Palette private constructor(private val shades: Map<Family, IntArray>, private val isBlackAndWhite: Boolean = false) {

    private val tones = ConcurrentHashMap<Pair<Family, Float>, Int>()

    /** Only the shades that Android has are possible. */
    @ColorInt
    operator fun get(family: Family, shade: Int): Int {
        val index = SHADES.indexOf(shade)
        require(index >= 0) { "There's no shade $shade" }
        return shades.getValue(family)[index]
    }

    /**
     * Black or white for something that would have the main color, or null with every other style. In [PaletteStyle.BLACK_AND_WHITE],
     * the shades of gray are only for backgrounds.
     */
    @ColorInt
    fun blackOrWhite(isWhite: Boolean): Int? = when {
        !isBlackAndWhite -> null
        isWhite -> Color.WHITE
        else -> Color.BLACK
    }

    /**
     * The same for something that looks like the main color as long as the user doesn't choose another one. A [source] outside
     * of the launcher would bring a color back.
     */
    fun blackOrWhiteFor(source: ColorSource, isWhite: Boolean): Int? = if (source is ColorSource.Phone || source is ColorSource.Wallpaper) blackOrWhite(isWhite) else null

    /** A color of any [lightness], which matters if two of them have to differ only a bit. */
    @ColorInt
    fun getTone(family: Family, @FloatRange(from = 0.0, to = 100.0) lightness: Float): Int = tones.getOrPut(family to lightness) {
        val color = Cam.fromInt(this[family, 500])
        Cam.getInt(color.hue, color.chroma, lightness)
    }

    /** These replace the colors of the phone in widgets. */
    @RequiresApi(31)
    fun toResources() = SparseIntArray(Family.entries.size * SHADES.size).apply {
        for ((family, colors) in shades) family.resources().forEachIndexed { i, id -> put(id, findMainColor(family, SHADES[i]) ?: colors[i]) }
    }

    /** Widgets have the main colors in these two shades: the first one if they're dark, and the second one if they're light. */
    private fun findMainColor(family: Family, shade: Int): Int? = when {
        family == Family.NEUTRAL || family == Family.NEUTRAL_VARIANT -> null
        shade == 200 -> blackOrWhite(isWhite = true)
        shade == 600 -> blackOrWhite(isWhite = false)
        else -> null
    }

    override fun equals(other: Any?) = other is Palette && isBlackAndWhite == other.isBlackAndWhite && shades.all { (family, colors) -> colors.contentEquals(other.shades[family]) }

    override fun hashCode() = shades.values.fold(0) { hash, colors -> 31 * hash + colors.contentHashCode() }

    companion object {
        private val SHADES = intArrayOf(0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000)

        /** The palette that Android made. */
        @RequiresApi(31)
        fun ofPhone(context: Context) = create { family -> IntArray(SHADES.size).also { colors -> family.resources().forEachIndexed { i, id -> colors[i] = context.getColor(id) } } }

        fun of(@ColorInt color: Int, style: PaletteStyle): Palette {
            val scheme = ColorScheme(color or Color.BLACK, style.style)
            return create(isBlackAndWhite = style == PaletteStyle.BLACK_AND_WHITE) { family ->
                when (family) {
                    Family.NEUTRAL -> scheme.neutral1
                    Family.NEUTRAL_VARIANT -> scheme.neutral2
                    Family.PRIMARY -> scheme.accent1
                    Family.SECONDARY -> scheme.accent2
                    Family.TERTIARY -> scheme.accent3
                }.toShades()
            }
        }

        private fun create(isBlackAndWhite: Boolean = false, getShades: (Family) -> IntArray) = Palette(Family.entries.associateWithTo(EnumMap(Family::class.java), getShades), isBlackAndWhite)

        /** Google's code leaves out white. */
        private fun TonalPalette.toShades() = intArrayOf(Color.WHITE, *allShades.toIntArray())
    }
}
