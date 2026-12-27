package app.ultimatelauncher.ease

import android.content.Context
import androidx.annotation.StringRes
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R

/** How large the icons and names are everywhere, on top of the sizes that the user chose for the single places. */
enum class EaseSize(@param:StringRes val label: Int, private val factor: Float) {
    NORMAL(R.string.ease_size_normal, 1f),
    LARGE(R.string.ease_size_large, 1.2f),
    VERY_LARGE(R.string.ease_size_very_large, 1.4f),
    ;

    /** @param size compared to the normal one. What is large already doesn't get much larger. */
    fun enlarge(size: Float, most: Float = MOST) = (size * factor).coerceAtMost(maxOf(size, most))

    /**
     * Enlarges names of apps as far as some letters of them still fit next to each other.
     *
     * @param chosen the size that the user chose, compared to the [normal] one in pixels.
     * @param room for each name, in pixels.
     * @param textScale how much larger all text is in Android, which is already part of [normal].
     */
    fun enlargeNames(normal: Float, chosen: Float, room: Float, textScale: Float): Float {
        val least = chosen / textScale.coerceAtLeast(1f)
        return normal * enlarge(chosen).coerceAtMost(maxOf(least, room / (LETTERS * LETTER_WIDTH * normal)))
    }

    /**
     * Enlarges icons as far as they still fit next to each other.
     *
     * @param chosen the size that the user chose, compared to the [normal] one in pixels.
     * @param room for each icon, in pixels.
     */
    fun enlargeIcons(normal: Float, chosen: Float, room: Float) = normal * enlarge(chosen).coerceAtMost(maxOf(chosen, room * PART_FOR_ICON / normal))

    private companion object {
        /** Of most names, one knows the app with that many letters. */
        const val LETTERS = 8

        /** Of thick letters, compared to the size of the text. */
        const val LETTER_WIDTH = 0.58f
        const val PART_FOR_ICON = 0.88f

        /** There wouldn't be room for more on most grids. */
        const val MOST = 1.6f
    }
}

/** Things fade in and out where they are instead of flying, jumping and zooming, if the user wants that. */
object LessMotion {
    @JvmStatic
    fun isOn(context: Context) = UltimateSettings.get(context).lessMotion.value
}

/**
 * Everything has one color behind it if the user wants that, so all texts are easy to read. The settings for glass and
 * transparency don't change, so everything looks as before without it.
 */
object SolidBackgrounds {
    @JvmStatic
    fun isOn(context: Context) = UltimateSettings.get(context).solidBackgrounds.value

    /** @param chosen from 0 to 1. */
    @JvmStatic
    fun findOpacity(context: Context, chosen: Float) = if (isOn(context)) 1f else chosen
}
