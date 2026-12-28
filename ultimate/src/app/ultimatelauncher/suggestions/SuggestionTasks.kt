package app.ultimatelauncher.suggestions

import com.android.launcher3.LauncherModel.ModelUpdateTask
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_HOTSEAT
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_WIDGETS_PREDICTION
import com.android.launcher3.icons.cache.CacheLookupFlag
import com.android.launcher3.model.AllAppsList
import com.android.launcher3.model.BgDataModel
import com.android.launcher3.model.ModelTaskController
import com.android.launcher3.model.ModelUtils.WIDGET_FILTER
import com.android.launcher3.model.PredictorState
import com.android.launcher3.model.data.PredictedContainerInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.widget.PendingAddWidgetInfo
import com.android.launcher3.widget.picker.WidgetRecommendationCategoryProvider

/** Shows the first [count] of the [apps] in the place that [state] is for. */
class AppSuggestionsTask(
    private val state: PredictorState,
    private val apps: List<ComponentKey>,
    private val count: Int,
    private val isDock: Boolean = false,
) : ModelUpdateTask {

    override fun execute(taskController: ModelTaskController, dataModel: BgDataModel, apps: AllAppsList) {
        val inDock = if (isDock) dataModel.itemsIdMap.filter { it.container == CONTAINER_HOTSEAT }.mapNotNull { it.componentKey }.toSet() else emptySet()
        val old = (dataModel.itemsIdMap[state.containerId] as? PredictedContainerInfo)?.getContents()?.map { it.componentKey }
        var items = createItems(taskController, apps, this.apps.filter { it !in inDock }, count, state.lookupFlag)
        // The dock has room for only some of them, and those have to be the best ones
        if (!isDock && old != null) items = items.keepPlaces(old) { it.componentKey }
        if (items.map { it.componentKey } == old) return
        items.forEach { it.container = state.containerId }
        val container = PredictedContainerInfo(state.containerId, items)
        dataModel.updateAndDispatchItem(container, null)
        taskController.bindUpdatedWorkspaceItems(setOf(container))
        state.storage.write(taskController.context, container.getContents())
    }
}

/** Shows one widget of each of the first [apps] that has some, and that isn't on the home screen. */
class WidgetSuggestionsTask(private val state: PredictorState, private val apps: List<ComponentKey>) : ModelUpdateTask {

    override fun execute(taskController: ModelTaskController, dataModel: BgDataModel, apps: AllAppsList) {
        val onHomeScreen = dataModel.itemsIdMap.filter(WIDGET_FILTER::test).mapNotNull { it.componentKey }.toSet()
        val widgets = dataModel.widgetsModel.widgetsByComponentKeyForPicker
            .filter { (key, widget) -> widget.widgetInfo != null && key !in onHomeScreen }.values
            .groupBy { it.componentName.packageName to it.user }
        val categories = WidgetRecommendationCategoryProvider()
        val items = this.apps.asSequence().map { it.componentName.packageName to it.user }.distinct()
            .mapNotNull { widgets[it]?.first() }
            .take(MAX_WIDGETS)
            .map { PendingAddWidgetInfo(it.widgetInfo, CONTAINER_WIDGETS_PREDICTION, categories.getWidgetRecommendationCategory(taskController.context, it)) }
            .toList()
        val container = PredictedContainerInfo(state.containerId, items)
        dataModel.updateAndDispatchItem(container, null)
        taskController.bindUpdatedWorkspaceItems(setOf(container))
    }

    private companion object {
        const val MAX_WIDGETS = 20
    }
}

/** Everything that was there before stays where it was, and new things take the places of others. [old] has the keys from before. */
internal fun <T, K> List<T>.keepPlaces(old: List<K>, getKey: (T) -> K): List<T> {
    if (old.size != size) return this
    val byKey = associateBy(getKey)
    val new = filter { getKey(it) !in old }.iterator()
    return old.map { byKey[it] ?: new.next() }
}

/** The first [count] of the [keys] that are still there, with their icons. */
internal fun createItems(taskController: ModelTaskController, apps: AllAppsList, keys: List<ComponentKey>, count: Int, flag: CacheLookupFlag): List<WorkspaceItemInfo> {
    val byKey = apps.data.associateBy { it.toComponentKey() }
    return keys.asSequence().mapNotNull(byKey::get).take(count).map { app ->
        taskController.iconCache.getTitleAndIcon(app, flag)
        app.makeWorkspaceItem(taskController.context)
    }.toList()
}
