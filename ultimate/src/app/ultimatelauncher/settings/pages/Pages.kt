package app.ultimatelauncher.settings.pages

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import app.ultimatelauncher.Edition
import app.ultimatelauncher.home.RecentsProvider
import app.ultimatelauncher.online.onlinePage
import app.ultimatelauncher.search.SearchProviderId
import app.ultimatelauncher.search.SearchRoute
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.ui.Found
import app.ultimatelauncher.settings.ui.LocalShowSetting
import app.ultimatelauncher.settings.ui.Obstacle
import app.ultimatelauncher.settings.ui.Page
import app.ultimatelauncher.settings.ui.PageView
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.util.AppLanguage

val LocalPages = staticCompositionLocalOf<Pages> { error("Only the settings have pages") }

/** All screens that are described by a [Page], in the order in which a search shows them. */
class Pages(context: Context) {
    private val app = context.applicationContext
    private val settings = UltimateSettings.get(app)

    internal val all: Map<Route, Page> = buildMap {
        put(Route.Look, lookPage(settings))
        put(Route.Animations, animationsPage(settings))
        put(Route.Icons, iconsPage(settings, app))
        put(Route.ThemedIcons, themedIconsPage(settings))
        put(Route.Glass, glassPage(settings))
        put(Route.Themes, themesPage(settings))
        put(Route.Menus, menusPage(settings))
        put(Route.HomeScreen, homeScreenPage(settings, app))
        put(Route.Widgets, widgetsPage(settings))
        put(Route.AtAGlance, atAGlancePage(settings, app, isWidget = false))
        put(Route.Dock, dockPage(settings))
        put(Route.DynamicPanel, sideDockPage(settings))
        put(Route.Drawer, drawerPage(settings, app))
        put(Route.Suggestions, suggestionsPage(settings, app))
        put(Route.Search(), searchPage(settings, app))
        put(Route.Search(SearchRoute.DOCK_SEARCH), dockSearchPage(settings))
        SearchProviderId.entries.filterNot { Edition.isPlay && (it == SearchProviderId.CONTACTS || it == SearchProviderId.FILES) }.forEach { put(Route.SearchResult(it), searchResultPage(settings, it, app)) }
        put(Route.Folders, foldersPage(settings))
        put(Route.Gestures, gesturesPage(settings))
        put(Route.Dots, dotsPage(settings))
        put(Route.MultiFinger, multiFingerPage(settings))
        put(Route.AppCare, appCarePage(settings))
        if (RecentsProvider.isActive) put(Route.Recents, recentsPage(settings, app))
        put(Route.Online, onlinePage(settings, app))
        put(Route.Backup, backupPage(settings))
        put(Route.Ease, easePage(settings))
        put(Route.Checkup, checkupPage(settings))
        if (AppLanguage.canChange) put(Route.Language, languagePage(app))
        put(Route.Experiments, experimentsPage(settings))
        put(Route.Guide, guidePage())
    }

    /** These can be opened, but a search doesn't find them. */
    private val hidden: Map<Route, Page> by lazy {
        mapOf(Route.Recents to recentsPage(settings, app), Route.AtAGlanceWidget to atAGlancePage(settings, app, isWidget = true))
    }

    /** The setting to light up on the next screen that opens. */
    @StringRes
    private var next: Int? = null

    operator fun get(route: Route): Page = all[route] ?: hidden.getValue(route)

    fun lightUp(@StringRes title: Int) {
        next = title
    }

    internal fun takeNext() = next.also { next = null }
}

/** Shows one of [Pages]. */
@Composable
fun PageScreen(route: Route) {
    val pages = LocalPages.current
    val navigation = LocalNavigation.current
    var found by remember { mutableStateOf(pages.takeNext()?.let(::Found)) }
    val section = Sections.find(route)
    val show = { obstacle: Obstacle ->
        if (obstacle.route == null || obstacle.route == route) {
            found = Found(obstacle.title)
        } else {
            pages.lightUp(obstacle.title)
            navigation.navigate(obstacle.route)
        }
    }
    CompositionLocalProvider(LocalShowSetting provides show) {
        PageView(pages[route], found, section?.summary?.let { text(it) }, section?.symbol)
    }
}
