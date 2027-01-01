package app.ultimatelauncher.settings.pages

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.widget.Toast
import androidx.compose.ui.res.stringResource
import app.ultimatelauncher.colors.WallpaperTextColor
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.home.RecentsProvider
import app.ultimatelauncher.pageeffects.PageEffect
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.ThemeChoice
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.SliderUnit
import app.ultimatelauncher.settings.ui.and
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.widgets.WidgetCorners
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.celllayout.CellPosMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

internal fun homeScreenPage(s: UltimateSettings, context: Context) = page(R.string.home_screen_label) {
    val canMove = needs(R.string.ease_motion, Route.Ease) { !s.lessMotion.asState().value }
    group(R.string.layout) {
        link(Route.Grid, R.string.home_screen_grid, R.string.home_screen_grid_description) {
            stringResource(R.string.x_by_y, s.workspaceColumns.asState().value, s.workspaceRows.asState().value)
        }
        slider(s.workspacePaddingHorizontalFactor, R.string.horizontal_padding_label, 0f..2f, 0.05f, summary = R.string.horizontal_padding_description)
        slider(s.workspacePaddingVerticalFactor, R.string.vertical_padding_label, 0f..2f, 0.05f, summary = R.string.vertical_padding_description)
        switch(s.lockHomeScreen, R.string.home_screen_lock, R.string.home_screen_lock_description)
        homeLayout(s)
        // New apps can't get an icon while nothing on the home screen may change, and without the drawer they always do
        switch(
            s.addIconToHome,
            R.string.auto_add_shortcuts_label,
            R.string.auto_add_shortcuts_description,
            obstacle = needs(R.string.all_on_home_label) { !s.deckLayout.asState().value } and needs(R.string.home_screen_lock) { !s.lockHomeScreen.asState().value },
        )
    }
    group(R.string.icons) {
        slider(s.homeIconSizeFactor, R.string.icon_sizes, 0.5f..1.5f, 0.1f, summary = R.string.home_icon_size_description)
        switch(s.showIconLabelsOnHomeScreen, R.string.show_labels, R.string.home_labels_description)
        val hasLabels = needs(R.string.show_labels) { s.showIconLabelsOnHomeScreen.asState().value }
        slider(s.homeIconLabelSizeFactor, R.string.label_size, 0.5f..1.5f, 0.1f, summary = R.string.label_size_description, obstacle = hasLabels)
        choice(s.workspaceTextColor, R.string.home_screen_text_color, WallpaperTextColor.options, R.string.home_screen_text_color_description)
    }
    group(R.string.wallpaper) {
        link(Route.VideoWallpaper, R.string.video_wallpaper_label, R.string.video_wallpaper_description)
        switch(s.wallpaperScrolling, R.string.wallpaper_scrolling_label, R.string.wallpaper_scrolling_description, obstacle = canMove)
        switch(s.dimWallpaper, R.string.dim_wallpaper, R.string.dim_wallpaper_description, obstacle = needs(R.string.theme_label, Route.Look) { s.launcherTheme.asState().value != ThemeChoice.LIGHT })
        val isBlurred: Condition = { s.enableWallpaperBlur.asState().value }
        switch(s.enableWallpaperBlur, R.string.soft_wallpaper, R.string.soft_wallpaper_description)
        slider(s.wallpaperBlur, R.string.soft_wallpaper_strength, 5..100, 5, SliderUnit.PERCENT, R.string.soft_wallpaper_strength_description, obstacle = needs(R.string.soft_wallpaper, isMet = isBlurred))
        wallpaperAccess(R.string.soft_wallpaper_access, R.string.soft_wallpaper_access_description, R.string.soft_wallpaper_live, isBlurred)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            switch(s.wallpaperDepthEffect, R.string.wallpaper_depth_effect_label, R.string.wallpaper_depth_effect_description)
        }
        switch(s.showTopShadow, R.string.show_sys_ui_scrim, R.string.show_sys_ui_scrim_description)
    }
    group(R.string.navigation_bar) {
        switch(s.showNavigationBar, R.string.show_navigation_bar, R.string.show_navigation_bar_description)
    }
    group(R.string.status_bar_label) {
        switch(s.showStatusBar, R.string.show_status_bar, R.string.show_status_bar_description)
        val hasStatusBar = needs(R.string.show_status_bar) { s.showStatusBar.asState().value }
        switch(s.darkStatusBar, R.string.dark_status_bar_label, R.string.dark_status_bar_description, obstacle = hasStatusBar)
        if (RecentsProvider.isActive) {
            switch(s.statusBarClock, R.string.status_bar_clock_label, R.string.status_bar_clock_description, obstacle = hasStatusBar)
        }
    }
    group(R.string.home_pages) {
        choice(s.homePageEffect, R.string.page_effect_label, PageEffect.options, R.string.page_effect_description, obstacle = canMove)
        switch(s.infiniteScrolling, R.string.infinite_scrolling_label, R.string.infinite_scrolling_description)
        slider(s.pageIndicatorHeightFactor, R.string.page_indicator_height, 0f..1f, 0.1f, summary = R.string.page_indicator_height_description)
        custom(R.string.left_page_swipe, R.string.left_page) { LeftPageRows(s) }
    }
    group(R.string.sideways) {
        switch(s.allowRotation, R.string.home_screen_rotation_label, R.string.sideways_description)
        val hasNames = needs(R.string.home_screen_rotation_label) { s.allowRotation.asState().value } and needs(R.string.show_labels) { s.showIconLabelsOnHomeScreen.asState().value }
        switch(s.namesBesideIcons, R.string.names_beside_icons, R.string.names_beside_icons_description, obstacle = hasNames)
    }
    if (hasMotionSensor(context)) {
        group(R.string.home_movement) {
            switch(s.panToMoveEnabled, R.string.pan_to_move_icon_label, R.string.pan_to_move_icon_description)
            slider(s.panToMoveSensitivity, R.string.pan_to_move_sensitivity_label, 0f..1f, 0.05f, summary = R.string.pan_to_move_sensitivity_description, obstacle = needs(R.string.pan_to_move_icon_label) { s.panToMoveEnabled.asState().value })
        }
    }
    group(R.string.home_screen_actions) {
        action(
            R.string.remove_all_views_from_home_screen,
            R.string.remove_all_views_description,
            question = R.string.remove_all_views_from_home_screen_desc,
            onClick = ::clearHomeScreen,
        )
    }
}

