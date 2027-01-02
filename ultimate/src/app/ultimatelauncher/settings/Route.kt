package app.ultimatelauncher.settings

import android.net.Uri
import app.ultimatelauncher.search.SearchProviderId
import app.ultimatelauncher.search.SearchRoute
import kotlinx.serialization.Serializable

/** A screen of the settings, with everything it needs to know. */
@Serializable
sealed interface Route {
    /** Has all sections. */
    @Serializable
    data object Start : Route

    /** Sets up the whole launcher at once, see [app.ultimatelauncher.presets.Presets]. */
    @Serializable
    data object QuickSetup : Route

    /** The guide for somebody who is new, see [app.ultimatelauncher.presets.Welcome]. */
    @Serializable
    data object Welcome : Route

    /** What the launcher can do, and how. */
    @Serializable
    data object Guide : Route

    // How everything looks

    @Serializable
    data object Themes : Route

    @Serializable
    data object Look : Route

    @Serializable
    data object Animations : Route

    @Serializable
    data object Icons : Route

    @Serializable
    data object IconPack : Route

    @Serializable
    data object ThemedIcons : Route

    @Serializable
    data object Glass : Route

    @Serializable
    data class Shape(val isForFolders: Boolean = false) : Route

    @Serializable
    data class ShapeEditor(val isForFolders: Boolean = false) : Route

    /** The [setting] is the key of the one that the font is for. */
    @Serializable
    data class Font(val setting: String) : Route

    /** The [setting] is the key of the one that the color is for. */
    @Serializable
    data class Color(val setting: String) : Route

    /** The menus that open when the user holds an icon or an empty place. */
    @Serializable
    data object Menus : Route

    @Serializable
    data object IconMenu : Route

    @Serializable
    data object HomeMenu : Route

    // The places of the launcher

    @Serializable
    data object HomeScreen : Route

    @Serializable
    data object Grid : Route

    @Serializable
    data object VideoWallpaper : Route

    @Serializable
    data object Widgets : Route

    @Serializable
    data class WidgetStack(val id: Int) : Route

    @Serializable
    data object AtAGlance : Route

    /** For the widget, which has some settings of its own. */
    @Serializable
    data object AtAGlanceWidget : Route

    @Serializable
    data object Dock : Route

    @Serializable
    data class DockSearchPart(val isSecond: Boolean = false) : Route

    @Serializable
    data object DynamicPanel : Route

    @Serializable
    data object DynamicPanelApps : Route

    /** One of the folders in the dynamic panel, or a new one. */
    @Serializable
    data class PanelFolder(val id: Int) : Route

    @Serializable
    data class PanelFolderApps(val id: Int) : Route

    @Serializable
    data object Drawer : Route

    @Serializable
    data object DrawerFolders : Route

    @Serializable
    data class DrawerFolder(val id: Int) : Route

    @Serializable
    data object Categories : Route

    @Serializable
    data class Category(val name: String) : Route

    @Serializable
    data object HiddenApps : Route

    @Serializable
    data object LockedApps : Route

    @Serializable
    data object Suggestions : Route

    @Serializable
    data object NeverSuggested : Route

    @Serializable
    data object Folders : Route

    // How the user works with it

    @Serializable
    data class Search(val place: SearchRoute = SearchRoute.DRAWER_SEARCH) : Route

    @Serializable
    data class SearchResult(val type: SearchProviderId) : Route

    @Serializable
    data object Gestures : Route

    @Serializable
    data object MultiFinger : Route

    @Serializable
    data object Dots : Route

    @Serializable
    data object Modes : Route

    @Serializable
    data class Mode(val id: Int) : Route

    @Serializable
    data object AppCare : Route

    @Serializable
    data object SlowApps : Route

    @Serializable
    data object UnusedApps : Route

    @Serializable
    data object UsageAccess : Route

    @Serializable
    data object Recents : Route

    // The launcher itself

    @Serializable
    data object Online : Route

    /** The [place] is a [app.ultimatelauncher.online.Place] as JSON, or empty for the one that the user chose. */
    @Serializable
    data class Weather(val place: String = "") : Route

