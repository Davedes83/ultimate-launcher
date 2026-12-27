package app.ultimatelauncher.bigitems

import android.view.View
import com.android.launcher3.CellLayout
import com.android.launcher3.Launcher
import com.android.launcher3.celllayout.CellLayoutLayoutParams
import com.android.launcher3.model.data.ItemInfo

/** Gives an icon or folder on the home screen another size. */
object BigItemResizer {

    /** Returns false if the page has no room for this size, even after moving other items. */
    fun resize(launcher: Launcher, view: View, size: BigItemSize): Boolean {
        val workspace = launcher.workspace
        val layout = workspace.getParentCellLayoutForView(view) ?: return false
        val lp = view.layoutParams as? CellLayoutLayoutParams ?: return false
        val info = view.tag as? ItemInfo ?: return false
        if (lp.cellHSpan == size.spanX && lp.cellVSpan == size.spanY) return true

        layout.markCellsAsUnoccupiedForView(view)
        val cell = findCell(layout, view, lp, size)
        if (cell == null) {
            // Else every item goes to the place of its last drag.
            layout.setUseTempCoords(false)
            layout.markCellsAsOccupiedForView(view)
            return false
        }
        lp.cellX = cell.first
        lp.cellY = cell.second
        lp.tmpCellX = cell.first
        lp.tmpCellY = cell.second
        lp.useTmpCoords = false
        lp.cellHSpan = size.spanX
        lp.cellVSpan = size.spanY
        layout.markCellsAsOccupiedForView(view)
        launcher.modelWriter.modifyItemInDatabase(
            info,
            info.container,
            workspace.getCellLayoutId(layout),
            cell.first,
            cell.second,
            size.spanX,
            size.spanY,
        )
        view.requestLayout()
        layout.shortcutsAndWidgets.requestLayout()
        return true
    }

    /** Prefers a place that is free already, and else moves the items around it. */
    private fun findCell(layout: CellLayout, view: View, lp: CellLayoutLayoutParams, size: BigItemSize): Pair<Int, Int>? {
        val places = (0 until size.spanY).flatMap { dy -> (0 until size.spanX).map { dx -> lp.cellX - dx to lp.cellY - dy } }
            .filter { (x, y) -> x >= 0 && y >= 0 && x + size.spanX <= layout.countX && y + size.spanY <= layout.countY }
        places.firstOrNull { (x, y) -> layout.isRegionVacant(x, y, size.spanX, size.spanY) }?.let { return it }
        return places.firstOrNull { (x, y) ->
            layout.createAreaForResize(x, y, size.spanX, size.spanY, view, intArrayOf(0, 1), true)
        }
    }
}
