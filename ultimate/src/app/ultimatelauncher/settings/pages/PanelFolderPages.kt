package app.ultimatelauncher.settings.pages

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import app.ultimatelauncher.gestures.Action
import app.ultimatelauncher.gestures.OpenApp
import app.ultimatelauncher.gestures.PanelFolder
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.AppChoicePage
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.ReorderGroup
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.TextRow
import app.ultimatelauncher.settings.ui.rememberApps
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import app.ultimatelauncher.sidedock.SideDockIcons
import com.android.launcher3.R
import com.android.launcher3.util.ComponentKey

private fun List<Action>.findFolder(id: Int) = firstNotNullOfOrNull { action -> (action as? PanelFolder)?.takeIf { it.id == id } } ?: PanelFolder(id, "", emptyList())

/** A new folder is in the panel as soon as it has a name or an app. */
private fun Setting<List<Action>>.change(id: Int, change: (PanelFolder) -> PanelFolder) {
    val changed = change(value.findFolder(id))
    fun isThis(action: Action) = action is PanelFolder && action.id == id
    set(if (value.any(::isThis)) value.map { if (isThis(it)) changed else it } else value + changed)
}

/** A folder that is only in the dynamic panel. */
@Composable
fun PanelFolderPage(id: Int) {
    val setting = ultimateSettings().sideDockItems
    val items by setting.asState()
    val folder = items.findFolder(id)
    val context = LocalContext.current
    val navigation = LocalNavigation.current
    PageFrame(folder.getName(context)) {
        CardGroup {
            TextRow(text(R.string.app_sheet_name), folder.name, { name -> setting.change(id) { it.copy(name = name) } }, placeholder = text(R.string.unnamed_folder))
            ActionRow(text(R.string.side_dock_choose_apps), onClick = { navigation.navigate(Route.PanelFolderApps(id)) })
            if (folder in items) {
                ActionRow(text(R.string.side_dock_own_icon), onClick = { context.startActivity(SettingsActivity.createIntent(context, Route.ChooseIcon(IconTarget.PanelEntry(SideDockIcons.getKey(folder)).toString()))) })
            }
        }
        if (folder.apps.isNotEmpty()) {
            ReorderGroup(
                items = folder.apps,
                key = { it.app.toString() },
                onReorder = { apps -> setting.change(id) { it.copy(apps = apps) } },
                title = text(R.string.side_dock_folder_contents),
            ) { app, handle ->
                SettingRow(
                    title = app.name,
                    start = { ActionPicture(app) },
                    end = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton({ setting.change(id) { it.copy(apps = it.apps - app) } }) { Icon(painterResource(R.drawable.ic_close), text(R.string.widget_stack_remove, app.name)) }
                            handle()
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun PanelFolderAppsPage(id: Int) {
    val setting = ultimateSettings().sideDockItems
    val items by setting.asState()
    val apps = rememberApps()
    AppChoicePage(
        title = text(R.string.side_dock_choose_apps),
        chosen = items.findFolder(id).apps.mapTo(mutableSetOf()) { it.app.toString() },
        onChange = { chosen -> setting.change(id) { it.copy(apps = it.apps.change(chosen, apps.orEmpty().associate { app -> app.id to app.label })) } },
    )
}

/** Keeps the order of those that are still [chosen]. New ones come after them. */
internal fun List<OpenApp>.change(chosen: Set<String>, names: Map<String, String>): List<OpenApp> {
    val kept = filter { it.app.toString() in chosen }
    val before = kept.mapTo(mutableSetOf()) { it.app.toString() }
    return kept + chosen.filter { it !in before }.mapNotNull { id -> ComponentKey.fromString(id)?.let { OpenApp(it, names[id].orEmpty()) } }
}
