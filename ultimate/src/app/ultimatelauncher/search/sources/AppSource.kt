package app.ultimatelauncher.search.sources

import android.content.pm.ShortcutInfo
import android.util.Log
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.search.AppFinder
import app.ultimatelauncher.search.AppResult
import app.ultimatelauncher.search.Place
import app.ultimatelauncher.search.SearchMode
import app.ultimatelauncher.search.SearchRequest
import app.ultimatelauncher.search.SearchSource
import app.ultimatelauncher.search.Section
import app.ultimatelauncher.search.ShortcutResult
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.Phone
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.popup.PopupPopulator
import com.android.launcher3.shortcuts.ShortcutRequest

/** Finds apps by their name and nicknames, and the shortcuts of an app if it's the only one. */
class AppSource : SearchSource {

    override fun isOn(settings: UltimateSettings) = settings.searchResultApps.value || SearchMode.isAppsOnly(settings.searchAlgorithm.value)

    override suspend fun find(request: SearchRequest): List<Section> {
        val apps = AppFinder(request.launcher).find(request.apps, request.query)
        val shortcuts = apps.singleOrNull()?.let { getShortcuts(request.launcher, it) }.orEmpty()
        return listOf(Section(Place.APPS, apps.take(request.settings.maxAppSearchResultCount.value).map(::AppResult) + shortcuts.map(::ShortcutResult)))
    }

    private fun getShortcuts(launcher: HomeActivity, app: AppInfo): List<ShortcutInfo> {
        // Android only tells them to the home app
        if (!Phone.usesThisLauncher(launcher)) return emptyList()
        return try {
            val shortcuts = ShortcutRequest(launcher, app.user).withContainer(app.targetComponent).query(ShortcutRequest.PUBLISHED)
            PopupPopulator.sortAndFilterShortcuts(shortcuts)
        } catch (e: RuntimeException) {
            Log.w("AppSource", "No shortcuts of ${app.targetPackage}", e)
            emptyList()
        }
    }
}
