package app.ultimatelauncher.grid

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.util.TypedValue
import app.ultimatelauncher.findApp
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.InvariantDeviceProfile.GridOption
import com.android.launcher3.InvariantDeviceProfile.TYPE_MULTI_DISPLAY
import com.android.launcher3.R
import java.io.File

/**
 * Brings the sizes that the user chose into the ones of Launcher3, which only knows a few fixed grids. Everything that
 * depends on the grid, like the space around icons, comes from the fixed one that is closest to the user's.
 */
class GridSettings private constructor(private val app: Context) {
    private val settings = UltimateSettings.get(app)

    /** The grid that the user chose. */
    val grid get() = HomeGrid.of(settings)

    /** Which ones there are depends on the kind of device. */
    private fun readFixedGrids() = InvariantDeviceProfile.parseAllGridOptions(app)

    /** The name of the smallest fixed grid with room for [grid]. */
    fun findName(grid: HomeGrid): String {
        val fixed = readFixedGrids()
        return (fixed.firstOrNull { it.numRows >= grid.rows && it.numColumns >= grid.columns } ?: fixed.last()).name
    }

    /** Another app chose a fixed grid, for example the one for wallpapers. */
    fun useFixedGrid(name: String) {
        val grid = readFixedGrids().firstOrNull { it.name == name } ?: return
        settings.workspaceRows.set(grid.numRows)
        settings.workspaceColumns.set(grid.numColumns)
        settings.hotseatColumns.set(grid.numHotseatIcons)
    }

    /**
     * Changes the [profile], which has the sizes of the [fixed] grid. A picture of a dock that isn't chosen yet has its
     * own [unfoldedDock]. The [resources] already know the size of the text and the screen, also when they just changed.
     */
    fun apply(profile: InvariantDeviceProfile, fixed: GridOption, unfoldedDock: Int?, resources: Resources) = with(profile) {
        numFolderRows[InvariantDeviceProfile.INDEX_DEFAULT] = settings.folderRows.get(fixed)
        numFolderColumns[InvariantDeviceProfile.INDEX_DEFAULT] = settings.folderColumns.get(fixed)
        numAllAppsColumns = settings.drawerColumns.get(fixed)
        numAllAppsColumnsSideways = settings.drawerColumnsSideways.get(fixed)
        numDatabaseAllAppsColumns = maxOf(numAllAppsColumns, numAllAppsColumnsSideways)

        // A foldable has two screens with the same icons, so there has to be room for those of the larger one
        if (InvariantDeviceProfile.deviceType == TYPE_MULTI_DISPLAY) {
            val largeDock = unfoldedDock ?: settings.hotseatColumnsUnfolded.value
            numShownHotseatIcons = minOf(settings.hotseatColumns.value, largeDock)
            numDatabaseHotseatIcons = largeDock
            numDatabaseAllAppsColumns = maxOf(numAllAppsColumns, settings.drawerColumnsUnfolded.get(fixed))
        }
        val allDockIcons = numShownHotseatIcons * settings.hotseatRows.value.coerceIn(1, MAX_DOCK_ROWS) * settings.dockPages.value.coerceIn(1, MAX_DOCK_PAGES)
        numDatabaseHotseatIcons = maxOf(numDatabaseHotseatIcons, allDockIcons)

        val ease = settings.easeSize.value
        iconSize.multiply(ease.enlarge(settings.homeIconSizeFactor.value))
        // The drawer is as wide as the screen, except for the space at its sides
        val metrics = resources.displayMetrics
        val room = resources.configuration.smallestScreenWidthDp * metrics.density * WIDTH_OF_DRAWER / numAllAppsColumns
        fun FloatArray.multiply(unit: Int, enlarge: (Float) -> Float) = TypedValue.applyDimension(unit, first(), metrics).let { normal -> multiply(enlarge(normal) / normal) }
        allAppsIconSize.multiply(TypedValue.COMPLEX_UNIT_DIP) { ease.enlargeIcons(it, settings.drawerIconSizeFactor.value, room) }
        val nameSize = if (settings.showIconLabelsInDrawer.value) settings.drawerIconLabelSizeFactor.value else 0f
        val roomForNames = room - 2 * resources.getDimension(R.dimen.dynamic_grid_cell_padding_x)
        allAppsIconTextSize.multiply(TypedValue.COMPLEX_UNIT_SP) { ease.enlargeNames(it, nameSize, roomForNames, resources.configuration.fontScale) }
    }

    /** There is one size for each way to hold the phone. */
    private fun FloatArray.multiply(factor: Float) = indices.forEach { this[it] *= factor }

    /** The ones of other grids, whose icons are already in the current one. */
    fun removeOldDatabases() {
        val current = InvariantDeviceProfile.INSTANCE.get(app).dbFile
        val files = app.getDatabasePath(current).parentFile?.listFiles().orEmpty()
        files.filter { it.name.startsWith("launcher") && !it.name.startsWith(current) }.forEach(File::delete)
    }

    companion object {
        private const val WIDTH_OF_DRAWER = 0.93f
        private const val MAX_DOCK_ROWS = 2
        private const val MAX_DOCK_PAGES = 5

        // It's the context of the whole app
        @SuppressLint("StaticFieldLeak")
        private var instance: GridSettings? = null

        @JvmStatic
        @Synchronized
        fun get(context: Context): GridSettings = instance ?: GridSettings(context.findApp()).also { instance = it }
    }
}
