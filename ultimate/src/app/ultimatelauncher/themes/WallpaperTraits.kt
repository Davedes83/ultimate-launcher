package app.ultimatelauncher.themes

import android.app.WallpaperColors
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.annotation.StringRes
import androidx.annotation.WorkerThread
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.colors.averageColor
import app.ultimatelauncher.wallpaper.SeedColors
import app.ultimatelauncher.wallpaper.WallpaperLook
import app.ultimatelauncher.wallpaper.WallpaperPicture
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.androidinternal.graphics.cam.Cam
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** How much there is to see in a picture. */
enum class Detail(@param:StringRes val label: Int) {
    /** Symbols and thin lines are easy to see on it. */
    LITTLE(R.string.wallpaper_detail_little),
    SOME(R.string.wallpaper_detail_some),

    /** Icons and texts need something behind them. */
    MUCH(R.string.wallpaper_detail_much),
}

/**
 * What a theme has to know about a wallpaper to go with it.
 *
 * @property colors the most important one is the first. Empty if everything is gray.
 * @property areColorsKnown whether the [colors] are from the wallpaper. Otherwise it's the one of the phone.
 * @property detail of the whole picture, or null if the launcher only knows the colors.
 * @property detailAtDock the same for the lower part.
 * @property canHaveSymbols whether icons without a background are easy to see everywhere on it.
 */
data class WallpaperTraits(val colors: List<Int>, val detail: Detail?, val detailAtDock: Detail?, val mood: Mood, val canHaveSymbols: Boolean, val areColorsKnown: Boolean = true) {

    companion object {
        /** Large enough to see what is in the picture, and small enough to be fast. */
        private const val WIDTH = 112

        /** Below this, a color isn't one that somebody would remember. */
        private const val MIN_CHROMA = 9f

        // Differences between neighboring pixels, where 1 is the one between black and white. A sky or hills in the fog have
        // less than the first one, and a city or a jungle have more than the second one
        private const val SOME = 0.015f
        private const val MUCH = 0.03f

        /** An edge that isn't only noise. */
        private const val EDGE = 0.05f

        // On something between them, neither light nor dark symbols are easy to see
        private const val DARK = 0.42f
        private const val LIGHT = 0.7f

        /** How much steeper than flat a line can be to count as a straight one. */
        private const val STRAIGHT = 0.12f

        /** The wallpaper that is on the phone now. */
        @WorkerThread
        fun ofCurrent(context: Context): WallpaperTraits {
            val (width, height) = context.getScreenSize()
            val picture = WallpaperPicture.load(context, WIDTH)?.cropTo(WIDTH, WIDTH * height / width)
            val look = WallpaperLook.get(context)
            if (look.areColorsKnown || picture != null) return of(look.colors, picture)
            return of(listOf(ColorSource.Phone.getColor(context)), null).copy(areColorsKnown = false)
        }

        @WorkerThread
        fun of(picture: Bitmap): WallpaperTraits {
            val small = picture.cropTo(WIDTH, WIDTH * picture.height / picture.width)
            return of(if (Utilities.ATLEAST_O_MR1) SeedColors.find(WallpaperColors.fromBitmap(small)) else listOf(small.averageColor), small)
        }

        private fun of(colors: List<Int>, picture: Bitmap?): WallpaperTraits {
            val strong = colors.filter { Cam.fromInt(it).chroma >= MIN_CHROMA }
            if (picture == null) return WallpaperTraits(strong, null, null, Mood.CALM, canHaveSymbols = false)
            val brightness = Brightness(picture)
            val detail = brightness.getDetail(0, picture.height)
            val mood = when {
                brightness.hasStraightLines -> Mood.SHARP
                detail == Detail.LITTLE -> Mood.CALM
                else -> Mood.SOFT
            }
            return WallpaperTraits(strong, detail, brightness.getDetail(picture.height * 7 / 10, picture.height), mood, canHaveSymbols = detail == Detail.LITTLE && brightness.isLightOrDark)
        }
    }

    /** How bright the parts of a picture are, and where that changes. */
    private class Brightness(picture: Bitmap) {
        private val width = picture.width
        private val gray = IntArray(width * picture.height).also { picture.getPixels(it, 0, width, 0, 0, width, picture.height) }.let { pixels ->
            FloatArray(pixels.size) { (Color.red(pixels[it]) * 0.3f + Color.green(pixels[it]) * 0.59f + Color.blue(pixels[it]) * 0.11f) / 255 }
        }
        private val height = picture.height

        private inline fun forEach(top: Int, bottom: Int, block: (dx: Float, dy: Float) -> Unit) {
            for (y in top until bottom - 1) for (x in 0 until width - 1) gray[y * width + x].let { block(gray[y * width + x + 1] - it, gray[(y + 1) * width + x] - it) }
        }

        fun getDetail(top: Int, bottom: Int): Detail {
            var sum = 0f
            var count = 0
            forEach(top, bottom) { dx, dy ->
                sum += hypot(dx, dy)
                count++
            }
            val average = sum / max(1, count)
            return if (average < SOME) {
                Detail.LITTLE
            } else if (average < MUCH) {
                Detail.SOME
            } else {
                Detail.MUCH
            }
        }

        /** Whether almost all of the picture is one of both. */
        val isLightOrDark: Boolean
            get() = gray.sortedArray().let { it[it.size * 9 / 10] < DARK || it[it.size / 10] > LIGHT }

        /** Whether many lines go straight up, as in cities and patterns. In nature, most straight lines are the horizon. */
        val hasStraightLines: Boolean
            get() {
                var all = 0
                var upright = 0
                var flat = 0
                forEach(0, height) { dx, dy ->
                    if (hypot(dx, dy) < EDGE) return@forEach
                    all++
                    if (abs(dy) < abs(dx) * STRAIGHT) upright++
                    if (abs(dx) < abs(dy) * STRAIGHT) flat++
                }
                return all > 0 && (upright > all * 0.21f && flat > all * 0.16f || upright > all * 0.4f)
            }
    }
}
