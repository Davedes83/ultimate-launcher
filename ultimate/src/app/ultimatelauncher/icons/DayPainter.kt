package app.ultimatelauncher.icons

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import kotlin.math.abs

/** Replaces the number on the icon of a calendar. */
internal object DayPainter {
    /** Both layers of an icon are larger than what can be seen of them. */
    private const val SIZE = 432
    private const val VISIBLE = SIZE * 2 / 3
    private const val EDGE = (SIZE - VISIBLE) / 2

    /** Next to the number, where there is only the paper. */
    private val LEFT = at(0.195f)
    private val RIGHT = at(0.805f)

    /** Where the number can be. The part above it often has another color. */
    private val COLUMNS = at(0.215f)..at(0.785f)
    private val ROWS = at(0.4f)..at(0.92f)

    /** How much a color has to differ from the paper, of at most 765. */
    private const val MIN_CONTRAST = 200

    /** Around the number, for its soft edges. */
    private const val MARGIN = 4

    private class Number(val bounds: Rect, val color: Int)

    /** Null if there is no number with two digits on [icon]. */
    fun paint(icon: AdaptiveIconDrawable, day: Int): Drawable? {
        val picture = createBitmap(SIZE, SIZE)
        val canvas = Canvas(picture)
        listOf(icon.background, icon.foreground).forEach {
            it?.setBounds(0, 0, SIZE, SIZE)
            it?.draw(canvas)
        }
        val number = findNumber(picture) ?: return null
        removeNumber(picture, number.bounds)
        canvas.drawDay(day, number.bounds, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = number.color })
        return ShapedIcon(picture.asDrawable(), ColorDrawable(Color.TRANSPARENT), paintThemed(day))
    }

    private fun at(part: Float) = EDGE + (VISIBLE * part).toInt()

    private fun Bitmap.asDrawable() = BitmapDrawable(Resources.getSystem(), this)

    /** The color that the paper has at a place, which can be a gradient. */
    private fun Bitmap.getPaper(x: Int, y: Int) = ColorUtils.blendARGB(getPixel(LEFT, y), getPixel(RIGHT, y), ((x - LEFT) / (RIGHT - LEFT).toFloat()).coerceIn(0f, 1f))

    private fun getContrast(a: Int, b: Int) = abs(Color.red(a) - Color.red(b)) + abs(Color.green(a) - Color.green(b)) + abs(Color.blue(a) - Color.blue(b))

    private fun findNumber(picture: Bitmap): Number? {
        val ink = HashMap<Int, MutableList<Int>>()
        var strongest = MIN_CONTRAST
        var color = 0
        for (y in ROWS) {
            for (x in COLUMNS) {
                val pixel = picture.getPixel(x, y)
                val contrast = getContrast(pixel, picture.getPaper(x, y))
                if (contrast < MIN_CONTRAST) continue
                ink.getOrPut(x) { mutableListOf() } += y
                if (contrast > strongest) {
                    strongest = contrast
                    color = pixel
                }
            }
        }
        if (color == 0) return null
        val digits = mutableListOf<Rect>()
        for (x in COLUMNS) {
            val rows = ink[x] ?: continue
            val last = digits.lastOrNull()
            if (last != null && last.right == x) {
                last.union(x + 1, rows.first())
                last.union(x + 1, rows.last() + 1)
            } else {
                digits += Rect(x, rows.first(), x + 1, rows.last() + 1)
            }
        }
        if (digits.size != 2) return null
        val bounds = Rect(digits[0]).apply { union(digits[1]) }
        val isNumber = digits.all { it.height() > bounds.height() * 0.85f } &&
            bounds.height() in VISIBLE / 5..VISIBLE * 11 / 20 &&
            abs(bounds.centerX() - SIZE / 2) < VISIBLE / 12 &&
            bounds.left > COLUMNS.first && bounds.right <= COLUMNS.last && bounds.top > ROWS.first && bounds.bottom <= ROWS.last
        return if (isNumber) Number(bounds, color) else null
    }

    private fun removeNumber(picture: Bitmap, bounds: Rect) {
        for (y in bounds.top - MARGIN until bounds.bottom + MARGIN) {
            for (x in bounds.left - MARGIN until bounds.right + MARGIN) {
                picture.setPixel(x, y, picture.getPaper(x, y))
            }
        }
    }

    /** All days are as high as [place], so that the size stays the same each day. */
    private fun Canvas.drawDay(day: Int, place: Rect, paint: Paint) {
        paint.typeface = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) Typeface.create(Typeface.SANS_SERIF, 500, false) else Typeface.DEFAULT_BOLD
        paint.textSize = place.height().toFloat()
        val digits = Rect()
        paint.getTextBounds("0", 0, 1, digits)
        paint.textSize *= place.height() / digits.height().toFloat()
        val text = "$day"
        paint.getTextBounds(text, 0, text.length, digits)
        drawText(text, place.exactCenterX() - digits.exactCenterX(), place.exactCenterY() - digits.exactCenterY(), paint)
    }

    /** A calendar in one color for themed icons, with the number cut out. */
    private fun paintThemed(day: Int): Drawable {
        val picture = createBitmap(SIZE, SIZE)
        val canvas = Canvas(picture)
        val dp = SIZE / 108f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawRoundRect(33 * dp, 34 * dp, 75 * dp, 76 * dp, 8 * dp, 8 * dp, paint)
        for (x in listOf(43f, 65f)) canvas.drawRoundRect((x - 2) * dp, 29 * dp, (x + 2) * dp, 40 * dp, 2 * dp, 2 * dp, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        canvas.drawDay(day, Rect((40 * dp).toInt(), (48 * dp).toInt(), (68 * dp).toInt(), (67 * dp).toInt()), paint)
        return picture.asDrawable()
    }
}
