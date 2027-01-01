package app.ultimatelauncher.search

import androidx.annotation.WorkerThread
import app.ultimatelauncher.apps.UsageAccess
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.search.ResultAction.Fill
import app.ultimatelauncher.search.ResultAction.Open
import app.ultimatelauncher.search.ResultAction.Run
import app.ultimatelauncher.search.ResultIcon.Symbol
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.suggestions.Reason
import app.ultimatelauncher.suggestions.Suggestions
import com.android.launcher3.R
import com.android.launcher3.model.data.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the search shows before anything is typed: the apps used last, and the last searches. */
class StartPage(private val launcher: HomeActivity, private val chosenTab: StartTab) {
    private val settings = UltimateSettings.get(launcher)
    private val suggestions = Suggestions.get(launcher)

    /** Without anything to show, the list of all apps stays. */
    val isOn get() = settings.searchResultRecentApps.value || showsSuggestions || showsSearches

    private val showsSuggestions get() = settings.suggestionsInSearch.value && suggestions.isOn
    private val showsSearches get() = settings.searchResultRecentSuggestion.value && !SearchMode.isAppsOnly(settings.searchAlgorithm.value)

    @WorkerThread
    fun load(apps: List<AppInfo>): List<Result> = buildList {
        val columns = launcher.deviceProfile.numShownAllAppsColumns
        val hasTabs = settings.searchTabs.value
        val tab = if (hasTabs) chosenTab else StartTab.RECENT
        var tabApps = emptyList<AppInfo>()
        if (settings.searchResultRecentApps.value) {
            tabApps = tab.find(launcher, apps, settings.recentAppsRows.value * columns)
            if (hasTabs) {
                add(TabsResult(tab))
            } else if (tabApps.isNotEmpty()) {
                add(HeaderResult("recent", launcher.getString(R.string.recent_apps_label), 0))
            }
            tabApps.mapTo(this, ::AppResult)
        }
        if (showsSuggestions) {
            val byKey = apps.associateBy { it.toComponentKey() }
            val suggested = suggestions.now.value.orEmpty().asSequence()
                .mapNotNull { suggestion -> byKey[suggestion.app]?.let { it to suggestion.reason } }
                .filter { (app) -> app !in tabApps }.take(columns).toList()
            if (suggested.isNotEmpty()) add(HeaderResult("suggested", createSuggestionsTitle(suggested.map { it.second }), 0))
            suggested.mapTo(this) { (app) -> AppResult(app) }
        }
        if (settings.searchResultRecentApps.value && tab != StartTab.NEW && !UsageAccess.isGranted(launcher)) add(createAccessHint())
        if (showsSearches) {
            val searches = RecentSearches.getInstance(launcher).getAll().take(settings.maxRecentResultCount.value)
            if (searches.isNotEmpty()) add(HeaderResult("searches", launcher.getString(R.string.recent_searches), 0))
            searches.mapTo(this, ::createRow)
        }
        if (isEmpty()) add(MessageResult(launcher.getString(R.string.search_start_title), launcher.getString(R.string.search_start_text)))
        add(FooterResult(showsAllAppsButton = true))
    }

    /** The headphones are only worth a word if they are why an app is there. */
    private fun createSuggestionsTitle(reasons: List<Reason>) = reasons.firstNotNullOfOrNull { (it as? Reason.Sound)?.name }
        ?.let { Reason.describeSound(launcher, it) } ?: launcher.getString(R.string.suggestions_now)

    private fun createAccessHint() = RowResult(
        key = "usage_access",
        title = launcher.getString(R.string.recent_apps_usage_access_title),
        subtitle = launcher.getString(R.string.recent_apps_usage_access_subtitle),
        icon = Symbol(R.drawable.ic_recent),
        action = Open(UsageAccess.requestIntent(launcher)),
    )

    private fun createRow(search: String) = RowResult(
        key = "search:$search",
        title = search,
        icon = Symbol(R.drawable.ic_recent),
        action = Fill(search),
        buttons = listOf(
            RowButton(
                Symbol(R.drawable.ic_close),
                launcher.getString(R.string.recent_searches_remove),
                Run("forget:$search", leavesSearch = false) {
                    withContext(Dispatchers.IO) { RecentSearches.getInstance(it).remove(search) }
                    it.appsView.searchUiManager.refreshResults()
                },
            ),
        ),
    )
}
