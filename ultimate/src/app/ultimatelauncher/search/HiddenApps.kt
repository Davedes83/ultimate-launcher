package app.ultimatelauncher.search

import app.ultimatelauncher.settings.HiddenAppsInSearch
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.model.data.AppInfo

/** Whether the search may show an app that the user has hidden. */
class HiddenApps(settings: UltimateSettings) {
    private val apps = settings.hiddenApps.value
    private val rule = settings.hiddenAppsInSearch.value

    fun mayShow(app: AppInfo, query: String): Boolean {
        if (rule == HiddenAppsInSearch.ALWAYS || app.toComponentKey().toString() !in apps) return true
        return rule == HiddenAppsInSearch.IF_NAME_TYPED && app.title.toString().equals(query.trim(), ignoreCase = true)
    }
}
