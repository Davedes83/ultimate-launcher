package app.ultimatelauncher.bigitems

import android.graphics.RectF

/** Where the logo and the shortcuts go on the card of a big icon. */
class CardLayout(val logo: RectF, val shortcuts: List<RectF>) {

    companion object {
        private const val MAX_IN_LINE = 3

        /** Size of a shortcut and of the space it needs, relative to the short side of the card. */
        private const val SLOT = 0.62f
        private const val SLOT_SPACE = 0.76f

        fun create(body: RectF, shortcutCount: Int, isRtl: Boolean): CardLayout {
            val w = body.width()
            val h = body.height()
            return when {
                w > h * 1.4f -> createLine(body, shortcutCount, isHorizontal = true, isRtl)
                h > w * 1.4f -> createLine(body, shortcutCount, isHorizontal = false, isRtl)
                else -> createLarge(body, shortcutCount, isRtl)
            }
        }

        /** The logo in a square at the start, the shortcuts in a line after it. */
        private fun createLine(body: RectF, count: Int, isHorizontal: Boolean, isRtl: Boolean): CardLayout {
            val length = if (isHorizontal) body.width() else body.height()
            val thickness = if (isHorizontal) body.height() else body.width()
            val free = length - thickness
            val fitting = minOf(count, MAX_IN_LINE, (free / (thickness * SLOT_SPACE)).toInt())
            if (fitting <= 0) return CardLayout(square(body.centerX(), body.centerY(), thickness), emptyList())

            fun at(position: Float, size: Float) = if (isHorizontal) {
                square(if (isRtl) body.right - position else body.left + position, body.centerY(), size)
            } else {
                square(body.centerX(), body.top + position, size)
            }

            val size = thickness * SLOT
            // The same space at the end as above and below the shortcuts.
            val end = length - (thickness - size) / 2
            val step = (end - thickness * 0.94f) / fitting
            val slots = List(fitting) { at(end - step * (fitting - it) + step - size / 2, size) }
            return CardLayout(at(thickness / 2, thickness), slots)
        }

        /** A big logo with a row of shortcuts below it. */
        private fun createLarge(body: RectF, count: Int, isRtl: Boolean): CardLayout {
            val w = body.width()
            val h = body.height()
            val fitting = minOf(count, MAX_IN_LINE)
            if (fitting == 0) return CardLayout(square(body.centerX(), body.centerY(), minOf(w, h)), emptyList())
            val size = minOf(w, h) * 0.25f
            val row = size * 1.45f
            val centerY = body.bottom - row / 2 - h * 0.02f
            val step = w * 0.86f / MAX_IN_LINE
            val slots = List(fitting) {
                val offset = (it - (fitting - 1) / 2f) * step
                square(body.centerX() + if (isRtl) -offset else offset, centerY, size)
            }
            val logo = h - row
            return CardLayout(square(body.centerX(), body.top + logo / 2 + h * 0.01f, logo), slots)
        }

        private fun square(x: Float, y: Float, size: Float) = RectF(x - size / 2, y - size / 2, x + size / 2, y + size / 2)
    }
}
