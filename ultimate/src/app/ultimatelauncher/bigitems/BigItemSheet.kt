package app.ultimatelauncher.bigitems

import android.view.View
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.sheets.HomeSheet
import app.ultimatelauncher.sheets.SheetBody
import com.android.launcher3.BubbleTextView
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.model.data.AppPairInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo

/** Lets the user choose how many cells of the home screen an icon or a folder takes up. */
object BigItemSheet {

    fun isAvailableFor(info: ItemInfo, view: View?) = view != null &&
        info.container == Favorites.CONTAINER_DESKTOP &&
        BigItems.canBeBig(info) &&
        info !is AppPairInfo

    fun show(launcher: Launcher, view: View) {
        val info = view.tag as? ItemInfo ?: return
        HomeSheet.show(launcher) {
            var size by remember { mutableStateOf(BigItemSize.of(info)) }
            var hasShortcuts by remember { mutableStateOf(info !is WorkspaceItemInfo || info.options and BigItems.FLAG_HIDE_SHORTCUTS == 0) }
            SheetBody(text(R.string.item_size), text(R.string.item_size_sheet_description)) {
                SizeChoice(
                    selected = size,
                    onSelect = {
                        if (BigItemResizer.resize(launcher, view, it)) {
                            size = it
                        } else {
                            Toast.makeText(launcher, R.string.item_size_no_room, Toast.LENGTH_LONG).show()
                        }
                    },
                )
                AnimatedVisibility(info is WorkspaceItemInfo && info.itemType == Favorites.ITEM_TYPE_APPLICATION && size != BigItemSize.NORMAL) {
                    CardGroup(Modifier.padding(top = 16.dp)) {
                        SwitchRow(
                            title = text(R.string.item_size_shortcuts),
                            isOn = hasShortcuts,
                            onChange = {
                                hasShortcuts = it
                                showShortcuts(launcher, info as WorkspaceItemInfo, view, it)
                            },
                            summary = text(R.string.item_size_shortcuts_description),
                        )
                    }
                }
            }
        }
    }

    private fun showShortcuts(launcher: Launcher, info: WorkspaceItemInfo, view: View, isOn: Boolean) {
        info.options = if (isOn) info.options and BigItems.FLAG_HIDE_SHORTCUTS.inv() else info.options or BigItems.FLAG_HIDE_SHORTCUTS
        launcher.modelWriter.updateItemInDatabase(info)
        (view as? BubbleTextView)?.updateBigIcon()
    }

    @Composable
    private fun SizeChoice(selected: BigItemSize, onSelect: (BigItemSize) -> Unit, modifier: Modifier = Modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
        ) {
            BigItemSize.entries.forEach { size ->
                val isSelected = size == selected
                val border = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.large)
                        .border(if (isSelected) 2.dp else 1.dp, border, MaterialTheme.shapes.large)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(size) })
                        .padding(vertical = 16.dp, horizontal = 8.dp),
                ) {
                    SizePicture(size)
                    Text(
                        text = text(size.label),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
    }

    /** Shows how many of four cells the item takes up. */
    @Composable
    private fun SizePicture(size: BigItemSize, modifier: Modifier = Modifier) {
        val filled = MaterialTheme.colorScheme.primary
        val empty = MaterialTheme.colorScheme.surfaceVariant
        Canvas(modifier = modifier.widthIn(max = 48.dp).aspectRatio(1f)) {
            val gap = this.size.width * 0.08f
            val cell = (this.size.width - gap) / 2
            val radius = CornerRadius(cell * 0.3f)
            repeat(4) {
                val offset = Offset((it % 2) * (cell + gap), (it / 2) * (cell + gap))
                drawRoundRect(empty, offset, Size(cell, cell), radius)
            }
            val itemSize = Size(cell * size.spanX + gap * (size.spanX - 1), cell * size.spanY + gap * (size.spanY - 1))
            drawRoundRect(filled, Offset.Zero, itemSize, radius)
        }
    }
}
