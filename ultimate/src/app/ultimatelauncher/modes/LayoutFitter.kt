package app.ultimatelauncher.modes

import android.content.ContentValues
import app.ultimatelauncher.grid.GridArranger
import app.ultimatelauncher.grid.GridItem
import com.android.launcher3.LauncherSettings.Favorites

/**
 * Moves the items of a saved layout that don't fit in the current grid any more.
 *
 * The launcher deletes such items when it loads the layout, for example after the grid became
 * smaller while another mode was in use.
 *
 * @param glanceWidth how many cells at the top left of the first page belong to At a Glance.
 */
class LayoutFitter(columns: Int, rows: Int, glanceWidth: Int) {
    private val arranger = GridArranger(columns, rows, glanceWidth)

    fun fit(items: List<ContentValues>) {
        val onHomeScreen = items.filter { it.getAsInteger(Favorites.CONTAINER) == Favorites.CONTAINER_DESKTOP }
        arranger.arrange(onHomeScreen.mapIndexed { index, item -> item.toGridItem(index) }).forEach { place ->
            onHomeScreen[place.id].apply {
                put(Favorites.SCREEN, place.page)
                put(Favorites.CELLX, place.x)
                put(Favorites.CELLY, place.y)
                put(Favorites.SPANX, place.width)
                put(Favorites.SPANY, place.height)
            }
        }
    }

    private fun ContentValues.toGridItem(id: Int) = GridItem(
        id = id,
        page = getAsInteger(Favorites.SCREEN) ?: 0,
        x = getAsInteger(Favorites.CELLX) ?: 0,
        y = getAsInteger(Favorites.CELLY) ?: 0,
        width = (getAsInteger(Favorites.SPANX) ?: 1).coerceAtLeast(1),
        height = (getAsInteger(Favorites.SPANY) ?: 1).coerceAtLeast(1),
    )
}
