package app.ultimatelauncher.glass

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
import androidx.core.graphics.get
import com.android.launcher3.Utilities
import kotlin.random.Random

/**
 * Draws a piece of glass.
 *
 * @param density how many pixels a dp has.
 */
class GlassPainter(private val density: Float) {

    /** What is behind the glass, already as blurred as this kind of glass needs it. */
    var picture: Bitmap? = null
        set(value) {
            if (field === value) return
            field = value
            pictureShader = value?.let { BitmapShader(it, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        }

    /** Where the [picture] is. */
    val pictureMatrix = Matrix()

    /** The main colors of the wallpaper, for glass without a [picture]. */
    var colors: IntArray = intArrayOf(Color.WHITE, Color.LTGRAY)
        set(value) {
            if (field === value) return
            field = value
            shaderArea.setEmpty()
        }

    private var pictureShader: BitmapShader? = null
    private val liquid by lazy { if (Utilities.ATLEAST_T) LiquidShader(density) else null }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val veil = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val roundRect = Path()

    private val toPicture = Matrix()
    private val samples = FloatArray(2 * SAMPLES * SAMPLES)

    // They're made for one place and look, and are used again as long as those stay the same
    private val shaderArea = RectF()
    private var shaderLook: GlassLook? = null
    private var shineShader: Shader? = null
    private var mixShader: Shader? = null
    private var gradientShader: Shader? = null

    /** Draws a rectangle with round corners. */
    fun draw(canvas: Canvas, look: GlassLook, area: RectF, radius: Float, hasShadow: Boolean = false) {
        if (area.isEmpty) return
        val fitting = radius.coerceAtMost(minOf(area.width(), area.height()) / 2)
        roundRect.rewind()
        roundRect.addRoundRect(area, fitting, fitting, Path.Direction.CW)
        draw(canvas, look, roundRect, area, fitting, hasShadow)
    }

    /**
     * Draws any [shape].
     *
     * @param radius of the corners of a rectangle that is close to the shape.
     */
    fun draw(canvas: Canvas, look: GlassLook, shape: Path, area: RectF, radius: Float, hasShadow: Boolean = false) {
        if (area.isEmpty) return
        if (shaderArea != area || shaderLook != look) createShaders(look, area)
        if (hasShadow) drawShadow(canvas, shape)
        if (look.kind == GlassKind.COLOR) return drawVeil(canvas, shape, ColorUtils.setAlphaComponent(look.color, (255 * look.getStrength(0f)).toInt()))
        val gradient = gradientShader
        val behind = pictureShader?.takeIf { look.kind.needsWallpaper }
        if (gradient != null) {
            drawShader(canvas, shape, gradient)
            shineShader?.let { drawShader(canvas, shape, it) }
        } else if (behind == null) {
            drawWithoutPicture(canvas, look, shape)
        } else {
            behind.setLocalMatrix(pictureMatrix)
            drawPicture(canvas, look, shape, area, radius, behind)
        }
        if (look.kind == GlassKind.FROSTED) drawGrain(canvas, shape, if (look.isDark) 0.7f else 1f)
        drawRim(canvas, look, shape)
    }

    private fun drawPicture(canvas: Canvas, look: GlassLook, shape: Path, area: RectF, radius: Float, behind: BitmapShader) {
        // Dragged things are drawn into a picture first, where Android doesn't allow this kind of shader
        val liquid = if (look.kind == GlassKind.LIQUID && canvas.isHardwareAccelerated) liquid else null
        if (Utilities.ATLEAST_T && liquid != null) {
            liquid.update(behind, area, radius, look, look.getTint(getBrightness(area)) * 0.8f)
            fill.shader = liquid.shader
            canvas.drawPath(shape, fill)
            return
        }
        fill.shader = behind
        canvas.drawPath(shape, fill)
        drawVeil(canvas, shape, ColorUtils.setAlphaComponent(look.color, (look.getStrength(getBrightness(area)) * 255).toInt()))
        if (look.kind != GlassKind.FROSTED) shineShader?.let { drawShader(canvas, shape, it) }
    }

    /** Of the part of the picture that is behind the [area]. A few points are enough, because it's blurred. */
    private fun getBrightness(area: RectF): Float {
        val picture = picture
        if (picture == null || !pictureMatrix.invert(toPicture)) return 0.5f
        repeat(SAMPLES * SAMPLES) {
            samples[2 * it] = area.left + area.width() * (it % SAMPLES + 0.5f) / SAMPLES
            samples[2 * it + 1] = area.top + area.height() * (it / SAMPLES + 0.5f) / SAMPLES
        }
        toPicture.mapPoints(samples)
        var sum = 0f
        repeat(SAMPLES * SAMPLES) {
            val x = samples[2 * it].toInt().coerceIn(0, picture.width - 1)
            val y = samples[2 * it + 1].toInt().coerceIn(0, picture.height - 1)
            sum += GlassLook.getBrightness(picture[x, y])
        }
        return sum / (SAMPLES * SAMPLES)
    }

    /** The real wallpaper is visible through it, just not blurred. */
    private fun drawWithoutPicture(canvas: Canvas, look: GlassLook, shape: Path) {
        val mix = mixShader
        if (mix == null) {
            drawVeil(canvas, shape, ColorUtils.setAlphaComponent(look.color, (255 * look.clearStrength).toInt()))
        } else {
            drawShader(canvas, shape, mix)
        }
        if (look.kind == GlassKind.GLASS || look.kind == GlassKind.LIQUID) shineShader?.let { drawShader(canvas, shape, it) }
    }

    private fun drawShader(canvas: Canvas, shape: Path, shader: Shader) {
        veil.color = Color.BLACK
        veil.shader = shader
        canvas.drawPath(shape, veil)
    }

    private fun drawVeil(canvas: Canvas, shape: Path, color: Int) {
        veil.shader = null
        veil.color = color
        canvas.drawPath(shape, veil)
    }

    private fun drawGrain(canvas: Canvas, shape: Path, strength: Float) {
        veil.color = Color.argb((255 * strength).toInt(), 0, 0, 0)
        veil.shader = GRAIN
        canvas.drawPath(shape, veil)
    }

    private fun drawRim(canvas: Canvas, look: GlassLook, shape: Path) {
        // Half of the line is outside of the shape
        rim.strokeWidth = 2 * density * if (look.kind == GlassKind.LIQUID) 1.1f else 0.9f
        val saved = canvas.save()
        canvas.clipPath(shape)
        canvas.drawPath(shape, rim)
        canvas.restoreToCount(saved)
    }

    private fun createShaders(look: GlassLook, area: RectF) {
        shaderArea.set(area)
        shaderLook = look
        val isLiquid = look.kind == GlassKind.LIQUID

        // The sky in the upper half
        val shine = if (look.isDark) 0.5f else 1f
        shineShader = LinearGradient(
            0f,
            area.top,
            0f,
            area.bottom,
            intArrayOf(white(0.28f * shine), white(0.05f * shine), white(0f), 0x12000000),
            floatArrayOf(0f, 0.45f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )

        // Light comes in at the top left. In a drop some of it is reflected at the other side
        val light = when (look.kind) {
            GlassKind.LIQUID -> if (look.isDark) 0.62f else 0.95f
            GlassKind.FROSTED -> if (look.isDark) 0.2f else 0.4f
            else -> if (look.isDark) 0.35f else 0.6f
        }
        rim.shader = LinearGradient(
            area.left,
            area.top,
            // Rather from top to bottom, so that a long piece has light along its whole upper edge
            area.left + area.width() * 0.35f,
            area.bottom,
            intArrayOf(white(light), white(light * 0.22f), white(light * 0.18f), white(light * if (isLiquid) 0.75f else 0.3f)),
            floatArrayOf(0f, 0.38f, 0.62f, 1f),
            Shader.TileMode.CLAMP,
        )

        gradientShader = if (look.gradient.size < 2) {
            null
        } else {
            val colors = look.gradient.map { ColorUtils.setAlphaComponent(it, (255 * look.getStrength(0f)).toInt()) }
            LinearGradient(area.left, area.top, area.right, area.bottom, colors.toIntArray(), null, Shader.TileMode.CLAMP)
        }

        val color = 1 - look.transparency
        val (ownColor, opacity) = when (look.kind) {
            GlassKind.FROSTED -> 0.6f to 0.55f + 0.4f * color
            GlassKind.GLASS -> 0.5f to 0.3f + 0.6f * color
            else -> 0f to 0f
        }
        mixShader = if (opacity == 0f) {
            null
        } else {
            val mixed = colors.map { ColorUtils.setAlphaComponent(ColorUtils.blendARGB(it, look.color, ownColor), (255 * opacity).toInt()) }
            LinearGradient(area.left, area.top, area.right, area.bottom, mixed.first(), mixed.last(), Shader.TileMode.CLAMP)
        }
    }

    /** Only around the shape, because the glass is see-through. */
    private fun drawShadow(canvas: Canvas, shape: Path) {
        shadow.color = Color.BLACK
        shadow.setShadowLayer(10 * density, 0f, 4 * density, 0x4D000000)
        canvas.save()
        canvas.clipOutPath(shape)
        canvas.drawPath(shape, shadow)
        canvas.restore()
    }

    private companion object {
        fun white(alpha: Float) = Color.argb((alpha * 255).toInt(), 255, 255, 255)

        const val GRAIN_SIZE = 96

        /** In each direction. */
        const val SAMPLES = 4

        /** Tiny light and dark dots. */
        val GRAIN: Shader by lazy {
            val random = Random(5)
            val pixels = IntArray(GRAIN_SIZE * GRAIN_SIZE) {
                val dot = random.nextInt(-15, 16)
                if (dot >= 0) Color.argb(dot, 255, 255, 255) else Color.argb(-dot, 0, 0, 0)
            }
            val bitmap = Bitmap.createBitmap(pixels, GRAIN_SIZE, GRAIN_SIZE, Bitmap.Config.ARGB_8888)
            BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
    }
}
