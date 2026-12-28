package app.ultimatelauncher.glass

import android.content.ComponentName
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings

/** Glass as the background of a [view] that the launcher draws itself. */
class GlassDrawable(view: View, look: GlassLook, private val radius: Float, showsWallpaper: Boolean = true) : Drawable() {
    private val layer = GlassLayer(view, look, showsWallpaper) { invalidateSelf() }
    private val area = RectF()

    var look by layer::look

    override fun draw(canvas: Canvas) {
        area.set(bounds)
        layer.draw(canvas, area, radius)
    }

    override fun getOutline(outline: Outline) {
        outline.setRoundRect(bounds, radius)
        outline.alpha = 0f
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/**
 * Makes a card in one of the launcher's own widgets of glass, if widgets are. Android can't do it, because
 * these widgets aren't drawn like those of other apps.
 */
fun View.applyWidgetGlass(widget: ComponentName, radius: Float) {
    val s = UltimateSettings.get(context)
    if (widget.flattenToShortString() in s.widgetsWithoutGlass.value) return
    val look = s.widgetGlass.getLook(context) ?: return
    val mask = GradientDrawable().apply {
        setColor(Color.WHITE)
        cornerRadius = radius
    }
    val textColor = SymbolColor.findTextColor(context, look)
    val touchColor = ColorStateList.valueOf(ColorUtils.setAlphaComponent(textColor, 0x33))
    background = RippleDrawable(touchColor, GlassDrawable(this, look, radius), mask)
    applyTextColor(textColor)
}
