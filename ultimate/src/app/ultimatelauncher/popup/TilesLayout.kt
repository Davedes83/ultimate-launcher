package app.ultimatelauncher.popup

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import androidx.core.view.isGone
import kotlin.math.roundToInt

/** Puts the tiles of a menu next to each other, and into the next row if there are too many. */
class TilesLayout(context: Context, attrs: AttributeSet?) : ViewGroup(context, attrs) {
    private val density = resources.displayMetrics.density
    private val space = (SPACE * density).roundToInt()
    private val tileWidth = (MenuLook.growWithText(context, MenuLook.TILES_WIDTH) - (COLUMNS + 1) * space) / COLUMNS
    private val tileHeight = ((SYMBOL_HEIGHT + TEXT_HEIGHT * resources.configuration.fontScale.coerceAtLeast(1f)) * density).roundToInt()

    private fun getTiles() = children.filterNot(View::isGone).toList()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val tiles = getTiles()
        val width = MeasureSpec.makeMeasureSpec(tileWidth, MeasureSpec.EXACTLY)
        val height = MeasureSpec.makeMeasureSpec(tileHeight, MeasureSpec.EXACTLY)
        tiles.forEach { it.measure(width, height) }
        val rows = (tiles.size + COLUMNS - 1) / COLUMNS
        setMeasuredDimension(COLUMNS * (tileWidth + space) + space, if (rows == 0) 0 else rows * (tileHeight + space) + space)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val isRtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val tiles = getTiles()
        tiles.forEachIndexed { index, tile ->
            val row = index / COLUMNS
            // The last row is in the middle if it isn't full
            val inRow = minOf(COLUMNS, tiles.size - row * COLUMNS)
            val start = (COLUMNS - inRow) * (tileWidth + space) / 2
            val column = (index % COLUMNS).let { if (isRtl) inRow - 1 - it else it }
            val x = space + start + column * (tileWidth + space)
            val y = space + row * (tileHeight + space)
            tile.layout(x, y, x + tileWidth, y + tileHeight)
        }
    }

    private companion object {
        const val COLUMNS = 3

        /** In dp. */
        const val SPACE = 6
        const val SYMBOL_HEIGHT = 42
        const val TEXT_HEIGHT = 36
    }
}
