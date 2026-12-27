package app.ultimatelauncher.glance.view

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.view.Gravity
import android.view.ViewGroup
import androidx.core.view.isVisible
import app.ultimatelauncher.fonts.TextRole
import app.ultimatelauncher.glance.GlancePosition
import app.ultimatelauncher.util.PageDots
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The large part of a style, the pages, and a dot for each of them. Nothing here is laid out again while the pages
 * move, it all gets another place with [arrange].
 */
@SuppressLint("ViewConstructor")
class GlanceBoard(context: Context, private val sizes: GlanceSizes, private val position: GlancePosition) : ViewGroup(context) {
    private val density = resources.displayMetrics.density
    private val shadow = HomeShadow(context)
    private val dots = PageDots(density * DOT_SCALE, shadow.textColor)
    private val gap = (if (sizes.isHeadAbove) GAP_BELOW_DP else GAP_BESIDE_DP) * density
    private val headView = GlancePartView(context, shadow, sizes.head, sizes.headSymbol, TextRole.HEADING).also {
        it.isVisible = false
        addView(it)
    }
    private var pages = emptyList<GlancePageView>()
    private var needsHalo = false
    private val isRtl get() = layoutDirection == LAYOUT_DIRECTION_RTL

    val count get() = pages.size

    /** The page that the user sees. It's between two pages while they move. */
    var place = 0f
        set(value) {
            val next = value.coerceIn(0f, max(0f, pages.lastIndex.toFloat()))
            if (field == next) return
            field = next
            arrange()
        }

    /** How far the finger moves from one page to the next. */
    val pageWidth get() = width * SLIDE

    init {
        clipChildren = false
        setWillNotDraw(false)
    }

    fun getId(index: Int) = pages.getOrNull(index)?.id

    /** The [current] page is the one that the user sees after this. */
    fun show(content: GlanceContent, current: Int) {
        headView.isVisible = content.head != null
        content.head?.let(headView::show)
        val old = pages.associateBy { it.id }
        // Next to a large part, the lines begin at the same place. Otherwise they are where everything is
        val side = if (sizes.isHeadAbove || content.head == null) position.gravity else Gravity.START
        pages = content.pages.map { page ->
            val view = old[page.id] ?: GlancePageView(context, shadow, sizes, side, page.id).also {
                it.setNeedsHalo(needsHalo)
                addView(it)
            }
            view.also { it.show(page) }
        }
        (old - pages.map { it.id }.toSet()).values.forEach(::removeView)
        place = current.toFloat()
        arrange()
        requestLayout()
    }

    fun setNeedsHalo(needsHalo: Boolean) {
        if (this.needsHalo == needsHalo) return
        this.needsHalo = needsHalo
        headView.setNeedsHalo(needsHalo)
        pages.forEach { it.setNeedsHalo(needsHalo) }
    }

    // Sizes

    private val headWidth get() = if (headView.isVisible) headView.measuredWidth else 0
    private val headHeight get() = if (headView.isVisible) headView.measuredHeight else 0
    private val linesHeight get() = pages.maxOfOrNull { it.linesHeight } ?: 0

    /** Where the lines start next to the large part. */
    private val linesStart get() = if (headView.isVisible && !sizes.isHeadAbove) headWidth + gap else 0f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val room = MeasureSpec.getSize(widthMeasureSpec)
        val any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        headView.measure(MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST), any)
        val left = max(0, room - linesStart.roundToInt())
        pages.forEach { it.measure(MeasureSpec.makeMeasureSpec(left, MeasureSpec.AT_MOST), any) }
        val height = if (sizes.isHeadAbove && headView.isVisible) headHeight + gap + linesHeight else max(headHeight, linesHeight).toFloat()
        // The dots always have their place, so that nothing jumps when there's more to see
        setMeasuredDimension(room, (height + DOTS_DP * density).roundToInt())
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val textHeight = height - DOTS_DP * density
        fun GlancePageView.layOut(middle: Float) {
            val y = (middle - measuredHeight / 2f).roundToInt()
            layout(0, y, measuredWidth, y + measuredHeight)
        }
        val headTop = if (sizes.isHeadAbove) 0 else ((textHeight - headHeight) / 2).roundToInt()
        headView.layout(0, headTop, headWidth, headTop + headHeight)
        val middle = if (sizes.isHeadAbove && headView.isVisible) headHeight + gap + linesHeight / 2f else textHeight / 2
        pages.forEach { it.layOut(middle) }
        arrange()
    }

    // Movement

    private fun arrange() {
        val lineStart = linesStart
        val isBeside = lineStart > 0

        /** Where everything starts while this page is in view. */
        fun startOf(page: GlancePageView?) = (width - lineStart - (page?.measuredWidth ?: 0)) * position.bias

        val first = floor(place).toInt()
        val progress = place - first
        val headStart = if (isBeside) startOf(pages.getOrNull(first)) * (1 - progress) + startOf(pages.getOrNull(first + 1) ?: pages.getOrNull(first)) * progress else (width - headWidth) * position.bias
        headView.translationX = toX(headStart, headWidth)
        pages.forEachIndexed { index, page ->
            val distance = index - place
            page.isVisible = abs(distance) < 1
            page.alpha = (1 - FADE * abs(distance)).coerceIn(0f, 1f)
            val slide = distance * pageWidth
            page.translationX = toX(startOf(page) + lineStart + slide, page.measuredWidth)
            page.clipBounds = if (isBeside && slide < 0) getClip(page, slide) else null
        }
        invalidate()
    }

    /** Languages that are read from the right have everything the other way around. */
    private fun toX(start: Float, itemWidth: Int) = if (isRtl) width - start - itemWidth else start

    /** Pages don't cover the large part next to them. */
    private fun getClip(page: GlancePageView, slide: Float): Rect {
        val hidden = (-slide - gap / 2).roundToInt().coerceAtLeast(-MUCH)
        return if (isRtl) Rect(-MUCH, -MUCH, page.measuredWidth - hidden, page.measuredHeight + MUCH) else Rect(hidden, -MUCH, page.measuredWidth + MUCH, page.measuredHeight + MUCH)
    }

    override fun onDraw(canvas: Canvas) {
        if (pages.size < 2) return
        val dotsWidth = dots.getWidth(pages.size).coerceAtMost(width.toFloat())
        val start = (width - dotsWidth) * position.bias
        val middle = if (isRtl) width - start - dotsWidth / 2 else start + dotsWidth / 2
        dots.draw(canvas, middle, height - DOT_BOTTOM_DP * density, width.toFloat(), pages.size, place, isRtl)
    }

    private companion object {
        const val GAP_BELOW_DP = 2f
        const val GAP_BESIDE_DP = 12f

        /** The space for the dots, and from their middle to the bottom. */
        const val DOTS_DP = 14f
        const val DOT_BOTTOM_DP = 3f
        const val DOT_SCALE = 0.85f

        /** In relation to the width. */
        const val SLIDE = 0.4f

        /** A page is gone before the next one appears. */
        const val FADE = 2f
        const val MUCH = 1000
    }
}
