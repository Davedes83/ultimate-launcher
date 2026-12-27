package app.ultimatelauncher.grid

import app.ultimatelauncher.ease.EaseSize
import app.ultimatelauncher.settings.UltimateSettings

/** How many icons fit on a page of the home screen, and next to each other in the dock. */
data class HomeGrid(val rows: Int, val columns: Int, val dock: Int) {
    /** The database with the icons. A change of the grid makes a new one out of the old one. */
    val databaseName get() = "launcher_${rows}_${columns}_$dock.db"

    companion object {
        private val NAME = Regex("""launcher_(\d+)_(\d+)_(\d+)\.db""")

        /** Null if the [databaseName] is one of older versions. */
        fun find(databaseName: String): HomeGrid? {
            val (rows, columns, dock) = NAME.matchEntire(databaseName)?.destructured ?: return null
            return HomeGrid(rows.toInt(), columns.toInt(), dock.toInt())
        }

        fun of(settings: UltimateSettings) = HomeGrid(settings.workspaceRows.value, settings.workspaceColumns.value, settings.hotseatColumns.value)
    }
}

/**
 * How large the names of the apps are, compared to the normal size. They are 0 without names.
 *
 * @param textScale how much larger all text is in Android.
 */
data class NameSizes(
    private val homeScreen: Float,
    private val folders: Float,
    private val ease: EaseSize = EaseSize.NORMAL,
    private val textScale: Float = 1f,
) {

    /** For the title of an open folder, compared to the normal size. */
    val folderTitle get() = ease.enlarge(folders)

    /** Returns the size in pixels of names that have [room] pixels next to each other. */
    fun forHomeScreen(normal: Int, room: Int) = find(homeScreen, normal, room)

    fun inFolder(normal: Int, room: Int) = find(folders, normal, room)

    private fun find(chosen: Float, normal: Int, room: Int) = if (normal == 0) 0 else ease.enlargeNames(normal.toFloat(), chosen, room.toFloat(), textScale).toInt()

    companion object {
        @JvmField
        val NONE = NameSizes(0f, 0f)

        @JvmStatic
        fun of(settings: UltimateSettings, textScale: Float) = NameSizes(
            homeScreen = if (settings.showIconLabelsOnHomeScreen.value) settings.homeIconLabelSizeFactor.value else 0f,
            folders = if (settings.showIconLabelsOnHomeScreenFolder.value) settings.homeIconLabelFolderSizeFactor.value else 0f,
            ease = settings.easeSize.value,
            textScale = textScale,
        )
    }
}
