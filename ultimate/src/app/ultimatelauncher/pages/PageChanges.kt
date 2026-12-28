package app.ultimatelauncher.pages

import android.content.ContentValues
import android.content.Context
import android.util.Log
import app.ultimatelauncher.modes.LayoutModes
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.Workspace.FIRST_SCREEN_ID
import com.android.launcher3.model.ModelDbController
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import com.android.launcher3.util.IntArray as LauncherIntArray
import com.android.launcher3.util.IntSet

/**
 * What was changed in the page manager.
 *
 * @param visible the numbers of the pages in their new order, or null for a new page.
 * @param home where the home page is in this list.
 */
class PageChanges(
    private val visible: List<Int?>,
    hidden: List<Int>,
    private val deleted: List<Int>,
    private val home: Int,
) {
    /** New numbers for the pages that were hidden, or that are shown again. */
    private val newIds = mutableMapOf<Int, Int>()
    private val order: List<Int>
    private val hasNewPages = null in visible

    init {
        val all = visible.filterNotNull() + hidden + deleted
        var nextId = (all.filterNot(HiddenPages::isHidden).maxOrNull() ?: FIRST_SCREEN_ID) + 1
        var nextHiddenId = maxOf(HiddenPages.FIRST_ID, (all.maxOrNull() ?: 0) + 1)
        val ids = visible.map { if (it == null || HiddenPages.isHidden(it)) nextId++ else it }.toMutableList()
        // The home screen always has a page with the first number
        if (FIRST_SCREEN_ID !in ids) ids[0] = FIRST_SCREEN_ID
        visible.zip(ids).forEach { (old, new) -> if (old != null && old != new) newIds[old] = new }
        hidden.filterNot(HiddenPages::isHidden).forEach { newIds[it] = nextHiddenId++ }
        order = ids
    }

    /** @param openPage where the page to show afterwards is in the list of visible pages. */
    fun apply(launcher: Launcher, openPage: Int) {
        val workspace = launcher.workspace
        val screenOrder = LauncherIntArray().apply { order.forEach(::add) }
        if (newIds.isEmpty() && deleted.isEmpty() && !hasNewPages) {
            workspace.reorderBoundWorkspaceScreens(screenOrder)
            launcher.modelWriter.persistWorkspaceScreenOrderSync(screenOrder)
            workspace.setDefaultPage(home)
            workspace.setCurrentPage(openPage)
            return
        }
        val context = launcher.applicationContext
        val oldAddedPages = AddedPages.get(context)
        val addedPages = order.filterIndexed { index, _ -> visible[index].let { it == null || it in oldAddedPages } }
        val widgetHolder = launcher.appWidgetHolder
        launcher.setPagesToBindSynchronously(IntSet.wrap(order[openPage]))
        MODEL_EXECUTOR.execute {
            val model = LauncherAppState.getInstance(context).model
            val oldWidgets = try {
                changeDatabase(context, model.modelDbController)
            } catch (e: RuntimeException) {
                Log.e(TAG, "Couldn't change the pages", e)
                return@execute
            }
            LauncherPrefs.get(context).putSync(LauncherPrefs.WORKSPACE_SCREEN_ORDER.to(screenOrder.toConcatString()))
            AddedPages.set(context, addedPages)
            oldWidgets.forEach(widgetHolder::deleteAppWidgetId)
            MAIN_EXECUTOR.execute {
                workspace.setDefaultPage(home)
                model.forceReload()
            }
        }
    }

    /** Returns the ids of the widgets that aren't needed any more. */
    private fun changeDatabase(context: Context, database: ModelDbController): List<Int> = database.newTransaction().use { transaction ->
        val widgets = deletePages(context, database)
        // Two steps, because a new number can be the old one of another page
        newIds.keys.forEach { database.renumber(it, TEMPORARY_ID - it) }
        newIds.forEach { (old, new) -> database.renumber(TEMPORARY_ID - old, new) }
        transaction.commit()
        widgets
    }

    private fun ModelDbController.renumber(old: Int, new: Int) {
        val values = ContentValues().apply { put(Favorites.SCREEN, new) }
        update(values, "$ON_HOME_SCREEN AND ${Favorites.SCREEN} = $old", null)
    }

    private fun deletePages(context: Context, database: ModelDbController): List<Int> {
        if (deleted.isEmpty()) return emptyList()
        val onDeletedPages = "$ON_HOME_SCREEN AND ${Favorites.SCREEN} IN (${deleted.joinToString()})"
        val items = mutableListOf<Int>()
        val widgets = mutableListOf<Int>()
        database.query(arrayOf(Favorites._ID, Favorites.ITEM_TYPE, Favorites.APPWIDGET_ID), onDeletedPages, null, null).use {
            while (it.moveToNext()) {
                items += it.getInt(0)
                if (it.getInt(1) == Favorites.ITEM_TYPE_APPWIDGET) widgets += it.getInt(2)
            }
        }
        // What is in a folder has the id of the folder as its container
        if (items.isNotEmpty()) database.delete("${Favorites.CONTAINER} IN (${items.joinToString()})", null)
        database.delete(onDeletedPages, null)
        return widgets.filterNot { LayoutModes.isWidgetInOtherMode(context, it) }
    }

    companion object {
        private const val TAG = "PageChanges"
        private const val TEMPORARY_ID = -1_000_000
        private const val ON_HOME_SCREEN = "${Favorites.CONTAINER} = ${Favorites.CONTAINER_DESKTOP}"
    }
}
