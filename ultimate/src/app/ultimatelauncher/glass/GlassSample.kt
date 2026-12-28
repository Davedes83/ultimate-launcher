package app.ultimatelauncher.glass

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import kotlin.math.roundToInt

/** A picture with colors and edges that shows what glass does. It's for the settings. */
object GlassSample {

    /** Its main colors, for glass that can't show the picture. */
    val COLORS = intArrayOf(0xFF2B3A9E.toInt(), 0xFFD65A8A.toInt())

    fun create(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), COLORS.first(), COLORS.last(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        val side = minOf(width, height).toFloat()
        paint.color = 0xFFFFB347.toInt()
        canvas.drawCircle(width * 0.72f, height * 0.3f, side * 0.24f, paint)
        paint.color = 0xFF3CC8C8.toInt()
        canvas.drawCircle(width * 0.24f, height * 0.74f, side * 0.3f, paint)
        paint.color = 0xFFF4F1E8.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = side * 0.05f
        canvas.drawLine(0f, height * 0.42f, width.toFloat(), height * 0.62f, paint)
        canvas.drawLine(width * 0.56f, height.toFloat(), width * 0.86f, height * 0.5f, paint)
        return bitmap
    }

    /**
     * The [picture] as this [kind] of glass shows it on the home screen, where [width] pixels of it would fill
     * the width. Returns null if this glass doesn't show a picture.
     */
    fun blur(picture: Bitmap, kind: GlassKind, width: Int): Bitmap? {
        val blur = GlassWallpaper.Blur.of(kind) ?: return null
        val radius = (blur.radius * width.toFloat() / blur.width).roundToInt()
        return BoxBlur.apply(picture.copy(Bitmap.Config.ARGB_8888, true), radius)
    }
}
