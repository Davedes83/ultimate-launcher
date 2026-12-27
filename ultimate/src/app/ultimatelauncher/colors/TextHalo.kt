package app.ultimatelauncher.colors

import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils

/**
 * What is around a text on the home screen where the wallpaper has almost the same brightness as the text. So all names
 * can have the same color: dark ones shine there, and light ones have a stronger shadow.
 */
object TextHalo {
    private const val SHINE = 0xF2FFFFFF.toInt()
    private const val SHADOW = 0xB3000000.toInt()

    /**
     * How far it goes, compared to the shadow that light texts have everywhere. The text is drawn once for each, first
     * with a wide and soft one and then with narrow ones that make it stronger.
     */
    @JvmField
    val SIZES = floatArrayOf(4.5f, 3f, 1.4f, 1.4f)

    @JvmStatic
    @ColorInt
    fun getColor(@ColorInt text: Int) = if (ColorUtils.calculateLuminance(text or Color.BLACK) < 0.18) SHINE else SHADOW
}
