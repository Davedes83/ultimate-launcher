package app.ultimatelauncher.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.Drawable
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import androidx.core.graphics.withScale

/** Makes the icons of apps that aren't in an icon pack look like they are. */
class IconFrame(private val backs: List<String>, private val masks: List<String>, private val covers: List<String>, private val scale: Float) {

    /** Draws the pack's background, the smaller [icon] and what's on top of it. The same [app] always gets the same one. */
    fun putAround(icon: Drawable, app: String, load: (String) -> Drawable?): Bitmap {
        fun List<String>.pick() = if (isEmpty()) null else load(this[Math.floorMod(app.hashCode(), size)])
        val bitmap = createBitmap(SIZE, SIZE)
        val canvas = Canvas(bitmap)
        canvas.saveLayer(null, null)
        canvas.withScale(scale, scale, SIZE / 2f, SIZE / 2f) { icon.drawOn(this) }
        masks.pick()?.let { mask ->
            // The mask covers everything that has to go away
            canvas.saveLayer(null, REMOVE)
            mask.drawOn(canvas)
            canvas.restore()
        }
        backs.pick()?.let { back ->
            canvas.saveLayer(null, BEHIND)
            back.drawOn(canvas)
            canvas.restore()
        }
        canvas.restore()
        covers.pick()?.drawOn(canvas)
        return bitmap
    }

    private fun Drawable.drawOn(canvas: Canvas) = canvas.withSave {
        setBounds(0, 0, SIZE, SIZE)
        draw(this)
    }

    private companion object {
        const val SIZE = 192
        val REMOVE = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
        val BEHIND = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OVER) }
    }
}
