package app.ultimatelauncher.settings.pages

import android.content.Context
import android.view.View
import app.ultimatelauncher.glance.Glance
import app.ultimatelauncher.glance.GlanceCalendar
import app.ultimatelauncher.glance.GlanceMode
import app.ultimatelauncher.glance.GlancePosition
import app.ultimatelauncher.glance.GlanceTimeFormat
import app.ultimatelauncher.glance.SMARTSPACER_PACKAGE
import app.ultimatelauncher.glance.cards.GoogleCards
import app.ultimatelauncher.glance.cards.RainCards
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

/** [isWidget] is for the widget, which has the same settings but isn't turned on and off here. */
internal fun atAGlancePage(s: UltimateSettings, context: Context, isWidget: Boolean) = page(R.string.smartspace_widget) {
    val isOurs: Condition = { isWidget || s.smartspaceMode.asState().value == GlanceMode.OWN }
    val isRightToLeft = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
    if (!isWidget) mainSwitch(s.enableSmartspace, R.string.smartspace_widget_toggle_label, R.string.glance_on_home_description)
    content(isOurs) { GlancePreview() }
    group {
        custom(R.string.glance_style, R.string.glance_style_description, isOurs) { GlanceStyleChoice() }
        slider(s.smartspaceSize, R.string.smartspace_size, 0.6f..2f, 0.1f, summary = R.string.smartspace_size_description, isVisible = isOurs)
        choice(s.smartspacePosition, R.string.drawer_search_place, GlancePosition.entries.map { Option(it) { text(it.getLabel(isRightToLeft)) } }, R.string.smartspace_position_description, isVisible = isOurs)
        if (!isWidget) {
            choice(s.smartspaceMode, R.string.smartspace_mode_label, GlanceMode.entries.map { Option(it, it.isAvailable(context)) { text(it.label) } }, R.string.smartspace_mode_description)
        }
    }
    group(R.string.what_to_show, isVisible = isOurs) {
        val isGoogle: Condition = { GoogleCards.isWeatherShown(context, s.smartspaceAagWidget.asState().value, s.smartspaceWeather.asState().value) }
        Glance.get(context).sources.filter { it.isAvailable }.forEach { source ->
            // The rain is from another service, and would sometimes say the opposite of Google
            val obstacle = if (source is RainCards) needs(R.string.weather_from_google) { !isGoogle() } else null
            custom(source.label, source.description, obstacle = obstacle) { GlanceSourceRow(source) }
        }
        link(Route.Weather(), R.string.glance_weather_place, R.string.glance_weather_place_description) { s.weatherPlace.asState().value?.name }
    }
    group(R.string.smartspace_date_and_time, isVisible = isOurs) {
        // Some calendars always show the same
        val canChoose: Condition = { s.smartspaceCalendar.asState().value == GlanceCalendar.GREGORIAN }
        // One of the two has to stay
        switch(s.smartspaceShowDate, R.string.smartspace_date, R.string.smartspace_date_description, isEnabled = { s.smartspaceShowTime.asState().value }, obstacle = needs(R.string.smartspace_calendar, isMet = canChoose))
        choice(s.smartspaceCalendar, R.string.smartspace_calendar, GlanceCalendar.entries.map { Option(it) { text(it.label) } }, R.string.smartspace_calendar_description, obstacle = needs(R.string.smartspace_date) {
            s.smartspaceShowDate.asState().value || !canChoose()
        })
        switch(s.smartspaceShowTime, R.string.smartspace_time, R.string.smartspace_time_description, isEnabled = { s.smartspaceShowDate.asState().value }, obstacle = needs(R.string.smartspace_calendar, isMet = canChoose))
        choice(s.smartspaceTimeFormat, R.string.smartspace_time_format, GlanceTimeFormat.entries.map { Option(it) { text(it.label) } }, R.string.smartspace_time_format_description)
    }
    group(R.string.smartspacer_settings, isVisible = { !isWidget && s.smartspaceMode.asState().value == GlanceMode.SMARTSPACER }) {
        slider(s.smartspacerMaxCount, R.string.maximum_number_of_targets, 5..15, summary = R.string.maximum_number_of_targets_description)
        action(R.string.open_smartspacer_settings) { app ->
            app.packageManager.getLaunchIntentForPackage(SMARTSPACER_PACKAGE)?.let { app.startActivity(it) }
        }
    }
}
