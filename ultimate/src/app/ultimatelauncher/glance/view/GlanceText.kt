package app.ultimatelauncher.glance.view

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.text.TextUtils
import android.widget.TextView
import app.ultimatelauncher.fonts.Fonts
import app.ultimatelauncher.fonts.TextRole

/** One line of text on the wallpaper. */
@SuppressLint("ViewConstructor", "AppCompatCustomView")
class GlanceText(context: Context, private val shadow: HomeShadow, sizeSp: Float, role: TextRole) : TextView(context) {

    private var layers = shadow.getLayers(false)

    init {
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        includeFontPadding = false
        textSize = sizeSp
        setTextColor(shadow.textColor)
        Fonts.apply(this, role)
        setNeedsHalo(false)
    }

    fun setNeedsHalo(needsHalo: Boolean) {
        layers = shadow.getLayers(needsHalo)
        // This is also how far a text may be drawn beyond its edges
        setShadowLayer(layers.maxOfOrNull { it.radius + it.offset } ?: 0f, 0f, 0f, layers.firstOrNull()?.color ?: 0)
    }

    override fun onDraw(canvas: Canvas) {
        if (layers.isEmpty()) {
            paint.clearShadowLayer()
            super.onDraw(canvas)
        }
        layers.forEach {
            paint.setShadowLayer(it.radius, it.offset, it.offset, it.color)
            super.onDraw(canvas)
        }
    }
}
