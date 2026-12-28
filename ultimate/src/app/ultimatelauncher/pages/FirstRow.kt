package app.ultimatelauncher.pages

import android.content.ContentValues
import android.content.Context
import android.util.Log
import androidx.annotation.WorkerThread
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.Workspace.FIRST_SCREEN_ID
import com.android.launcher3.model.ModelDbController
import com.android.launcher3.util.GridOccupancy

/**
 * At a Glance needs the first row of the first page. Without this, the launcher would delete what the user had there
 * before turning it on.
 */
object FirstRow {
    private const val TAG = "FirstRow"

    private class Item(val id: Int, val page: Int, val x: Int, val y: Int, val width: Int, val height: Int)

    /** Gives everything in this row another place. Call it before the home screen is loaded. */
    @JvmStatic
    @WorkerThread
    fun clear(context: Context, database: ModelDbController, grid: InvariantDeviceProfile) {
        val settings = UltimateSettings.get(context)
        if (!settings.enableSmartspace.value || settings.allowWidgetOverlap.value) return
        val items = readItems(database)
        val (inTheWay, others) = items.partition { it.page == FIRST_SCREEN_ID && it.y == 0 && it.x < grid.numSearchContainerColumns }
        if (inTheWay.isEmpty()) return
        Log.i(TAG, "Moving ${inTheWay.size} items")
        val pages = sortedMapOf<Int, GridOccupancy>()
        fun getPage(id: Int) = pages.getOrPut(id) {
            GridOccupancy(grid.numColumns, grid.numRows).apply { if (id == FIRST_SCREEN_ID) markCells(0, 0, grid.numSearchContainerColumns, 1, true) }
        }
        others.filterNot { HiddenPages.isHidden(it.page) }.forEach { getPage(it.page).markCells(it.x, it.y, it.width, it.height, true) }
        getPage(FIRST_SCREEN_ID)
        database.newTransaction().use { transaction ->
            inTheWay.sortedBy { it.x }.forEach { item ->
                val cell = IntArray(2)
                val free = pages.keys.firstOrNull { pages.getValue(it).findVacantCell(cell, item.width, item.height) }
                    ?: (pages.lastKey() + 1).takeIf { getPage(it).findVacantCell(cell, item.width, item.height) }
                    ?: return@forEach
                getPage(free).markCells(cell[0], cell[1], item.width, item.height, true)
                val values = ContentValues().apply {
                    put(Favorites.SCREEN, free)
                    put(Favorites.CELLX, cell[0])
                    put(Favorites.CELLY, cell[1])
                }
                database.update(values, "${Favorites._ID} = ${item.id}", null)
            }
            transaction.commit()
        }
    }

    private fun readItems(database: ModelDbController): List<Item> {
        val columns = arrayOf(Favorites._ID, Favorites.SCREEN, Favorites.CELLX, Favorites.CELLY, Favorites.SPANX, Favorites.SPANY)
        return database.query(columns, "${Favorites.CONTAINER} = ${Favorites.CONTAINER_DESKTOP}", null, null).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(Item(cursor.getInt(0), cursor.getInt(1), cursor.getInt(2), cursor.getInt(3), cursor.getInt(4).coerceAtLeast(1), cursor.getInt(5).coerceAtLeast(1)))
            }
        }
    }
}
