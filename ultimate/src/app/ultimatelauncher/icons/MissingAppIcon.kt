package app.ultimatelauncher.icons

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.annotation.WorkerThread
import com.android.launcher3.icons.BitmapInfo
import com.android.launcher3.icons.LauncherIcons

/** The first letter of an app that has a place on the home screen, but isn't on this phone, and has no picture in the backup. */
object MissingAppIcon {
    /** The launcher shows a missing app without colors and lighter, so this becomes a medium gray. */
    private const val BACKGROUND = 0xFF202020.toInt()

    @JvmStatic
    @WorkerThread
    fun make(context: Context, name: CharSequence?): BitmapInfo {
        val letter = name?.trim()?.takeIf { it.isNotEmpty() }?.let { String(Character.toChars(Character.codePointAt(it, 0))).uppercase() }
        return LauncherIcons.obtain(context).use { it.createBadgedIconBitmap(AdaptiveIconDrawable(ColorDrawable(BACKGROUND), Letter(letter ?: "?"))) }
    }

    private class Letter(private val text: String) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.DEFAULT_BOLD
        }
        private val size = Rect()

        override fun draw(canvas: Canvas) {
            // A third around the visible part of an icon is for effects
            paint.textSize = bounds.height() / 3f
            paint.getTextBounds(text, 0, text.length, size)
            canvas.drawText(text, bounds.exactCenterX() - size.exactCenterX(), bounds.exactCenterY() - size.exactCenterY(), paint)
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
        }

        override fun setColorFilter(filter: ColorFilter?) {
            paint.colorFilter = filter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
