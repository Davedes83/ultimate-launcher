package app.ultimatelauncher.settings.pages

import android.content.Context
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import app.ultimatelauncher.apps.UsageAccess
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.rememberUsageAccess
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.suggestions.SuggestionSource
import app.ultimatelauncher.suggestions.Suggestions
import com.android.launcher3.R

/** The apps that the launcher suggests, where it shows them, and how it finds them. */
internal fun suggestionsPage(s: UltimateSettings, context: Context) = page(R.string.suggestion_pref_screen_title) {
    val isOwn: Condition = { s.suggestionSource.asState().value == SuggestionSource.OWN }
    mainSwitch(s.enableGlobalPrediction, R.string.global_predictions_label, R.string.suggestions_description)
    content(isOwn) { SuggestedNow() }

    group(R.string.suggestions_places) {
        switch(s.showSuggestedAppsInDrawer, R.string.app_drawer_label, R.string.suggestions_in_drawer)
        switch(s.suggestionsInSearch, R.string.search_settings_label, R.string.suggestions_in_search, obstacle = needs(R.string.prediction_mode_label, isMet = isOwn))
        switch(s.dockSuggestions, R.string.dock_label, R.string.dock_suggestions_description)
    }

    group(R.string.suggestions_clues, footer = R.string.suggestions_private, isVisible = isOwn) {
        switch(s.suggestByTime, R.string.suggest_by_time, R.string.suggest_by_time_description)
        switch(s.suggestBySound, R.string.suggest_by_sound, R.string.suggest_by_sound_description)
        switch(s.suggestByPower, R.string.suggest_by_power, R.string.suggest_by_power_description)
        switch(s.suggestByOrder, R.string.suggest_by_order, R.string.suggest_by_order_description)
        custom(R.string.prediction_weighted_usage_stats_label, R.string.suggestions_usage_description) {
            val current = LocalContext.current
            val hasAccess = rememberUsageAccess()
            SwitchRow(
                title = text(R.string.prediction_weighted_usage_stats_label),
                isOn = s.suggestionsFromUsage.asState().value && hasAccess,
                onChange = {
                    s.suggestionsFromUsage.set(it)
                    if (it && !hasAccess) current.startActivity(UsageAccess.requestIntent(current))
                },
                summary = text(R.string.suggestions_usage_description),
            )
        }
    }

    group(isVisible = isOwn) {
        link(Route.NeverSuggested, R.string.dismissed_prediction_apps_label, R.string.dismissed_prediction_apps_description) {
            val count = s.neverSuggested.asState().value.size
            pluralStringResource(R.plurals.apps_count, count, count)
        }
        action(R.string.suggestions_forget, R.string.suggestions_forget_description, question = R.string.suggestions_forget_question) { Suggestions.get(it).forget() }
    }

    // Android only lets a few launchers use its own suggestions
    val sources = SuggestionSource.entries.filter { it.isAvailable(context) }
    group(isVisible = { SuggestionSource.SYSTEM in sources || !isOwn() }) {
        choice(s.suggestionSource, R.string.prediction_mode_label, sources.map { Option(it) { text(it.label) } }, R.string.prediction_mode_description)
        if (SYSTEM_SETTINGS.resolveActivity(context.packageManager) != null) {
            action(R.string.prediction_system_settings, isVisible = { s.suggestionSource.asState().value == SuggestionSource.SYSTEM }) { it.startActivity(SYSTEM_SETTINGS) }
        }
    }
}

private val SYSTEM_SETTINGS = Intent("android.settings.ACTION_CONTENT_SUGGESTIONS_SETTINGS")
