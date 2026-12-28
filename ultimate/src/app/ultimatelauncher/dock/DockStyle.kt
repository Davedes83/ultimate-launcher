package app.ultimatelauncher.dock

import android.content.Context
import androidx.annotation.StringRes
import app.ultimatelauncher.colors.ColorLook
import app.ultimatelauncher.colors.Family
import app.ultimatelauncher.colors.Palette
import app.ultimatelauncher.glass.GlassKind
import com.android.launcher3.R

/**
 * Looks for the background of the dock.
 *
 * @property colors the colors of the gradient, from the top left to the bottom right, if they're always the same.
 */
enum class DockStyle(@param:StringRes val label: Int, vararg val colors: Int) {
    /** One color of the user's choice, behind the whole dock. */
    COLOR(R.string.dock_style_color),
    GLASS(R.string.dock_style_glass),
    CLEAR(R.string.glass_clear),
    FROSTED(R.string.glass_frosted),
    LIQUID(R.string.glass_liquid),
    MINT(R.string.dock_style_mint, 0xFFC9F7DF.toInt(), 0xFF8EDFC9.toInt(), 0xFFA9DDF5.toInt()),
    BLUSH(R.string.dock_style_blush, 0xFFFFDCE5.toInt(), 0xFFF8B4C8.toInt(), 0xFFDDC3F6.toInt()),
    SUNSET(R.string.dock_style_sunset, 0xFFFFC078.toInt(), 0xFFFF7F7A.toInt(), 0xFFB76BD9.toInt()),
    NIGHT(R.string.dock_style_night, 0xFF16203F.toInt(), 0xFF2A2A63.toInt(), 0xFF54307A.toInt()),
    METAL(R.string.dock_style_metal, 0xFFF3F5F8.toInt(), 0xFFB4BBC5.toInt(), 0xFF8B939E.toInt(), 0xFFD3D8DE.toInt()),

    /** The colors that the launcher has, see [getColors]. */
    THEME(R.string.dock_style_theme),

    /** The icons stand on a glass plate. */
    SHELF(R.string.dock_style_shelf),
    PICTURE(R.string.dock_style_picture),
    ;

    /** Null if it isn't made of glass. */
    val glass
        get() = when (this) {
            GLASS -> GlassKind.GLASS
            CLEAR -> GlassKind.CLEAR
            FROSTED -> GlassKind.FROSTED
            LIQUID -> GlassKind.LIQUID
            else -> null
        }

    /** The [colors] of the gradient with this [palette]. */
    fun getColors(palette: Palette, isDark: Boolean): IntArray = when {
        this != THEME -> colors
        isDark -> intArrayOf(palette.getTone(Family.PRIMARY, 34f), palette.getTone(Family.SECONDARY, 26f), palette.getTone(Family.TERTIARY, 34f))
        else -> intArrayOf(palette.getTone(Family.PRIMARY, 82f), palette.getTone(Family.SECONDARY, 88f), palette.getTone(Family.TERTIARY, 82f))
    }

    fun getColors(context: Context) = ColorLook.of(context).let { getColors(it.palette, it.isDark) }

    companion object {
        /** In dp, until the user chooses another one. */
        const val CORNER_RADIUS = 28f

        fun fromString(name: String) = entries.firstOrNull { it.name == name } ?: COLOR
    }
}
