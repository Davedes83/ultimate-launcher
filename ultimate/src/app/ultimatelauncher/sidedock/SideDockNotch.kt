package app.ultimatelauncher.sidedock

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.annotation.ColorInt
import androidx.core.math.MathUtils.clamp
import kotlin.math.min

/**
 * The shape that grows out of the edge, as if the screen was pulled back there. The screen has round corners
 * where the shape begins, like next to the camera of a laptop.
 *
 * @param background black or white, like the theme.
 */
internal class SideDockNotch(private val density: Float, private val isLeft: Boolean, @ColorInt background: Int) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = background
        setShadowLayer(16 * density, 0f, 0f, 0x66000000)
    }

    /** The edge of the screen catches some light. Otherwise nobody would see the shape on something with the same color. */
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (background == Color.BLACK) 0x2EFFFFFF else 0x24000000
        style = Paint.Style.STROKE
        strokeWidth = density
    }

    /** It isn't closed at the edge of the screen. */
    val outline = Path()

    /** The shape without the round corners at the edge. */
    val body = RectF()

    private val mirror = Matrix()

    /** How long the [strip] is that it grows out of, and where the middle of it is. */
    class Strip(val center: Float, val length: Float)

    /**
     * @param dock where the dock is once it's completely out. It begins at the edge.
     * @param progress from 0 to 1, or more while it swings.
     */
    fun update(dock: RectF, strip: Strip, progress: Float, screenWidth: Int) {
        val depth = dock.width() * progress.coerceAtLeast(0f)
        // It gets long before it gets wide
        val rest = 1 - progress.coerceIn(0f, 1f)
        val growth = 1 - rest * rest + (progress - 1).coerceAtLeast(0f) * 0.4f
        val center = strip.center + (dock.centerY() - strip.center) * growth
        val half = (strip.length + (dock.height() - strip.length) * growth) / 2
        val top = center - half
        val bottom = center + half

        val flareX = min(FLARE_DP * density, depth / 2)
        val flareY = min(FLARE_DP * density, depth)
        val cornerX = min(CORNER_DP * density, depth - flareX)
        val cornerY = min(CORNER_DP * density, half)
        outline.run {
            rewind()
            moveTo(0f, top - flareY)
            cubicTo(0f, top - flareY * (1 - ROUND), flareX * (1 - ROUND), top, flareX, top)
            lineTo(depth - cornerX, top)
            cubicTo(depth - cornerX * (1 - ROUND), top, depth, top + cornerY * (1 - ROUND), depth, top + cornerY)
            lineTo(depth, bottom - cornerY)
            cubicTo(depth, bottom - cornerY * (1 - ROUND), depth - cornerX * (1 - ROUND), bottom, depth - cornerX, bottom)
            lineTo(flareX, bottom)
            cubicTo(flareX * (1 - ROUND), bottom, 0f, bottom + flareY * (1 - ROUND), 0f, bottom + flareY)
        }
        body.set(0f, top, depth, bottom)
        if (isLeft) return
        mirror.setScale(-1f, 1f)
        mirror.postTranslate(screenWidth.toFloat(), 0f)
        outline.transform(mirror)
        mirror.mapRect(body)
    }

    /** How much of the icons can be seen: they appear when there's enough space for them. */
    fun findContentAlpha(progress: Float) = clamp((progress - 0.3f) / 0.5f, 0f, 1f)

    fun draw(canvas: Canvas) {
        canvas.drawPath(outline, fill)
        canvas.drawPath(outline, rim)
    }

    companion object {
        /** The round corners of the screen next to the shape. */
        const val FLARE_DP = 22
        const val CORNER_DP = 30

        /** Makes a curve as round as a circle. */
        private const val ROUND = 0.5523f
    }
}
