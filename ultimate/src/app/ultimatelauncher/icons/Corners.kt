package app.ultimatelauncher.icons

import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A point of a corner. 0, 0 is where the two edges would meet, and 1, 1 the end of the corner on both of them. */
internal class Point(val x: Float, val y: Float)

/** Part of the outline of a corner: a straight line to one point, or a curve with two control points and its end. */
internal typealias Step = List<Point>

private fun line(x: Float, y: Float): Step = listOf(Point(x, y))

/** A curve to the other end. It gets rounder the closer the control points are to the edges' ends. */
private fun curve(x: Float, y: Float = x): List<Step> = listOf(listOf(Point(0f, y), Point(x, 0f), Point(1f, 0f)))

/** What a corner looks like. The keys are in saved settings. */
enum class CornerStyle(private vararg val keys: String) {
    ROUND("arc") {
        override val steps get() = curve(.44777152f)
    },
    SOFT_1("ultrasquircle") {
        override val steps get() = curve(.37f)
    },
    SOFT_2("strongsquircle") {
        override val steps get() = curve(.3f)
    },
    SOFT_3("squircle", "cubic") {
        override val steps get() = curve(.2f)
    },
    SOFT_4("lightsquircle") {
        override val steps get() = curve(.1f)
    },
    ONE_UI("sammy") {
        override val steps get() = curve(.4431717f, .14010102f)
    },
    IOS("cupertino") {
        override val steps
            get() = listOf(
                line(0f, .697284f),
                listOf(Point(0f, .4965f), Point(0f, .396134f), Point(.0341666f, .28805f)),
                listOf(Point(.0771166f, .17005f), Point(.17005f, .0771166f), Point(.28805f, .0341666f)),
                listOf(Point(.396134f, 0f), Point(.4965f, 0f), Point(.697284f, 0f)),
                line(1f, 0f),
            )
    },
    CUT("cut") {
        override val steps get() = listOf(line(1f, 0f))
    },
    HEXAGON("cuthex") {
        override val start = Point(1 - sqrt(3f) / 2, 1f)
        override val steps get() = listOf(line(1f, 0f))
    },
    ;

    /** Where the corner starts, next to the vertical edge. */
    internal open val start get() = Point(0f, 1f)

    /** The outline from there to the horizontal edge. */
    internal abstract val steps: List<Step>

    val key get() = keys.first()

    /** Continues the outline of a shape with this corner. */
    internal fun addTo(outline: Outline, x: Float, y: Float, width: Float, height: Float, startsAtVerticalEdge: Boolean) {
        val points = listOf(start) + steps.flatten()
        val sizes = steps.map { it.size }
        val ordered = (if (startsAtVerticalEdge) points else points.asReversed()).map { x + it.x * width to y + it.y * height }
        outline.lineTo(ordered.first())
        var next = 1
        (if (startsAtVerticalEdge) sizes else sizes.asReversed()).forEach { size ->
            if (size == 1) outline.lineTo(ordered[next]) else outline.curveTo(ordered.subList(next, next + size))
            next += size
        }
    }

    companion object {
        fun of(key: String) = entries.firstOrNull { key in it.keys }
    }
}

/** Writes an outline down the way that Android and SVG pictures do. */
internal class Outline {
    private val text = StringBuilder()
    private var last: Pair<Float, Float>? = null

    fun lineTo(point: Pair<Float, Float>) {
        if (point.isSameAs(last)) return
        add(if (last == null) 'M' else 'L', listOf(point))
    }

    fun curveTo(points: List<Pair<Float, Float>>) {
        if (points.all { it.isSameAs(last) }) return
        add('C', points)
    }

    private fun add(command: Char, points: List<Pair<Float, Float>>) {
        text.append(command)
        points.joinTo(text, " ") { (x, y) -> "${x.rounded()} ${y.rounded()}" }
        last = points.last()
    }

    fun close() = text.append('Z').toString()

    private fun Pair<Float, Float>.isSameAs(other: Pair<Float, Float>?) = other != null && first.rounded() == other.first.rounded() && second.rounded() == other.second.rounded()

    private fun Float.rounded() = (this * 1000).roundToInt() / 1000f
}

/** A corner that takes up a part of half the edges. */
data class Corner(val style: CornerStyle, val width: Float, val height: Float = width) {

    override fun toString() = "${style.key},$width,$height"

    companion object {
        fun parse(text: String): Corner? {
            val parts = text.split(",")
            val style = CornerStyle.of(parts[0]) ?: return null
            val sizes = parts.drop(1).map { it.toFloatOrNull()?.takeIf { size -> size in 0f..1f } ?: return null }
            return Corner(style, sizes.firstOrNull() ?: return null, sizes.getOrElse(1) { sizes[0] })
        }
    }
}

/** A shape that is a square with other corners. */
data class Corners(val topLeft: Corner, val topRight: Corner, val bottomLeft: Corner, val bottomRight: Corner) {

    constructor(all: Corner) : this(all, all, all, all)

    /** The part of half the edges that round corners take up if they're all the same, or null. */
    val radius: Float?
        get() = topLeft.width.takeIf { topLeft.style == CornerStyle.ROUND && topLeft.height == it && this == Corners(topLeft) }

    /** The outline in a square of 100 x 100. */
    fun getOutline(): String {
        val outline = Outline()
        fun Corner.add(x: Float, y: Float, right: Int, down: Int) = style.addTo(outline, x, y, right * width * 50, down * height * 50, startsAtVerticalEdge = right == down)
        topLeft.add(0f, 0f, 1, 1)
        topRight.add(100f, 0f, -1, 1)
        bottomRight.add(100f, 100f, -1, -1)
        bottomLeft.add(0f, 100f, 1, -1)
        return outline.close()
    }

    override fun toString() = "v1|$topLeft|$topRight|$bottomLeft|$bottomRight"

    companion object {
        fun parse(text: String): Corners? {
            val parts = text.trim().split("|")
            if (parts.size != 5 || parts[0] != "v1") return null
            val corners = parts.drop(1).map { Corner.parse(it) ?: return null }
            return Corners(corners[0], corners[1], corners[2], corners[3])
        }
    }
}
