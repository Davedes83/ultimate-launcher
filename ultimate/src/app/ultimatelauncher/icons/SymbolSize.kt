package app.ultimatelauncher.icons

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.core.graphics.createBitmap
import kotlin.math.max

/** How much of an icon its symbol fills. 1 is from edge to edge. */
internal object SymbolSize {
    /** The layers of an icon are larger than what one sees of them. */
    private const val LAYERS = 108
    private const val VISIBLE = 72f

    /** Below this, a symbol looks lost on its background. */
    private const val SMALL = 0.5f
    private const val GOOD = 0.6f
    private const val MOST = 0.85f

    /** Null if there's no symbol, or if it's a picture that fills the whole icon. */
    fun measure(icon: AdaptiveIconDrawable): Float? {
        val symbol = icon.foreground ?: return null
        val bitmap = createBitmap(LAYERS, LAYERS)
        symbol.setBounds(0, 0, LAYERS, LAYERS)
        symbol.draw(Canvas(bitmap))
        val pixels = IntArray(LAYERS * LAYERS)
        bitmap.getPixels(pixels, 0, LAYERS, 0, 0, LAYERS, LAYERS)
        bitmap.recycle()
        val visible = pixels.indices.filter { Color.alpha(pixels[it]) > 40 }
        if (visible.isEmpty()) return null
        val width = visible.maxOf { it % LAYERS } - visible.minOf { it % LAYERS } + 1
        val height = visible.last() / LAYERS - visible.first() / LAYERS + 1
        return (max(width, height) / VISIBLE).takeIf { it < 1 }
    }

    /** A symbol of this [size] can't get larger than the icon. */
    fun limit(scale: Float, size: Float) = scale.coerceAtMost((MOST / size).coerceAtLeast(1f))

    /** What symbols of the usual [size] in a pack have to be multiplied with. */
    fun findScale(size: Float) = if (size < SMALL) (GOOD / size).coerceAtMost(1.5f) else 1f
}
