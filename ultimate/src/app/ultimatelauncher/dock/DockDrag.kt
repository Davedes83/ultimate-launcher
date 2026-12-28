package app.ultimatelauncher.dock

import android.view.View
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.CellLayout
import com.android.launcher3.folder.FolderIcon

/**
 * What happens when an icon is dragged over the dock. The other apps make room, because that is what
 * people want there most of the time. A drop only makes a new folder if the user turned that on, or
 * if the dock is full.
 */
object DockDrag {
    private const val NEVER = -1f
    private const val MAKE_ROOM_AFTER = 180

    /** A folder waits longer, so that there is time to reach its middle and drop the app into it. */
    private const val FOLDER_MAKES_ROOM_AFTER = 450

    /** How far from the middle of [target] an icon is dropped into a folder. */
    @JvmStatic
    fun folderRadius(page: CellLayout, target: View?, iconRadius: Float): Float = when {
        target is FolderIcon -> iconRadius * 0.75f
        !page.hasEmptyCell() -> iconRadius
        UltimateSettings.get(page.context).foldersInDock.value -> iconRadius * 0.5f
        else -> NEVER
    }

    /** The time in milliseconds until [target] moves out of the way. */
    @JvmStatic
    fun makeRoomDelay(target: View?): Int = if (target is FolderIcon) FOLDER_MAKES_ROOM_AFTER else MAKE_ROOM_AFTER
}
