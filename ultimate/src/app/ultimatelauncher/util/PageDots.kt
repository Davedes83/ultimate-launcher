package app.ultimatelauncher.util

import android.graphics.Canvas
import android.graphics.Paint
import androidx.annotation.ColorInt
import kotlin.math.abs
import kotlin.math.roundToInt

/** A row with a dot for each page. The one of the current page is wider. */
class PageDots(private val density: Float, @param:ColorInt private val color: Int) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = color }
    private val opacity = paint.alpha

    /** How wide the row is for this [count] if it has enough room. */
    fun getWidth(count: Int) = ((count - 1) * GAP_DP + WIDE_DP) * density

    /**
     * @param x the middle of the row, which has at most this [width].
     * @param progress the current page. It's between two pages while they move.
     */
    fun draw(canvas: Canvas, x: Float, y: Float, width: Float, count: Int, progress: Float, isRtl: Boolean) {
        val wanted = getWidth(count)
        val scale = (width / wanted).coerceAtMost(1f)
        val radius = SIZE_DP / 2 * density * scale
        var left = x - wanted * scale / 2
        repeat(count) {
            val page = if (isRtl) count - 1 - it else it
            val closeness = (1 - abs(progress - page)).coerceIn(0f, 1f)
            val length = (SIZE_DP + (WIDE_DP - SIZE_DP) * closeness) * density * scale
            paint.alpha = (opacity * (FAINT + (1 - FAINT) * closeness)).roundToInt()
            canvas.drawRoundRect(left, y - radius, left + length, y + radius, radius, radius, paint)
            left += length + (GAP_DP - SIZE_DP) * density * scale
        }
    }

    private companion object {
        const val SIZE_DP = 6f
        const val WIDE_DP = 16f
        const val GAP_DP = 13f
        const val FAINT = 0.35f
    }
}
