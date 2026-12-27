package app.ultimatelauncher.grid

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.annotation.WorkerThread
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.model.DeviceGridState
import com.android.launcher3.provider.LauncherDbUtils
import com.android.launcher3.widget.WidgetManagerHelper

/** Moves the home screen into a new grid, which has a database of its own. */
class GridChange(private val context: Context, private val profile: InvariantDeviceProfile) {
    private val settings = UltimateSettings.get(context)
    private val dockRows = settings.hotseatRows.value.coerceIn(1, 2)
    private val dock = profile.run {
        val shownSlots = numShownHotseatIcons * dockRows
        // The dock of an unfolded phone can have more columns than the one that's in use now
        if (numDatabaseHotseatIcons % shownSlots == 0) DockShape(numShownHotseatIcons, dockRows, numDatabaseHotseatIcons / shownSlots) else DockShape(numDatabaseHotseatIcons, 1, 1)
    }

    /** Copies everything from the [old] database to the [new] one. Whatever is in there already gets lost. */
    @WorkerThread
    fun run(old: SQLiteDatabase, new: SQLiteDatabase, oldGrid: DeviceGridState) {
        LauncherDbUtils.copyTable(old, Favorites.TABLE_NAME, new, Favorites.TABLE_NAME, context)
        LauncherDbUtils.SQLiteTransaction(new).use { transaction ->
            // Databases of older versions don't have these numbers in their names
            val before = HomeGrid.find(oldGrid.dbFile) ?: HomeGrid(oldGrid.rows, oldGrid.columns, oldGrid.numHotseat.coerceAtLeast(1))
            val items = readItems(new, before)
            val moved = createArranger().arrange(items)
            Log.i(TAG, "$oldGrid -> ${profile.dbFile}: ${moved.size} items")
            moved.forEach { new.update(Favorites.TABLE_NAME, it.toValues(), "${Favorites._ID} = ${it.id}", null) }
            transaction.commit()
        }
    }

    private fun createArranger(): GridArranger {
        val hasGlance = settings.enableSmartspace.value && !settings.allowWidgetOverlap.value
        return GridArranger(profile.numColumns, profile.numRows, if (hasGlance) profile.numSearchContainerColumns else 0, dock)
    }

    private fun readItems(database: SQLiteDatabase, before: HomeGrid): List<GridItem> {
        val containers = "${Favorites.CONTAINER} IN (${Favorites.CONTAINER_DESKTOP}, ${Favorites.CONTAINER_HOTSEAT})"
        return database.query(Favorites.TABLE_NAME, COLUMNS, containers, null, null, null, null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(readItem(cursor, before)) }
        }
    }

    private fun readItem(cursor: Cursor, before: HomeGrid): GridItem {
        val screen = cursor.getInt(2)
        val item = GridItem(cursor.getInt(0), screen, cursor.getInt(3), cursor.getInt(4), cursor.getInt(5).coerceAtLeast(1), cursor.getInt(6).coerceAtLeast(1))
        if (cursor.getInt(1) == Favorites.CONTAINER_HOTSEAT) {
            val oldDock = DockShape(before.dock, dockRows, 1)
            val slot = screen % oldDock.slotsPerPage
            return item.copy(page = screen / oldDock.slotsPerPage, x = slot % oldDock.columns, y = slot / oldDock.columns, isInDock = true)
        }
        val isWidget = cursor.getInt(7) == Favorites.ITEM_TYPE_APPWIDGET
        return if (isWidget) item.withWidgetSize(cursor.getInt(8), cursor.getString(9), before) else item
    }

    private fun GridItem.withWidgetSize(widgetId: Int, provider: String?, before: HomeGrid): GridItem {
        val name = provider?.let(ComponentName::unflattenFromString) ?: return this
        val sizes = WidgetManagerHelper(context).getLauncherAppWidgetInfo(widgetId, name)?.minSpans ?: return this
        // Without a size, the widget can't be resized in this direction. The user may have made it smaller than it wants.
        val sized = copy(minWidth = if (sizes.x > 0) minOf(sizes.x, width) else width, minHeight = if (sizes.y > 0) minOf(sizes.y, height) else height)
        // One from edge to edge stays like that
        return if (width == before.columns && sizes.x in 1..profile.numColumns) sized.copy(width = profile.numColumns) else sized
    }

    private fun GridItem.toValues() = ContentValues().apply {
        put(Favorites.CONTAINER, if (isInDock) Favorites.CONTAINER_HOTSEAT else Favorites.CONTAINER_DESKTOP)
        put(Favorites.SCREEN, if (isInDock) page * dock.slotsPerPage + y * dock.columns + x else page)
        put(Favorites.CELLX, x)
        put(Favorites.CELLY, y)
        put(Favorites.SPANX, width)
        put(Favorites.SPANY, height)
    }

    private companion object {
        const val TAG = "GridChange"
        val COLUMNS = arrayOf(
            Favorites._ID, Favorites.CONTAINER, Favorites.SCREEN, Favorites.CELLX, Favorites.CELLY, Favorites.SPANX, Favorites.SPANY,
            Favorites.ITEM_TYPE, Favorites.APPWIDGET_ID, Favorites.APPWIDGET_PROVIDER,
        )
    }
}
