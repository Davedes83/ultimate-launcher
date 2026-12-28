package app.ultimatelauncher.folder

import app.ultimatelauncher.bigitems.BigItemSheet
import app.ultimatelauncher.popup.HeldItemMenu
import app.ultimatelauncher.popup.HeldItemMenu.option
import app.ultimatelauncher.sheets.FolderSheet
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.DropTarget.DragObject
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.dragndrop.DragOptions.PreDragCondition
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.model.data.ItemInfo

/** The menu of a folder on the home screen, which opens when it's held. */
object FolderMenu {

    /** Returns when the folder starts to move with the finger instead, or null if it has no menu. */
    @JvmStatic
    fun show(icon: FolderIcon): PreDragCondition? {
        // Those in the app drawer have another menu
        if (icon.mInfo.container == ItemInfo.NO_ID) return null
        val launcher = Launcher.getLauncher(icon.context)
        val options = listOfNotNull(
            option(launcher, R.string.action_customize, R.drawable.ic_edit) { FolderSheet.show(launcher, icon) },
            option(launcher, R.string.item_size, R.drawable.ic_item_size) { BigItemSheet.show(launcher, icon) }
                .takeIf { BigItemSheet.isAvailableFor(icon.mInfo, icon) },
        )
        val menu = HeldItemMenu.show(launcher, icon, options) ?: return null
        return MoveCondition(icon, menu)
    }

    private class MoveCondition(private val icon: FolderIcon, menu: AbstractFloatingView) : HeldItemMenu.MoveCondition(icon, menu) {

        override fun onPreDragStart(dragObject: DragObject) = icon.setIconVisible(false)

        override fun onPreDragEnd(dragObject: DragObject, dragStarted: Boolean) {
            icon.setIconVisible(true)
            super.onPreDragEnd(dragObject, dragStarted)
        }
    }
}
