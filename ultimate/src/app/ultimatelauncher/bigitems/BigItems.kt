package app.ultimatelauncher.bigitems

import android.graphics.Rect
import android.view.View
import androidx.annotation.StringRes
import com.android.launcher3.DeviceProfile
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.celllayout.CellLayoutLayoutParams
import com.android.launcher3.model.data.AppPairInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo

/** The sizes that an app or folder on the home screen can have, in cells. */
enum class BigItemSize(val spanX: Int, val spanY: Int, @StringRes val label: Int) {
    NORMAL(1, 1, R.string.item_size_normal),
    WIDE(2, 1, R.string.item_size_wide),
    TALL(1, 2, R.string.item_size_tall),
    LARGE(2, 2, R.string.item_size_large),
    ;

    companion object {
        fun of(info: ItemInfo) = entries.firstOrNull { it.spanX == info.spanX && it.spanY == info.spanY } ?: NORMAL
    }
}

/** An icon or folder view that can fill several cells. */
interface BigItemView {
    /** [card] is the area inside this view that the icon fills, or null at the normal size. */
    fun setCard(card: Rect?)
}

object BigItems {

    /** Set in the options of an app whose shortcuts should not be shown in its big icon. */
    const val FLAG_HIDE_SHORTCUTS = 1 shl 8

    private const val MAX_SPAN = 2

    /** Only items on a home page can be big: a size left over from there is ignored elsewhere. */
    @JvmStatic
    fun spanFor(container: Int, span: Int): Int = if (container == Favorites.CONTAINER_DESKTOP) span.coerceIn(1, MAX_SPAN) else 1

    @JvmStatic
    fun isBig(info: ItemInfo?): Boolean = canBeBig(info) && (info!!.spanX > 1 || info.spanY > 1)

    @JvmStatic
    fun isBig(view: View?): Boolean = isBig(view?.tag as? ItemInfo)

    @JvmStatic
    fun canBeBig(info: ItemInfo?): Boolean = info is WorkspaceItemInfo || info is FolderInfo || info is AppPairInfo

    /**
     * Returns the area inside a big item's view that its icon fills. The edges line up with the
     * normal icons in the cells around it.
     */
    @JvmStatic
    fun getCard(
        profile: DeviceProfile,
        lp: CellLayoutLayoutParams,
        cellWidth: Int,
        cellHeight: Int,
        contentHeight: Int,
    ): Rect {
        val iconSize = profile.iconSizePx
        val marginX = ((cellWidth - iconSize) / 2).coerceAtLeast(0)
        val top = if (profile.cellYPaddingPx >= 0 && !profile.iconCenterVertically) {
            profile.cellYPaddingPx
        } else {
            ((cellHeight - contentHeight) / 2).coerceAtLeast(0)
        }
        val bottomMargin = (cellHeight - top - iconSize).coerceAtLeast(0)
        return Rect(marginX, top, lp.width - marginX, lp.height - bottomMargin)
    }

    /** The space between the edge of the icon area and the visible icon. */
    fun getInset(profile: DeviceProfile): Float = (profile.iconSizePx - profile.folderIconSizePx) / 2f

    fun getCornerRadius(profile: DeviceProfile, width: Float, height: Float): Float = (profile.iconSizePx * 0.4f).coerceAtMost(minOf(width, height) / 2)
}
