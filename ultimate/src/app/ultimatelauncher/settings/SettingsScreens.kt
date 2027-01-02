package app.ultimatelauncher.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.ultimatelauncher.drawer.AppCategory
import app.ultimatelauncher.lock.LockGate
import app.ultimatelauncher.online.Place
import app.ultimatelauncher.online.WeatherPage
import app.ultimatelauncher.settings.pages.AboutPage
import app.ultimatelauncher.settings.pages.AppJanitorPage
import app.ultimatelauncher.settings.pages.CategoriesPage
import app.ultimatelauncher.settings.pages.CategoryPage
import app.ultimatelauncher.settings.pages.ChooseIconPage
import app.ultimatelauncher.settings.pages.ColorPage
import app.ultimatelauncher.settings.pages.CopyScreenPage
import app.ultimatelauncher.settings.pages.CreateBackupPage
import app.ultimatelauncher.settings.pages.Dashboard
import app.ultimatelauncher.settings.pages.DrawerFolderPage
import app.ultimatelauncher.settings.pages.DrawerFoldersPage
import app.ultimatelauncher.settings.pages.FontPage
import app.ultimatelauncher.settings.pages.GridPage
import app.ultimatelauncher.settings.pages.HiddenAppsPage
import app.ultimatelauncher.settings.pages.HomeMenuPage
import app.ultimatelauncher.settings.pages.IconMenuPage
import app.ultimatelauncher.settings.pages.IconPackPage
import app.ultimatelauncher.settings.pages.LayoutHistoryPage
import app.ultimatelauncher.settings.pages.LicensePage
import app.ultimatelauncher.settings.pages.LicensesPage
import app.ultimatelauncher.settings.pages.LocalPages
import app.ultimatelauncher.settings.pages.LockedAppsPage
import app.ultimatelauncher.settings.pages.ModePage
import app.ultimatelauncher.settings.pages.ModesPage
import app.ultimatelauncher.settings.pages.NeverSuggestedPage
import app.ultimatelauncher.settings.pages.OtherLauncherPage
import app.ultimatelauncher.settings.pages.IconTarget
import app.ultimatelauncher.settings.pages.PackIconsPage
import app.ultimatelauncher.settings.pages.PanelFolderAppsPage
import app.ultimatelauncher.settings.pages.PanelFolderPage
import app.ultimatelauncher.settings.pages.PageScreen
import app.ultimatelauncher.settings.pages.Pages
import app.ultimatelauncher.settings.pages.PickAppScreen
import app.ultimatelauncher.settings.pages.PickFolderPage
import app.ultimatelauncher.settings.pages.PickShortcutPage
import app.ultimatelauncher.settings.pages.PickWidgetPage
import app.ultimatelauncher.settings.pages.QuickSetupPage
import app.ultimatelauncher.settings.pages.RestorePage
import app.ultimatelauncher.settings.pages.SearchPartPage
import app.ultimatelauncher.settings.pages.Sections
import app.ultimatelauncher.settings.pages.ShapeEditorPage
import app.ultimatelauncher.settings.pages.ShapePage
import app.ultimatelauncher.settings.pages.SideDockAppsPage
import app.ultimatelauncher.settings.pages.SlowAppsPage
import app.ultimatelauncher.settings.pages.UsageAccessPage
import app.ultimatelauncher.settings.pages.WelcomePage
import app.ultimatelauncher.settings.pages.WidgetStackPage
import app.ultimatelauncher.video.VideoWallpaperPage
import com.android.launcher3.R

/** Opens other screens, and goes back. */
val LocalNavigation = staticCompositionLocalOf<NavController> { error("Only the settings have it") }

/** Whether there is so much space that the sections stay next to the open screen, for example on a tablet. */
val LocalIsWide = compositionLocalOf { false }

/** In dp. Phones only have that much sideways. */
private const val WIDE = 720

/** Compared to the whole width. */
private const val SIDEBAR = 0.42f
private val SIDEBAR_WIDTH = 330.dp..420.dp

/** All screens of the settings, beginning with [start]. The [setting] with this title lights up there. */
@Composable
fun SettingsScreens(start: Route, @StringRes setting: Int? = null) {
    val context = LocalContext.current
    val navigation = rememberNavController()
    val isWide = LocalConfiguration.current.screenWidthDp >= WIDE
    val section = rememberSection(navigation, start)
    Surface(color = MaterialTheme.colorScheme.surface) {
        CompositionLocalProvider(
            LocalNavigation provides navigation,
            LocalIsWide provides isWide,
            LocalPages provides remember { Pages(context).also { pages -> setting?.let(pages::lightUp) } },
        ) {
            val screens = remember { movableContentOf { Screens(navigation, start) } }
            if (isWide && !start.isAlone) WithSections(navigation, start, section, screens) else screens()
        }
    }
}

