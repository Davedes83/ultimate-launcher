package app.ultimatelauncher.folder

import android.content.Context
import android.os.LocaleList
import android.os.Process
import android.view.View
import androidx.annotation.WorkerThread
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.drawer.DrawerSortKeys
import app.ultimatelauncher.drawer.DrawerSortOrder
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Launcher
import com.android.launcher3.compat.AlphabeticIndexCompat
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.CollectionInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.util.LabelComparator
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Sorts what folders show, on their icons and when they're open. The contents of a [FolderInfo] and the saved ranks always stay
 * in the order of the user, so that one comes back unchanged.
 */
object FolderSorting {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loading: Job? = null
    private val loaded = MutableStateFlow<DrawerSortKeys?>(null)

    /** How much each app is used, or null as long as no folder needs it. */
    val usage: StateFlow<DrawerSortKeys?> get() = loaded

    // Which order

    private fun getOrder(context: Context, folder: FolderInfo): FolderOrder = when (folder.container) {
        // The app drawer has already sorted these
        ItemInfo.NO_ID -> FolderOrder.MY_ORDER

        else -> FolderOrder.of(folder) ?: UltimateSettings.get(context).folderOrder.value
    }

    /** The order of a folder that the user made in the app drawer. */
    fun getDrawerOrder(context: Context, id: Int): FolderOrder = with(UltimateSettings.get(context)) { drawerFolderOrders[id] ?: drawerFolderOrder.value }

    /** Whether the user can't move the apps in the [folder]. */
    @JvmStatic
    fun isSorted(context: Context, folder: FolderInfo) = getOrder(context, folder) != FolderOrder.MY_ORDER

    // Sorting

    /** What's in the [folder], as it's shown. */
    @JvmStatic
    fun sort(context: Context, folder: FolderInfo): List<ItemInfo> = sort(context, folder.getContents(), getOrder(context, folder))

    /** The same, but it waits if it has to find out first how much the apps are used. */
    @WorkerThread
    fun sortNow(context: Context, folder: FolderInfo): List<ItemInfo> {
        if (getOrder(context, folder) == FolderOrder.MOST_USED && loaded.value == null) loaded.value = DrawerSortKeys.load(context, DrawerSortOrder.MOST_USED)
        return sort(context, folder)
    }

    fun <T : ItemInfo> sort(context: Context, items: List<T>, order: FolderOrder): List<T> = if (order == FolderOrder.MY_ORDER) items else items.sortedWith(getComparator(context, order))

    /** Puts the [views] of an open folder in the same order. */
    @JvmStatic
    fun sortViews(context: Context, folder: FolderInfo, views: List<View>): List<View> {
        val order = getOrder(context, folder)
        if (order == FolderOrder.MY_ORDER) return views
        val comparator = getComparator(context, order)
        return views.sortedWith { a, b -> comparator.compare(a.tag as ItemInfo, b.tag as ItemInfo) }
    }

    private fun getComparator(context: Context, order: FolderOrder, keys: DrawerSortKeys? = null): Comparator<ItemInfo> {
        val byName = createNameComparator()
        if (order != FolderOrder.MOST_USED) return byName
        val used = keys ?: loaded.value
        // Until it's known, they're sorted by name
        if (used == null) load(context)
        return if (used == null) byName else compareByDescending<ItemInfo> { used.of(it) }.then(byName)
    }

    /** A folder or a pair is used as much as the app in it that is used most. */
    private fun DrawerSortKeys.of(item: ItemInfo): Long = if (item is CollectionInfo) item.getAppContents().maxOfOrNull { this[it] } ?: 0 else this[item]

    /** Like [com.android.launcher3.allapps.AppInfoComparator], which sorts the app drawer, but not only for apps. */
    private fun createNameComparator(): Comparator<ItemInfo> {
        val labels = LabelComparator()
        val byLabel = Comparator<ItemInfo> { a, b -> labels.compare(a.name, b.name) }
        val byName = if (isSimplifiedChinese()) compareBy<ItemInfo>(::getSection).then(byLabel) else byLabel
        val me = Process.myUserHandle()
        return byName.thenBy { it.targetComponent?.flattenToString().orEmpty() }.thenBy { it.user != me }.thenBy { it.rank }
    }

    private val ItemInfo.name get() = title?.toString().orEmpty()

    private fun isSimplifiedChinese() = Locale.getDefault().let { it.language == "zh" && (it.country == "CN" || it.script == "Hans") }

    /** Finding the letter of a name takes a table that is slow to make. */
    private var sections: Pair<LocaleList, AlphabeticIndexCompat>? = null

    @Synchronized
    private fun getSection(item: ItemInfo): String {
        if (item is AppInfo) return item.sectionName
        val locales = LocaleList.getDefault()
        val index = sections?.takeIf { it.first == locales } ?: (locales to AlphabeticIndexCompat(locales)).also { sections = it }
        return index.second.computeSectionName(item.name)
    }

    // How much the apps are used

    @Synchronized
    private fun load(context: Context) {
        if (loading?.isActive == true) return
        val app = context.applicationContext
        loading = scope.launch { loaded.value = DrawerSortKeys.load(app, DrawerSortOrder.MOST_USED) }
    }

    /** Call this when the user comes back to the home screen. It does nothing if no folder is sorted by use. */
    fun onReturn(context: Context) {
        if (loaded.value != null) load(context)
    }

    /** Sorts the folders on the home screen again when the use of the apps has changed. */
    fun start(launcher: Launcher) {
        var old = loaded.value
        launcher.lifecycleScope.launch {
            usage.collect { new ->
                if (new != null && new != old) {
                    launcher.workspace.mapOverItems { _, view ->
                        if (view is FolderIcon && hasChanged(launcher, view.mInfo, old, new)) update(view)
                        false
                    }
                }
                old = new
            }
        }
    }

    private fun hasChanged(context: Context, folder: FolderInfo, old: DrawerSortKeys?, new: DrawerSortKeys): Boolean {
        val inner = folder.getContents().any { it is FolderInfo && hasChanged(context, it, old, new) }
        if (inner || getOrder(context, folder) != FolderOrder.MOST_USED) return inner
        val before = if (old == null) createNameComparator() else getComparator(context, FolderOrder.MOST_USED, old)
        return folder.getContents().sortedWith(before) != folder.getContents().sortedWith(getComparator(context, FolderOrder.MOST_USED, new))
    }

    /** Shows a folder on the home screen in its order. */
    fun update(icon: FolderIcon) {
        icon.folder?.rearrangeChildren()
        icon.onItemsChanged(false)
    }
}
