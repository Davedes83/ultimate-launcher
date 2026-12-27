package app.ultimatelauncher.settings.pages

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Interests
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.ui.Badge
import app.ultimatelauncher.settings.ui.GroupBuilder
import app.ultimatelauncher.settings.ui.LocalIsFound
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.Symbol
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the launcher can do, in a few steps each, with a button to the settings that belong to it. */
internal fun guidePage() = page(R.string.guide_label) {
    group(R.string.guide_moves) {
        custom { MoveRows() }
        link(Route.Gestures, R.string.guide_moves_change, R.string.gestures_summary)
    }
    group(R.string.guide_look) {
        topic(R.string.guide_themes, R.string.guide_themes_summary, R.string.guide_themes_steps, Symbol(Icons.Rounded.Style, 330f), R.string.themes_label, Route.Themes)
        topic(R.string.guide_pages, R.string.guide_pages_summary, R.string.guide_pages_steps, Symbol(Icons.Rounded.AutoStories, 255f), R.string.home_screen_grid, Route.Grid)
        topic(R.string.guide_folders, R.string.guide_folders_summary, R.string.guide_folders_steps, Symbol(Icons.Rounded.Folder, 80f), R.string.folders_label, Route.Folders)
        topic(R.string.guide_icons, R.string.guide_icons_summary, R.string.guide_icons_steps, Symbol(Icons.Rounded.Interests, 300f), R.string.icons, Route.Icons)
        topic(R.string.guide_widgets, R.string.guide_widgets_summary, R.string.guide_widgets_steps, Symbol(Icons.Rounded.Widgets, 145f), R.string.widget_button_text, Route.Widgets)
        topic(R.string.guide_glass, R.string.guide_glass_summary, R.string.guide_glass_steps, Symbol(Icons.Rounded.BlurOn, 235f), R.string.glass_label, Route.Glass)
    }
    group(R.string.guide_quick) {
        topic(R.string.guide_search, R.string.guide_search_summary, R.string.guide_search_steps, Symbol(Icons.Rounded.Search, 225f), R.string.search_settings_label, Route.Search())
        topic(R.string.guide_panel, R.string.guide_panel_summary, R.string.guide_panel_steps, Symbol(Icons.Rounded.ViewSidebar, 285f), R.string.side_dock_label, Route.DynamicPanel)
        topic(R.string.guide_icon_menu, R.string.guide_icon_menu_summary, R.string.guide_icon_menu_steps, Symbol(Icons.Rounded.TouchApp, 175f), R.string.menu_of_apps, Route.IconMenu)
        topic(R.string.guide_modes, R.string.guide_modes_summary, R.string.guide_modes_steps, Symbol(Icons.Rounded.Workspaces, 310f), R.string.modes_label, Route.Modes)
        topic(R.string.guide_glance, R.string.guide_glance_summary, R.string.guide_glance_steps, Symbol(Icons.Rounded.Today, 350f), R.string.smartspace_widget, Route.AtAGlance)
    }
    group(R.string.guide_safe) {
        topic(R.string.guide_backup, R.string.guide_backup_summary, R.string.guide_backup_steps, Symbol(Icons.Rounded.Save, 135f), R.string.backup_and_restore_label, Route.Backup)
        topic(R.string.guide_new_phone, R.string.guide_new_phone_summary, R.string.guide_new_phone_steps, Symbol(Icons.Rounded.PhonelinkSetup, 205f), R.string.backup_and_restore_label, Route.Backup)
        topic(R.string.guide_earlier, R.string.guide_earlier_summary, R.string.guide_earlier_steps, Symbol(Icons.Rounded.Undo, 45f), R.string.layout_history_label, Route.LayoutHistory)
    }
    group(R.string.guide_help) {
        topic(R.string.guide_restricted, R.string.guide_restricted_summary, R.string.guide_restricted_steps, Symbol(Icons.Rounded.Android, 145f), R.string.app_info_drop_target_label, ::openAppInfo)
        topic(R.string.guide_no_glass, R.string.guide_no_glass_summary, R.string.guide_no_glass_steps, Symbol(Icons.Rounded.BlurOff, 235f), R.string.glass_label, Route.Glass)
        topic(R.string.guide_no_dots, R.string.guide_no_dots_summary, R.string.guide_no_dots_steps, Symbol(Icons.Rounded.Notifications, 25f), R.string.notification_dots, Route.Dots)
        topic(R.string.guide_no_feed, R.string.guide_no_feed_summary, R.string.guide_no_feed_steps, Symbol(Icons.Rounded.Newspaper, 205f), R.string.home_screen_label, Route.HomeScreen)
        topic(R.string.guide_other_home, R.string.guide_other_home_summary, R.string.guide_other_home_steps, Symbol(Icons.Rounded.Home, 255f), R.string.guide_home_app) {
            it.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        }
        topic(R.string.guide_slow, R.string.guide_slow_summary, R.string.guide_slow_steps, Symbol(Icons.Rounded.Speed, 105f), R.string.checkup_label, Route.Checkup)
    }
}

