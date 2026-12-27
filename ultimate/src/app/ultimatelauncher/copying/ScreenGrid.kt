package app.ultimatelauncher.copying

import android.graphics.Rect
import app.ultimatelauncher.copying.ScreenItem.Kind
import kotlin.math.roundToInt

/** Finds the cells of the grid from the places on the screen. */
internal class ScreenGrid(copy: CopiedScreen) {
    private val screen = copy.screen
    private val fixed = findFixed(copy.pages)

    /** Some launchers also have a search bar there. */
    val dock: List<ScreenItem> = fixed.filter { it.kind != Kind.WIDGET }.sortedBy { it.bounds.centerX() }

    /** Without the dock. */
    val pages: List<List<ScreenItem>> = copy.pages.map { page -> page.filter { item -> !item.isInDock && fixed.none(item::isLike) } }
        // The launcher that they're from doesn't have empty pages either
        .filter { it.isNotEmpty() }

    private val icons = pages.flatten().filter { it.kind != Kind.WIDGET }
    private val everything = pages.flatten()

    private val cellWidth = findDistance(icons.map { it.bounds.centerX() }) ?: icons.maxOfOrNull { it.bounds.width() } ?: (screen.width() / DEFAULT_COLUMNS)

    /** There can be a margin at both sides. */
    val columns = (screen.width().toFloat() / cellWidth + 0.15f).toInt().coerceIn(MIN_SIZE, MAX_SIZE)
    private val left = findStart(icons.map { it.bounds.centerX() }, cellWidth, screen.left) ?: screen.left

    private val cellHeight = findDistance(icons.map { it.bounds.centerY() }) ?: icons.maxOfOrNull { it.bounds.height() } ?: (cellWidth * 5 / 4)
    private val top = findStart(icons.map { it.bounds.centerY() }, cellHeight, screen.top + screen.height() / 40) ?: everything.minOfOrNull { it.bounds.top } ?: screen.top
    val rows = maxOf(
        everything.maxOfOrNull { getCell(it).bottom } ?: 0,
        // There can be free rows above the dock
        dock.minOfOrNull { ((it.bounds.top - top) / cellHeight.toFloat() + 0.1f).toInt() } ?: 0,
    ).coerceIn(MIN_SIZE, MAX_SIZE)

    /** The cells that an [item] is on. */
    fun getCell(item: ScreenItem): Rect {
        val isLarge = item.kind == Kind.WIDGET || item.bounds.width() > cellWidth * 1.5f || item.bounds.height() > cellHeight * 1.5f
        val width = if (isLarge) (item.bounds.width().toFloat() / cellWidth).roundToInt().coerceIn(1, columns) else 1
        val height = if (isLarge) (item.bounds.height().toFloat() / cellHeight).roundToInt().coerceIn(1, MAX_SIZE) else 1
        val x = ((item.bounds.centerX() - left).toFloat() / cellWidth - width / 2f).roundToInt().coerceIn(0, columns - width)
        val y = ((item.bounds.centerY() - top).toFloat() / cellHeight - height / 2f).roundToInt().coerceAtLeast(0)
        return Rect(x, y, x + width, y + height)
    }

    /**
     * Finds what doesn't move with the pages. If the launcher doesn't say what is in the dock, it's what is on every
     * page. If there's only one page, it's the last row.
     */
    private fun findFixed(pages: List<List<ScreenItem>>): List<ScreenItem> {
        val said = pages.flatten().filter { it.isInDock }
        if (said.isNotEmpty()) return said.fold(emptyList()) { dock, item -> if (dock.any(item::isLike)) dock else dock + item }

        val first = pages.maxByOrNull { it.size }.orEmpty().filter { it.bounds.centerY() > screen.top + screen.height() * DOCK_START }
        if (pages.size > 1) return first.filter { item -> pages.all { page -> page.any(item::isLike) } }
        val icons = first.filter { it.kind != Kind.WIDGET }
        return icons.filter { it.bounds.bottom >= icons.maxOf { icon -> icon.bounds.centerY() } }
    }

    /** The smallest distance between two rows or two columns. */
    private fun findDistance(centers: List<Int>): Int? {
        val lines = mutableListOf<Int>()
        centers.sorted().forEach { if (lines.isEmpty() || it - lines.last() > SAME_LINE) lines += it }
        return lines.zipWithNext { a, b -> b - a }.minOrNull()
    }

    /** Where the first row or column begins, so that all cells have the same size and nothing is before the [start]. */
    private fun findStart(centers: List<Int>, size: Int, start: Int): Int? {
        val first = (centers.minOrNull() ?: return null) - size / 2
        // The first icon can be in any row
        val before = ((first - start).toFloat() / size + 0.1f).toInt().coerceAtLeast(0)
        return first - before * size
    }

    private companion object {
        const val SAME_LINE = 30

        /** The dock is in the lower part of the screen. */
        const val DOCK_START = 0.7f
        const val DEFAULT_COLUMNS = 4
        const val MIN_SIZE = 3
        const val MAX_SIZE = 12
    }
}
