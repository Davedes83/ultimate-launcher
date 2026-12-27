package app.ultimatelauncher.pages

import android.view.LayoutInflater
import android.view.View.MeasureSpec
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ultimatelauncher.backup.LayoutHistory
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.CellLayout
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.Workspace.FIRST_SCREEN_ID
import com.android.launcher3.celllayout.CellLayoutLayoutParams
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/**
 * A page in the page manager.
 *
 * @property id its number, or null if it was just added.
 * @property content its icons and widgets, to draw a small picture of them.
 */
class ManagedPage(val id: Int?, val content: ViewGroup?) {
    val key = nextKey++
    val hasItems = content != null && content.childCount > 0

    private companion object {
        var nextKey = 0
    }
}

/** The pages as the user arranges them. Nothing is changed on the home screen before [save]. */
class PageManagerState(private val launcher: Launcher) {
    private class DeletedPage(val page: ManagedPage, val index: Int, val wasHidden: Boolean, val wasHome: Boolean)

    private val workspace = launcher.workspace
    private val isAtAGlanceOn = UltimateSettings.get(launcher).enableSmartspace.value
    private val deleted = mutableListOf<ManagedPage>()
    private var saveJob: Job? = null
    private var isChanged = false

    val visible = mutableStateListOf<ManagedPage>()
    val hidden = mutableStateListOf<ManagedPage>()
    var home by mutableStateOf<ManagedPage?>(null)
        private set

    /** The page that was deleted last, as long as this can be undone with one tap. */
    private var lastDeleted by mutableStateOf<DeletedPage?>(null)
    val canUndo get() = lastDeleted != null

    /** How wide a page is compared to its height. */
    val pageRatio: Float

    init {
        val order = workspace.screenOrder
        (0 until order.size()).map(order::get).filter { it >= 0 }.mapTo(visible) {
            ManagedPage(it, workspace.getScreenWithId(it).shortcutsAndWidgets)
        }
        val homeId = workspace.getScreenIdForPageIndex(workspace.defaultPage)
        home = visible.firstOrNull { it.id == homeId } ?: visible.firstOrNull()
        val area = (workspace.getChildAt(0) as CellLayout).shortcutsAndWidgets
        pageRatio = area.width.coerceAtLeast(1).toFloat() / area.height.coerceAtLeast(1)
        loadHiddenPages()
    }

    private fun loadHiddenPages() = launcher.model.enqueueModelUpdateTask { _, dataModel, _ ->
        val items = synchronized(dataModel) {
            dataModel.itemsIdMap.filter { it.container == Favorites.CONTAINER_DESKTOP && HiddenPages.isHidden(it.screenId) }
        }
        MAIN_EXECUTOR.execute {
            items.groupBy { it.screenId }.toSortedMap().mapTo(hidden) { (id, pageItems) -> ManagedPage(id, inflate(pageItems)) }
        }
    }

    /** Hidden pages have no views, so they are made only for the picture. */
    private fun inflate(items: List<ItemInfo>): ViewGroup {
        val sample = workspace.getChildAt(0) as CellLayout
        val layout = LayoutInflater.from(launcher).inflate(R.layout.workspace_screen, workspace, false) as CellLayout
        layout.setCellLayoutContainer(workspace)
        layout.setPadding(sample.paddingLeft, sample.paddingTop, sample.paddingRight, sample.paddingBottom)
        items.forEach { item ->
            val view = launcher.itemInflater.inflateItem(item) ?: return@forEach
            layout.addViewToCellLayout(view, -1, item.id, CellLayoutLayoutParams(item.cellX, item.cellY, item.spanX, item.spanY), true)
        }
        layout.measure(
            MeasureSpec.makeMeasureSpec(sample.width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(sample.height, MeasureSpec.EXACTLY),
        )
        layout.layout(0, 0, sample.width, sample.height)
        return layout.shortcutsAndWidgets
    }

    /** At a Glance can't move to another page, so its page has to stay. */
    fun holdsAtAGlance(page: ManagedPage) = isAtAGlanceOn && page.id == FIRST_SCREEN_ID

    fun canRemove(page: ManagedPage) = page in hidden || visible.size > 1 && !holdsAtAGlance(page)

    fun move(from: Int, to: Int) {
        if (from !in visible.indices || to !in visible.indices) return
        visible.add(to, visible.removeAt(from))
        isChanged = true
    }

    fun makeHome(page: ManagedPage) {
        home = page
        isChanged = true
    }

    fun add() {
        visible += ManagedPage(null, null)
        isChanged = true
    }

    fun hide(page: ManagedPage) {
        if (!canRemove(page)) return
        visible -= page
        // There is nothing to keep of an empty page
        if (page.hasItems) hidden += page
        onRemoved(page)
    }

    fun show(page: ManagedPage) {
        hidden -= page
        visible += page
        isChanged = true
    }

    fun delete(page: ManagedPage) {
        if (!canRemove(page)) return
        // While the home screen is still complete, so that the page can be brought back later
        if (page.hasItems && saveJob == null) {
            saveJob = scope.launch { LayoutHistory.getInstance(launcher).saveBefore(LayoutHistory.Reason.DELETE_PAGE) }
        }
        val list = if (page in hidden) hidden else visible
        lastDeleted = DeletedPage(page, list.indexOf(page), list === hidden, page == home)
        list -= page
        deleted += page
        onRemoved(page)
    }

    private fun onRemoved(page: ManagedPage) {
        if (home == page) home = visible.first()
        isChanged = true
    }

    fun undoDelete() {
        val last = lastDeleted ?: return
        lastDeleted = null
        deleted -= last.page
        val list = if (last.wasHidden) hidden else visible
        list.add(last.index.coerceAtMost(list.size), last.page)
        if (last.wasHome) home = last.page
    }

    fun forgetUndo() {
        lastDeleted = null
    }

    /** Changes the home screen, and shows [open] or else the page from before if it is still there. */
    fun save(open: ManagedPage?) {
        val current = workspace.getScreenIdForPageIndex(workspace.currentPage)
        val openPage = visible.indexOf(open ?: visible.firstOrNull { it.id == current } ?: home).coerceAtLeast(0)
        if (!isChanged) {
            if (open != null) workspace.setCurrentPage(openPage)
            return
        }
        val changes = PageChanges(
            visible = visible.map { it.id },
            hidden = hidden.mapNotNull { it.id },
            deleted = deleted.mapNotNull { it.id },
            home = visible.indexOf(home).coerceAtLeast(0),
        )
        scope.launch {
            saveJob?.join()
            changes.apply(launcher, openPage)
        }
    }

    private companion object {
        /** Saving has to finish even if the page manager is closed. */
        val scope = MainScope()
    }
}
