package app.ultimatelauncher.search.sources

import app.ultimatelauncher.online.Online
import app.ultimatelauncher.search.Place
import app.ultimatelauncher.search.ResultAction
import app.ultimatelauncher.search.ResultIcon
import app.ultimatelauncher.search.RowButton
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.SearchRequest
import app.ultimatelauncher.search.SearchSource
import app.ultimatelauncher.search.Section
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Suggestions of the search engine that the user chose. */
class WebSource : SearchSource {
    override val isLocal get() = false
    override val keepsOldResults get() = true

    override fun isOn(settings: UltimateSettings) = settings.searchResultStartPageSuggestion.value && settings.useInternet.value

    override suspend fun find(request: SearchRequest): List<Section> {
        val settings = request.settings
        val engine = settings.webSuggestionProvider.value
        delay(TYPING_MS)
        val suggestions = withTimeoutOrNull(settings.maxWebSuggestionDelay.value.toLong()) {
            Online.getSuggestions(request.launcher, engine.getSuggestionEngine(settings), request.query)
        }.orEmpty()
        // The row above them already searches for the query itself
        val rows = suggestions.map { it.trim() }.filter { it.isNotEmpty() && !it.equals(request.query, ignoreCase = true) }.distinct().take(MAX_RESULTS).map { suggestion ->
            RowResult(
                key = "suggestion:$suggestion",
                title = suggestion,
                icon = ResultIcon.Symbol(R.drawable.ic_search),
                action = ResultAction.Open(engine.createIntent(settings, suggestion)),
                buttons = listOf(RowButton(ResultIcon.Symbol(R.drawable.ic_fill), request.getString(R.string.search_fill, suggestion), ResultAction.Fill("$suggestion "))),
            )
        }
        return listOf(Section(Place.WEB, rows, R.string.all_apps_search_result_suggestions, settings.maxWebSuggestionResultCount.value))
    }

    private companion object {
        /** Don't ask for each letter while the user is still typing. */
        const val TYPING_MS = 120L
        const val MAX_RESULTS = 10
    }
}
