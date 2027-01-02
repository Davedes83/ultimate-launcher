package app.ultimatelauncher.settings.pages

import android.Manifest
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ultimatelauncher.Edition
import app.ultimatelauncher.search.FileAccess
import app.ultimatelauncher.search.RecentSearches
import app.ultimatelauncher.search.SearchMode
import app.ultimatelauncher.search.SearchProviderId
import app.ultimatelauncher.search.SearchRoute
import app.ultimatelauncher.search.WebEngine
import app.ultimatelauncher.settings.HiddenAppsInSearch
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.GroupBuilder
import app.ultimatelauncher.settings.ui.LinkSwitchRow
import app.ultimatelauncher.settings.ui.ObstacleFinder
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.SliderUnit
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.TextRow
import app.ultimatelauncher.settings.ui.and
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.rememberPermission
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.suggestions.SuggestionSource
import com.android.launcher3.R
import com.android.launcher3.util.Executors.MODEL_EXECUTOR

/** The search that opens with a swipe up, and in the list of all apps. */
internal fun searchPage(s: UltimateSettings, context: Context) = page(R.string.search_settings_label) {
    // The other one only finds apps
    val isFullSearch: Condition = { !SearchMode.isAppsOnly(s.searchAlgorithm.asState().value) }

    val findsAll = needs(R.string.search_mode, isMet = isFullSearch)

    group(R.string.recent_apps_label) {
        switch(s.searchResultRecentApps, R.string.recent_apps_label, R.string.recent_apps_description)
        val hasRecentApps = needs(R.string.recent_apps_label) { s.searchResultRecentApps.asState().value }
        switch(s.searchTabs, R.string.search_tabs_label, R.string.search_tabs_description, obstacle = hasRecentApps)
        slider(s.recentAppsRows, R.string.recent_apps_rows, 1..4, summary = R.string.recent_apps_rows_description, obstacle = hasRecentApps)
        usageAccess(R.string.recent_apps_usage_access_description) { s.searchResultRecentApps.asState().value }
    }
    group {
        switch(
            s.suggestionsInSearch,
            R.string.app_predictions_label,
            R.string.suggestions_in_search,
            obstacle = needs(R.string.global_predictions_label, Route.Suggestions) { s.enableGlobalPrediction.asState().value } and
                needs(R.string.prediction_mode_label, Route.Suggestions) { s.suggestionSource.asState().value == SuggestionSource.OWN },
        )
    }
    group(R.string.show_search_result_types) {
        linkSwitch(s, SearchProviderId.APPS, isEnabled = isFullSearch) { text(R.string.search_apps_description) }
        linkSwitch(s, SearchProviderId.WEB, obstacle = findsAll) {
            val provider by s.webSuggestionProvider.asState()
            when {
                !s.useInternet.asState().value -> text(R.string.online_needed)
                provider == WebEngine.CUSTOM -> text(provider.label)
                else -> text(R.string.search_pref_result_web_provider_description, text(provider.label))
            }
        }
        if (!Edition.isPlay) linkSwitch(s, SearchProviderId.CONTACTS, { rememberPermission(Manifest.permission.READ_CONTACTS).isGranted }, findsAll) {
            text(R.string.search_pref_result_contacts_description)
        }
        if (!Edition.isPlay) linkSwitch(s, SearchProviderId.FILES, { FileAccess.of(context).collectAsStateWithLifecycle().value.isAny }, findsAll) {
            text(R.string.search_pref_result_files_description)
        }
        linkSwitch(s, SearchProviderId.SETTINGS, obstacle = findsAll) { text(R.string.search_phone_settings_description) }
        linkSwitch(s, SearchProviderId.HISTORY, obstacle = findsAll) { text(R.string.search_history_description) }
        switch(s.searchResultCalculator, R.string.all_apps_search_result_calculator, R.string.search_calculator_description, obstacle = findsAll)
        switch(s.searchResultCommands, R.string.commands_label, R.string.commands_description, obstacle = findsAll)
        link(Route.Online, R.string.online_label, if (Edition.isPlay) R.string.online_summary_store else R.string.online_summary, obstacle = findsAll)
    }
    group(R.string.search_how) {
        choice(
            s.searchAlgorithm,
            R.string.search_mode,
            listOf(
                Option(SearchMode.EVERYTHING) { text(R.string.search_mode_everything) },
                Option(SearchMode.APPS_ONLY) { text(R.string.search_mode_apps) },
            ),
            R.string.search_mode_description,
        )
        choice(s.hiddenAppsInSearch, R.string.show_hidden_apps_in_search_results, HiddenAppsInSearch.options, R.string.hidden_apps_in_search_description, isVisible = { s.hiddenApps.asState().value.isNotEmpty() })
    }
    group(R.string.search_bars) {
        link(Route.Drawer, R.string.search_drawer_label, R.string.search_drawer_description) { text(s.drawerSearchPlace.asState().value.label) }
        link(Route.Search(SearchRoute.DOCK_SEARCH), R.string.search_dock_label, R.string.dock_search_bar_description)
    }
}

