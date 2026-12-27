package app.ultimatelauncher.search.sources

import android.content.Intent
import android.net.Uri
import android.util.Patterns
import app.ultimatelauncher.search.Place
import app.ultimatelauncher.search.ResultAction
import app.ultimatelauncher.search.ResultIcon
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.SearchMode
import app.ultimatelauncher.search.SearchRequest
import app.ultimatelauncher.search.SearchSource
import app.ultimatelauncher.search.Section
import app.ultimatelauncher.search.WebEngine
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R

/** Rows that go on with the search in the browser or in the app store, and open web addresses. */
class ElsewhereSource : SearchSource {

    override fun isOn(settings: UltimateSettings) = true

    override suspend fun find(request: SearchRequest): List<Section> {
        // Nothing is sent before the user taps one of them
        val hasWeb = !SearchMode.isAppsOnly(request.settings.searchAlgorithm.value)
        return listOf(
            Section(Place.POSSIBLE_COMMANDS, listOfNotNull(if (hasWeb) createWebsite(request) else null)),
            // The suggestions come below it
            Section(Place.WEB, listOfNotNull(if (hasWeb) createWebSearch(request) else null), R.string.all_apps_search_result_suggestions),
            Section(Place.ELSEWHERE, listOfNotNull(createStoreSearch(request))),
        )
    }

    /** "example.com" */
    private fun createWebsite(request: SearchRequest): RowResult? {
        val address = request.query.trim()
        if (!Patterns.WEB_URL.matcher(address).matches()) return null
        val uri = Uri.parse(if ("://" in address) address else "https://$address")
        return RowResult(
            key = "website",
            title = request.getString(R.string.search_open_website, address),
            icon = ResultIcon.Symbol(R.drawable.ic_website),
            action = ResultAction.Open(Intent(Intent.ACTION_VIEW, uri)),
        )
    }

    private fun createWebSearch(request: SearchRequest): RowResult {
        val engine = request.settings.webSuggestionProvider.value
        return RowResult(
            key = "web",
            title = request.getString(R.string.all_apps_search_on_web_message, engine.getName(request)),
            icon = if (engine == WebEngine.CUSTOM) ResultIcon.Symbol(engine.icon) else ResultIcon.Drawing(engine.icon),
            action = ResultAction.Open(engine.createIntent(request.settings, request.query)),
        )
    }

    private fun createStoreSearch(request: SearchRequest): RowResult? {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?c=apps&q=" + Uri.encode(request.query)))
        if (intent.resolveActivity(request.launcher.packageManager) == null) return null
        return RowResult(
            key = "store",
            title = request.getString(R.string.all_apps_search_market_message),
            icon = ResultIcon.Symbol(R.drawable.ic_open_in_store),
            action = ResultAction.Open(intent),
        )
    }
}
