package app.ultimatelauncher.folder

import android.graphics.PointF
import androidx.annotation.StringRes
import com.android.launcher3.R
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** How the apps of a folder are shown while it's open. */
enum class OpenFolderStyle(@param:StringRes val label: Int) {
    GRID(R.string.open_folder_grid),

    /** Around a middle point close to the folder. */
    CIRCLE(R.string.open_folder_circle),

    /** Around the lower corner on the side of the folder, where the thumb is. */
    ARC(R.string.open_folder_arc),

    /** In rows over the whole screen. */
    FULL_SCREEN(R.string.open_folder_full_screen),
    ;

    companion object {
        fun fromString(name: String) = entries.firstOrNull { it.name == name } ?: GRID
    }
}

/**
 * Where the apps of a folder are.
 *
 * @property center the point around which they are.
 * @property radius how far away the last ones are, upwards.
 * @property scale how large the icons are. With 1, they have their usual size.
 * @property pages the middle of each app. There's only more than one page if there are too many apps for the screen.
 */
class RoundPlaces(val center: PointF, val radius: Float, val scale: Float, val pages: List<List<PointF>>) {

    /** The number of the place on the [page] that is the closest to the [point], counted from the first page. Null if all are further away than the [reach]. */
    fun findClosest(page: Int, point: PointF, reach: Float): Int? {
        fun distance(place: PointF) = hypot(place.x - point.x, place.y - point.y)
        val places = pages.getOrNull(page) ?: return null
        val closest = places.indices.minByOrNull { distance(places[it]) }?.takeIf { distance(places[it]) < reach } ?: return null
        return pages.take(page).sumOf { it.size } + closest
    }
}

/**
 * Finds room for any number of apps. A few of them have a single ring. With more, the icons get a bit smaller or there's
 * another ring, whatever leaves them larger. What still doesn't fit is on more pages.
 */
object RoundPlacement {

    /** From here on, two rings with larger icons are better than a single one. */
    private const val SMALLEST_IN_ONE_RING = 0.92f

    /** Smaller icons would be hard to hit. */
    private const val SMALLEST = 0.72f
    private const val STEP = 0.02f

    private class Ring(val radius: Float, val capacity: Int)

    /** @property rings from the outside to the inside, all of the same size on each page. */
    private class Arrangement(val scale: Float, val rings: List<Ring>, count: Int, pageCount: Int = 1) {
        /** How many apps each ring has, page by page. */
        val pages = List(pageCount) { page -> share(count / pageCount + if (page < count % pageCount) 1 else 0, rings.map { it.capacity }) }
    }

    /**
     * @param cell the space that an app needs in its usual size.
     * @return null if there isn't even room for one ring.
     */
    fun circle(count: Int, width: Float, top: Float, bottom: Float, cell: Float, folderY: Float): RoundPlaces? {
        val space = min(width, bottom - top)
        val arrangement = arrange(count) { scale ->
            val size = cell * scale
            val spacing = size * 1.05f
            // The button in the middle needs some room too
            generateSequence((space - size) / 2) { it - spacing }.takeWhile { it >= size * 0.75f }
                .map { Ring(it, (2 * PI * it / spacing).toInt()) }.toList()
        } ?: return null
        val size = cell * arrangement.scale
        val largest = (space - size) / 2
        val isSingle = arrangement.rings.size == 1 && arrangement.pages.size == 1
        val radii = if (isSingle) listOf((count * size * 1.05f / (2 * PI).toFloat()).coerceIn(min(size * 1.3f, largest), largest)) else arrangement.rings.map { it.radius }
        val reach = radii.first() + size / 2
        val center = PointF(width / 2, if (top + reach < bottom - reach) folderY.coerceIn(top + reach, bottom - reach) else (top + bottom) / 2)
        val pages = arrangement.pages.map { sizes ->
            radii.zip(sizes).flatMapIndexed { ring, (radius, size) ->
                // Every other ring begins half a step later, so its apps are between the ones around them
                List(size) { center.at(radius, -PI / 2 + 2 * PI * (it + ring % 2 / 2f) / size) }
            }
        }
        return RoundPlaces(center, radii.first(), arrangement.scale, pages)
    }

