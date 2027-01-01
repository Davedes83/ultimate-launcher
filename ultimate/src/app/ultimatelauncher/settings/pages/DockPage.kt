package app.ultimatelauncher.settings.pages

import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import app.ultimatelauncher.dock.DockStyle
import app.ultimatelauncher.dock.DockStylePreference
import app.ultimatelauncher.search.SearchRoute
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.SliderUnit
import app.ultimatelauncher.settings.ui.and
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

internal fun dockPage(s: UltimateSettings) = page(R.string.dock_label) {
    mainSwitch(s.isHotseatEnabled, R.string.show_hotseat_title, R.string.show_hotseat_description)
    preview(isVisible = { LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT }) { DockPreview() }
    group(R.string.style) {
        val isSame: Condition = { s.sameLook.asState().value }
        val hasBackground: Condition = { s.hotseatBG.asState().value }
        val isFree: Condition = { hasBackground() && !isSame() }
        switch(s.hotseatBG, R.string.hotseat_background, R.string.hotseat_background_description)
        link(Route.Glass, R.string.dock_style, R.string.same_look_is_on, isVisible = { hasBackground() && isSame() }) { text(R.string.same_look_short) }
        val hasGlass: Condition = { hasBackground() && s.dockStyle.asState().value.glass != null }
        custom(R.string.dock_style, isVisible = isFree) {
            val style by s.dockStyle.asState()
            val askForAccess = rememberAccessQuestion()
            DockStylePreference(selected = style, onSelect = {
                s.setDockStyle(it)
                askForAccess(it.glass)
            })
        }
        glassTint(s, s.dockGlass) { hasGlass() && !isSame() }
        searchBarGlassSwitch(s) { hasGlass() && s.hasDockSearch.asState().value }
        wallpaperAccess { hasBackground() && s.dockStyle.asState().value.glass?.needsWallpaper == true }
        color(s.hotseatBackgroundColor, R.string.hotseat_bg_color_label, R.string.hotseat_bg_color_description, isVisible = { isFree() && s.dockStyle.asState().value == DockStyle.COLOR })
        switch(s.dockShadow, R.string.dock_shadow, R.string.dock_shadow_description, obstacle = needs(R.string.hotseat_background, isMet = hasBackground) and
            needs(R.string.dock_style) { s.dockStyle.asState().value != DockStyle.COLOR })
        slider(s.hotseatBackgroundCornerRadius, R.string.hotseat_bg_corner_radius, 0f..100f, 1f, SliderUnit.DP, R.string.hotseat_bg_corner_radius_description, obstacle = needs(R.string.hotseat_background, isMet = hasBackground))
        slider(s.hotseatBGAlpha, R.string.hotseat_bg_alpha, 5..100, 5, SliderUnit.PERCENT, R.string.background_opacity_description, { isFree() && !hasGlass() }, notSolid(s))
    }
    group(R.string.search_bar_label) {
        link(Route.Search(SearchRoute.DOCK_SEARCH), R.string.search_bar_label, R.string.dock_search_bar_description) {
            text(if (s.hasDockSearch.asState().value) R.string.side_dock_on else R.string.side_dock_off)
        }
    }
    group(R.string.grid) {
        foldingSlider(s.hotseatColumns, s.hotseatColumnsUnfolded, R.string.dock_icons, 3..10, R.string.dock_icons_description)
        slider(s.hotseatRows, R.string.dock_rows, 1..2, summary = R.string.dock_rows_description)
        slider(s.dockPages, R.string.dock_pages, 1..5, summary = R.string.dock_pages_description)
        slider(s.dockSideSpace, R.string.dock_side_space, -40..80, 4, SliderUnit.DP, R.string.dock_side_space_description)
        slider(s.hotseatBottomFactor, R.string.hotseat_bottom_space_label, 0f..1.7f, 0.1f, summary = R.string.hotseat_bottom_space_description)
    }
    group(R.string.dock_margins, R.string.dock_margins_description, isVisible = { s.hotseatBG.asState().value }) {
        slider(s.hotseatBGHorizontalInsetLeft, R.string.hotseat_bg_horizontal_inset_left, -50..100, 5, SliderUnit.PX, R.string.dock_margin_left_description)
        slider(s.hotseatBGHorizontalInsetRight, R.string.hotseat_bg_horizontal_inset_right, -50..100, 5, SliderUnit.PX, R.string.dock_margin_right_description)
        slider(s.hotseatBGVerticalInsetTop, R.string.hotseat_bg_vertical_inset_top, 0..100, 5, SliderUnit.PX, R.string.dock_margin_top_description)
        slider(s.hotseatBGVerticalInsetBottom, R.string.hotseat_bg_vertical_inset_bottom, 0..100, 5, SliderUnit.PX, R.string.dock_margin_bottom_description)
    }
    group(R.string.icons) {
        switch(s.enableLabelInDock, R.string.show_labels, R.string.dock_labels_description)
        switch(s.dockSuggestions, R.string.dock_suggestions, R.string.dock_suggestions_description, obstacle = needs(R.string.global_predictions_label, Route.Suggestions) { s.enableGlobalPrediction.asState().value })
        switch(s.foldersInDock, R.string.dock_folders, R.string.dock_folders_description)
    }
}

/** The new looks are made for round corners. A radius that the user chose stays. */
internal fun UltimateSettings.setDockStyle(style: DockStyle) {
    if (style != DockStyle.COLOR && !hotseatBackgroundCornerRadius.isSet) hotseatBackgroundCornerRadius.set(DockStyle.CORNER_RADIUS)
    dockStyle.set(style)
}
