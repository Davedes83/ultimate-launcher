package app.ultimatelauncher.drawer

import android.graphics.Rect
import android.graphics.RectF
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.sheets.HomeSheet
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.logging.StatsLogManager.LauncherEvent
import com.android.launcher3.model.data.AppInfo as DrawerApp
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.views.OptionsPopupView
import com.android.launcher3.views.OptionsPopupView.OptionItem
import kotlinx.coroutines.launch

/** The menus of folders and categories in the app drawer. */
object DrawerMenus {

    fun show(launcher: Launcher, icon: FolderIcon): Boolean {
        val folder = icon.mInfo
        val isOwn = folder.id != ItemInfo.NO_ID
        val category = if (isOwn) null else AppCategory.entries.firstOrNull { launcher.getString(it.title) == folder.title }
        val bounds = Rect().also { launcher.dragLayer.getDescendantRectRelativeToSelf(icon, it) }
        val items = buildList {
            if (isOwn) {
                add(item(launcher, R.string.folder_rename, R.drawable.ic_edit) { HomeSheet.show(launcher) { RenameFolder(folder, ::close) } })
                add(item(launcher, R.string.drawer_folder_apps, R.drawable.ic_category) { launcher.startActivity(SettingsActivity.createIntent(launcher, Route.DrawerFolder(folder.id))) })
            }
            if (category != null) {
                add(item(launcher, R.string.drawer_folder_apps, R.drawable.ic_category) { launcher.startActivity(SettingsActivity.createIntent(launcher, Route.Category(category.name))) })
            }
            if (!UltimateSettings.get(launcher).lockHomeScreen.value) add(item(launcher, R.string.drawer_folder_to_home, R.drawable.ic_home_pin) { addToHome(launcher, folder) })
            if (isOwn) add(item(launcher, R.string.folder_delete, R.drawable.ic_delete) { HomeSheet.show(launcher) { DeleteFolder(folder, ::close) } })
        }
        return OptionsPopupView.show<Launcher>(launcher, RectF(bounds), items, true) != null
    }

    private fun item(launcher: Launcher, @StringRes label: Int, @DrawableRes icon: Int, onClick: () -> Unit) = OptionItem(launcher, label, icon, LauncherEvent.IGNORE) {
        onClick()
        true
    }

    private fun addToHome(launcher: Launcher, folder: FolderInfo) {
        val apps = folder.getContents().filterIsInstance<DrawerApp>()
        launcher.lifecycleScope.launch {
            HomeFolders.add(launcher.applicationContext) { listOf((folder.title ?: "") to apps) }
            Toast.makeText(launcher, R.string.drawer_folder_on_home, Toast.LENGTH_SHORT).show()
        }
    }
}