/** One of the things that the search finds. */
internal fun searchResultPage(s: UltimateSettings, type: SearchProviderId, context: Context) = when (type) {
    SearchProviderId.CONTACTS -> contactsPage(s)

    SearchProviderId.FILES -> filesPage(s, context)

    else -> page(type.title) {
        mainSwitch(type.getSetting(s), type.title, type.description)
        group {
            slider(type.getMaxCount(s), type.maxCountTitle, 2..10, summary = R.string.max_results_description)
            when (type) {
                SearchProviderId.APPS -> switch(s.enableFuzzySearch, R.string.search_typos, R.string.search_typos_description)

                SearchProviderId.HISTORY -> action(R.string.clear_history) { context ->
                    MODEL_EXECUTOR.execute { RecentSearches.getInstance(context).clear() }
                }

                SearchProviderId.WEB -> {
                    val isOwn: Condition = { s.webSuggestionProvider.asState().value == WebEngine.CUSTOM }
                    slider(s.maxWebSuggestionDelay, R.string.max_web_suggestion_delay, 500..5000, 500, SliderUnit.MILLISECONDS, R.string.max_web_suggestion_delay_description)
                    choice(s.webSuggestionProvider, R.string.allapps_web_suggestion_provider_label, WebEngine.entries.map { Option(it) { text(it.label) } }, R.string.web_engine_description)
                    custom(R.string.custom_search_label, isVisible = isOwn) {
                        val name by s.webSuggestionProviderName.asState()
                        TextRow(text(R.string.custom_search_label), name, s.webSuggestionProviderName::set, placeholder = text(R.string.custom), isValid = { it.isNotBlank() })
                    }
                    listOf(
                        Triple(s.webSuggestionProviderUrl, R.string.custom_search_url, R.string.custom_search_input_hint),
                        Triple(s.webSuggestionProviderSuggestionsUrl, R.string.custom_search_suggestions_url, R.string.custom_search_suggestions_hint),
                    ).forEach { (setting, title, hint) ->
                        custom(title, isVisible = isOwn) {
                            val url by setting.asState()
                            TextRow(text(title), url, setting::set, placeholder = text(R.string.custom_search_input_placeholder), hint = text(hint), isValid = { "%s" in it })
                        }
                    }
                }

                else -> {}
            }
        }
    }
}

internal val SearchProviderId.title
    get() = when (this) {
        SearchProviderId.APPS -> R.string.search_pref_result_apps_and_shortcuts_title
        SearchProviderId.CONTACTS -> R.string.search_pref_result_people_title
        SearchProviderId.FILES -> R.string.search_pref_result_files_title
        SearchProviderId.HISTORY -> R.string.recent_searches
        SearchProviderId.SETTINGS -> R.string.search_settings_found
        SearchProviderId.WEB -> R.string.search_pref_result_web_title
    }