/** Most of these close after the user has chosen something, so other screens would only be in the way. */
private val Route.isAlone
    get() = when (this) {
        Route.Welcome -> true
        is Route.PickApp, is Route.PickAppForPair, is Route.PickShortcut, is Route.PickFolder, is Route.PickWidget, is Route.ChooseIcon, is Route.PackIcons -> true
        else -> false
    }

/** The section of the open screen. It stays while screens within the section are open. */
@Composable
private fun rememberSection(navigation: NavController, start: Route): Route {
    var section by rememberSaveable(stateSaver = RouteSaver) { mutableStateOf(start.takeIf { Sections.find(it) != null } ?: Route.Look) }
    val entry by navigation.currentBackStackEntryAsState()
    LaunchedEffect(entry) {
        val screen = entry?.destination ?: return@LaunchedEffect
        if (screen.hasRoute<Route.Start>()) section = Route.Look else Sections.find(screen)?.let { section = it.route }
    }
    return section
}

@Composable
private fun WithSections(navigation: NavController, start: Route, section: Route, screens: @Composable () -> Unit) = Row {
    val width = (LocalConfiguration.current.screenWidthDp * SIDEBAR).dp.coerceIn(SIDEBAR_WIDTH)
    // Each side only has to make room for the camera or the buttons at its own edge
    Box(Modifier.width(width).consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.End))) {
        Dashboard(section) { route ->
            navigation.navigate(route) {
                launchSingleTop = true
                // The list is the only screen below it, for when the phone is held upright again
                if (start == Route.Start) popUpTo<Route.Start>() else popUpTo(navigation.graph.id)
            }
        }
    }
    Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))) { screens() }

    // The list is already visible, so there's nothing to go back to
    val entry by navigation.currentBackStackEntryAsState()
    val activity = LocalActivity.current
    BackHandler(entry != null && navigation.previousBackStackEntry?.destination?.hasRoute<Route.Start>() == true) { activity?.finish() }
}

private val RouteSaver = Saver<Route, String>({ SettingsFile.JSON.encodeToString(it) }, { SettingsFile.JSON.decodeFromString<Route>(it) })

private const val DURATION = 300
private const val FADE_OUT = 90

@Composable
private fun Screens(navigation: NavHostController, start: Route) {
    val distance = with(LocalDensity.current) { 30.dp.roundToPx() } * if (ultimateSettings().lessMotion.asState().value) {
        0
    } else if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
        -1
    } else {
        1
    }
    fun enter(from: Int) = slideInHorizontally(tween(DURATION)) { from } + fadeIn(tween(DURATION - FADE_OUT, FADE_OUT))
    fun exit(to: Int) = slideOutHorizontally(tween(DURATION)) { to } + fadeOut(tween(FADE_OUT))
    NavHost(
        navController = navigation,
        startDestination = start,
        enterTransition = { enter(distance) },
        exitTransition = { exit(-distance) },
        popEnterTransition = { enter(-distance) },
        popExitTransition = { exit(distance) },
        predictivePopEnterTransition = { enter(-distance) },
        predictivePopExitTransition = { exit(distance) },
    ) {
        lookScreens()
        placeScreens()
        useScreens()
        launcherScreens()
        choiceScreens()
    }
}

/** One that shows itself. */
private inline fun <reified T : Route> NavGraphBuilder.screen(noinline content: @Composable (T) -> Unit) = composable<T> { entry ->
    content(remember(entry) { entry.toRoute<T>() })
}

/** One of [Pages]. */
private inline fun <reified T : Route> NavGraphBuilder.page() = screen<T> { PageScreen(it) }

