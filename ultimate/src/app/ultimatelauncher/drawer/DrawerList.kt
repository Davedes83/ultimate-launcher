package app.ultimatelauncher.drawer

import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.folder.FolderOrder
import app.ultimatelauncher.folder.FolderSorting
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.InvariantDeviceProfile.OnIDPChangeListener
import com.android.launcher3.R
import com.android.launcher3.allapps.AllAppsStore
import com.android.launcher3.allapps.AlphabeticalAppsList
import com.android.launcher3.allapps.PrivateProfileManager
import com.android.launcher3.allapps.WorkProfileManager
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.views.ActivityContext
import java.util.concurrent.TimeUnit
import java.util.function.Predicate
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What's in the app drawer, from top to bottom: apps in the chosen order without the hidden ones,
 * together with the user's folders, sorted into categories, or with a tab for each of those.
 */
class DrawerList<T>(
    private val context: T,
    appsStore: AllAppsStore<T>,
    workProfileManager: WorkProfileManager?,
    privateProfileManager: PrivateProfileManager?,
) : AlphabeticalAppsList<T>(context, appsStore, workProfileManager, privateProfileManager),
    OnIDPChangeListener,
    DefaultLifecycleObserver
    where T : Context, T : ActivityContext {

    /** Some of the user's apps that belong together. */
    private class Group(val key: String, val title: String, val apps: List<AppInfo>, val folderId: Int = ItemInfo.NO_ID)

    private val settings = UltimateSettings.get(context)
    private val folders = DrawerFolders.INSTANCE.get(context)
    private val categories = AppCategories.INSTANCE.get(context)

    /** Work apps and search results are only sorted. */
    private val isPersonal = workProfileManager == null && privateProfileManager != null
    private val isForApps = workProfileManager != null || privateProfileManager != null

    private var hiddenApps = settings.hiddenApps.value

    private var sortOrder = DrawerSortOrder.NAME
    private var sortKeys = DrawerSortKeys()
    private var sorting: Job? = null

    private var loadingCategories: Job? = null

    /** What the folders showed last. Unless something changed they are used again, so they don't have to be drawn again. */
    private var folderInfos = emptyMap<String, FolderInfo>()

    /** All apps, unless the user hides them, and one tab per folder or category. Or empty if tabs are turned off. */
    var tabs: List<DrawerTab> = emptyList()
        private set
    var selectedTab: String? = null
        private set
    var onItemsChanged: (() -> Unit)? = null

    private val hasCategories get() = isPersonal && !settings.drawerList.value

    init {
        context.deviceProfile.inv.addOnChangeListener(this)
        context.lifecycle.addObserver(this)
        settings.hiddenApps.onChange(context) {
            hiddenApps = settings.hiddenApps.value
            onAppsUpdated()
        }
        settings.drawerSortOrder.onChange(context, ::updateSortOrder)
        updateSortOrder()
        if (isPersonal) {
            context.lifecycleScope.launch { folders.all.collect { if (it != null) updateAdapterItems() } }
            context.lifecycleScope.launch { FolderSorting.usage.collect { if (it != null && hasFoldersByUse()) updateAdapterItems() } }
            listOf<Setting<*>>(settings.drawerList, settings.drawerTabs, settings.hideAllTab, settings.folderApps, settings.hideSingleAppFolders, settings.appCategories, settings.categoriesPerRow, settings.newAppsTile, settings.drawerFolderOrder, settings.drawerFolderOrders)
                .forEach { it.onChange(context) { updateAdapterItems() } }
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        // Apps may have been used, installed or updated in the meantime
        if (!sortOrder.isByName) updateSortOrder()
        if (hasCategories) updateUsage()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        context.deviceProfile.inv.removeOnChangeListener(this)
    }

    override fun onIdpChanged(modelPropertiesChanged: Boolean) = onAppsUpdated()

    // Which apps, and in which order

    override fun updateItemFilter(itemFilter: Predicate<ItemInfo>?) {
        mItemFilter = Predicate { itemFilter?.test(it) != false && it.componentKey?.toString() !in hiddenApps }
        onAppsUpdated()
    }

    override fun onAppsUpdated() {
        super.onAppsUpdated()
        if (sortOrder == DrawerSortOrder.LAST_INSTALLED || sortOrder == DrawerSortOrder.LAST_UPDATED) updateSortOrder()
    }

    override fun getAppComparator(nameComparator: Comparator<AppInfo>): Comparator<AppInfo> = when (sortOrder) {
        DrawerSortOrder.NAME -> nameComparator
        DrawerSortOrder.NAME_REVERSED -> nameComparator.reversed()
        else -> compareByDescending<AppInfo> { sortKeys[it] }.then(nameComparator)
    }

    public override fun hasLetterSections() = sortOrder.isByName

    override fun canHaveTiles() = isPersonal

    /** Search results are always a list, and on a phone that's held sideways there's hardly space for one row. */
    override fun hasPages() = isForApps && settings.drawerPages.value && context.deviceProfile.deviceProperties.let { !it.isPhone || !it.isLandscape }

    /** Loads what the chosen order needs, and sorts the list again if that changed. */
    private fun updateSortOrder() {
        val newOrder = settings.drawerSortOrder.value
        sorting?.cancel()
        if (newOrder.isByName) {
            sortBy(newOrder, DrawerSortKeys())
        } else {
            sorting = context.lifecycleScope.launch {
                sortBy(newOrder, withContext(Dispatchers.IO) { DrawerSortKeys.load(context, newOrder) })
            }
        }
    }

    private fun sortBy(newOrder: DrawerSortOrder, newKeys: DrawerSortKeys) {
        if (newOrder == sortOrder && newKeys == sortKeys) return
        sortOrder = newOrder
        sortKeys = newKeys
        super.onAppsUpdated()
    }

    // Folders, categories and tabs

    override fun updateAdapterItems() {
        super.updateAdapterItems()
        onItemsChanged?.invoke()
    }

    fun selectTab(key: String?) {
        selectedTab = key
        updateAdapterItems()
    }

    override fun addAppsWithSections(appList: List<AppInfo>, startPosition: Int): Int {
        // The apps of the private space come here too, after the others
        if (!isPersonal || appList.isEmpty() || isWorkOrPrivateSpace(appList)) return super.addAppsWithSections(appList, startPosition)

        val hasTabs = settings.drawerTabs.value
        val groups = if (hasCategories) getCategories(appList, withNew = !hasTabs) else getFolders(appList)
        if (hasTabs) return addTab(appList, groups, startPosition)
        tabs = emptyList()
        if (hasCategories && groups.isNotEmpty()) return addFolders(groups, startPosition, areTiles = true)

        val shown = if (settings.hideSingleAppFolders.value) groups.filter { it.apps.size > 1 } else groups
        val position = addFolders(shown, startPosition, areTiles = false)
        val inFolders = if (settings.folderApps.value) shown.flatMapTo(HashSet()) { it.apps } else emptySet()
        return super.addAppsWithSections(appList.filterNot(inFolders::contains), position)
    }

    private fun getFolders(apps: List<AppInfo>): List<Group> {
        val folders = folders.all.value.orEmpty()
        if (folders.isEmpty()) return emptyList()
        val byKey = apps.associateBy { it.key }
        return folders.map {
            Group(getKey(it.id), it.title, FolderSorting.sort(context, it.apps.mapNotNull(byKey::get), FolderSorting.getDrawerOrder(context, it.id)), it.id)
        }.filter { it.apps.isNotEmpty() }
    }

    private fun hasFoldersByUse() = !hasCategories && folders.all.value.orEmpty().any { FolderSorting.getDrawerOrder(context, it.id) == FolderOrder.MOST_USED }

    /** Right after the user chose this layout the categories aren't known yet. Then the list changes as soon as they are. */
    private fun getCategories(apps: List<AppInfo>, withNew: Boolean): List<Group> {
        val known = apps.filter(categories::isLoaded)
        if (known.size < apps.size) loadCategories(apps)
        val byImportance = if (sortOrder.isByName && withNew) known.sortedByDescending { categories.usage[it] } else known
        val result = byImportance.groupBy { categories[it] }.toSortedMap()
            .map { (category, members) -> Group(category.name, context.getString(category.title), members) }
        val new = if (withNew && settings.newAppsTile.value) getNewApps(known) else emptyList()
        return if (new.isEmpty()) result else listOf(Group(NEW, context.getString(R.string.category_new), new)) + result
    }

    private fun getNewApps(apps: List<AppInfo>): List<AppInfo> {
        val start = System.currentTimeMillis() - NEW_MS
        return apps.filter { categories.getInstallTime(it) > start }.sortedByDescending { categories.getInstallTime(it) }.take(MAX_NEW)
    }

    private fun loadCategories(apps: List<AppInfo>) {
        if (loadingCategories?.isActive == true) return
        loadingCategories = context.lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                categories.load(apps)
                categories.updateUsage()
            }
            loadingCategories = null
            updateAdapterItems()
        }
    }

    private fun updateUsage() {
        context.lifecycleScope.launch {
            if (withContext(Dispatchers.IO) { categories.updateUsage() }) updateAdapterItems()
        }
    }

    private fun addFolders(groups: List<Group>, startPosition: Int, areTiles: Boolean): Int {
        val tilesPerRow = getTilesPerRow()
        folderInfos = groups.associate { it.key to getFolderInfo(it) }
        groups.forEach { mAdapterItems.add(DrawerItem(it.key, folderInfos.getValue(it.key), areTiles, tilesPerRow)) }
        return startPosition + groups.size
    }

    private fun getFolderInfo(group: Group): FolderInfo {
        val old = folderInfos[group.key]
        if (old != null && old.title?.toString() == group.title && old.getContents() == group.apps) return old
        return FolderInfo().apply {
            id = group.folderId
            title = group.title
            group.apps.forEach(::add)
        }
    }

    /** The setting is for a phone that's held upright. There's room for more of them on a wide screen. */
    private fun getTilesPerRow(): Int {
        val profile = context.deviceProfile.deviceProperties
        val phones = profile.availableWidthPx / (PHONE_WIDTH_DP * context.resources.displayMetrics.density)
        val chosen = settings.categoriesPerRow.value
        return TILE_COUNTS.minBy { abs(it - chosen * phones.coerceAtLeast(1f)) }
    }

    /** Shows only the apps of the selected tab. */
    private fun addTab(apps: List<AppInfo>, folders: List<Group>, startPosition: Int): Int {
        val hidesAll = settings.hideAllTab.value
        val groups = if (hidesAll) addOthers(folders, apps) else folders
        tabs = when {
            groups.isEmpty() -> emptyList()
            hidesAll -> groups.map { DrawerTab(it.key, it.title) }
            else -> listOf(DrawerTab(null, context.getString(R.string.drawer_tab_all))) + groups.map { DrawerTab(it.key, it.title) }
        }
        // While the categories load it's not certain yet that the tab is gone
        if (tabs.isNotEmpty() && tabs.none { it.key == selectedTab }) selectedTab = tabs.first().key
        val selected = groups.firstOrNull { it.key == selectedTab }?.apps?.toSet()
        return super.addAppsWithSections(if (selected == null) apps else apps.filter(selected::contains), startPosition)
    }

    /** Apps that are in none of the [groups] would only be in the tab for all apps, so they get one at the end. */
    private fun addOthers(groups: List<Group>, apps: List<AppInfo>): List<Group> {
        if (groups.isEmpty()) return groups
        val others = apps - groups.flatMapTo(HashSet()) { it.apps }
        if (others.isEmpty()) return groups
        // One of the categories has the same name, and the ones that are still loading go there
        val category = groups.filter { it.key == AppCategory.OTHER.name }
        return groups - category.toSet() + Group(AppCategory.OTHER.name, context.getString(AppCategory.OTHER.title), category.flatMap { it.apps } + others)
    }

    companion object {
        private const val NEW = "new"
        private const val MAX_NEW = 9
        private const val PHONE_WIDTH_DP = 412f
        private val NEW_MS = TimeUnit.DAYS.toMillis(30)

        /** These numbers of tiles fit in a grid of 12 columns. */
        private val TILE_COUNTS = listOf(2, 3, 4, 6, 12)
        private const val TILE_SPANS = 12

        /** The key of a folder that the user made, for its [DrawerItem] and its tab. */
        fun getKey(folderId: Int) = "folder $folderId"

        /** Makes the columns of the grid so narrow that both apps and tiles fit. */
        @JvmStatic
        fun addTileSpans(spans: Int): Int = generateSequence(spans) { it + spans }.first { it % TILE_SPANS == 0 }
    }
}
