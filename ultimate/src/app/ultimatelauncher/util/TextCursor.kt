package app.ultimatelauncher.util

import android.content.res.ColorStateList
import android.os.Build
import android.widget.EditText
import androidx.annotation.ColorInt

object TextCursor {
    /** Gives the line in a text field and the handles that mark a part of it one color. Older phones keep that of the theme. */
    @JvmStatic
    fun setColor(field: EditText, @ColorInt color: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val tint = ColorStateList.valueOf(color)
        listOf(field.textCursorDrawable, field.textSelectHandle, field.textSelectHandleLeft, field.textSelectHandleRight).forEach { it?.setTintList(tint) }
    }
}
