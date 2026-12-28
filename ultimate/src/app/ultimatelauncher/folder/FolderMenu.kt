package app.ultimatelauncher.folder

import androidx.compose.runtime.remember
import app.ultimatelauncher.bigitems.BigItemSheet
import app.ultimatelauncher.popup.HeldItemMenu
import app.ultimatelauncher.popup.HeldItemMenu.option
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.sheets.FolderSheet
import app.ultimatelauncher.sheets.HomeSheet
import app.ultimatelauncher.sheets.SheetBody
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
            option(launcher, R.string.move_into_folder, R.drawable.ic_folder) { showPlaces(launcher, icon) }
                .takeIf { InnerFolders.findPlaces(launcher, icon.mInfo).isNotEmpty() },
        )
        val menu = HeldItemMenu.show(launcher, icon, options) ?: return null
        return MoveCondition(icon, menu)
    }

    /** Lets the user choose the folder that this one goes into. */
    private fun showPlaces(launcher: Launcher, icon: FolderIcon) = HomeSheet.show(launcher) {
        val places = remember { InnerFolders.findPlaces(launcher, icon.mInfo) }
        SheetBody(text(R.string.move_into_folder)) {
            CardGroup {
                places.forEach { place ->
                    SettingRow(
                        title = place.mInfo.title?.toString().orEmpty().ifBlank { text(R.string.unnamed_folder) },
                        summary = place.mInfo.getAppContents().mapNotNull { it.title }.joinToString(", "),
                        onClick = {
                            InnerFolders.move(launcher, icon, place)
                            close()
                        },
                    )
                }
            }
        }
    }

    private class MoveCondition(private val icon: FolderIcon, menu: AbstractFloatingView) : HeldItemMenu.MoveCondition(icon, menu) {

        override fun onPreDragStart(dragObject: DragObject) = icon.setIconVisible(false)

        override fun onPreDragEnd(dragObject: DragObject, dragStarted: Boolean) {
            icon.setIconVisible(true)
            super.onPreDragEnd(dragObject, dragStarted)
        }
    }
}
