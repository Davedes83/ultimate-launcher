package app.ultimatelauncher.popup

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import androidx.core.view.isGone
import kotlin.math.roundToInt

/** The entries of a menu as symbols without text, in rows of the same length. */
class SymbolsLayout(context: Context, attrs: AttributeSet?) : ViewGroup(context, attrs) {
    private val density = resources.displayMetrics.density
    private val symbolSize = (SYMBOL * density).roundToInt()
    private val space get() = ((if (isTiles) TILES_SPACE else SPACE) * density).roundToInt()
    private val gap get() = if (isTiles) space else 0

    /** Each symbol has its own background, so there has to be something between them. */
    var isTiles = false
        set(value) {
            field = value
            requestLayout()
        }

    private val symbols get() = children.filterNot(View::isGone).toList()

    val rowCount
        get() = symbols.size.let { count -> if (count == 0) 0 else divideUp(count, countColumns(count, isTiles)) }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val symbols = symbols
        val columns = countColumns(symbols.size, isTiles)
        val width = resolveSize(columns * (symbolSize + gap) - gap + 2 * space, widthMeasureSpec)
        val symbolWidth = MeasureSpec.makeMeasureSpec(findSymbolWidth(width, columns), MeasureSpec.EXACTLY)
        val symbolHeight = MeasureSpec.makeMeasureSpec(symbolSize, MeasureSpec.EXACTLY)
        symbols.forEach { it.measure(symbolWidth, symbolHeight) }
        val rows = rowCount
        setMeasuredDimension(width, if (rows == 0) 0 else rows * (symbolSize + gap) - gap + 2 * space)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val isRtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val symbols = symbols
        val columns = countColumns(symbols.size, isTiles)
        val width = findSymbolWidth(right - left, columns)
        symbols.forEachIndexed { index, symbol ->
            val row = index / columns
            // The last row is in the middle if it isn't full
            val inRow = minOf(columns, symbols.size - row * columns)
            val start = (columns - inRow) * (width + gap) / 2
            val column = (index % columns).let { if (isRtl) inRow - 1 - it else it }
            val x = space + start + column * (width + gap)
            val y = space + row * (symbolSize + gap)
            symbol.layout(x, y, x + width, y + symbolSize)
        }
    }

    /** They get wider if the menu has more room, because of the shortcuts of the app. */
    private fun findSymbolWidth(width: Int, columns: Int) = ((width - 2 * space + gap) / columns - gap).coerceAtLeast(0)

    // The menus of Android want to set margins
    override fun checkLayoutParams(params: LayoutParams?) = params is MarginLayoutParams

    override fun generateLayoutParams(attrs: AttributeSet?): LayoutParams = MarginLayoutParams(context, attrs)

    override fun generateLayoutParams(params: LayoutParams?): LayoutParams = MarginLayoutParams(params)

    override fun generateDefaultLayoutParams(): LayoutParams = MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)

    companion object {
        /** In dp. */
        private const val SYMBOL = 48
        private const val SPACE = 4
        private const val TILES_SPACE = 6

        /** So many fit next to each other in the narrowest menu. The one with tiles is wider. */
        private const val MOST_COLUMNS = 4
        private const val MOST_TILES = 5

        /** Rather 3 and 3 than 4 and 2. */
        fun countColumns(count: Int, isTiles: Boolean): Int {
            if (count == 0) return 1
            return divideUp(count, divideUp(count, if (isTiles) MOST_TILES else MOST_COLUMNS))
        }

        private fun divideUp(count: Int, by: Int) = (count + by - 1) / by
    }
}
