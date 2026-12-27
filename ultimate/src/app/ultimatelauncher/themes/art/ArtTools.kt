package app.ultimatelauncher.themes.art

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import java.util.stream.IntStream
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * What all pictures are painted with. Places go from 0 to 1, so that a picture looks the same in each size.
 *
 * @property colors from the back to the front.
 */
internal class ArtTools(val picture: Bitmap, val colors: List<Int>, val random: Random) {
    val canvas = Canvas(picture)
    val width = picture.width.toFloat()
    val height = picture.height.toFloat()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG or Paint.FILTER_BITMAP_FLAG)
    val path = Path()

    /** Whether it's a picture for the dark mode. */
    val isDark = ColorUtils.calculateLuminance(colors[0].mix(colors[1], 0.5f)) < 0.25

    fun between(from: Float, to: Float) = from + random.nextFloat() * (to - from)

    fun chance(share: Float) = random.nextFloat() < share

    fun fill(@ColorInt color: Int) {
        paint.color = color
        canvas.drawRect(0f, 0f, width, height, paint)
    }

    /** From the top to the place [end]. Below that it stays the same. */
    fun fillSky(top: Int, bottom: Int, end: Float = 1f) {
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, 0f, 0f, height * end, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.shader = null
    }

    /** A soft light without an edge. */
    fun cloud(x: Float, y: Float, radius: Float, color: Int, strength: Float) {
        val steps = FloatArray(6) { it / 5f }
        // Falls off like a hill, because a straight gradient has a visible middle
        val shades = steps.map { color.withAlpha(strength * exp(-4.5f * it * it) * (1 - it.pow(4))) }.toIntArray()
        paint.color = Color.BLACK
        paint.shader = RadialGradient(x, y, radius, shades, steps, Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y, radius, paint)
        paint.shader = null
    }

    /** The sun or the moon. */
    fun sun(x: Float, y: Float, radius: Float, color: Int) {
        cloud(x, y, radius * 5, color, 0.55f)
        paint.color = color
        canvas.drawCircle(x, y, radius, paint)
    }

    fun stars(count: Int, bottom: Float = 1f, strength: Float = 1f) {
        repeat(count) {
            val size = random.nextFloat().pow(5)
            val x = between(0f, width)
            val y = between(0f, height * bottom)
            paint.color = Color.WHITE.withAlpha(between(0.12f, 0.8f) * strength)
            canvas.drawCircle(x, y, width * (0.0008f + 0.0022f * size), paint)
            if (size > 0.75f) cloud(x, y, width * 0.02f, Color.WHITE, 0.45f * strength)
        }
    }

    /** Fills everything below the line [y], which gets a place from 0 to 1. */
    fun layer(y: (Float) -> Float, setUp: (top: Float) -> Unit) {
        val points = List(POINTS + 1) { it / POINTS.toFloat() }.map { it * width to y(it) }
        path.rewind()
        path.moveTo(-width * 0.2f, points.first().second)
        points.forEach { (x, height) -> path.lineTo(x, height) }
        path.lineTo(width * 1.2f, points.last().second)
        path.lineTo(width * 1.2f, height * 1.2f)
        path.lineTo(-width * 0.2f, height * 1.2f)
        path.close()
        paint.color = Color.BLACK
        setUp(points.minOf { it.second })
        canvas.drawPath(path, paint)
        paint.shader = null
        paint.clearShadowLayer()
    }

    /** Puts a new point between two others again and again, each time closer to the line between them. */
    fun makeRidge(rough: Float, size: Float): FloatArray {
        var line = floatArrayOf(between(0f, size), between(-size, size), between(0f, size))
        var step = size
        repeat(7) {
            line = FloatArray(line.size * 2 - 1) { i -> if (i % 2 == 0) line[i / 2] else (line[i / 2] + line[i / 2 + 1]) / 2 + between(-step, step) * 0.5f }
            step *= rough
        }
        return line
    }

    fun FloatArray.at(x: Float): Float {
        val place = x.coerceIn(0f, 1f) * (size - 1)
        val index = place.toInt().coerceAtMost(size - 2)
        return this[index] + (this[index + 1] - this[index]) * (place - index)
    }

    /**
     * Paints each pixel on its own. Both places go from 0, and 1 is the width of the picture. All cores of the processor
     * help with that, so [color] may only depend on the place.
     *
     * @param most the most pixels next to each other. A soft picture doesn't need many of them.
     */
    inline fun pixels(most: Int, crossinline color: (x: Float, y: Float) -> Int) {
        val columns = min(most, width.toInt()).coerceAtLeast(2)
        val rows = (columns * height / width).toInt().coerceAtLeast(2)
        val pixels = IntArray(columns * rows)
        IntStream.range(0, rows).parallel().forEach { row ->
            for (column in 0 until columns) pixels[row * columns + column] = color((column + 0.5f) / columns, (row + 0.5f) / columns)
        }
        val picture = Bitmap.createBitmap(pixels, columns, rows, Bitmap.Config.ARGB_8888)
        paint.color = Color.BLACK
        canvas.drawBitmap(picture, null, RectF(0f, 0f, width, height), paint)
    }

    /** So little that one doesn't see it, but a screen would show the steps of a long gradient without it. */
    fun addGrain() {
        val dots = Random(3)
        val pixels = IntArray(GRAIN * GRAIN) {
            val dot = dots.nextInt(-5, 6)
            if (dot >= 0) Color.argb(dot, 255, 255, 255) else Color.argb(-dot, 0, 0, 0)
        }
        paint.color = Color.BLACK
        paint.shader = BitmapShader(Bitmap.createBitmap(pixels, GRAIN, GRAIN, Bitmap.Config.ARGB_8888), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.shader = null
    }

    companion object {
        const val POINTS = 90
        private const val GRAIN = 128
    }
}

