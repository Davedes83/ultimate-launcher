package app.ultimatelauncher.dock

import com.android.launcher3.folder.ClippedFolderIconLayoutRule.ICON_OVERLAP_FACTOR
import kotlin.math.ceil
import kotlin.math.max

object DockCell {
    /** Folders are larger than icons, and everything has to be large enough for a finger. All in pixels. */
    @JvmStatic
    fun getHeight(iconSize: Int, nameHeight: Int, hasNames: Boolean, smallest: Int): Int {
        val folder = ceil(iconSize * 2 * ICON_OVERLAP_FACTOR).toInt() - iconSize / 2
        return max(if (hasNames) folder + nameHeight else folder, smallest)
    }
}