/** What widgets look like and how large they can be. */
internal fun widgetsPage(s: UltimateSettings) = page(R.string.widget_button_text) {
    val hasGlass: Condition = { s.widgetGlass.kind.asState().value != GlassKind.NONE }
    preview { GlassPreview() }
    group(R.string.widgets_background) {
        glass(s, s.widgetGlass)
        wallpaperAccess { s.widgetGlass.kind.asState().value.needsWallpaper }
        switch(s.replaceWidgetBackground, R.string.glass_replaces_background, R.string.glass_replaces_background_description, obstacle = needs(R.string.dock_style, isMet = hasGlass))
        switch(s.readableWidgetTexts, R.string.readable_widget_texts, R.string.readable_widget_texts_description)
    }
    group(R.string.widgets_shape) {
        switch(s.roundedWidgets, R.string.force_rounded_widgets, R.string.force_rounded_widgets_description)
        slider(s.widgetCorners, R.string.corner_radius_label, 0..WidgetCorners.MAX, 1, SliderUnit.DP, R.string.widget_corners_description, obstacle = needs(R.string.force_rounded_widgets) { s.roundedWidgets.asState().value })
        slider(s.widgetPaddingFactor, R.string.widget_padding_label, 0f..2f, 0.05f, summary = R.string.widget_padding_description)
        switch(s.forceWidgetResize, R.string.force_widget_resize_label, R.string.force_widget_resize_description)
        switch(s.widgetUnlimitedSize, R.string.widget_unlimited_size_label, R.string.widget_unlimited_size_description)
        switch(s.allowWidgetOverlap, R.string.allow_widget_overlap, R.string.allow_widget_overlap_description)
    }
    group(R.string.glass_widgets, R.string.glass_widgets_description, isVisible = hasGlass) {
        custom { WidgetSwitches(s) }
    }
}

private fun hasMotionSensor(context: Context): Boolean {
    val sensors = context.getSystemService(SensorManager::class.java) ?: return false
    return listOf(Sensor.TYPE_GYROSCOPE, Sensor.TYPE_ACCELEROMETER).any { sensors.getDefaultSensor(it) != null }
}

private fun clearHomeScreen(context: Context) {
    MainScope().launch(Dispatchers.Main) {
        val model = LauncherAppState.getInstance(context).model
        val writer = model.getWriter(verifyChanges = false, cellPosMapper = CellPosMapper.DEFAULT, owner = null)
        if (writer.clearAllHomeScreenViewsByType(Favorites.CONTAINER_DESKTOP)) {
            model.forceReload()
            Toast.makeText(context, R.string.home_screen_all_views_removed_msg, Toast.LENGTH_SHORT).show()
        }
    }
}
