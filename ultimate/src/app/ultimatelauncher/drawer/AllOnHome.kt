package app.ultimatelauncher.drawer

import android.content.Context
import android.content.pm.LauncherApps
import android.os.UserHandle
import android.util.Log
import androidx.annotation.WorkerThread
import app.ultimatelauncher.modes.LayoutModes
import app.ultimatelauncher.modes.ModesScope
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherModel.ModelUpdateTask
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.model.BgDataModel
import com.android.launcher3.model.ItemInstallQueue
import com.android.launcher3.model.ModelTaskController
import com.android.launcher3.model.ModelWriter
import com.android.launcher3.model.WorkspaceItemSpaceFinder
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import com.android.launcher3.util.IntArray
import kotlin.coroutines.resume
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * The layout without an app drawer: all apps are on the home screen, in a folder for each category.
 * The normal home screen is kept in the meantime, and comes back when this is turned off. So does
 * this one when it's turned on again.
 */
class AllOnHome(private val context: Context) {

    private val settings = UltimateSettings.get(context)
    private val categories = AppCategories.INSTANCE.get(context)

    /** Half a layout would be bad, so this goes on even if the screen that started it closes. */
    suspend fun turnOn() = withContext(NonCancellable) {
        settings.deckLayout.set(true)
        show(isOn = false)
    }

    suspend fun turnOff() = withContext(NonCancellable) {
        LayoutModes.getInstance(context).showNormal()
        settings.deckLayout.set(false)
    }

    /** Another mode may still have its normal home screen. */
    suspend fun onModeChanged() {
        if (settings.deckLayout.value) withContext(NonCancellable) { show(isOn = true) }
    }

    private suspend fun show(isOn: Boolean) {
        val isBack = LayoutModes.getInstance(context).showAllOnHome(isOn)
        // Only a few new apps can be missing in a layout from before, and loading that takes a while
        if (isBack) ModesScope.launch { addMissing() } else addMissing()
    }

    private suspend fun addMissing() {
        val hidden = settings.hiddenApps.value
        HomeFolders.add(context, areUnique = true) { all ->
            // It may have been turned off again before everything was loaded
            if (!settings.deckLayout.value) return@add emptyList()
            val apps = all.filter { it.targetPackage != context.packageName && it.key !in hidden }.sortedBy { it.title.toString().lowercase() }
            categories.load(apps)
            apps.groupBy { categories[it] }.toSortedMap().map { (category, members) -> context.getString(category.title) to members }
        }
    }

    /** Puts new apps in the folder of their category, or else on a home page. */
    @WorkerThread
    fun addNew(packages: Array<String>, user: UserHandle, controller: ModelTaskController, data: BgDataModel) {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val changed = packages.mapNotNull { packageName ->
            val app = launcherApps.getActivityList(packageName, user).firstOrNull()?.let { AppInfo(context, it, user) } ?: return@mapNotNull null
            categories.load(listOf(app))
            val folder = HomeFolders.find(data, context.getString(categories[app].title))
            if (folder == null) {
                ItemInstallQueue.INSTANCE.get(context).queueItem(packageName, user)
            } else {
                HomeFolders.addTo(folder, listOf(app.makeWorkspaceItem(context)), controller.getModelWriter())
            }
            folder
        }
        if (changed.isNotEmpty()) controller.bindUpdatedWorkspaceItems(changed)
    }
}

/** Makes folders on the home screen from apps in the drawer. */
object HomeFolders {

    private const val TAG = "HomeFolders"
    private const val COLUMNS = 4
    private const val TRIES = 100
    private const val RETRY_MS = 200L

