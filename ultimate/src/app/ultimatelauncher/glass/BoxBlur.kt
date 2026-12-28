package app.ultimatelauncher.glass

import android.graphics.Bitmap
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Three times the average of the pixels around is close to a real blur.
 *
 * It mixes light and not the numbers of the colors, which are about the square root of it. Otherwise thin
 * bright lines on a dark wallpaper would nearly disappear.
 */
internal object BoxBlur {

    /** The color for each amount of light. */
    private val colorOf by lazy { ByteArray(255 * 255 + 1) { sqrt(it.toFloat()).roundToInt().toByte() } }

    fun apply(bitmap: Bitmap, radius: Int): Bitmap {
        if (radius <= 0) return bitmap
        val width = bitmap.width
        val height = bitmap.height
        val source = IntArray(width * height)
        val target = IntArray(width * height)
        bitmap.getPixels(source, 0, width, 0, 0, width, height)
        repeat(3) {
            for (y in 0 until height) average(source, target, y * width, 1, width, radius)
            for (x in 0 until width) average(target, source, x, width, height, radius)
        }
        bitmap.setPixels(source, 0, width, 0, 0, width, height)
        return bitmap
    }

    /** One line of [count] pixels. The sum moves along with it, so the time doesn't depend on the [radius]. */
    private fun average(source: IntArray, target: IntArray, start: Int, step: Int, count: Int, radius: Int) {
        val colorOf = colorOf
        val size = 2 * radius + 1
        val last = count - 1
        var red = 0
        var green = 0
        var blue = 0
        for (offset in -radius..radius) {
            val color = source[start + offset.coerceIn(0, last) * step]
            red += light(color shr 16)
            green += light(color shr 8)
            blue += light(color)
        }
        for (i in 0 until count) {
            target[start + i * step] = -0x1000000 or
                (colorOf[red / size].toInt() and 0xFF shl 16) or
                (colorOf[green / size].toInt() and 0xFF shl 8) or
                (colorOf[blue / size].toInt() and 0xFF)
            val old = source[start + (i - radius).coerceAtLeast(0) * step]
            val new = source[start + (i + radius + 1).coerceAtMost(last) * step]
            red += light(new shr 16) - light(old shr 16)
            green += light(new shr 8) - light(old shr 8)
            blue += light(new) - light(old)
        }
    }

    private fun light(color: Int): Int {
        val value = color and 0xFF
        return value * value
    }
}