    @Serializable
    data object Backup : Route

    @Serializable
    data object CreateBackup : Route

    /** The [source] is the address of the file, see [app.ultimatelauncher.settings.pages.makeRestoreRoute]. */
    @Serializable
    data class Restore(val source: String) : Route

    @Serializable
    data object LayoutHistory : Route

    @Serializable
    data object OtherLauncher : Route

    /** The [launcher] is the package of the one whose home screen is copied. */
    @Serializable
    data class CopyScreen(val launcher: String) : Route

    /** Everything for people who don't see, hear or move so well. */
    @Serializable
    data object Ease : Route

    /** How fast the launcher is and what it needs. */
    @Serializable
    data object Checkup : Route

    /** The language of the launcher. */
    @Serializable
    data object Language : Route

    @Serializable
    data object Experiments : Route

    @Serializable
    data object About : Route

    @Serializable
    data object Licenses : Route

    @Serializable
    data class License(val title: String, val asset: String) : Route

    // Other parts of the launcher open these, and the user chooses something there

    @Serializable
    data object PickApp : Route

    @Serializable
    data object PickAppForPair : Route

    @Serializable
    data object PickShortcut : Route

    @Serializable
    data object PickFolder : Route

    /** The widgets of the packages in [first], with commas between them, come first. They can be the ones of a folder. */
    @Serializable
    data class PickWidget(val first: String? = null, val isFolder: Boolean = false) : Route

    /** The [app] is an [app.ultimatelauncher.settings.pages.IconTarget]. */
    @Serializable
    data class ChooseIcon(val app: String) : Route

    /** Without a [pack], it has the icons of all apps. */
    @Serializable
    data class PackIcons(val app: String, val pack: String = "") : Route

    companion object {
        /** The names in links like ultimatelauncher://settings/dock, which any app can open. */
        val links = mapOf(
            "quick-setup" to QuickSetup,
            "welcome" to Welcome,
            "guide" to Guide,
            "themes" to Themes,
            "look" to Look,
            "animations" to Animations,
            "icons" to Icons,
            "icon-pack" to IconPack,
            "themed-icons" to ThemedIcons,
            "shape" to Shape(),
            "shape-editor" to ShapeEditor(),
            "glass" to Glass,
            "menus" to Menus,
            "icon-menu" to IconMenu,
            "home-menu" to HomeMenu,
            "home-screen" to HomeScreen,
            "grid" to Grid,
            "video-wallpaper" to VideoWallpaper,
            "widgets" to Widgets,
            "at-a-glance" to AtAGlance,
            "dock" to Dock,
            "dock-search" to Search(SearchRoute.DOCK_SEARCH),
            "dock-search-part" to DockSearchPart(),
            "dynamic-panel" to DynamicPanel,
            "app-drawer" to Drawer,
            "drawer-folders" to DrawerFolders,
            "categories" to Categories,
            "hidden-apps" to HiddenApps,
            "locked-apps" to LockedApps,
            "suggestions" to Suggestions,
            "never-suggested" to NeverSuggested,
            "folders" to Folders,
            "search" to Search(),
            "search-result" to SearchResult(SearchProviderId.APPS),
            "gestures" to Gestures,
            "multi-finger" to MultiFinger,
            "dots" to Dots,
            "modes" to Modes,
            "app-care" to AppCare,
            "slow-apps" to SlowApps,
            "unused-apps" to UnusedApps,
            "usage-access" to UsageAccess,
            "recents" to Recents,
            "online" to Online,
            "weather" to Weather(),
            "backup" to Backup,
            "create-backup" to CreateBackup,
            "layout-history" to LayoutHistory,
            "other-launcher" to OtherLauncher,
            "easy-to-use" to Ease,
            "check-up" to Checkup,
            "language" to Language,
            "experiments" to Experiments,
            "about" to About,
            "licenses" to Licenses,
        )

        fun fromLink(link: Uri) = links[link.lastPathSegment]
    }
}