/** Something that the launcher can do. Each line of the [steps] is one step, and the button opens the [place]. */
private fun GroupBuilder.topic(@StringRes title: Int, @StringRes summary: Int, @StringRes steps: Int, symbol: Symbol, @StringRes place: Int, route: Route) = custom(title, summary) {
    val navigation = LocalNavigation.current
    TopicRow(text(title), text(summary), text(steps), symbol, text(place)) { navigation.navigate(route) }
}

private fun GroupBuilder.topic(@StringRes title: Int, @StringRes summary: Int, @StringRes steps: Int, symbol: Symbol, @StringRes place: Int, onOpen: (Context) -> Unit) = custom(title, summary) {
    val context = LocalContext.current
    TopicRow(text(title), text(summary), text(steps), symbol, text(place)) { onOpen(context) }
}

/** Shows its steps after a tap, or right away if the user searched for it. */
@Composable
private fun TopicRow(title: String, summary: String, steps: String, symbol: Symbol, place: String, onOpen: () -> Unit) {
    val isFound = LocalIsFound.current
    var showsSteps by rememberSaveable { mutableStateOf(isFound) }
    val scope = rememberCoroutineScope()
    val requester = remember { BringIntoViewRequester() }
    val toggle = {
        showsSteps = !showsSteps
        if (showsSteps) {
            scope.launch {
                delay(OPENING_TIME)
                requester.bringIntoView()
            }
        }
        true
    }
    val turn by animateFloatAsState(if (showsSteps) 180f else 0f, label = "arrow")
    val colors = MaterialTheme.colorScheme
    Column(Modifier.background(colors.surfaceContainer).bringIntoViewRequester(requester)) {
        SettingRow(
            title = title,
            modifier = Modifier.semantics { if (showsSteps) collapse(action = toggle) else expand(action = toggle) },
            summary = summary,
            start = { Badge(symbol) },
            end = { Icon(Icons.Rounded.ExpandMore, null, Modifier.rotate(turn), colors.onSurfaceVariant) },
            onClick = { toggle() },
        )
        AnimatedVisibility(showsSteps) {
            Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 16.dp), Arrangement.spacedBy(12.dp)) {
                val lines = steps.lines()
                lines.forEachIndexed { index, line -> Step(if (lines.size > 1) index + 1 else null, line) }
                FilledTonalButton(onOpen, Modifier.align(Alignment.End)) { Text(text(R.string.guide_open, place)) }
            }
        }
    }
}

/** Then all steps have their place, and the page can scroll to them. */
private const val OPENING_TIME = 350L

/** Without a [number], it's the only one. */
@Composable
private fun Step(number: Int?, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    val colors = MaterialTheme.colorScheme
    if (number != null) {
        Box(Modifier.sizeIn(24.dp, 24.dp).background(colors.primary.copy(alpha = 0.14f), CircleShape).clearAndSetSemantics {}, Alignment.Center) {
            Text(number.toString(), color = colors.primary, style = MaterialTheme.typography.labelMedium)
        }
    }
    Text(text, Modifier.weight(1f).padding(top = 2.dp), colors.onSurface, style = MaterialTheme.typography.bodyMedium)
}
