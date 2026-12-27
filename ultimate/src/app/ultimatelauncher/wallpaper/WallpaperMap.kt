package app.ultimatelauncher.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RectF
import android.util.Base64
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.scale
import app.ultimatelauncher.colors.Readable
import app.ultimatelauncher.glass.GlassLook
import app.ultimatelauncher.glass.GlassWallpaper
import com.android.launcher3.Utilities
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/** The colors of the wallpaper, part by part. It's so small that it can always stay in the memory. */
class WallpaperMap private constructor(private val width: Int, private val height: Int, private val pixels: IntArray) {
    private val answers = ConcurrentHashMap<Pair<Int, List<GlassLook>>, Boolean>()

    /** The average color of what is behind the [area] on a [screen]. */
    @ColorInt
    fun getColor(area: RectF, screen: Screen): Int {
        val part = RectF(area)
        Matrix().also { screen.place(width, height).invert(it) }.mapRect(part)
        val left = floor(part.left).toInt().coerceIn(0, width - 1)
        val top = floor(part.top).toInt().coerceIn(0, height - 1)
        val right = ceil(part.right).toInt().coerceIn(left + 1, width)
        val bottom = ceil(part.bottom).toInt().coerceIn(top + 1, height)
        var red = 0
        var green = 0
        var blue = 0
        for (y in top until bottom) {
            for (x in left until right) {
                val color = pixels[y * width + x]
                red += Color.red(color)
                green += Color.green(color)
                blue += Color.blue(color)
            }
        }
        val count = (right - left) * (bottom - top)
        return Color.rgb(red / count, green / count, blue / count)
    }

    /**
     * Whether texts anywhere on this wallpaper have to be dark. It's one answer for all of it, so everything on the home
     * screen looks the same.
     *
     * @param dim what lies on the wallpaper, or a clear color.
     * @param glass what the dock and the widgets are made of. The texts on them have to look like that, too.
     */
    fun needsDarkText(@ColorInt dim: Int, glass: List<GlassLook>): Boolean = answers.getOrPut(dim to glass) {
        val rows = 0 until height step 2
        val columns = 0 until width step 2
        val colors = rows.flatMap { y -> columns.map { x -> ColorUtils.compositeColors(dim, pixels[y * width + x] or Color.BLACK) } }
        Readable.needsDarkText(colors, glass)
    }

    /** For a file with settings. */
    fun toText(): String {
        val bytes = ByteArrayOutputStream()
        Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, bytes)
        return Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
    }

    override fun equals(other: Any?) = other is WallpaperMap && width == other.width && pixels.contentEquals(other.pixels)

    override fun hashCode() = pixels.contentHashCode()

    /**
     * Where the wallpaper is on the screen.
     *
     * @property offset which part of a wide wallpaper is visible, from 0 for the left to 1 for the right.
     */
    data class Screen(val width: Float, val height: Float, val offset: Float, val isRtl: Boolean) {

        /** Moves a picture of the wallpaper that has this size to where Android shows it. */
        fun place(pictureWidth: Int, pictureHeight: Int): Matrix {
            val scale = max(width / pictureWidth, height / pictureHeight)
            val zoom = GlassWallpaper.zoom
            return Matrix().apply {
                setScale(scale, scale)
                postTranslate(-findHidden(pictureWidth * scale), (height - pictureHeight * scale) / 2)
                postScale(zoom, zoom, width / 2, height / 2)
            }
        }

        /** How much of a wide wallpaper is on the left of the screen. It moves together with the pages. */
        private fun findHidden(whole: Float): Float {
            // Newer versions of Android cut off what is wider than two screens
            val used = if (Utilities.ATLEAST_V) whole.coerceAtMost(2 * width) else whole
            val cutOff = if (isRtl) whole - used else 0f
            return cutOff + (used - width) * offset
        }
    }

    companion object {
        /** An app with its name is about six of them wide. */
        private const val COLUMNS = 32

        /** @param visibleWidth of the part of the [picture] that fits on the upright screen. */
        fun of(picture: Bitmap, visibleWidth: Int): WallpaperMap {
            val scale = COLUMNS / visibleWidth.toFloat()
            return read(picture.scale((picture.width * scale).roundToInt().coerceAtLeast(1), (picture.height * scale).roundToInt().coerceAtLeast(1)))
        }

        fun parse(text: String): WallpaperMap? = runCatching {
            val bytes = Base64.decode(text, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let(::read)
        }.getOrNull()

        private fun read(picture: Bitmap): WallpaperMap {
            val pixels = IntArray(picture.width * picture.height)
            picture.getPixels(pixels, 0, picture.width, 0, 0, picture.width, picture.height)
            return WallpaperMap(picture.width, picture.height, pixels)
        }
    }
}
