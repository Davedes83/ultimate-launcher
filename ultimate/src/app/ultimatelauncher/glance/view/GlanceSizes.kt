package app.ultimatelauncher.glance.view

import app.ultimatelauncher.glance.GlanceStyle

/**
 * The sizes of the texts of a style in sp, and of its symbols in dp.
 *
 * @property isHeadAbove false if it's next to the lines.
 */
class GlanceSizes private constructor(val lines: List<Float>, val head: Float = 0f, val headSymbol: Float = 0f, val isHeadAbove: Boolean = false) {

    fun getSymbol(line: Int) = lines[line] * SYMBOL

    companion object {
        /** In relation to the text next to it. */
        private const val SYMBOL = 1.4f

        fun of(style: GlanceStyle) = when (style) {
            GlanceStyle.TWO_LINES -> GlanceSizes(listOf(18f, 14f))
            GlanceStyle.ONE_LINE -> GlanceSizes(listOf(17f))
            GlanceStyle.CLOCK -> GlanceSizes(listOf(15f), head = 50f, isHeadAbove = true)
            GlanceStyle.DAY -> GlanceSizes(listOf(18f, 14f), head = 50f)
            GlanceStyle.WEATHER -> GlanceSizes(listOf(18f, 14f), head = 38f, headSymbol = 46f)
        }
    }
}
