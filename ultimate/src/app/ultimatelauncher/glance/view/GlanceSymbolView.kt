package app.ultimatelauncher.glance.view

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.view.View
import androidx.core.graphics.drawable.toBitmap
import app.ultimatelauncher.glance.GlanceSymbol

/** A symbol on the wallpaper, with the same shadow as the texts. */
@SuppressLint("ViewConstructor")
class GlanceSymbolView(context: Context, private val shadow: HomeShadow, private val sizePx: Int) : View(context) {

    /** A blurred copy of the symbol. */
    private class Shade(val picture: Bitmap, val x: Float, val y: Float, val paint: Paint)

    private var symbol: GlanceSymbol? = null
    private var drawable: Drawable? = null
    private var shades = emptyList<Shade>()
    private var needsHalo = false

    /** Where the symbol is while it's larger than it looks, so that one can hit it. */
    private val inset get() = (width - sizePx) / 2f

    fun show(symbol: GlanceSymbol?) {
        if (this.symbol === symbol) return
        this.symbol = symbol
        drawable = symbol?.icon?.loadDrawable(context)?.mutate()?.apply {
            setBounds(0, 0, sizePx, sizePx)
            // Some symbols have a tint of their own
            if (!symbol.isColored) setTint(shadow.textColor)
        }
        updateShades()
    }

    fun setNeedsHalo(needsHalo: Boolean) {
        if (this.needsHalo == needsHalo) return
        this.needsHalo = needsHalo
        updateShades()
    }

    private fun updateShades() {
        invalidate()
        val layers = shadow.getLayers(needsHalo)
        val picture = drawable?.takeIf { layers.isNotEmpty() }?.toBitmap(sizePx, sizePx)
        // The drawable was moved to paint this
        drawable?.setBounds(0, 0, sizePx, sizePx)
        shades = if (picture == null) {
            emptyList()
        } else {
            layers.map { layer ->
                val offset = IntArray(2)
                val blur = Paint(Paint.ANTI_ALIAS_FLAG).apply { maskFilter = BlurMaskFilter(layer.radius, BlurMaskFilter.Blur.NORMAL) }
                val shade = picture.extractAlpha(blur, offset)
                Shade(shade, offset[0] + layer.offset, offset[1] + layer.offset, Paint(Paint.FILTER_BITMAP_FLAG).apply { color = layer.color })
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) = setMeasuredDimension(
        sizePx + paddingLeft + paddingRight,
        sizePx + paddingTop + paddingBottom,
    )

    override fun onDraw(canvas: Canvas) {
        canvas.translate(inset, (height - sizePx) / 2f)
        shades.forEach { canvas.drawBitmap(it.picture, it.x, it.y, it.paint) }
        drawable?.draw(canvas)
    }
}
