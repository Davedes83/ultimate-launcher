package app.ultimatelauncher.suggestions

import android.content.Context
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_DESKTOP
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_HOTSEAT
import com.android.launcher3.LauncherSettings.Favorites.DESKTOP_ICON_FLAG
import com.android.launcher3.model.data.WorkspaceItemInfo
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** The suggested apps for a widget. */
object SuggestedItems {

    /** The first [count] of the [apps] that aren't in the dock or on the same [page] of the home screen. */
    suspend fun load(context: Context, apps: List<Suggestion>, count: Int, page: Int?): List<WorkspaceItemInfo> = suspendCancellableCoroutine { result ->
        LauncherAppState.getInstance(context).model.enqueueModelUpdateTask { taskController, dataModel, allApps ->
            val inSight = dataModel.itemsIdMap
                .filter { it is WorkspaceItemInfo && (it.container == CONTAINER_HOTSEAT || (it.container == CONTAINER_DESKTOP && it.screenId == page)) }
                .mapNotNull { it.componentKey }.toSet()
            result.resume(createItems(taskController, allApps, apps.map { it.app }.filter { it !in inSight }, count, DESKTOP_ICON_FLAG))
        }
    }
}