    /**
     * Puts folders in the first empty places. [getFolders] gets all apps, and returns the names and
     * contents. With [areUnique], apps that are on the home screen already are left out, and the
     * others go to a folder that already has the name.
     */
    suspend fun add(context: Context, areUnique: Boolean = false, getFolders: (List<AppInfo>) -> List<Pair<CharSequence, List<AppInfo>>>) = runWhenLoaded(context) { controller, data, apps ->
        val present = if (areUnique) data.itemsIdMap.mapNotNullTo(HashSet()) { item -> item.componentKey.takeIf { item is WorkspaceItemInfo } } else emptySet()
        val changed = ArrayList<FolderInfo>()
        val items = getFolders(apps.data.toList()).mapNotNull { (title, all) ->
            val members = all.filter { it.componentKey !in present }
            val folder = if (areUnique && members.isNotEmpty()) find(data, title.toString()) else null
            if (folder == null) return@mapNotNull createItem(context, title, members)
            addTo(folder, members.map { it.makeWorkspaceItem(context) }, controller.getModelWriter())
            changed += folder
            null
        }
        if (changed.isNotEmpty()) controller.bindUpdatedWorkspaceItems(changed)
        if (items.isNotEmpty()) {
            addItems(controller, data, items)
            controller.scheduleCallbackTask { it.bindItemsAdded(items) }
        }
    }

    /** Returns when the change can be seen. While the home screen loads, the launcher drops tasks like this one. */
    private suspend fun runWhenLoaded(context: Context, task: ModelUpdateTask) {
        val model = LauncherAppState.getInstance(context).model
        model.loadAsync { }
        repeat(TRIES) {
            val hasRun = suspendCancellableCoroutine { waiting ->
                var hasRun = false
                model.enqueueModelUpdateTask { controller, data, apps ->
                    task.execute(controller, data, apps)
                    hasRun = true
                }
                MODEL_EXECUTOR.execute { MAIN_EXECUTOR.execute { waiting.resume(hasRun) } }
            }
            if (hasRun) return
            delay(RETRY_MS)
        }
        Log.e(TAG, "The home screen doesn't load")
    }

    fun find(data: BgDataModel, title: String) = synchronized(data) {
        data.itemsIdMap.firstOrNull { it is FolderInfo && it.container == Favorites.CONTAINER_DESKTOP && it.title?.toString() == title } as? FolderInfo
    }

    /** One app doesn't need a folder. */
    private fun createItem(context: Context, title: CharSequence, apps: List<AppInfo>): ItemInfo? = when (apps.size) {
        0 -> null

        1 -> apps.single().makeWorkspaceItem(context)

        else -> FolderInfo().also { folder ->
            folder.title = title
            apps.forEach { folder.add(it.makeWorkspaceItem(context)) }
        }
    }

    private fun addItems(controller: ModelTaskController, data: BgDataModel, items: List<ItemInfo>) = synchronized(data) {
        val context = controller.context
        val finder = WorkspaceItemSpaceFinder(data, InvariantDeviceProfile.INSTANCE.get(context), LauncherAppState.getInstance(context).model)
        val writer = controller.getModelWriter()
        val pages = data.itemsIdMap.collectWorkspaceScreens(context)
        val newPages = IntArray()
        val added = ArrayList<ItemInfo>()
        items.forEach { item ->
            val (page, x, y) = finder.findSpaceForItem(pages, newPages, added, item.spanX, item.spanY, context)
            writer.addItemToDatabase(item, Favorites.CONTAINER_DESKTOP, page, x, y)
            if (item is FolderInfo) save(item, item.getContents(), 0, writer)
            added += item
        }
    }

    fun addTo(folder: FolderInfo, apps: List<WorkspaceItemInfo>, writer: ModelWriter) {
        val start = folder.getContents().size
        apps.forEach(folder::add)
        save(folder, apps, start, writer)
    }

    private fun save(folder: FolderInfo, apps: List<ItemInfo>, start: Int, writer: ModelWriter) = apps.forEachIndexed { index, app ->
        app.rank = start + index
        writer.addOrMoveItemInDatabase(app, folder.id, 0, app.rank % COLUMNS, app.rank / COLUMNS)
    }
}
