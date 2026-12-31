package app.ultimatelauncher.settings.pages

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.drawer.DrawerFolders
import app.ultimatelauncher.gestures.OpenFolder
import app.ultimatelauncher.modes.ModesDatabase.Companion.readItems
import app.ultimatelauncher.pages.HiddenPages
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.ui.GroupTitle
import app.ultimatelauncher.settings.ui.ListPageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.cardItems
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** @property apps what tells folders without a name apart. */
private class FolderEntry(val action: OpenFolder, val apps: String)

private class FolderGroup(val title: Int, val folders: List<FolderEntry>)

/** Lets the user choose a folder. Null if they went back. */
suspend fun pickFolder(activity: Activity) = pickAction(activity, SettingsActivity.createIntent(activity, Route.PickFolder)) as? OpenFolder

@Composable
fun PickFolderPage() {
    val context = LocalContext.current
    val activity = context as Activity
    val groups by produceState<List<FolderGroup>?>(null) { value = (loadHomeFolders(context) + loadDrawerFolders(context)).filter { it.folders.isNotEmpty() } }

    ListPageFrame(text(R.string.pick_folder)) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            val loaded = groups
            if (loaded == null) {
                item { Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) { CircularProgressIndicator() } }
            } else if (loaded.isEmpty()) {
                item { Text(text(R.string.pick_folder_empty), Modifier.padding(horizontal = 36.dp, vertical = 16.dp), MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            loaded?.forEach { group ->
                item { GroupTitle(text(group.title)) }
                cardItems(group.folders, { "${group.title} ${it.action.id}" }) { folder ->
                    SettingRow(
                        title = folder.action.name.ifEmpty { text(R.string.unnamed_folder) },
                        summary = folder.apps.ifEmpty { null },
                        start = { Icon(painterResource(R.drawable.ic_folder), null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary) },
                        onClick = { activity.finishWith(folder.action) },
                    )
                }
            }
            item { Box(Modifier.size(24.dp)) }
        }
    }
}

/** The ones on the pages, then the ones in the dock. The home screen itself may not be running. */
private suspend fun loadHomeFolders(context: Context): List<FolderGroup> {
    val items = withContext(MODEL_EXECUTOR.asCoroutineDispatcher()) {
        LauncherAppState.getInstance(context).model.modelDbController.query(null, null, null, "${Favorites.SCREEN}, ${Favorites.CELLY}, ${Favorites.CELLX}")?.use { it.readItems() }.orEmpty()
    }
    val inside = items.sortedBy { it.getAsInteger(Favorites.RANK) ?: 0 }.groupBy { it.getAsInteger(Favorites.CONTAINER) }
    val folders = items.filter { it.getAsInteger(Favorites.ITEM_TYPE) == Favorites.ITEM_TYPE_FOLDER && !HiddenPages.isHidden(it.getAsInteger(Favorites.SCREEN) ?: 0) }
    return listOf(R.string.home_screen_label to Favorites.CONTAINER_DESKTOP, R.string.dock_label to Favorites.CONTAINER_HOTSEAT).map { (title, container) ->
        FolderGroup(
            title,
            folders.filter { it.getAsInteger(Favorites.CONTAINER) == container }.map { folder ->
                val id = folder.getAsInteger(Favorites._ID)
                val apps = inside[id].orEmpty().mapNotNull { it.getAsString(Favorites.TITLE) }
                FolderEntry(OpenFolder(id, folder.getAsString(Favorites.TITLE).orEmpty()), apps.take(MAX_APPS).joinToString())
            },
        )
    }
}

/** Categories take the place of these folders, and without an app drawer there are none. */
private suspend fun loadDrawerFolders(context: Context): FolderGroup {
    val settings = UltimateSettings.get(context)
    val areShown = settings.drawerList.value && !settings.deckLayout.value
    val folders = if (areShown) DrawerFolders.INSTANCE.get(context).all.filterNotNull().first() else emptyList()
    return FolderGroup(R.string.app_drawer_label, folders.filter { it.apps.isNotEmpty() }.map { FolderEntry(OpenFolder(it.id, it.title, isInDrawer = true), "") })
}

private const val MAX_APPS = 4
