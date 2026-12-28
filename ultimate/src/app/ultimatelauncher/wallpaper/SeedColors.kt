package app.ultimatelauncher.wallpaper

import android.app.WallpaperColors
import android.util.Log
import androidx.annotation.RequiresApi
import com.android.launcher3.Utilities
import com.androidinternal.graphics.cam.Cam
import kotlin.math.abs
import kotlin.math.min

/** Finds the colors of a wallpaper that a palette can start with. */
internal object SeedColors {
    private const val TAG = "SeedColors"
    private const val MAX_COLORS = 5

    /** Below this, a color looks gray. */
    private const val MIN_CHROMA = 5f

    /** How far two colors have to be apart in the circle of 360°. */
    private const val MIN_DISTANCE = 20f

    /** Colors within this distance count as the same one. */
    private const val SAME_COLOR = 15f

    /** A color has to cover this part of the wallpaper. */
    private const val MIN_SHARE = 0.01

    @RequiresApi(27)
    fun find(colors: WallpaperColors): List<Int> {
        val mainColors = listOfNotNull(colors.primaryColor, colors.secondaryColor, colors.tertiaryColor).map { it.toArgb() }
        val seeds = sort(getAllColors(colors))
        // A gray wallpaper has none
        return merge(seeds, mainColors).ifEmpty { mainColors.take(1) }
    }

    /** Leaves out grays, and colors that are too similar to one before them. */
    fun merge(vararg lists: List<Int>): List<Int> {
        val hues = mutableListOf<Float>()
        return lists.flatMap { it }.filter { color ->
            val cam = Cam.fromInt(color)
            val isNew = cam.chroma >= MIN_CHROMA && hues.none { getDistance(it, cam.hue) < MIN_DISTANCE }
            if (isNew) hues += cam.hue
            isNew
        }.take(MAX_COLORS)
    }

    /** The colors with the number of pixels that have them. Android only shows the main ones to all apps. */
    @RequiresApi(27)
    private fun getAllColors(colors: WallpaperColors): Map<Int, Int> {
        if (!Utilities.ATLEAST_S) return emptyMap()
        return try {
            @Suppress("UNCHECKED_CAST")
            WallpaperColors::class.java.getMethod("getAllColors").invoke(colors) as? Map<Int, Int> ?: emptyMap()
        } catch (e: ReflectiveOperationException) {
            Log.d(TAG, "Only the main colors are known", e)
            emptyMap()
        }
    }

    /** The best ones are strong and cover much of the wallpaper. */
    private fun sort(colors: Map<Int, Int>): List<Int> {
        val total = colors.values.sum().toDouble()
        if (total <= 0) return emptyList()
        val cams = colors.keys.associateWith(Cam::fromInt)
        val shares = cams.mapValues { (_, cam) ->
            colors.entries.sumOf { (other, count) -> if (getDistance(cam.hue, cams.getValue(other).hue) < SAME_COLOR) count else 0 } / total
        }
        return colors.keys
            .filter { cams.getValue(it).chroma >= MIN_CHROMA && shares.getValue(it) > MIN_SHARE }
            .sortedByDescending { shares.getValue(it) + min(cams.getValue(it).chroma, 60f) / 100 }
    }

    private fun getDistance(first: Float, second: Float): Float {
        val difference = abs(first - second) % 360
        return min(difference, 360 - difference)
    }
}
