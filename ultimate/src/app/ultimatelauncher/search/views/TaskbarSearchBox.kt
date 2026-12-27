package app.ultimatelauncher.search.views

import android.content.Context
import android.util.AttributeSet
import app.ultimatelauncher.search.AppFinder
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherAppState
import com.android.launcher3.allapps.BaseAllAppsAdapter
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.allapps.search.AppsSearchContainerLayout
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.search.SearchAlgorithm
import com.android.launcher3.search.SearchCallback
import com.android.launcher3.util.Executors

/** The search in the list of apps of the taskbar on tablets and foldables. It only finds apps. */
class TaskbarSearchBox(context: Context, attrs: AttributeSet?) : AppsSearchContainerLayout(context, attrs) {

    override fun createSearchAlgorithm() = object : SearchAlgorithm<AdapterItem> {
        private val model = LauncherAppState.getInstance(context).model
        private val finder = AppFinder(context)

        /** Tells the last search from earlier ones that are still running. */
        @Volatile
        private var current: Any? = null

        override fun doSearch(query: String, callback: SearchCallback<AdapterItem>) {
            val search = Any()
            current = search
            model.enqueueModelUpdateTask { _, _, apps ->
                if (current !== search) return@enqueueModelUpdateTask
                val maxCount = UltimateSettings.get(context).maxAppSearchResultCount.value
                val items = finder.find(apps.data.toList(), query).take(maxCount).mapTo(ArrayList(), AdapterItem::asApp)
                if (items.isEmpty()) items += createMessage(query)
                Executors.MAIN_EXECUTOR.execute { if (current === search) callback.onSearchResult(query, items) }
            }
        }

        override fun cancel(interruptActiveRequests: Boolean) {
            if (interruptActiveRequests) current = null
        }
    }

    private fun createMessage(query: String) = AdapterItem(BaseAllAppsAdapter.VIEW_TYPE_EMPTY_SEARCH).apply {
        itemInfo = AppInfo().apply { title = query }
    }
}
