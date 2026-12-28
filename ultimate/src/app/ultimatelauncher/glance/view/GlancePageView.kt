package app.ultimatelauncher.glance.view

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.view.children
import androidx.core.view.isVisible
import app.ultimatelauncher.fonts.TextRole
import app.ultimatelauncher.glance.GlanceButton
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** One page of At a Glance. The buttons always have enough room, and long texts end before them. */
@SuppressLint("ViewConstructor")
class GlancePageView(context: Context, private val shadow: HomeShadow, private val sizes: GlanceSizes, side: Int, val id: String) : ViewGroup(context) {
    private val density = resources.displayMetrics.density
    private val lines = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = side
        clipChildren = false
    }
    private val buttons = LinearLayout(context).apply { clipChildren = false }
    private var needsHalo = false

    /** Without the room above and below them that is only there for the buttons. */
    val linesHeight get() = lines.measuredHeight

    /** From the last text to the first button. */
    private val space get() = if (buttons.childCount > 0) (BUTTON_SPACE_DP * density).roundToInt() else 0

    init {
        clipChildren = false
        addView(lines)
        addView(buttons)
    }

    fun show(page: GlancePage) {
        page.lines.forEachIndexed { index, parts -> showLine(index, parts) }
        while (lines.childCount > page.lines.size) lines.removeViewAt(lines.childCount - 1)
        showButtons(page.buttons)
        setNeedsHalo(needsHalo)
    }

    private fun showLine(index: Int, parts: List<GlancePart>) {
        val line = lines.getChildAt(index) as LinearLayout? ?: LinearLayout(context).also {
            it.gravity = Gravity.CENTER_VERTICAL
            it.clipChildren = false
            lines.addView(it, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { if (index > 0) topMargin = dp(LINE_SPACE_DP) })
        }
        parts.forEachIndexed { place, part ->
            val view = line.getChildAt(place) as GlancePartView? ?: GlancePartView(
                context,
                shadow,
                sizes.lines[index],
                sizes.getSymbol(index),
                if (index == 0 && sizes.lines.size > 1) TextRole.HEADING else TextRole.BODY_MEDIUM,
            ).also {
                line.addView(it, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { if (place > 0) marginStart = dp(PART_SPACE_DP) })
            }
            view.show(part)
        }
        while (line.childCount > parts.size) line.removeViewAt(line.childCount - 1)
    }

    private fun showButtons(new: List<GlanceButton>) {
        while (buttons.childCount > new.size) buttons.removeViewAt(buttons.childCount - 1)
        new.forEachIndexed { index, button ->
            val view = buttons.getChildAt(index) as GlanceSymbolView? ?: GlanceSymbolView(context, shadow, dp(BUTTON_DP)).also {
                val padding = dp(BUTTON_PADDING_DP)
                it.setPadding(padding, padding, padding, padding)
                buttons.addView(it)
            }
            view.show(button.symbol)
            view.contentDescription = button.label
            view.setOnClickListener { button.tap.run(context) }
        }
        buttons.isVisible = new.isNotEmpty()
    }

    fun setNeedsHalo(needsHalo: Boolean) {
        this.needsHalo = needsHalo
        lines.children.forEach { line -> (line as ViewGroup).children.forEach { (it as GlancePartView).setNeedsHalo(needsHalo) } }
        buttons.children.forEach { (it as GlanceSymbolView).setNeedsHalo(needsHalo) }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val room = MeasureSpec.getSize(widthMeasureSpec)
        val any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        buttons.measure(any, any)
        lines.measure(MeasureSpec.makeMeasureSpec(max(0, room - buttons.measuredWidth - space), MeasureSpec.AT_MOST), any)
        setMeasuredDimension(min(room, lines.measuredWidth + space + buttons.measuredWidth), max(lines.measuredHeight, buttons.measuredHeight))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val isRtl = layoutDirection == LAYOUT_DIRECTION_RTL
        fun place(view: View, start: Int) {
            val x = if (isRtl) width - start - view.measuredWidth else start
            val y = (height - view.measuredHeight) / 2
            view.layout(x, y, x + view.measuredWidth, y + view.measuredHeight)
        }
        place(lines, 0)
        place(buttons, width - buttons.measuredWidth)
    }

    private fun dp(value: Float) = (value * density).roundToInt()

    private companion object {
        const val LINE_SPACE_DP = 5f
        const val PART_SPACE_DP = 12f
        const val BUTTON_DP = 26f
        const val BUTTON_PADDING_DP = 9f
        const val BUTTON_SPACE_DP = 8f
    }
}
