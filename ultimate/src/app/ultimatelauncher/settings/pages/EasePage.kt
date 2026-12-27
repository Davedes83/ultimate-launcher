package app.ultimatelauncher.settings.pages

import android.content.Intent
import android.content.res.Configuration
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ultimatelauncher.colors.WallpaperTextColor
import app.ultimatelauncher.ease.EaseSize
import app.ultimatelauncher.grid.HomeGrid
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.GroupTitle
import app.ultimatelauncher.settings.ui.HomeScreenPreview
import app.ultimatelauncher.settings.ui.LinkRow
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.R

/** Everything for people who don't see well, get dizzy from moving things, or can't swipe. */
internal fun easePage(s: UltimateSettings) = page(R.string.ease_label) {
    content { EasePreview(s) }
    group(R.string.ease_see) {
        choice(s.easeSize, R.string.ease_size, EaseSize.entries.map { size -> Option(size) { text(size.label) } }, R.string.ease_size_description)
        link(Route.Grid, R.string.home_screen_grid, R.string.ease_grid_description) { stringResource(R.string.x_by_y, s.workspaceColumns.asState().value, s.workspaceRows.asState().value) }
        switch(s.boldNames, R.string.ease_bold, R.string.ease_bold_description)
        switch(s.solidBackgrounds, R.string.ease_solid, R.string.ease_solid_description)
        choice(s.workspaceTextColor, R.string.home_screen_text_color, WallpaperTextColor.options, R.string.home_screen_text_color_description)
    }
    group(R.string.ease_move) {
        switch(s.lessMotion, R.string.ease_motion, R.string.ease_motion_description)
    }
    group(R.string.ease_touch) {
        switch(s.homeButtons, R.string.ease_buttons, R.string.ease_buttons_description)
        switch(s.lockHomeScreen, R.string.home_screen_lock, R.string.home_screen_lock_description)
        link(Route.Gestures, R.string.gestures_label, R.string.ease_gestures_description)
    }
    group(R.string.ease_reader, R.string.ease_reader_footer) {
        custom(R.string.ease_reader_state, R.string.ease_reader_off) { ReaderRow() }
        custom(R.string.ease_reader_home, R.string.ease_reader_home_description) { SettingRow(text(R.string.ease_reader_home), summary = text(R.string.ease_reader_home_description)) }
        custom(R.string.ease_reader_icons, R.string.ease_reader_icons_description) { SettingRow(text(R.string.ease_reader_icons), summary = text(R.string.ease_reader_icons_description)) }
        action(R.string.ease_android, R.string.ease_android_description) { it.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    }
}

/** The lower half of the home screen as it is with the settings now. */
@Composable
private fun EasePreview(s: UltimateSettings) {
    if (LocalConfiguration.current.orientation != Configuration.ORIENTATION_PORTRAIT) return
    val context = LocalContext.current
    // It's drawn once, so it has to be made again after a change
    val look = listOf(s.easeSize, s.boldNames, s.solidBackgrounds, s.workspaceTextColor, s.homeButtons).map { it.asState().value }
    Column(Modifier.fillMaxWidth()) {
        GroupTitle(text(R.string.preview_label))
        key(look) {
            val profile = remember { InvariantDeviceProfile(context, HomeGrid.of(s), null) }
            HomeScreenPreview(profile, Modifier.padding(horizontal = 16.dp), part = 0.45f)
        }
    }
}

/** Whether a screen reader is on now. */
@Composable
private fun ReaderRow() {
    val context = LocalContext.current
    val manager = remember { context.getSystemService<AccessibilityManager>() }
    var isOn by remember { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    LifecycleResumeEffect(Unit) {
        isOn = manager?.isTouchExplorationEnabled == true
        onPauseOrDispose { }
    }
    SettingRow(text(R.string.ease_reader_state), summary = text(if (isOn) R.string.ease_reader_on else R.string.ease_reader_off))
}

/** For pages with settings that don't do anything while everything has one color behind it. */
@Composable
internal fun SolidBackgroundsRow() = LinkRow(text(R.string.ease_solid), Route.Ease, summary = text(R.string.ease_solid_is_on))
