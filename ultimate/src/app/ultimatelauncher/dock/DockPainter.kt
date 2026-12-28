package app.ultimatelauncher.dock

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import kotlin.math.max
import kotlin.random.Random

/**
 * Draws one look of the dock into any area.
 *
 * @param density how many pixels a dp has.
 * @param colors see [DockStyle.getColors].
 */
class DockPainter(private val style: DockStyle, private val density: Float, private val colors: IntArray) {
    /** The picture that the user chose. */
    var picture: Bitmap? = null
        set(value) {
            field = value
            shaderArea.setEmpty()
        }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = density
    }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shaderArea = RectF()
    private val path = Path()

    fun draw(canvas: Canvas, area: RectF, radius: Float, alpha: Float, hasShadow: Boolean) {
        if (area.isEmpty) return
        if (shaderArea != area) {
            shaderArea.set(area)
            createShaders(area)
        }
        val layer = if (alpha < 1f) canvas.saveLayerAlpha(null, (alpha * 255).toInt()) else canvas.save()
        if (style == DockStyle.SHELF) drawShelf(canvas, area, hasShadow) else drawCard(canvas, area, radius, hasShadow)
        canvas.restoreToCount(layer)
    }

    private fun drawCard(canvas: Canvas, area: RectF, wantedRadius: Float, hasShadow: Boolean) {
        val radius = wantedRadius.coerceAtMost(area.height() / 2)
        path.rewind()
        path.addRoundRect(area, radius, radius, Path.Direction.CW)
        if (hasShadow) drawShadow(canvas, path)
        canvas.drawPath(path, fill)
        canvas.save()
        canvas.clipPath(path)
        when (style) {
            DockStyle.NIGHT -> drawStars(canvas, area)
            DockStyle.METAL -> drawBrushedLines(canvas, area)
            else -> Unit
        }
        if (style != DockStyle.PICTURE) canvas.drawRect(area, shine)
        canvas.restore()
        val inset = edge.strokeWidth / 2
        canvas.drawRoundRect(area.left + inset, area.top + inset, area.right - inset, area.bottom - inset, radius - inset, radius - inset, edge)
    }

    /** Only around the shape, because some looks are see-through. */
    private fun drawShadow(canvas: Canvas, shape: Path) {
        shadow.color = Color.BLACK
        shadow.setShadowLayer(10 * density, 0f, 4 * density, 0x66000000)
        canvas.save()
        canvas.clipOutPath(shape)
        canvas.drawPath(shape, shadow)
        canvas.restore()
    }

    private fun drawStars(canvas: Canvas, area: RectF) {
        // Always the same sky
        val random = Random(7)
        repeat(STARS) {
            shine.shader = null
            shine.color = ColorUtils.setAlphaComponent(Color.WHITE, random.nextInt(60, 200))
            val x = area.left + random.nextFloat() * area.width()
            val y = area.top + random.nextFloat() * area.height()
            canvas.drawCircle(x, y, density * (0.4f + random.nextFloat() * 0.7f), shine)
        }
        shine.color = Color.BLACK
        shine.shader = shineShader
    }

    private fun drawBrushedLines(canvas: Canvas, area: RectF) {
        val random = Random(3)
        shine.shader = null
        var y = area.top
        while (y < area.bottom) {
            shine.color = if (random.nextBoolean()) Color.WHITE else Color.BLACK
            shine.alpha = random.nextInt(4, 26)
            canvas.drawRect(area.left, y, area.right, y + density * 0.6f, shine)
            y += density * 0.6f
        }
        shine.color = Color.BLACK
        shine.shader = shineShader
    }

    /** A plate that gets wider to the front, with a thick front edge. */
    private fun drawShelf(canvas: Canvas, area: RectF, hasShadow: Boolean) {
        val front = 5 * density
        val slope = area.height() * 0.55f
        path.rewind()
        path.moveTo(area.left + slope, area.top)
        path.lineTo(area.right - slope, area.top)
        path.lineTo(area.right, area.bottom - front)
        path.lineTo(area.right, area.bottom)
        path.lineTo(area.left, area.bottom)
        path.lineTo(area.left, area.bottom - front)
        path.close()
        if (hasShadow) drawShadow(canvas, path)
        canvas.drawPath(path, fill)
        shine.shader = null
        shine.color = 0x99FFFFFF.toInt()
        canvas.drawRect(area.left, area.bottom - front, area.right, area.bottom, shine)
        shine.color = 0xE6FFFFFF.toInt()
        canvas.drawRect(area.left, area.bottom - front, area.right, area.bottom - front + density * 0.8f, shine)
        shine.color = Color.BLACK
        shine.shader = shineShader
    }

    private var shineShader: Shader? = null

    /** A strong shine would look like milk on dark colors. */
    private val isDark = colors.isNotEmpty() && ColorUtils.calculateLuminance(colors[colors.size / 2]) < 0.15

    private fun createShaders(area: RectF) {
        shineShader = LinearGradient(
            0f,
            area.top,
            0f,
            area.bottom,
            intArrayOf(if (isDark) 0x24FFFFFF else 0x59FFFFFF, 0x0DFFFFFF, 0x00FFFFFF, 0x14000000),
            floatArrayOf(0f, 0.45f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        shine.shader = shineShader
        edge.shader = LinearGradient(0f, area.top, 0f, area.bottom, 0x8CFFFFFF.toInt(), 0x1FFFFFFF, Shader.TileMode.CLAMP)
        fill.colorFilter = null
        fill.color = Color.BLACK
        fill.shader = when (style) {
            DockStyle.PICTURE -> picture?.let { createPictureShader(it, area) }
            DockStyle.SHELF -> LinearGradient(0f, area.top, 0f, area.bottom, 0x33FFFFFF, 0x8CFFFFFF.toInt(), Shader.TileMode.CLAMP)
            DockStyle.METAL -> LinearGradient(0f, area.top, 0f, area.bottom, colors, null, Shader.TileMode.CLAMP)
            else -> LinearGradient(area.left, area.top, area.right, area.bottom, colors, null, Shader.TileMode.CLAMP)
        }
    }

    private fun createPictureShader(picture: Bitmap, area: RectF) = BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(
            Matrix().apply {
                val scale = max(area.width() / picture.width, area.height() / picture.height)
                setScale(scale, scale)
                postTranslate(area.centerX() - picture.width * scale / 2, area.centerY() - picture.height * scale / 2)
            },
        )
    }

    private companion object {
        const val STARS = 46
    }
}
