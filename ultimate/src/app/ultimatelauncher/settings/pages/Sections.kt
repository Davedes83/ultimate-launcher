package app.ultimatelauncher.settings.pages

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CallToAction
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Interests
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Toc
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Workspaces
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import app.ultimatelauncher.Edition
import app.ultimatelauncher.home.RecentsProvider
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.Symbol
import app.ultimatelauncher.settings.ultimateSettings
import app.ultimatelauncher.util.AppLanguage
import com.android.launcher3.BuildConfig
import com.android.launcher3.R

/** A part of the launcher that has its own screen in the settings. */
internal class Section(
    val route: Route,
    val symbol: Symbol,
    @param:StringRes val title: Int,
    @param:StringRes val summary: Int,
    val isVisible: Condition? = null,
)

/** Parts of the launcher that belong together. */
internal class SectionGroup(@param:StringRes val title: Int, val sections: List<Section>)

internal object Sections {
    val quickSetup = Section(Route.QuickSetup, Symbol(Icons.Rounded.RocketLaunch, 275f), R.string.quick_setup_label, R.string.quick_setup_summary)
    val guide = Section(Route.Guide, Symbol(Icons.Rounded.School, 190f), R.string.guide_label, R.string.guide_summary)
    val themes = Section(Route.Themes, Symbol(Icons.Rounded.Style, 330f), R.string.themes_label, R.string.themes_description)

    private val look = SectionGroup(
        R.string.sections_look,
        listOf(
            Section(Route.Look, Symbol(Icons.Rounded.Palette, 20f), R.string.look_label, R.string.look_description),
            Section(Route.Icons, Symbol(Icons.Rounded.Interests, 300f), R.string.icons, R.string.icons_description),
            Section(Route.Glass, Symbol(Icons.Rounded.BlurOn, 235f), R.string.glass_label, R.string.glass_description),
            Section(Route.Animations, Symbol(Icons.Rounded.Animation, 110f), R.string.animations_label, R.string.animations_description),
            Section(Route.Menus, Symbol(Icons.Rounded.Toc, 175f), R.string.menus_label, R.string.menus_description),
        ),
    )

    val home = Section(Route.HomeScreen, Symbol(Icons.Rounded.Smartphone, 255f), R.string.home_screen_label, R.string.home_screen_summary)
    val widgets = Section(Route.Widgets, Symbol(Icons.Rounded.Widgets, 145f), R.string.widget_button_text, R.string.widgets_summary)
    val dock = Section(Route.Dock, Symbol(Icons.Rounded.CallToAction, 205f), R.string.dock_label, R.string.dock_summary)
    val sideDock = Section(Route.DynamicPanel, Symbol(Icons.Rounded.ViewSidebar, 285f), R.string.side_dock_label, R.string.side_dock_summary)
    val drawer = Section(Route.Drawer, Symbol(Icons.Rounded.Apps, 45f), R.string.app_drawer_label, R.string.app_drawer_summary) {
        !ultimateSettings().deckLayout.asState().value
    }
    val folders = Section(Route.Folders, Symbol(Icons.Rounded.Folder, 80f), R.string.folders_label, R.string.folders_summary)
    val glance = Section(Route.AtAGlance, Symbol(Icons.Rounded.Today, 350f), R.string.smartspace_widget, R.string.smartspace_summary)

    private val places = SectionGroup(R.string.sections_places, listOf(home, widgets, dock, sideDock, drawer, folders, glance))

    private val use = SectionGroup(
        R.string.sections_use,
        listOf(
            Section(Route.Search(), Symbol(Icons.Rounded.Search, 225f), R.string.search_settings_label, R.string.search_settings_summary),
            Section(Route.Gestures, Symbol(Icons.Rounded.Swipe, 160f), R.string.gestures_label, R.string.gestures_summary),
            Section(Route.Dots, Symbol(Icons.Rounded.Notifications, 25f), R.string.notification_dots, R.string.notification_dots_summary),
            Section(Route.Modes, Symbol(Icons.Rounded.Workspaces, 310f), R.string.modes_label, R.string.modes_summary),
            Section(Route.AppCare, Symbol(Icons.Rounded.Timer, 60f), R.string.app_care_label, R.string.app_care_summary),
            Section(Route.Recents, Symbol(Icons.Rounded.ViewCarousel, 190f), R.string.quickstep_label, R.string.quickstep_summary) {
                RecentsProvider.isActive || BuildConfig.DEBUG
            },
        ),
    )

    /** Shown as rows and not as tiles. */
    val launcher = SectionGroup(
        R.string.sections_launcher,
        listOf(
            Section(Route.Language, Symbol(Icons.Rounded.Translate, 45f), R.string.language_label, R.string.language_summary) { AppLanguage.canChange },
            Section(Route.Online, Symbol(Icons.Rounded.Language, 215f), R.string.online_label, if (Edition.isPlay) R.string.online_summary_store else R.string.online_summary),
            Section(Route.Backup, Symbol(Icons.Rounded.SettingsBackupRestore, 135f), R.string.backup_and_restore_label, R.string.backup_and_restore_summary),
            Section(Route.Ease, Symbol(Icons.Rounded.Accessibility, 330f), R.string.ease_label, R.string.ease_summary),
            Section(Route.Checkup, Symbol(Icons.Rounded.Speed, 105f), R.string.checkup_label, R.string.checkup_summary),
            Section(Route.About, Symbol(Icons.Rounded.Info, 265f), R.string.about_label, R.string.about_summary),
        ),
    )

    val tiles = listOf(look, places, use)

    val all = listOf(quickSetup, guide, themes) + tiles.flatMap { it.sections } + launcher.sections

    fun find(route: Route) = all.firstOrNull { it.route == route }

    fun find(screen: NavDestination) = all.firstOrNull { screen.hasRoute(it.route::class) }
}