private fun NavGraphBuilder.lookScreens() {
    screen<Route.Start> {
        val navigation = LocalNavigation.current
        // The sections are already next to it
        if (LocalIsWide.current) PageScreen(Route.Look) else Dashboard(current = null, onOpen = navigation::navigate)
    }
    screen<Route.QuickSetup> { QuickSetupPage() }
    screen<Route.Welcome> { WelcomePage() }
    page<Route.Guide>()
    page<Route.Themes>()
    page<Route.Look>()
    page<Route.Animations>()
    page<Route.Icons>()
    screen<Route.IconPack> { IconPackPage() }
    page<Route.ThemedIcons>()
    page<Route.Glass>()
    screen<Route.Shape> { ShapePage(startsWithFolders = it.isForFolders) }
    screen<Route.ShapeEditor> { ShapeEditorPage(it.isForFolders) }
    screen<Route.Font> { FontPage(it.setting) }
    screen<Route.Color> { ColorPage(it.setting) }
    page<Route.Menus>()
    screen<Route.IconMenu> { IconMenuPage() }
    screen<Route.HomeMenu> { HomeMenuPage() }
}

private fun NavGraphBuilder.placeScreens() {
    page<Route.HomeScreen>()
    screen<Route.Grid> { GridPage() }
    screen<Route.VideoWallpaper> { VideoWallpaperPage() }
    page<Route.Widgets>()
    screen<Route.WidgetStack> { WidgetStackPage(it.id) }
    page<Route.AtAGlance>()
    page<Route.AtAGlanceWidget>()
    page<Route.Dock>()
    screen<Route.DockSearchPart> { SearchPartPage(it.isSecond) }
    page<Route.DynamicPanel>()
    screen<Route.DynamicPanelApps> { SideDockAppsPage() }
    screen<Route.PanelFolder> { PanelFolderPage(it.id) }
    screen<Route.PanelFolderApps> { PanelFolderAppsPage(it.id) }
    page<Route.Drawer>()
    screen<Route.DrawerFolders> { DrawerFoldersPage() }
    screen<Route.DrawerFolder> { DrawerFolderPage(it.id) }
    screen<Route.Categories> { CategoriesPage() }
    screen<Route.Category> { route -> AppCategory.fromName(route.name)?.let { CategoryPage(it) } }
    screen<Route.HiddenApps> {
        val isLocked by ultimateSettings().lockHiddenApps.asState()
        LockGate(isLocked) { HiddenAppsPage() }
    }
    screen<Route.LockedApps> { LockGate(true) { LockedAppsPage() } }
    page<Route.Suggestions>()
    screen<Route.NeverSuggested> { NeverSuggestedPage() }
    page<Route.Folders>()
}

private fun NavGraphBuilder.useScreens() {
    page<Route.Search>()
    page<Route.SearchResult>()
    page<Route.Gestures>()
    page<Route.MultiFinger>()
    page<Route.Dots>()
    screen<Route.Modes> { ModesPage() }
    screen<Route.Mode> { ModePage(it.id) }
    page<Route.AppCare>()
    screen<Route.SlowApps> { SlowAppsPage() }
    screen<Route.UnusedApps> { AppJanitorPage() }
    screen<Route.UsageAccess> { UsageAccessPage() }
    page<Route.Recents>()
}

private fun NavGraphBuilder.launcherScreens() {
    page<Route.Online>()
    screen<Route.Weather> { WeatherPage(readPlace(it.place)) }
    page<Route.Backup>()
    screen<Route.CreateBackup> { CreateBackupPage() }
    screen<Route.Restore> { RestorePage(it) }
    screen<Route.LayoutHistory> { LayoutHistoryPage() }
    screen<Route.OtherLauncher> { OtherLauncherPage() }
    screen<Route.CopyScreen> { CopyScreenPage(it) }
    page<Route.Ease>()
    page<Route.Checkup>()
    page<Route.Language>()
    page<Route.Experiments>()
    screen<Route.About> { AboutPage() }
    screen<Route.Licenses> { LicensesPage() }
    screen<Route.License> { LicensePage(it.title, it.asset) }
}

private fun NavGraphBuilder.choiceScreens() {
    screen<Route.PickApp> { PickAppScreen(R.string.pick_app) }
    screen<Route.PickAppForPair> { PickAppScreen(R.string.app_pair_pick) }
    screen<Route.PickShortcut> { PickShortcutPage() }
    screen<Route.PickFolder> { PickFolderPage() }
    screen<Route.PickWidget> { PickWidgetPage(it.first?.split(',').orEmpty().toSet(), it.isFolder) }
    screen<Route.ChooseIcon> { ChooseIconPage(IconTarget.parse(it.app)!!) }
    screen<Route.PackIcons> { PackIconsPage(IconTarget.parse(it.app)!!, it.pack) }
}

@Composable
private fun readPlace(text: String): Place? = remember(text) {
    if (text.isEmpty()) null else SettingsFile.JSON.decodeFromString<Place>(text)
}