/** The color at a place from 0 to 1 of a gradient through all these [colors]. */
internal fun along(colors: List<Int>, place: Float): Int {
    val position = place.coerceIn(0f, 1f) * (colors.size - 1)
    val index = min(position.toInt(), colors.size - 2)
    return colors[index].mix(colors[index + 1], position - index)
}

internal fun Int.mix(other: Int, share: Float): Int {
    val part = (share.coerceIn(0f, 1f) * 256).toInt()
    val rest = 256 - part
    val alpha = ((this ushr 24) * rest + (other ushr 24) * part) shr 8
    val red = ((this shr 16 and 0xFF) * rest + (other shr 16 and 0xFF) * part) shr 8
    val green = ((this shr 8 and 0xFF) * rest + (other shr 8 and 0xFF) * part) shr 8
    val blue = ((this and 0xFF) * rest + (other and 0xFF) * part) shr 8
    return alpha shl 24 or (red shl 16) or (green shl 8) or blue
}

/** Darker with a negative [share], lighter with a positive one. */
internal fun Int.shade(share: Float) = if (share < 0) mix(Color.BLACK, -share) else mix(Color.WHITE, share)

internal fun Int.withAlpha(alpha: Float) = ColorUtils.setAlphaComponent(this, (alpha.coerceIn(0f, 1f) * 255).toInt())

/** Much faster than the exact one of Kotlin, which counts with millions of pixels. */
internal fun hypot(x: Float, y: Float) = sqrt(x * x + y * y)

internal fun smooth(from: Float, to: Float, value: Float): Float {
    val place = ((value - from) / (to - from)).coerceIn(0f, 1f)
    return place * place * (3 - 2 * place)
}

/** Hills and valleys without an end. Each place has a height from about -1 to 1. */
internal class Noise(random: Random) {
    private val order = IntArray(SIZE * 2)

    init {
        val numbers = (0 until SIZE).shuffled(random)
        for (i in order.indices) order[i] = numbers[i % SIZE]
    }

    fun at(x: Float, y: Float): Float {
        val left = floor(x)
        val top = floor(y)
        val u = x - left
        val v = y - top
        val column = left.toInt() and (SIZE - 1)
        val row = top.toInt() and (SIZE - 1)
        val shareX = u * u * u * (u * (u * 6 - 15) + 10)
        val shareY = v * v * v * (v * (v * 6 - 15) + 10)
        val upper = slope(column, row, u, v).let { it + (slope(column + 1, row, u - 1, v) - it) * shareX }
        val lower = slope(column, row + 1, u, v - 1).let { it + (slope(column + 1, row + 1, u - 1, v - 1) - it) * shareX }
        return (upper + (lower - upper) * shareY) * 1.4f
    }

    /** Several of them, each with smaller hills than the one before. */
    fun layers(x: Float, y: Float, count: Int): Float {
        var sum = 0f
        var size = 0.5f
        var scale = 1f
        repeat(count) {
            sum += at(x * scale + it * 17.3f, y * scale + it * 9.1f) * size
            size /= 2
            scale *= 2.03f
        }
        return sum
    }

    private fun slope(column: Int, row: Int, x: Float, y: Float): Float = when (order[order[column and (SIZE - 1)] + (row and (SIZE - 1))] and 7) {
        0 -> x + y
        1 -> x - y
        2 -> -x + y
        3 -> -x - y
        4 -> x * 1.41f
        5 -> -x * 1.41f
        6 -> y * 1.41f
        else -> -y * 1.41f
    }

    private companion object {
        const val SIZE = 256
    }
}
