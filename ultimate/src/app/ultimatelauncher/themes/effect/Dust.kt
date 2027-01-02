package app.ultimatelauncher.themes.effect

import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Cuts a picture into small squares and blows them away. Each square is two triangles.
 *
 * @param accent some of the dust gets this color.
 */
internal class Dust(private val width: Int, private val height: Int, private val density: Float, @param:ColorInt private val accent: Int) {
    private val cell = CELL_DP * density
    private val columns = ceil(width / cell).toInt()
    private val rows = ceil(height / cell).toInt()
    private val random = Random(1)
    private val seeds = FloatArray(columns * rows) { random.nextFloat() }

    /** Where each corner is now, and where it is in the picture. */
    val places = FloatArray(columns * rows * VALUES)
    val origins = FloatArray(columns * rows * VALUES)
    val colors = IntArray(columns * rows * CORNERS)

    /** How many corners there are. */
    var count = 0
        private set

    /** Above this, nothing has moved yet. */
    var wholeUntil = height.toFloat()
        private set

    /** @param progress from 0 to 1, when everything is gone. */
    fun move(progress: Float) {
        // The line below which squares start to fly goes up over the whole screen
        val firstRow = rowsThatWait(progress)
        wholeUntil = (firstRow * cell).coerceAtMost(height.toFloat())
        var next = 0
        for (row in firstRow until rows) {
            for (column in 0 until columns) {
                val seed = seeds[row * columns + column]
                val age = (progress - findStart(row, seed)) / LIFE
                if (age >= 1f) continue
                next = add(next, column, row, seed, age.coerceAtLeast(0f))
            }
        }
        count = next
    }

    private fun findStart(row: Int, seed: Float) = (1 - LIFE - SPREAD) * (1 - (row + 1f) / rows) + SPREAD * seed

    private fun rowsThatWait(progress: Float): Int {
        // Even the earliest square of the rows above hasn't started
        val part = 1 - progress / (1 - LIFE - SPREAD)
        return (part * rows - 1).toInt().coerceIn(0, rows)
    }

    private fun add(next: Int, column: Int, row: Int, seed: Float, age: Float): Int {
        val left = column * cell
        val top = row * cell
        val speed = 0.5f + seed
        val x = left + cell / 2 + sin(seed * 40 + age * 2 * PI.toFloat()) * WAVE_DP * density * age * speed
        val y = top + cell / 2 - age.pow(1.6f) * RISE_DP * density * speed
        // A little more than half, so there are no lines between them as long as they're in their place
        val half = cell / 2 * if (age == 0f) 1f else (1 - age) * 0.9f
        // Two triangles
        var i = next * 2
        for (corner in 0 until CORNERS) {
            val isRight = corner == 1 || corner == 2 || corner == 4
            val isLower = corner == 2 || corner == 4 || corner == 5
            places[i] = if (isRight) x + half else x - half
            places[i + 1] = if (isLower) y + half else y - half
            origins[i] = if (isRight) left + cell else left
            origins[i + 1] = if (isLower) top + cell else top
            i += 2
        }
        val color = if (seed > 1 - COLORED) ColorUtils.blendARGB(Color.WHITE, accent, (age * 3).coerceAtMost(1f)) else Color.WHITE
        colors.fill(color, next, next + CORNERS)
        return next + CORNERS
    }

    private companion object {
        const val CELL_DP = 6
        const val CORNERS = 6
        const val VALUES = CORNERS * 2

        /** How long each square flies, and how different the neighbors are, as parts of the whole time. */
        const val LIFE = 0.34f
        const val SPREAD = 0.12f
        const val WAVE_DP = 46
        const val RISE_DP = 170

        /** How many squares get the color of the theme. */
        const val COLORED = 0.35f
    }
}
