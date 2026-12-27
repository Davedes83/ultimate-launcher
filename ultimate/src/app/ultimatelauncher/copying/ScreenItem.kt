package app.ultimatelauncher.copying

import android.graphics.Rect

/**
 * Something on a page of another launcher, or in one of its folders.
 *
 * @property name of an app or a folder, as the user sees it. A widget has the name that it has in the list of widgets,
 * or none.
 * @property widgetPackage the app that a widget belongs to.
 * @property isInDock whether the other launcher says so. Not every one does.
 */
internal data class ScreenItem(
    val kind: Kind,
    val name: String,
    val bounds: Rect,
    val widgetPackage: String? = null,
    val isInDock: Boolean = false,
) {
    enum class Kind { APP, FOLDER, WIDGET }

    fun isLike(other: ScreenItem) = kind == other.kind && name == other.name && bounds.isNear(other.bounds)
}

private const val TOLERANCE = 12

private fun Rect.isNear(other: Rect) = kotlin.math.abs(centerX() - other.centerX()) < TOLERANCE && kotlin.math.abs(centerY() - other.centerY()) < TOLERANCE

/** @property places are the ones of everything, also of what the launcher doesn't know. So it's clear if a page is another one. */
internal data class ScreenPage(val items: List<ScreenItem>, val places: Set<Rect>) {

    fun isLike(other: ScreenPage) = items.size == other.items.size && items.all { item -> other.items.any(item::isLike) } && (items.isNotEmpty() || places == other.places)
}

/** Everything that was found in another launcher, page by page. */
internal class CopiedScreen(
    /** Its name. */
    val launcher: String,
    val screen: Rect,
    val pages: List<List<ScreenItem>>,
    /** What is in the folders. */
    val folders: Map<ScreenItem, List<ScreenItem>>,
    /** Which app belongs to an icon, if there are more with the same name. */
    val apps: Map<ScreenItem, String>,
)
