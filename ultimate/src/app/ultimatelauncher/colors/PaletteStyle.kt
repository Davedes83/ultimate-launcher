package app.ultimatelauncher.colors

import androidx.annotation.StringRes
import com.android.launcher3.R
import com.android.systemui.monet.Style

/**
 * How the launcher makes a whole [Palette] of one color.
 *
 * @property key is in the settings on the phones, so it has to stay the same.
 */
enum class PaletteStyle(val key: String, internal val style: Style, @StringRes val title: Int) {
    BALANCED("tonal_spot", Style.TONAL_SPOT, R.string.color_style_balanced),
    CALM("spritz", Style.SPRITZ, R.string.color_style_calm),
    VIBRANT("vibrant", Style.VIBRANT, R.string.color_style_vibrant),
    EXPRESSIVE("expressive", Style.EXPRESSIVE, R.string.color_style_expressive),
    RAINBOW("rainbow", Style.RAINBOW, R.string.color_style_rainbow),
    FRUIT_SALAD("fruit_salad", Style.FRUIT_SALAD, R.string.color_style_fruit_salad),
    TRUE_TO_COLOR("content", Style.CONTENT, R.string.color_style_true_to_color),
    BLACK_AND_WHITE("monochromatic", Style.MONOCHROMATIC, R.string.color_style_black_and_white),
    ;

    companion object {
        fun parse(key: String) = entries.find { it.key == key } ?: BALANCED
    }
}
