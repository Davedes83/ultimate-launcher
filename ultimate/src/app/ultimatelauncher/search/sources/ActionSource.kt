package app.ultimatelauncher.search.sources

import app.ultimatelauncher.gestures.SimpleAction
import app.ultimatelauncher.search.Place
import app.ultimatelauncher.search.ResultAction
import app.ultimatelauncher.search.ResultIcon
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.SearchRequest
import app.ultimatelauncher.search.SearchSource
import app.ultimatelauncher.search.Section
import app.ultimatelauncher.search.TextMatcher
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R

/** Finds what a gesture can do too, for example "flashlight" or "screenshot". */
class ActionSource : SearchSource {

    override fun isOn(settings: UltimateSettings) = settings.searchResultCommands.value

    override suspend fun find(request: SearchRequest): List<Section> {
        if (request.query.length < MIN_LENGTH) return emptyList()
        val matcher = TextMatcher(request.query)
        val found = ACTIONS.filter { action -> action.isUseful(request.launcher) && matcher.rate(action.getLabel(request.launcher))?.let { it < TextMatcher.MIDDLE } == true }
        // Words such as "open" are in many of them
        if (found.size > MAX_RESULTS) return emptyList()
        return listOf(Section(Place.POSSIBLE_COMMANDS, found.map { createRow(request, it) }))
    }

    private fun createRow(request: SearchRequest, action: SimpleAction): RowResult {
        val name = action.getLabel(request.launcher)
        return RowResult(
            key = "action:$name",
            title = name,
            subtitle = request.getString(R.string.search_action),
            icon = ResultIcon.Symbol(action.icon),
            action = ResultAction.Run(name) { launcher -> launcher.gestures.run(action) },
        )
    }

    private companion object {
        const val MIN_LENGTH = 3
        const val MAX_RESULTS = 3

        /** All but those that lead back to the search. */
        val ACTIONS = SimpleAction.entries - setOf(SimpleAction.NOTHING, SimpleAction.SEARCH_APPS, SimpleAction.DOCK_SEARCH, SimpleAction.APP_DRAWER)
    }
}
