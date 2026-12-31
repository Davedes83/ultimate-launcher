package app.ultimatelauncher.drawer

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import android.util.Log
import app.ultimatelauncher.data.LauncherDatabase
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.dagger.ApplicationContext
import com.android.launcher3.dagger.LauncherAppComponent
import com.android.launcher3.dagger.LauncherAppSingleton
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.util.DaggerSingletonObject
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A folder in the app drawer. The [apps] are component keys, in the order of the folder. */
data class DrawerFolder(val id: Int, val title: String, val apps: List<String>)

/** The folders that the user made in the app drawer. The drawer changes along with [all]. */
@LauncherAppSingleton
class DrawerFolders @Inject constructor(@ApplicationContext private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dao by lazy { LauncherDatabase.get(context).drawerFolderDao() }

    /** Null until they are loaded. */
    val all: StateFlow<List<DrawerFolder>?> by lazy {
        dao.observeAll()
            .map { folders ->
                folders.map { (folder, apps) -> DrawerFolder(folder.id, folder.title, apps.sortedBy { it.rank }.mapNotNull { it.app }) }
            }
            .catch {
                Log.e(TAG, "Failed to load the folders", it)
                emit(emptyList())
            }
            .stateIn(scope, SharingStarted.Eagerly, null)
    }

    /** Calls [onCreated] on the main thread with the id of the new folder. */
    fun create(title: String, apps: List<String> = emptyList(), onCreated: (Int) -> Unit) = change {
        val id = dao.create(title, apps)
        // It has to be in the list before something is shown for it
        all.first { folders -> folders?.any { it.id == id } == true }
        withContext(Dispatchers.Main) { onCreated(id) }
    }

    fun rename(id: Int, title: String) = change { dao.rename(id, title) }

    /** The user gave another name to an open folder. */
    fun onRenamed(folder: FolderInfo) {
        val title = folder.title?.toString()
        if (folder.id != ItemInfo.NO_ID && title != null && all.value?.any { it.id == folder.id && it.title != title } == true) rename(folder.id, title)
    }

    fun delete(id: Int) {
        UltimateSettings.get(context).drawerFolderOrders[id] = null
        change { dao.delete(id) }
    }

    fun setApps(id: Int, apps: List<String>) = change { dao.setApps(mapOf(id to apps)) }

    fun setOrder(ids: List<Int>) = change { dao.setOrder(ids) }

    /** Puts an app in a folder or takes it out. */
    fun setInFolder(id: Int, app: String, isInFolder: Boolean) = change {
        val apps = getAll().firstOrNull { it.id == id }?.apps ?: return@change
        dao.setApps(mapOf(id to if (isInFolder) apps + app else apps - app))
    }

    /**
     * Puts the apps that aren't in a folder yet into one per category. Apps are added to a folder that
     * already has the name of the category. Returns how many apps were sorted.
     */
    suspend fun sortByCategory(): Int = withContext(Dispatchers.IO) {
        val folders = getAll()
        val sorted = folders.flatMapTo(HashSet()) { it.apps }
        val user = Process.myUserHandle()
        val apps = context.getSystemService(LauncherApps::class.java).getActivityList(null, user)
            .filter { it.componentName.packageName != context.packageName }
            .map { AppInfo(context, it, user) }
            .filter { it.key !in sorted }
            .sortedBy { it.title.toString().lowercase() }
        val categories = AppCategories.INSTANCE.get(context).apply { load(apps) }
        var count = 0
        apps.groupBy { categories[it] }.toSortedMap().forEach { (category, categoryApps) ->
            val title = context.getString(category.title)
            val folder = folders.firstOrNull { it.title == title }
            // A folder with a single app isn't useful, and neither is one with what's left over
            if (folder == null && (categoryApps.size < 2 || category == AppCategory.OTHER)) return@forEach
            val keys = categoryApps.map { it.key }
            if (folder != null) dao.setApps(mapOf(folder.id to folder.apps + keys)) else dao.create(title, keys)
            count += keys.size
        }
        count
    }

    private suspend fun getAll() = all.filterNotNull().first()

    private fun change(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to change the folders", e)
            }
        }
    }

    companion object {
        private const val TAG = "DrawerFolders"

        @JvmField
        val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getDrawerFolders)
    }
}

/** How apps are saved in the folders. */
val AppInfo.key: String get() = toComponentKey().toString()
