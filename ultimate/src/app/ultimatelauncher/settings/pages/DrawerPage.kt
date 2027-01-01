package app.ultimatelauncher.settings.pages

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import app.ultimatelauncher.apps.WorkApps
import app.ultimatelauncher.drawer.DrawerSearchPlace
import app.ultimatelauncher.drawer.DrawerSortOrder
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.grid.Sideways
import app.ultimatelauncher.search.SearchRoute
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.and
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

internal fun drawerPage(s: UltimateSettings, context: Context) = page(R.string.app_drawer_label) {
    group(R.string.layout) {
        choice(
            s.drawerList,
            R.string.drawer_layout_label,
            listOf(Option(true) { text(R.string.drawer_layout_list) }, Option(false) { text(R.string.drawer_layout_categories) }),
            R.string.drawer_layout_description,
        )
        switch(s.drawerPages, R.string.drawer_pages_label, R.string.drawer_pages_description)
        link(Route.DrawerFolders, R.string.app_drawer_folder, R.string.app_drawer_folder_description, isVisible = { s.drawerList.asState().value })
        link(Route.Categories, R.string.categories_label, R.string.categories_description, isVisible = { !s.drawerList.asState().value })
        // Tabs show the apps of a category and not its tile
        val hasCategories: Condition = { !s.drawerList.asState().value }
        val noTabs = needs(R.string.drawer_tabs_label) { !s.drawerTabs.asState().value }
        slider(s.categoriesPerRow, R.string.categories_per_row, 2..4, summary = R.string.categories_per_row_description, isVisible = hasCategories, obstacle = noTabs)
        switch(s.newAppsTile, R.string.category_new_label, R.string.category_new_description, isVisible = hasCategories, obstacle = noTabs)
        switch(s.drawerTabs, R.string.drawer_tabs_label, R.string.drawer_tabs_description)
        switch(s.hideAllTab, R.string.drawer_hide_all_tab, R.string.drawer_hide_all_tab_description, obstacle = needs(R.string.drawer_tabs_label) { s.drawerTabs.asState().value })
        // The same as in DrawerNavigation: tiles have no letters, and apps only have them by name
        val hasLetters = needs(R.string.drawer_layout_label) { s.drawerList.asState().value || s.drawerTabs.asState().value } and
            needs(R.string.drawer_sort_label) { s.drawerSortOrder.asState().value.isByName }
        switch(s.drawerAlphabetStrip, R.string.drawer_letters_label, R.string.drawer_letters_description, obstacle = hasLetters)
    }
    group(R.string.search_bar_label) {
        choice(s.drawerSearchPlace, R.string.drawer_search_place, DrawerSearchPlace.entries.map { Option(it) { text(it.label) } }, R.string.drawer_search_place_description)
        val isOnTop = needs(R.string.drawer_search_place) { s.drawerSearchPlace.asState().value == DrawerSearchPlace.TOP }
        switch(s.autoShowKeyboardInDrawer, R.string.pref_search_auto_show_keyboard, R.string.auto_show_keyboard_description, obstacle = isOnTop)
        switch(s.appDrawerSearchBarBackground, R.string.pref_all_apps_search_bar_background, R.string.drawer_search_background_description, obstacle = isOnTop)
        switch(s.matchHotseatQsbStyle, R.string.drawer_search_like_dock, R.string.drawer_search_like_dock_description, obstacle = needs(R.string.drawer_search_place) {
            s.drawerSearchPlace.asState().value != DrawerSearchPlace.HIDDEN
        })
        link(Route.Search(SearchRoute.DRAWER_SEARCH), R.string.drawer_search_finds, R.string.search_settings_summary)
    }
    group(R.string.drawer_apps) {
        choice(s.drawerSortOrder, R.string.drawer_sort_label, DrawerSortOrder.options, R.string.drawer_sort_description)
        usageAccess(R.string.drawer_sort_usage_access_description) { s.drawerSortOrder.asState().value == DrawerSortOrder.MOST_USED }
        link(Route.HiddenApps, R.string.hidden_apps_label, R.string.hidden_apps_description) { countApps(s.hiddenApps.asState().value.size) }
        link(Route.LockedApps, R.string.app_lock_label, R.string.app_lock_short_description) { countApps(s.lockedApps.asState().value.size) }
        link(Route.Suggestions, R.string.suggestion_pref_screen_title, R.string.suggestions_description)
    }
    group(R.string.style) {
        glass(s, s.drawerGlass)
        wallpaperAccess { s.drawerGlass.kind.asState().value.needsWallpaper }
        val isPlain: Condition = { !s.sameLook.asState().value && s.drawerGlass.kind.asState().value == GlassKind.NONE }
        color(s.appDrawerBackgroundColor, R.string.app_drawer_bg_color_label, R.string.app_drawer_color_description, isPlain)
        slider(s.drawerOpacity, R.string.background_opacity, 0f..1f, 0.1f, summary = R.string.background_opacity_description, isVisible = isPlain, obstacle = notSolid(s))
    }
    if (WorkApps.getInstance(context).exist) {
        group(R.string.work_apps) {
            switch(s.workTab, R.string.work_tab, R.string.work_tab_description)
            val hasTab: Condition = { s.workTab.asState().value }
            color(s.workProfileTabBackgroundColor, R.string.work_profile_tab_background_label, R.string.work_profile_tab_background_description, hasTab)
            switch(s.workProfileTabContainerBackground, R.string.work_profile_tab_container_background_label, R.string.work_profile_tab_container_description, isVisible = hasTab)
        }
    }
    group(R.string.grid) {
        foldingSlider(s.drawerColumns, s.drawerColumnsUnfolded, R.string.app_drawer_columns, 3..10, R.string.app_drawer_columns_description)
        slider(s.drawerColumnsSideways, R.string.drawer_columns_sideways, Sideways.DRAWER_COLUMNS, R.string.drawer_columns_sideways_description, obstacle = needs(R.string.home_screen_rotation_label, Route.HomeScreen) { s.allowRotation.asState().value })
        slider(s.drawerCellHeightFactor, R.string.row_height_label, 0.3f..1.5f, 0.1f, summary = R.string.row_height_description)
        slider(s.drawerLeftRightMarginFactor, R.string.app_drawer_indent_label, 0f..1.5f, 0.05f, summary = R.string.app_drawer_indent_description)
        slider(s.drawerPaddingTopFactor, R.string.top_padding_label, 1f..2f, 0.05f, summary = R.string.top_padding_description)
    }
    group(R.string.icons) {
        val hasLabels = needs(R.string.show_labels) { s.showIconLabelsInDrawer.asState().value }
        slider(s.drawerIconSizeFactor, R.string.icon_sizes, 0.5f..1.5f, 0.1f, summary = R.string.drawer_icon_size_description)
        switch(s.showIconLabelsInDrawer, R.string.show_labels, R.string.drawer_labels_description)
        slider(s.drawerIconLabelSizeFactor, R.string.label_size, 0.5f..1.5f, 0.1f, summary = R.string.label_size_description, obstacle = hasLabels)
        switch(s.twoLineAllApps, R.string.twoline_label, R.string.twoline_description, obstacle = hasLabels)
    }
    group(R.string.drawer_scrolling) {
        switch(s.rememberPosition, R.string.pref_all_apps_remember_position_title, R.string.pref_all_apps_remember_position_description)
        switch(s.showScrollbar, R.string.pref_all_apps_show_scrollbar_title, R.string.show_scrollbar_description, obstacle = needs(R.string.drawer_pages_label) { !s.drawerPages.asState().value })
        if (hasGoodVibrator(context)) switch(s.appDrawerHapticFeedback, R.string.app_drawer_haptic_feedback_label, R.string.app_drawer_haptic_feedback_description)
    }
}

@Composable
private fun countApps(count: Int) = pluralStringResource(R.plurals.apps_count, count, count)
