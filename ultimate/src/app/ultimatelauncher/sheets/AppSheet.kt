package app.ultimatelauncher.sheets

import android.content.pm.LauncherActivityInfo
import android.os.Process
import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.apps.AppUsage
import app.ultimatelauncher.apps.UsageAccess
import app.ultimatelauncher.apps.describe
import app.ultimatelauncher.bigitems.BigItemSheet
import app.ultimatelauncher.drawer.AppCategories
import app.ultimatelauncher.drawer.DrawerGroupSheet
import app.ultimatelauncher.gestures.OpenApp
import app.ultimatelauncher.icons.ShapedIcon
import app.ultimatelauncher.lock.AppLockSwitch
import app.ultimatelauncher.search.AppNicknames
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.pages.IconSwipeRows
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.ValueRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.popup.SystemShortcut
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.PackageManagerHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Everything that the user can change about one app. */
object AppSheet {

    /** @param icon the one that the user has held, with its [item]. */
    fun show(launcher: Launcher, app: AppInfo, item: ItemInfo, icon: View) {
        val key = app.toComponentKey()
        val found = arrayOfNulls<Any>(1)
        val picture = Utilities.loadFullDrawableWithoutTheme(launcher, app, 0, 0, found)?.let(ShapedIcon::of) ?: app.newIcon(launcher)
        val originalName = ((found[0] as? LauncherActivityInfo)?.label ?: app.title)?.toString().orEmpty()
        val isOnHome = item.container != Favorites.CONTAINER_ALL_APPS && !item.isPredictedItem
        HomeSheet.show(launcher) {
            var name by remember { mutableStateOf(UltimateSettings.get(launcher).customAppName[key] ?: originalName) }
            fun changeIcon() {
                close()
                launcher.startActivity(SettingsActivity.createIntent(launcher, Route.ChooseIcon(key.toString())))
            }
            SheetBody(name.ifBlank { originalName }, rememberUsage(key), picture = { SheetPicture(picture, ::changeIcon) }) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SheetTiles(
                        listOfNotNull(
                            SheetTile(R.drawable.ic_shapes, R.string.icon_menu_change_icon, ::changeIcon),
                            SheetTile(R.drawable.ic_item_size, R.string.item_size) { BigItemSheet.show(launcher, icon) }.takeIf { BigItemSheet.isAvailableFor(item, icon) },
                            SheetTile(SystemShortcut.AppInfo.getDrawableId(), R.string.app_info_drop_target_label) {
                                close()
                                PackageManagerHelper.startDetailsActivityForInfo(launcher, app, Utilities.getViewBounds(icon), null)
                            },
                        ),
                    )
                    Names(launcher, key, name, originalName) { name = it }
                    InDrawer(launcher, app)
                    Opening(key, name.ifBlank { originalName })
                    if (isOnHome) IconSwipeRows(key.toString(), key.componentName.packageName)
                }
            }
        }
    }
}

/** Android counts only while the user allows it. */
@Composable
private fun rememberUsage(app: ComponentKey): String? {
    val context = LocalContext.current
    val usage by produceState<AppUsage?>(null) {
        if (app.user != Process.myUserHandle() || !UsageAccess.isGranted(context)) return@produceState
        value = withContext(Dispatchers.IO) { AppUsage.getToday(context)[app.componentName.packageName] ?: AppUsage(0, 0) }
    }
    return usage?.describe()
}

/** Everything written is saved when the sheet closes, because the home screen loads its icons again. */
@Composable
private fun Names(launcher: Launcher, app: ComponentKey, name: String, originalName: String, onChange: (String) -> Unit) {
    val s = ultimateSettings()
    val showsComponent by s.showComponentNames.asState()
    var nicknames by remember { mutableStateOf(AppNicknames.getText(launcher, app)) }
    val lastName by rememberUpdatedState(name)
    val lastNicknames by rememberUpdatedState(nicknames)
    DisposableEffect(Unit) {
        onDispose {
            AppNicknames.setText(launcher, app, lastNicknames)
            val new = lastName.trim().takeIf { it.isNotEmpty() && it != originalName }
            if (new != s.customAppName[app]) {
                s.customAppName[app] = new
                LauncherAppState.getInstance(launcher).model.onAppIconChanged(app.componentName.packageName, app.user)
            }
        }
    }
    CardGroup(footer = if (showsComponent) app.componentName.flattenToString() else null) {
        WritingRow(text(R.string.app_sheet_name), name, onChange, originalName, onReset = if (name == originalName) null else ({ onChange(originalName) }))
        WritingRow(text(R.string.app_nicknames_label), nicknames, { nicknames = it }, text(R.string.app_nicknames_example))
    }
}

@Composable
private fun InDrawer(launcher: Launcher, app: AppInfo) {
    val s = ultimateSettings()
    val hasFolders by s.drawerList.asState()
    val key = app.toComponentKey()
    CardGroup(title = text(R.string.app_drawer_label)) {
        SetSwitch(s.hiddenApps, key.toString(), R.string.hide_from_drawer, R.string.icon_menu_hide_description)
        if (app.user == Process.myUserHandle()) {
            ValueRow(
                title = text(if (hasFolders) R.string.drawer_folder else R.string.category_label),
                value = if (hasFolders) null else text(AppCategories.INSTANCE.get(launcher)[key].title),
                summary = text(if (hasFolders) R.string.app_sheet_folder_description else R.string.app_sheet_category_description),
                canOpen = true,
            ) { DrawerGroupSheet.show(launcher, app) }
        }
    }
}

@Composable
private fun Opening(app: ComponentKey, name: String) {
    val s = ultimateSettings()
    CardGroup(title = text(R.string.app_sheet_opening)) {
        AppLockSwitch(app)
        SetSwitch(s.slowApps, app.componentName.packageName, R.string.app_sheet_pause, R.string.app_sheet_pause_description)
        SetSwitch(s.neverSuggested, app.toString(), R.string.app_sheet_never_suggest, R.string.icon_menu_never_suggest_description)
        if (s.sideDock.asState().value) {
            val items by s.sideDockItems.asState()
            SwitchRow(
                title = text(R.string.app_sheet_panel),
                isOn = items.any { it is OpenApp && it.app == app },
                onChange = { isOn -> s.sideDockItems.set(if (isOn) items + OpenApp(app, name) else items.filterNot { it is OpenApp && it.app == app }) },
                summary = text(R.string.app_sheet_panel_description),
            )
        }
    }
}

/** Whether [item] is one of those in the [setting]. */
@Composable
private fun SetSwitch(setting: Setting<Set<String>>, item: String, title: Int, summary: Int) {
    val all by setting.asState()
    SwitchRow(text(title), item in all, { isOn -> setting.set(if (isOn) all + item else all - item) }, summary = text(summary))
}
