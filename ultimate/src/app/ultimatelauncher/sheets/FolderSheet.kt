package app.ultimatelauncher.sheets

import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.bigitems.BigItemSheet
import app.ultimatelauncher.folder.FolderCover
import app.ultimatelauncher.folder.FolderOrder
import app.ultimatelauncher.folder.FolderSorting
import app.ultimatelauncher.gestures.IconSwipe
import app.ultimatelauncher.settings.pages.IconSwipeRows
import app.ultimatelauncher.settings.pages.pickWidget
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.ChoiceRow
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.widgets.popup.FolderWidgetView
import app.ultimatelauncher.widgets.popup.PopupWidgets
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import kotlinx.coroutines.launch

/** Everything that the user can change about one folder on the home screen. */
object FolderSheet {

    fun show(launcher: Launcher, icon: FolderIcon) = HomeSheet.show(launcher) {
        val folder = icon.mInfo
        val oldName = folder.title?.toString().orEmpty()
        var name by remember { mutableStateOf(oldName) }
        var hasCover by remember { mutableStateOf(FolderCover.isOn(folder) && icon.outerFolder == null) }
        var order by remember { mutableStateOf(FolderOrder.of(folder)) }
        val lastName by rememberUpdatedState(name)
        DisposableEffect(Unit) {
            onDispose {
                if (lastName == oldName) return@onDispose
                folder.setTitle(lastName, launcher.modelWriter)
                icon.onTitleChanged(lastName)
                icon.folder?.reapplyItemInfo()
            }
        }
        val picture = remember(hasCover, order) { loadPicture(launcher, folder, hasCover) }
        SheetBody(name.ifBlank { text(R.string.unnamed_folder) }, picture = { SheetPicture(picture) }) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (BigItemSheet.isAvailableFor(folder, icon)) {
                    SheetTiles(listOf(SheetTile(R.drawable.ic_item_size, R.string.item_size) { BigItemSheet.show(launcher, icon) }))
                }
                CardGroup {
                    WritingRow(text(R.string.app_sheet_name), name, { name = it }, text(R.string.unnamed_folder))
                    // Inside of another folder, it always looks like a folder
                    if (icon.outerFolder == null) SwitchRow(
                        title = text(R.string.folder_cover),
                        isOn = hasCover,
                        onChange = {
                            hasCover = it
                            folder.setOption(FolderInfo.FLAG_COVER_MODE, it, launcher.modelWriter)
                            icon.updateCoverMode()
                        },
                        summary = text(R.string.folder_cover_description),
                    )
                    ChoiceRow(
                        title = text(R.string.folder_order),
                        value = order,
                        options = FolderOrder.optionsForOne,
                        onChoose = {
                            order = it
                            FolderOrder.set(folder, it, launcher.modelWriter)
                            FolderSorting.update(icon)
                        },
                    )
                    WidgetRow(launcher, folder)
                }
                if (icon.outerFolder == null) IconSwipeRows(IconSwipe.getFolderItem(folder.id), opensFolder = hasCover)
            }
        }
    }

    private fun loadPicture(launcher: Launcher, folder: FolderInfo, hasCover: Boolean): Drawable? {
        if (hasCover) return (FolderSorting.sort(launcher, folder).firstOrNull() as? WorkspaceItemInfo)?.newIcon(launcher)
        val size = launcher.deviceProfile.folderIconSizePx
        val picture = Utilities.loadFullDrawableWithoutTheme(launcher, folder, size, size, arrayOfNulls(1))
        // It would be cut to the shape of icons
        return if (picture is AdaptiveIconDrawable) LayerDrawable(arrayOf(picture.background, picture.foreground)) else picture
    }
}

/** The widget that is shown with the open folder. */
@Composable
private fun WidgetRow(launcher: Launcher, info: FolderInfo) {
    val folder = info.id
    val scope = rememberCoroutineScope()
    val widgets = remember { PopupWidgets.getInstance(launcher) }
    var widget by remember { mutableStateOf(FolderWidgetView.getWidget(launcher, folder)) }
    val name = remember(widget) { widget?.let(widgets.host::findProvider)?.loadLabel(launcher.packageManager) }

    fun choose() {
        scope.launch {
            val chosen = pickWidget(launcher, info.getAppContents().mapNotNull { it.targetPackage }.distinct(), isFolder = true)?.widget ?: return@launch
            if (widgets.getWidgetId(chosen) == null) {
                val info = widgets.host.findProvider(chosen) ?: return@launch
                widgets.addWidget(launcher, chosen, info) ?: return@launch
            }
            FolderWidgetView.setWidget(launcher, folder, chosen)
            widget = chosen
        }
    }

    fun remove() {
        FolderWidgetView.setWidget(launcher, folder, null)
        widget = null
    }

    SettingRow(
        title = text(R.string.folder_widget_label),
        summary = name ?: text(R.string.folder_widget_description),
        end = if (widget == null) null else ({ IconButton(::remove) { Icon(Icons.Rounded.Close, text(R.string.folder_widget_remove)) } }),
        onClick = ::choose,
    )
}
