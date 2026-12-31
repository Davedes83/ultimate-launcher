package app.ultimatelauncher.settings.pages

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ultimatelauncher.apps.UsageAccess
import app.ultimatelauncher.drawer.DrawerFolders
import app.ultimatelauncher.folder.FolderOrder
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.AppCheckRow
import app.ultimatelauncher.settings.ui.AppIcon
import app.ultimatelauncher.settings.ui.AppListPage
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.ChoiceRow
import app.ultimatelauncher.settings.ui.GroupTitle
import app.ultimatelauncher.settings.ui.MoreMenu
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.QuestionDialog
import app.ultimatelauncher.settings.ui.ReorderGroup
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.TextDialog
import app.ultimatelauncher.settings.ui.rememberApps
import app.ultimatelauncher.settings.ui.rememberUsageAccess
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R
import kotlinx.coroutines.launch

/** The folders in the app drawer. */
@Composable
fun DrawerFoldersPage() {
    val s = ultimateSettings()
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigation = LocalNavigation.current
    val scope = rememberCoroutineScope()
    val store = DrawerFolders.INSTANCE.get(context)
    val folders by store.all.collectAsStateWithLifecycle()
    var isAdding by remember { mutableStateOf(false) }
    PageFrame(text(R.string.app_drawer_folder)) {
        CardGroup {
            listOfNotNull(
                Triple(s.folderApps, R.string.apps_in_folder_label, R.string.apps_in_folder_description),
                Triple(s.hideSingleAppFolders, R.string.hide_single_app_folders_label, R.string.hide_single_app_folders_description),
                Triple(s.drawerTabs, R.string.drawer_tabs_label, R.string.drawer_tabs_description),
                Triple(s.hideAllTab, R.string.drawer_hide_all_tab, R.string.drawer_hide_all_tab_description).takeIf { s.drawerTabs.asState().value },
            ).forEach { (setting, title, summary) ->
                val isOn = setting.asState().value
                SwitchRow(text(title), isOn, setting::set, summary = text(summary))
            }
            ChoiceRow(s.drawerFolderOrder, text(R.string.folder_order), FolderOrder.options, summary = text(R.string.folder_order_description))
            if (s.drawerFolderOrder.asState().value == FolderOrder.MOST_USED && !rememberUsageAccess()) {
                ActionRow(text(R.string.usage_access_label), { context.startActivity(UsageAccess.requestIntent(context)) }, summary = text(R.string.drawer_sort_usage_access_description))
            }
        }
        CardGroup {
            ActionRow(text(R.string.add_folder), { isAdding = true }, start = { Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary) })
            ActionRow(
                title = text(R.string.drawer_folders_by_category),
                summary = text(R.string.drawer_folders_by_category_description),
                question = text(R.string.drawer_folders_by_category_confirmation),
                onClick = {
                    scope.launch {
                        val count = store.sortByCategory()
                        val done = resources.getQuantityString(R.plurals.drawer_folders_by_category_done, count, count)
                        Toast.makeText(context, done, Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }
        val list = folders.orEmpty()
        if (list.isNotEmpty()) {
            ReorderGroup(list, { it.id }, { store.setOrder(it.map { folder -> folder.id }) }, text(R.string.folders_label)) { folder, handle ->
                val count = folder.apps.size
                SettingRow(
                    title = folder.title,
                    summary = pluralStringResource(R.plurals.apps_count, count, count),
                    end = handle,
                    onClick = { navigation.navigate(Route.DrawerFolder(folder.id)) },
                )
            }
        }
    }
    if (isAdding) {
        TextDialog(
            title = text(R.string.add_folder),
            value = text(R.string.my_folder_label),
            isValid = { it.isNotBlank() },
            onDismiss = { isAdding = false },
            onConfirm = { name -> store.create(name) { navigation.navigate(Route.DrawerFolder(it)) } },
        )
    }
}

/** The apps in one folder, which can be put in another order, and those that can be added to it. */
@Composable
fun DrawerFolderPage(folderId: Int) {
    val navigation = LocalNavigation.current
    val store = DrawerFolders.INSTANCE.get(LocalContext.current)
    val folders by store.all.collectAsStateWithLifecycle()
    val folder = folders?.firstOrNull { it.id == folderId } ?: return
    val all = rememberApps()
    // Saving takes a moment, but a tap has to be seen right away
    var chosen by remember(folder.apps) { mutableStateOf(folder.apps) }
    var isRenaming by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var withOthers by remember { mutableStateOf(false) }

    fun save(apps: List<String>) {
        chosen = apps
        store.setApps(folderId, apps)
    }

    val elsewhere = folders.orEmpty().filter { it.id != folderId }.flatMapTo(mutableSetOf()) { it.apps }
    val inFolder = all?.associateBy { it.id }?.let { apps -> chosen.mapNotNull(apps::get) }.orEmpty()
    AppListPage(
        title = text(R.string.x_with_y_count, folder.title, chosen.size),
        // The chosen ones are above the list, but a search finds them too
        apps = all?.filter { withOthers || it.id !in elsewhere },
        actions = {
            MoreMenu(
                R.string.folder_rename to { isRenaming = true },
                R.string.folder_delete to { isDeleting = true },
                (if (withOthers) R.string.folder_hide_used else R.string.folder_show_used) to { withOthers = !withOthers },
            )
        },
        top = {
            item(key = "chosen") {
                Column(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(16.dp)) {
                    CardGroup {
                        val orders = ultimateSettings().drawerFolderOrders
                        ChoiceRow(text(R.string.folder_order), orders.asState().value[folderId], FolderOrder.optionsForOne, { orders[folderId] = it }, summary = text(R.string.folder_order_drawer_description))
                    }
                    if (inFolder.isNotEmpty()) {
                        ReorderGroup(inFolder, { it.id }, { apps -> save(apps.map { it.id }) }, text(R.string.folder_in_it)) { app, handle ->
                            SettingRow(app.label, start = { AppIcon(app) }, end = handle)
                        }
                    }
                }
            }
            item(key = "all") { GroupTitle(text(R.string.all_apps_label)) }
        },
    ) { app ->
        AppCheckRow(app, app.id in chosen) { save(if (it) chosen + app.id else chosen - app.id) }
    }
    if (isRenaming) {
        TextDialog(
            title = text(R.string.folder_rename),
            value = folder.title,
            isValid = { it.isNotBlank() },
            onDismiss = { isRenaming = false },
            onConfirm = { store.rename(folderId, it) },
        )
    }
    if (isDeleting) {
        QuestionDialog(
            title = text(R.string.folder_delete),
            question = text(R.string.folder_delete_question, folder.title),
            onDismiss = { isDeleting = false },
            onConfirm = {
                navigation.popBackStack()
                store.delete(folderId)
            },
        )
    }
}
