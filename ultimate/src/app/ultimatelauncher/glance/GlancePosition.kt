package app.ultimatelauncher.glance

import android.graphics.RectF
import android.view.Gravity
import androidx.annotation.StringRes
import com.android.launcher3.R

/**
 * Where the text of At a Glance is in its row.
 *
 * @property bias from 0 at the start to 1 at the end. The start is on the right for languages that are read from there.
 */
enum class GlancePosition(val gravity: Int, val bias: Float) {
    START(Gravity.START, 0f),
    CENTER(Gravity.CENTER_HORIZONTAL, 0.5f),
    END(Gravity.END, 1f),
    ;

    @StringRes
    fun getLabel(isRightToLeft: Boolean): Int = when (this) {
        CENTER -> R.string.position_center
        START -> if (isRightToLeft) R.string.side_dock_right else R.string.side_dock_left
        END -> if (isRightToLeft) R.string.side_dock_left else R.string.side_dock_right
    }

    /** The part of a view with this [width] and [height] that usually has the text. */
    fun getTextArea(width: Int, height: Int, isRightToLeft: Boolean, area: RectF) {
        val start = (if (isRightToLeft) 1 - bias else bias) * (1 - TEXT_WIDTH) * width
        area.set(start, 0f, start + TEXT_WIDTH * width, height.toFloat())
    }

    private companion object {
        /** In relation to the width of the row. */
        const val TEXT_WIDTH = 0.6f
    }
}