    /** The same around a lower corner. The first apps are the closest to the thumb. */
    fun arc(count: Int, width: Float, top: Float, bottom: Float, cell: Float, isRight: Boolean): RoundPlaces? {
        // The icons must not leave the screen at both ends
        fun margin(radius: Float, size: Float) = asin((size / 2 / radius).toDouble())
        val arrangement = arrange(count) { scale ->
            val size = cell * scale
            val spacing = size * 1.02f
            generateSequence(min(width, bottom - top) - size / 2) { it - spacing }.takeWhile { it > size * 1.2f }
                .map { Ring(it, ((PI / 2 - 2 * margin(it, size)) * it / spacing).toInt() + 1) }.toList()
        } ?: return null
        val size = cell * arrangement.scale
        val center = PointF(if (isRight) width else 0f, bottom)
        val pages = arrangement.pages.map { sizes ->
            arrangement.rings.zip(sizes).reversed().flatMap { (ring, count) ->
                val length = PI / 2 - 2 * margin(ring.radius, size)
                // A few apps stay next to each other in the middle of the arc
                val step = if (count > 1) min(length / (count - 1), size * 1.275 / ring.radius) else 0.0
                val start = PI / 4 - step * (count - 1) / 2
                List(count) {
                    val angle = start + step * it
                    center.at(ring.radius, if (isRight) PI + angle else -angle)
                }
            }
        }
        return RoundPlaces(center, arrangement.rings.first().radius, arrangement.scale, pages)
    }

    /**
     * In rows, page by page. They start below each other in the middle of the space.
     *
     * @param columns how many there are, if they have enough space.
     */
    fun rows(count: Int, left: Float, top: Float, right: Float, bottom: Float, cell: Float, columns: Int, isRtl: Boolean): RoundPlaces? {
        val width = right - left
        val scale = (width / columns / cell).coerceIn(SMALLEST, 1f)
        val size = cell * scale
        val rowHeight = size * 1.12f
        val inRow = min(columns, (width / size).toInt())
        val most = ((bottom - top - size) / rowHeight).toInt() + 1
        if (inRow < 1 || bottom - top < size) return null
        val pages = List(count) { it }.chunked(inRow * most)
        val rows = if (pages.size > 1) most else ceil(count / inRow.toFloat()).toInt()
        val height = size + (rows - 1) * rowHeight
        val first = top + (bottom - top - height) / 2 + size / 2
        val step = width / inRow
        return RoundPlaces(
            center = PointF((left + right) / 2, first),
            radius = 0f,
            scale = scale,
            pages = pages.map { page ->
                page.indices.map {
                    val column = it % inRow
                    PointF(left + step * ((if (isRtl) inRow - 1 - column else column) + 0.5f), first + it / inRow * rowHeight)
                }
            },
        )
    }

    /** @param findRings returns the ones that fit with a scale, the largest one first. */
    private fun arrange(count: Int, findRings: (Float) -> List<Ring>): Arrangement? {
        val scales = generateSequence(0) { it + 1 }.map { 1 - it * STEP }.takeWhile { it >= SMALLEST }.toList()
        for (scale in scales.takeWhile { it >= SMALLEST_IN_ONE_RING }) {
            findRings(scale).lastOrNull { count <= it.capacity }?.let { return Arrangement(scale, listOf(it), count) }
        }
        fun fit(count: Int, pageCount: Int): Arrangement? {
            for (scale in scales) {
                val rings = findRings(scale)
                val used = (1..rings.size).firstOrNull { number -> (count + pageCount - 1) / pageCount <= rings.take(number).sumOf { it.capacity } } ?: continue
                return Arrangement(scale, rings.take(used), count, pageCount)
            }
            return null
        }
        val most = findRings(scales.last()).sumOf { it.capacity }
        return if (most == 0) null else fit(count, (count + most - 1) / most)
    }

    /** Fills every ring about as much as the others. */
    private fun share(count: Int, capacities: List<Int>): List<Int> {
        val total = capacities.sum()
        var left = count
        return capacities.map { capacity ->
            min(left, ceil(count * capacity / total.toFloat()).toInt()).also { left -= it }
        }
    }

    private fun PointF.at(radius: Float, angle: Double) = PointF(x + radius * cos(angle).toFloat(), y + radius * sin(angle).toFloat())
}
