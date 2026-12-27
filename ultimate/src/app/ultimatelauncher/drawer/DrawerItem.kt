package app.ultimatelauncher.drawer

import com.android.launcher3.allapps.BaseAllAppsAdapter
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfoWithIcon

/**
 * A folder between the apps of the app drawer, or the big tile of a category. [key] stays the same
 * when the contents change.
 */
class DrawerItem(val key: String, val folder: FolderInfo, val isTile: Boolean, private val tilesPerRow: Int = 0) : AdapterItem(if (isTile) BaseAllAppsAdapter.VIEW_TYPE_CATEGORY else BaseAllAppsAdapter.VIEW_TYPE_FOLDER) {

    // The launcher changes the pictures inside of the apps
    private val pictures = folder.getContents().map { (it as? ItemInfoWithIcon)?.bitmap }

    override fun getItemsPerRow(appsPerRow: Int) = if (isTile) tilesPerRow else appsPerRow

    override fun isCountedForAccessibility() = true

    override fun isSameAs(other: AdapterItem) = other is DrawerItem && other.viewType == viewType && other.key == key

    override fun isContentSame(other: AdapterItem) = other is DrawerItem &&
        other.folder === folder &&
        other.tilesPerRow == tilesPerRow &&
        other.pictures.size == pictures.size &&
        pictures.indices.all { pictures[it] === other.pictures[it] }
}