private val SearchProviderId.description
    get() = when (this) {
        SearchProviderId.APPS -> R.string.search_apps_description
        SearchProviderId.CONTACTS -> R.string.search_pref_result_contacts_description
        SearchProviderId.FILES -> R.string.search_pref_result_files_description
        SearchProviderId.HISTORY -> R.string.search_history_description
        SearchProviderId.SETTINGS -> R.string.search_phone_settings_description
        SearchProviderId.WEB -> R.string.online_suggestions_description
    }

internal fun SearchProviderId.getSetting(s: UltimateSettings) = when (this) {
    SearchProviderId.APPS -> s.searchResultApps
    SearchProviderId.CONTACTS -> s.searchResultPeople
    SearchProviderId.FILES -> s.searchResultFilesToggle
    SearchProviderId.HISTORY -> s.searchResultRecentSuggestion
    SearchProviderId.SETTINGS -> s.searchResultSettingsEntry
    SearchProviderId.WEB -> s.searchResultStartPageSuggestion
}

private fun SearchProviderId.getMaxCount(s: UltimateSettings) = when (this) {
    SearchProviderId.APPS -> s.maxAppSearchResultCount
    SearchProviderId.CONTACTS -> s.maxPeopleResultCount
    SearchProviderId.FILES -> s.maxFileResultCount
    SearchProviderId.HISTORY -> s.maxRecentResultCount
    SearchProviderId.SETTINGS -> s.maxSettingsEntryResultCount
    SearchProviderId.WEB -> s.maxWebSuggestionResultCount
}

private val SearchProviderId.maxCountTitle
    get() = when (this) {
        SearchProviderId.APPS -> R.string.max_apps_result_count_title
        SearchProviderId.CONTACTS -> R.string.max_people_result_count_title
        SearchProviderId.FILES -> R.string.max_file_result_count_title
        SearchProviderId.HISTORY -> R.string.max_recent_result_count_title
        SearchProviderId.SETTINGS -> R.string.max_settings_entry_result_count_title
        SearchProviderId.WEB -> R.string.max_suggestion_result_count_title
    }

private fun contactsPage(s: UltimateSettings) = page(R.string.search_pref_result_people_title) {
    group {
        custom(R.string.search_pref_result_people_title) {
            val access = rememberPermission(Manifest.permission.READ_CONTACTS) { if (it) s.searchResultPeople.set(true) }
            val isOn = s.searchResultPeople.asState().value
            SwitchRow(
                title = text(R.string.search_pref_result_people_title),
                isOn = isOn && access.isGranted,
                onChange = { if (access.isGranted) s.searchResultPeople.set(it) else access.ask() },
                summary = text(if (access.isGranted) R.string.search_pref_result_contacts_description else R.string.permissions_needed),
            )
        }
        slider(s.maxPeopleResultCount, R.string.max_people_result_count_title, 2..10, summary = R.string.max_people_description, isVisible = {
            s.searchResultPeople.asState().value && rememberPermission(Manifest.permission.READ_CONTACTS).isGranted
        })
    }
}

/** Opens the page of a [type], with the switch for it on the row. */
private fun GroupBuilder.linkSwitch(
    s: UltimateSettings,
    type: SearchProviderId,
    isEnabled: Condition? = null,
    obstacle: ObstacleFinder? = null,
    summary: (@Composable () -> String)? = null,
) = custom(type.title, obstacle = obstacle) {
    val navigation = LocalNavigation.current
    val setting = type.getSetting(s)
    val isOn = setting.asState().value
    val canChange = isEnabled?.invoke() ?: true
    val context = LocalContext.current
    LinkSwitchRow(
        title = text(type.title),
        // The search always finds apps
        isOn = if (canChange) isOn else type == SearchProviderId.APPS,
        onChange = { if (type == SearchProviderId.FILES) setFindsFiles(s, context, it) else setting.set(it) },
        onClick = { navigation.navigate(Route.SearchResult(type)) },
        summary = summary?.invoke(),
        isSwitchEnabled = canChange,
    )
}
