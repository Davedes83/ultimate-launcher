package app.ultimatelauncher.settings

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import app.ultimatelauncher.Edition
import app.ultimatelauncher.backup.BackupFrequency
import app.ultimatelauncher.checkup.SpeedResult
import app.ultimatelauncher.checkup.StartTime
import app.ultimatelauncher.closing.ClosingEffect
import app.ultimatelauncher.closing.OpeningEffect
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.colors.PaletteStyle
import app.ultimatelauncher.colors.WallpaperTextColor
import app.ultimatelauncher.dock.DockStyle
import app.ultimatelauncher.dock.search.SearchApp
import app.ultimatelauncher.dock.search.SearchBarStyle
import app.ultimatelauncher.dock.search.SearchTarget
import app.ultimatelauncher.dock.search.dockGlassKind
import app.ultimatelauncher.dock.search.key
import app.ultimatelauncher.drawer.AppCategory
import app.ultimatelauncher.drawer.DrawerSearchPlace
import app.ultimatelauncher.drawer.DrawerSortOrder
import app.ultimatelauncher.ease.EaseSize
import app.ultimatelauncher.findApp
import app.ultimatelauncher.folder.FolderCard
import app.ultimatelauncher.folder.FolderCards
import app.ultimatelauncher.folder.FolderIconStyle
import app.ultimatelauncher.folder.FolderOrder
import app.ultimatelauncher.folder.FolderSpeed
import app.ultimatelauncher.folder.OpenFolderStyle
import app.ultimatelauncher.fonts.FlexFont
import app.ultimatelauncher.fonts.LauncherFont
import app.ultimatelauncher.fonts.TextRole
import app.ultimatelauncher.gestures.Action
import app.ultimatelauncher.gestures.Direction
import app.ultimatelauncher.gestures.GestureSensitivity
import app.ultimatelauncher.gestures.IconSwipe
import app.ultimatelauncher.gestures.MultiFingerGestures
import app.ultimatelauncher.gestures.OpenShortcut
import app.ultimatelauncher.gestures.SimpleAction
import app.ultimatelauncher.gestures.SleepMode
import app.ultimatelauncher.glance.GlanceCalendar
import app.ultimatelauncher.glance.GlanceMode
import app.ultimatelauncher.glance.GlancePosition
import app.ultimatelauncher.glance.GlanceStyle
import app.ultimatelauncher.glance.GlanceTimeFormat
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.glass.GlassLook
import app.ultimatelauncher.glass.GlassSettings
import app.ultimatelauncher.glass.GlassTint
import app.ultimatelauncher.glass.GlassTone
import app.ultimatelauncher.grid.Sideways
import app.ultimatelauncher.icons.Corners
import app.ultimatelauncher.icons.DarkIcons
import app.ultimatelauncher.icons.IconShape
import app.ultimatelauncher.icons.PackIcon
import app.ultimatelauncher.online.Place
import app.ultimatelauncher.online.TemperatureUnit
import app.ultimatelauncher.online.weather.WeatherSource
import app.ultimatelauncher.pageeffects.PageEffect
import app.ultimatelauncher.popup.HomeMenu
import app.ultimatelauncher.popup.IconMenu
import app.ultimatelauncher.popup.IconMenuEntry
import app.ultimatelauncher.popup.MenuStyle
import app.ultimatelauncher.popup.with
import app.ultimatelauncher.presets.Welcome
import app.ultimatelauncher.search.SearchMode
import app.ultimatelauncher.search.WebEngine
import app.ultimatelauncher.settings.Reload.GRID
import app.ultimatelauncher.settings.Reload.ICONS
import app.ultimatelauncher.settings.Reload.LAUNCHER
import app.ultimatelauncher.settings.Reload.TASKBAR
import app.ultimatelauncher.sidedock.SideDockEdge
import app.ultimatelauncher.sidedock.SideDockShape
import app.ultimatelauncher.suggestions.OldSuggestions
import app.ultimatelauncher.suggestions.SuggestionSource
import app.ultimatelauncher.themes.ArtPair
import app.ultimatelauncher.themes.DailySource
import app.ultimatelauncher.themes.ThemePart
import app.ultimatelauncher.util.AnimationSpeed
import app.ultimatelauncher.util.Phone
import app.ultimatelauncher.video.VideoPlayMode
import app.ultimatelauncher.widgets.WidgetCorners
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.InvariantDeviceProfile.INDEX_DEFAULT
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.R
import com.android.launcher3.Workspace
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.DisplayController
import com.google.android.msdl.data.model.FeedbackLevel
import com.google.android.msdl.domain.MSDLPlayer
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

/**
 * Everything the user can set. The keys must stay the same, because they're in the files on the phones and
 * in backups.
 */
class UltimateSettings private constructor(private val context: Context) {

    private val reloader = Reloader(context)

    /** Google's code has its settings in this file too, and reads some of ours. */
    private val shared = SettingsFile(LauncherPrefs.getPrefs(context), reloader)
    private val device = SettingsFile(LauncherPrefs.getDevicePrefs(context), reloader)

    private val own = SettingsFile(
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE).also {
            OldSettingsFile(context, "preferences").moveTo(it)
            splitSwipeUp(it)
            joinMenuSwitches(it)
            keepWeather(it)
            OldSuggestions.moveTo(context, it, NEVER_SUGGESTED)
        },
        reloader,
    )

    /** For changes that aren't in these files, for example of folders. */
    fun reload(vararg what: Reload) = reloader.request(what)

    /** Waits until all changes are in the files, for a backup. */
    fun flush() {
        shared.flush()
        own.flush()
        device.flush()
    }

    // Home screen

    private val gridSize by lazy { GridSize.get(DisplayController.INSTANCE.get(context).info.deviceType) }

    val workspaceColumns = shared.number("pref_workspaceColumns", { gridSize.columns })
    val workspaceRows = shared.number("pref_workspaceRows", { gridSize.rows })
    val workspaceIncreaseMaxGridSize = shared.flag("pref_workspace_increase_max_grid_size", false)
    val allowRotation = shared.flag("pref_allowRotation", false)
    val namesBesideIcons = own.flag("names_beside_icons", true, GRID)
    val addIconToHome = shared.flag("pref_add_icon_to_home", true)
    val lockHomeScreen = own.flag("lock_home_screen", false)
    val defaultHomePage = own.number("default_home_page", Workspace.DEFAULT_PAGE)
    val alwaysUseDefaultHomePage = own.flag("always_use_default_home_page", false)
    val homeIconSizeFactor = own.decimal("home_icon_size_factor", 1f, GRID)
    val showIconLabelsOnHomeScreen = own.flag("show_icon_labels_on_home_screen", true, GRID)
    val homeIconLabelSizeFactor = own.decimal("home_icon_label_size_factor", 1f, GRID)
    val workspaceTextColor = own.choice("workspace_text_color", WallpaperTextColor.AUTO, LAUNCHER)
    val workspacePaddingHorizontalFactor = own.decimal("workspace_padding_horizontal", 1f, GRID)
    val workspacePaddingVerticalFactor = own.decimal("workspace_padding_vertical", 1f, GRID)
    val pageIndicatorHeightFactor = own.decimal("page_indicator_height_factor", 1f, GRID)
    val infiniteScrolling = shared.flag("pref_infiniteScrolling", false)
    val homePageEffect = shared.choice("pref_homePageEffect", PageEffect.SLIDE)
    val panToMoveEnabled = shared.flag("pref_panToMoveEnabled", false)
    val panToMoveSensitivity = shared.decimal("pref_panToMoveSensitivity", 0.5f)

    /** What the menu of the home screen contains, and in which order. */
    val homeMenu = own.parsed("launcher_popup_order", HomeMenu.contents::getInitial, HomeMenu.contents::parse, HomeMenu.contents::format)

    /** The same for the menu of an icon. */
    val iconMenu = own.parsed(ICON_MENU, IconMenu.contents::getInitial, IconMenu.contents::parse, IconMenu.contents::format)

    // The look of the menus

    val iconMenuStyle = own.choice("icon_menu_style", MenuStyle.CARDS)
    val homeMenuStyle = own.choice("home_menu_style", MenuStyle.CARDS)

    /** The menu of an icon has no texts, except for the shortcuts of the app. Themes don't change this. */
    val iconMenuSymbols = own.flag("icon_menu_symbols", false)
    val menuGlass = own.glass("menu_glass")
    val menuColor = own.color("menu_color", ColorSource.Automatic)

    /** Otherwise it's the one of the glass, as far as the rows are easy to read. Themes don't change this. */
    val hasMenuTransparency = own.flag("menu_own_transparency", false)
    val menuTransparency = own.number("menu_transparency", 40)

    // Wallpaper and status bar

    val wallpaperScrolling = shared.flag("pref_wallpaperScrolling", true)
    val dimWallpaper = own.flag("dim_wallpaper", true, LAUNCHER)
    val wallpaperDepthEffect = own.flag("enable_wallpaper_depth_effect", true, LAUNCHER)
    val enableWallpaperBlur = shared.flag("pref_enableWallpaperBlur", false, LAUNCHER)
    val wallpaperBlur = shared.number("pref_wallpaperBlur", 25, LAUNCHER)
    val videoPlayMode = own.choice("video_play_mode", VideoPlayMode.LOOP)
    val videoSavesPower = own.flag("video_saves_power", true)
    val showTopShadow = own.flag("show_top_shadow", true)

    /**
     * Until version 0.16.1 the key was another one. The status bar was off for some time without the user knowing why,
     * so it comes back once.
     */
    val showStatusBar = own.flag("status_bar_visible", true, LAUNCHER)
    val showNavigationBar = own.flag("navigation_bar_visible", true, LAUNCHER) { DisplayController.INSTANCE.get(context).notifyConfigChange() }
    val darkStatusBar = own.flag("dark_status_bar", false)
    val statusBarClock = own.flag("status_bar_clock", false, GRID)

    // Widgets

    /** Without it, widgets keep the shape that their app gave them. */
    val roundedWidgets = own.flag("rounded_widgets", true, LAUNCHER)

    /** In dp. */
    val widgetCorners = own.number("widget_corners", { WidgetCorners.getPhoneRadius(context) }, LAUNCHER)
    val allowWidgetOverlap = own.flag("allow_widget_overlap", false, GRID)
    val forceWidgetResize = own.flag("force_widget_resize", false)
    val widgetUnlimitedSize = own.flag("widget_unlimited_size", false)

    /** Loading everything again also fills the list of widgets. */
    val widgetPaddingFactor = own.decimal("widget_padding_factor", 1f, GRID)
    val widgetColor = own.color("widget_color", ColorSource.Automatic, LAUNCHER)
    val widgetGlass = own.glass("widget_glass", LAUNCHER, color = widgetColor)

    /** With glass, widgets don't draw the background that they have themselves. */
    val replaceWidgetBackground = own.flag("widget_glass_replaces_background", true, LAUNCHER)

    /** See [app.ultimatelauncher.widgets.ReadableTexts]. */
    val readableWidgetTexts = own.flag("readable_widget_texts", true, LAUNCHER)

    /** See [app.ultimatelauncher.glass.GlassWidgets]. */
    val widgetsWithoutGlass = own.texts("widgets_without_glass")

    // Dock

    val isHotseatEnabled = own.flag("pref_show_hotseat", true, GRID, LAUNCHER)
    val hotseatColumns = shared.number("pref_hotseatColumns", { gridSize.dockColumns }, GRID)
    val hotseatColumnsUnfolded = shared.number("pref_hotseatColumnsUnfolded", { gridSize.dockColumnsUnfolded }, GRID)
    val hotseatRows = shared.number("pref_hotseatRows", 1, GRID)
    val dockPages = shared.number("pref_dockPages", 1, GRID)

    /** How much more space than usual there is next to the first and the last icon in the dock, in dp. */
    val dockSideSpace = own.number("dock_side_space", 0, GRID)
    val hotseatBottomFactor = own.decimal("hotseat_bottom_factor", 1f, GRID)
    val enableLabelInDock = own.flag("enable_label_dock", false, GRID)

    /** Whether an app that is dropped on another app in the dock makes a folder. */
    val foldersInDock = own.flag("dock_folders", false)
    val hotseatBG = shared.flag("pref_hotseatBG", false)
    val dockStyle = own.choice("dock_style", DockStyle.COLOR)
    val dockGlass = own.glassTint("dock_glass")
    val dockShadow = own.flag("dock_shadow", true)

    /** Goes up with every new picture. */
    val dockPictureVersion = own.number("dock_picture_version", 0)
    val hotseatBackgroundColor = own.color("hotseat_bg_color", ColorSource.Automatic)
    val hotseatBackgroundCornerRadius = own.decimal("hotseat_bg_corner_radius", 8f)
    val hotseatBGAlpha = shared.number("pref_hotseatBGTransparency", 100)
    val hotseatBGHorizontalInsetLeft = shared.number("pref_hotseatBGHRinsetLeft", 0)
    val hotseatBGHorizontalInsetRight = shared.number("pref_hotseatBGHRinsetRight", 0)
    val hotseatBGVerticalInsetTop = shared.number("pref_hotseatBGVRinsetTop", 0)
    val hotseatBGVerticalInsetBottom = shared.number("pref_hotseatBGVRinsetBottom", 0)

    // Dynamic panel at the side of the screen

    val sideDock = own.flag("side_dock", false)

    /** Apps and other actions, in the order in which they are shown. */
    val sideDockItems = own.json("side_dock_items", emptyList<Action>())

    /** By [app.ultimatelauncher.sidedock.SideDockIcons.getKey]. */
    val sideDockIcons = own.json("side_dock_icons", emptyMap<String, PackIcon>())
    val sideDockEdge = own.choice("side_dock_edge", SideDockEdge.RIGHT)

    /** Where the middle of the strip is, from 0 at the top of the screen to 1. */
    val sideDockPlace = own.decimal("side_dock_place", 0.45f)

    /** Whether the strip is visible. The swipe works either way. */
    val sideDockHandle = own.flag("side_dock_handle", true)

    /** In dp. */
    val sideDockHandleLength = own.number("side_dock_handle_length", 56)
    val sideDockHandleTransparency = own.number("side_dock_handle_transparency", 30)

    /** Whether it's in other apps too, see [app.ultimatelauncher.sidedock.SideDockOverlay]. */
    val sideDockEverywhere = own.flag("side_dock_everywhere", false)
    val sideDockShape = own.choice("side_dock_shape", SideDockShape.EDGE)
    val sideDockGlass = own.glass("side_dock_glass", default = GlassKind.FROSTED)
    val sideDockColor = own.color("side_dock_color", ColorSource.Automatic)
    val sideDockIconSize = own.number("side_dock_icon_size", 48)
    val sideDockColumns = own.number("side_dock_columns", 1)
    val sideDockNames = own.flag("side_dock_names", false)

    // Search bar in the dock

    /** Google's own widget was a third choice before version 0.12, see [moveGoogleWidget]. */
    val hasDockSearch: Setting<Boolean> = own.custom("hotseat_mode", { true }, { it != "disabled" }, { if (it) "on" else "disabled" }, arrayOf(GRID, LAUNCHER))
    val hasTwoSearchParts = own.flag("dock_search_two_parts", false)
    val firstSearchTarget = own.parsed("dock_search_bar_provider", { SearchTarget.getFirst(context) }, ::parseSearchTarget, SearchTarget::format)
    val secondSearchTarget = own.parsed("dock_search_second", { SearchTarget.getSecond(context) }, ::parseSearchTarget, SearchTarget::format)

    /** How much of the width the first part gets, in percent. */
    val firstSearchShare = own.number("dock_search_first_share", 62)
    val showSearchNames = own.flag("dock_search_names", true)
    val dockSearchStyle = own.choice("dock_search_look", SearchBarStyle.DOCK)
    val dockSearchGlass = own.glassTint("dock_search_glass")
    val matchHotseatQsbStyle = own.flag("use_drawer_search_icon", false, LAUNCHER)
    val themedHotseatQsb = own.flag("themed_hotseat_qsb", true)
    val hotseatQsbCornerRadius = shared.decimal("pref_hotseatQsbCornerRadius", 1f)
    val hotseatQsbAlpha = shared.number("pref_searchHotseatTranparency", 100)
    val hotseatQsbStrokeWidth = shared.decimal("pref_searchStrokeWidth", 0f)
    val strokeColorStyle = own.color("stroke_color", ColorSource.ofThisPhone())

    // Folders

    val folderRows = shared.grid("pref_folderRows", GRID) { numFolderRows[INDEX_DEFAULT] }
    val folderColumns = own.grid("folder_columns", GRID) { numFolderColumns[INDEX_DEFAULT] }
    val folderShape = own.shape("folder_shape")
    val customFolderShape = own.customShape("custom_folder_shape") { folderShape.set(it) }
    val folderIconStyle = own.choice("folder_icon_style", FolderIconStyle.GRID, GRID)
    val openFolderStyle = own.choice("open_folder_style", OpenFolderStyle.GRID)

    /** Instead of around their icon. Only for the grid. */
    val foldersInMiddle = own.flag("folders_in_middle", false)

    /** Whether folders can be moved into others. The ones that are in one already stay there. */
    val foldersInFolders = own.flag("folders_in_folders", false)

    /** For all folders on the home screen that have no order of their own, see [FolderOrder.of]. */
    val folderOrder = own.choice("folder_order", FolderOrder.MY_ORDER, GRID)
    val folderAnimationSpeed = own.choice("folder_animation_speed", FolderSpeed.NORMAL)
    val folderColor = own.color("folder_color", ColorSource.Automatic, GRID)
    val folderPreviewBackgroundOpacity = own.decimal("folder_preview_background_opacity", 1f, GRID)
    val folderBackgroundOpacity = own.decimal("folder_background_opacity", 1f, GRID)
    val folderGlass = own.glass("folder_glass", LAUNCHER)
    val showIconLabelsOnHomeScreenFolder = own.flag("show_icon_labels_on_home_screen_folder", true, GRID)
    val homeIconLabelFolderSizeFactor = own.decimal("home_icon_label_folder_size_factor", 1f, GRID)

    /** The widgets that are shown with open folders, by the id of the folder, see [FolderCards]. */
    val folderCards = own.json("folder_cards", emptyMap<Int, List<FolderCard>>())

    /** The same until version 1.1.6, with a single widget for each folder. */
    val folderWidgets = shared.map("pref_folderWidgets", { it.toInt() }, ComponentKey::fromString)

    // Icons and names

    val iconPackPackage = shared.text("pref_iconPackPackage", "", ICONS)

    /** The symbols on the icons of a pack, compared to the size that fits to other apps. */
    val packSymbolSize = own.decimal("icon_pack_symbol_size", 1f, ICONS)
    val useIconPackFrame = own.flag("icon_pack_frame", true, ICONS)

    /** Whether calendars show today's date, also if their own icon always shows the same one. */
    val dayOnCalendars = own.flag("day_on_calendars", true, ICONS)
    val themedIconPackPackage = shared.text("pref_themedIconPackPackage", "", ICONS)
    val themedIcons = shared.flag("themed_icons", false, ICONS)
    val drawerThemedIcons = shared.flag("drawer_themed_icons", false, ICONS)
    val forceIconMonochrome = shared.flag("pref_forceIconMonochrome", false)
    val prioritizeThemedIconSource = shared.flag("pref_prioritizeThemedIconSource", false, ICONS)
    val wrapAdaptiveIcons = shared.flag("prefs_wrapAdaptive", true)
    val transparentIconBackground = shared.flag("prefs_transparentIconBackground", false)
    val shadowBGIcons = shared.flag("pref_shadowBGIcons", true)
    val coloredBackgroundLightness = shared.decimal("pref_coloredBackgroundLightness", 1f)
    /** The symbols stay the same, but the background is black. */
    val darkIcons = own.choice("dark_icons", DarkIcons.OFF)
    val iconShape = own.shape("icon_shape")
    val customIconShape = own.customShape("custom_icon_shape") { iconShape.set(it) }
    val alwaysReloadIcons = own.flag("always_reload_icons", false)
    val customAppName = shared.map("pref_appNameMap", ComponentKey::fromString, { it }, GRID)

    /** Extra names for the search, see [app.ultimatelauncher.search.AppNicknames]. */
    val appNicknames = shared.map("pref_appNicknames", ComponentKey::fromString, { it })
    val showComponentNames = own.flag("show_component_names", false)

    // Badges

    val notificationDotColor = own.color("notification_dot_color", ColorSource.Automatic, GRID)
    val notificationDotTextColor = own.color("notification_dot_text_color", ColorSource.Automatic, GRID)
    val showNotificationCount = own.flag("show_notification_count", false, GRID)

    // App drawer

    val drawerColumns = own.grid("drawer_columns", GRID) { numAllAppsColumns }
    val drawerColumnsUnfolded = own.grid("drawer_columns_unfolded", GRID) { numAllAppsColumns + 2 }
    val drawerColumnsSideways = own.grid("drawer_columns_sideways", GRID) { Sideways.findDrawerColumns(drawerColumns.get(this)) }
    val workTab = own.flag("work_tab", true, LAUNCHER)

    /** The mode that the work apps are paused for, or 0, and whether they were on before. */
    val workPausedBy = device.number("work_paused_by", 0)
    val workComesBack = device.flag("work_comes_back", false)
    val drawerCellHeightFactor = own.decimal("drawer_cell_height_factor", 1f, GRID)
    val drawerLeftRightMarginFactor = own.decimal("drawer_left_right_factor", 0.1f, GRID)
    val drawerPaddingTopFactor = own.decimal("drawer_padding_top", 1f, GRID)
    val drawerIconSizeFactor = own.decimal("drawer_icon_size_factor", 1f, GRID)
    val showIconLabelsInDrawer = own.flag("show_icon_labels_in_drawer", true, GRID)
    val drawerIconLabelSizeFactor = own.decimal("drawer_icon_label_size_factor", 1f, GRID)
    val twoLineAllApps = own.flag("two_line_all_apps", false) { LauncherPrefs.get(context).put(LauncherPrefs.ENABLE_TWOLINE_ALLAPPS_TOGGLE, it) }

    // Many phones don't blur the wallpaper behind the drawer, and then text is hard to read at 50%
    val drawerOpacity = shared.decimal("pref_drawerOpacity", .85f, LAUNCHER)
    val appDrawerBackgroundColor = own.color("app_drawer_bg_color", ColorSource.Automatic, LAUNCHER)
    val drawerGlass = own.glass("drawer_glass", LAUNCHER)
    val drawerSortOrder = shared.choice("pref_drawerSortOrder", DrawerSortOrder.NAME)

    /** Shows all apps and the user's folders. If it's off, there's a tile for each category. */
    val drawerList = shared.flag("pref_drawerList", true)

    /** Shows the apps on pages next to each other. If it's off, they're in one list that scrolls up and down. */
    val drawerPages = own.flag("drawer_pages", false, LAUNCHER)

    /** Hides apps in the list that are in a folder. */
    val folderApps = shared.flag("pref_hideFolderApps", true)
    val hideSingleAppFolders = shared.flag("pref_hideSingleAppFolders", false)
    val drawerFolderOrder = own.choice("drawer_folder_order", FolderOrder.MY_ORDER)

    /** The folders in the app drawer that have an order of their own, by their id. */
    val drawerFolderOrders = own.map("drawer_folder_orders", { it.toInt() }, FolderOrder::parse)

    /** Shows folders or categories as tabs. */
    val drawerTabs = shared.flag("pref_drawerTabs", false)

    /** Then the apps that are in no folder have a tab of their own. */
    val hideAllTab = own.flag("drawer_hide_all_tab", false)

    /** The categories that the user chose for apps, in place of the automatic ones. */
    val appCategories = own.map("app_categories", ComponentKey::fromString, AppCategory::fromName)
    val categoriesPerRow = own.number("categories_per_row", 3)
    val newAppsTile = own.flag("new_apps_tile", true)

    /** Shows letters at the edge in place of the scroll bar. */
    val drawerAlphabetStrip = shared.flag("pref_drawerAlphabetStrip", true, GRID)
    val showScrollbar = own.flag("all_apps_show_scrollbar", true, LAUNCHER)
    val rememberPosition = own.flag("all_apps_remember_position", false, GRID)
    val appDrawerHapticFeedback = own.flag("app_drawer_haptic_feedback", true)
    val drawerSearchPlace = own.choice("drawer_search_place", DrawerSearchPlace.BOTTOM, LAUNCHER)
    val appDrawerSearchBarBackground = own.flag("all_apps_search_bar_background", true, LAUNCHER)
    val autoShowKeyboardInDrawer = own.flag("auto_show_keyboard_in_drawer", false)
    val workProfileTabBackgroundColor = own.color("work_profile_tab_background_color", ColorSource.Phone, LAUNCHER)
    val workProfileTabContainerBackground = own.flag("work_profile_tab_container_background", true, LAUNCHER)

    // Suggested apps

    val showSuggestedAppsInDrawer = own.flag("show_suggested_apps_at_drawer_top", true, LAUNCHER)
    val dockSuggestions = own.flag("dock_suggestions", false, LAUNCHER, TASKBAR)
    val enableGlobalPrediction = own.flag("enable_global_prediction", true)
    val suggestionSource = own.parsed("prediction_mode", { SuggestionSource.OWN }, SuggestionSource::parse, { it.id })
    val suggestionsInSearch = own.flag("suggestions_in_search", true)
    val suggestByTime = own.flag("suggest_by_time", true)
    val suggestBySound = own.flag("suggest_by_sound", true)
    val suggestByPower = own.flag("suggest_by_power", true)
    val suggestByOrder = own.flag("suggest_by_order", true)
    val suggestionsFromUsage = own.flag("suggestions_from_usage", true)
    val neverSuggested = own.texts(NEVER_SUGGESTED)

    // Hidden, locked and slow apps

    val hiddenApps = own.texts("hidden_apps")
    val hiddenAppsInSearch = own.text("hidden_apps_in_search", HiddenAppsInSearch.NEVER, LAUNCHER)
    val lockedApps = own.texts("locked_apps")
    val lockHiddenApps = own.flag("lock_hidden_apps", false)
    val lockAppsEveryTime = own.flag("lock_apps_every_time", false)

    /** The packages that open after a pause. */
    val slowApps = own.texts("slow_apps")
    val slowAppsPause = own.number("slow_apps_pause", 5)

    // Search

    val searchAlgorithm = own.text("search_algorithm", SearchMode.EVERYTHING, LAUNCHER)
    val enableFuzzySearch = own.flag("enable_fuzzy_search", true)
    val searchResultApps = shared.flag("pref_searchResultApps", true, LAUNCHER)
    val maxAppSearchResultCount = own.number("max_search_result_count", 5)
    val searchResultRecentApps = shared.flag("pref_searchResultRecentApps", true)
    val recentAppsRows = shared.number("pref_recentAppsRows", 2)
    val searchTabs = own.flag("search_tabs", true)
    val searchResultRecentSuggestion = shared.flag("pref_searchResultRecentSuggestion", false, LAUNCHER)
    val maxRecentResultCount = own.number("max_recent_result_count", 2)
    val searchResultCalculator = shared.flag("pref_searchResultCalculator", true)
    val searchResultCommands = shared.flag("pref_searchResultCommands", true)
    val searchResultPeople = shared.flag("pref_searchResultPeople", false, LAUNCHER)
    val maxPeopleResultCount = own.number("max_people_result_count", 10)
    val searchResultSettingsEntry = shared.flag("pref_searchResultSettingsEntry", true, LAUNCHER)
    val maxSettingsEntryResultCount = own.number("max_settings_entry_result_count", 5)
    val searchResultFilesToggle = shared.flag("pref_searchResultFiles", false, LAUNCHER)
    val searchResultAllFiles = shared.flag("pref_searchResultAllFiles", false, LAUNCHER)
    val searchResultAudio = shared.flag("pref_searchResultAudio", false, LAUNCHER)
    val searchResultVisualMedia = shared.flag("pref_searchResultVisualMedia", false, LAUNCHER)
    val maxFileResultCount = own.number("max_files_result_count", 3)

    // Internet

    /** Without it the launcher never goes online, see [app.ultimatelauncher.online.Http]. */
    val useInternet = own.flag("use_internet", true)
    val showExchangeRates = own.flag("show_exchange_rates", true)

    /** See [app.ultimatelauncher.online.Updates]. */
    val checkForUpdates = own.flag("check_for_updates", true)
    val newestVersion = device.text("newest_version", "")

    /** There was a notification for this one. */
    val announcedVersion = device.text("announced_version", "")

    /** Where to show the weather for, or null if the user didn't choose a place. */
    val weatherPlace = own.json<Place?>(WEATHER_PLACE, null)
    val weatherSource = own.choice("weather_source", WeatherSource.OPEN_METEO)
    val temperatureUnit = own.choice("temperature_unit", TemperatureUnit.AUTOMATIC)

    /** The keys of the user by the name of the [WeatherSource]. They never leave the phone with a backup. */
    val weatherKeys = device.json("weather_keys", emptyMap<String, String>())
    // Google Play wants people to agree before anything that they type leaves the phone
    val searchResultStartPageSuggestion = shared.flag("pref_searchResultStartPageSuggestion", !Edition.isPlay, LAUNCHER)
    val webSuggestionProvider = own.parsed("web_suggestion_provider", { WebEngine.GOOGLE }, WebEngine::fromId, { it.id }, LAUNCHER)
    val webSuggestionProviderUrl = own.text("web_suggestion_provider_url", "")
    val webSuggestionProviderSuggestionsUrl = own.text("web_suggestions_provider_suggestions_url", "")
    val webSuggestionProviderName = own.text("web_suggestion_provider_name", context.getString(R.string.custom))
    val maxWebSuggestionResultCount = own.number("max_suggestion_result_count", 3)
    val maxWebSuggestionDelay = own.number("max_web_suggestion_delay", 1000)

    /** The packages of the add-ons that get what the user types. */
    val enabledAddOns = own.texts("enabled_add_ons")

    // At a glance

    val enableSmartspace = own.flag("enable_smartspace", true, GRID, LAUNCHER)
    val smartspaceMode = own.parsed("smartspace_mode", { GlanceMode.OWN }, GlanceMode::parse, { it.key }, LAUNCHER)
    val smartspaceSize = own.decimal("smartspace_size", 1f)
    val smartspacePosition = own.choice("smartspace_position", GlancePosition.START)
    val glanceStyle = own.choice("glance_style", GlanceStyle.TWO_LINES)
    val smartspaceAagWidget = own.flag("enable_smartspace_aag_widget", true)
    val smartspaceWeather = own.flag(OWN_WEATHER, false)

    /** Whether At a Glance surely has the weather. Nobody knows if Google's widget does. */
    val hasOwnWeather get() = smartspaceWeather.value && weatherPlace.value != null
    val glanceRain = own.flag("glance_rain", true)
    val glanceEvents = own.flag("glance_events", false)
    val glanceAlarm = own.flag("glance_alarm", true)
    val smartspaceBatteryStatus = own.flag("enable_smartspace_battery_status", true)
    val smartspaceTorch = own.flag("enable_smartspace_torch", true)
    val smartspaceNowPlaying = own.flag("enable_smartspace_now_playing", true)
    val smartspaceOnboarding = own.flag("enable_smartspace_onboarding", true)
    val smartspaceShowDate = own.flag("smartspace_show_date", true)
    val smartspaceShowTime = own.flag("smartspace_show_time", false)
    val smartspaceTimeFormat = own.parsed("smartspace_time_format", { GlanceTimeFormat.SYSTEM }, GlanceTimeFormat::parse, { it.key })
    val smartspaceCalendar = own.parsed("smartspace_calendar", { GlanceCalendar.parse(context.getString(R.string.config_default_smart_space_calendar)) }, GlanceCalendar::parse, { it.key })
    val smartspacerMaxCount = own.number("smartspace_max_count", 5, LAUNCHER)

    // Gestures

    val swipeUpAction = own.action(SWIPE_UP, SimpleAction.APP_DRAWER)

    /** From the very bottom of the screen, see [app.ultimatelauncher.gestures.BottomEdgeSwipe]. */
    val bottomEdgeAction = own.action(BOTTOM_EDGE_SWIPE, SimpleAction.SEARCH_APPS)
    val swipeDownAction = own.action("swipe_down_gesture_handler", SimpleAction.NOTIFICATIONS)
    val doubleTapAction = own.action("double_tap_gesture_handler", SimpleAction.SLEEP)
    val twoFingerSwipeUpAction = own.action("two_finger_swipe_up_gesture_handler", SimpleAction.APP_DRAWER)
    val twoFingerSwipeDownAction = own.action("two_finger_swipe_down_gesture_handler", SimpleAction.QUICK_SETTINGS)
    val pinchInAction = own.action("pinch_in_gesture_handler", SimpleAction.HOME_MENU)
    val pinchOutAction = own.action("pinch_out_gesture_handler", SimpleAction.NOTHING)
    val homeAction = own.action(HOME_PRESS, SimpleAction.NOTHING)
    val backAction = own.action("back_press_gesture_handler", SimpleAction.NOTHING)
    val sleepMode = own.choice("sleep_mode", SleepMode.AUTO)

    /** For one and two fingers. */
    val swipeSensitivity = own.choice("swipe_sensitivity", GestureSensitivity.NORMAL)

    val multiFingerGestures = own.flag("multi_finger_gestures", false)

    /** What each gesture with three to five fingers does, see [app.ultimatelauncher.gestures.MultiFingerMove.key]. */
    val multiFingerActions = own.json("multi_finger_actions", MultiFingerGestures.DEFAULT_ACTIONS)
    val multiFingerSensitivity = own.choice("multi_finger_sensitivity", GestureSensitivity.NORMAL)
    val multiFingerVibration = own.flag("multi_finger_vibration", true)

    private val iconActions = ConcurrentHashMap<String, Setting<Action>>()

    /** What a swipe on one icon does. The [item] is an app or a folder, see [IconSwipe]. */
    fun getIconAction(item: String, direction: Direction): Setting<Action> = "$item:${direction.name}".let { key ->
        iconActions.getOrPut(key) { own.action(key, SimpleAction.NOTHING) }
    }

    /** Forgets the swipes of deleted folders, because a new folder can get the same number. */
    fun forgetFolderSwipes(isDeleted: (Int) -> Boolean) {
        val directions = Direction.entries.map { it.name }
        own.keys.filter { key -> key.substringAfterLast(':') in directions }
            .filter { key -> IconSwipe.findFolder(key.substringBeforeLast(':'))?.let(isDeleted) == true }
            .forEach { key -> getIconAction(key.substringBeforeLast(':'), Direction.valueOf(key.substringAfterLast(':'))).reset() }
    }

    /** The shortcuts of apps that a gesture or the search bar in the dock opens, as the app and the id. */
    fun findUsedShortcuts(): Set<Pair<ComponentKey, String>> {
        val inGestures = own.keys.mapNotNull { own[it] as? String }
            .filter { it.startsWith("{") }
            .flatMap { text ->
                // The text is one action, or several for the gestures with more fingers
                val json = runCatching { SettingsFile.JSON.parseToJsonElement(text).jsonObject }.getOrNull() ?: return@flatMap emptyList()
                (if ("type" in json) listOf(json) else json.values.filterIsInstance<JsonObject>()).mapNotNull {
                    runCatching { SettingsFile.JSON.decodeFromJsonElement<Action>(it) }.getOrNull() as? OpenShortcut
                }
            }
            .map { it.app to it.id }
        val inDock = listOf(firstSearchTarget.value, secondSearchTarget.value)
            .filterIsInstance<SearchTarget.Shortcut>()
            .mapNotNull { target -> target.key?.let { it to target.id } }
        val inSideDock = sideDockItems.value.filterIsInstance<OpenShortcut>().map { it.app to it.id }
        return (inGestures + inDock + inSideDock).toSet()
    }

    // Colors, fonts and movement

    val launcherTheme = shared.text("pref_launcherTheme", "system")
    val accentColor = own.color("accent_color", ColorSource.ofThisPhone())
    val colorStyle = own.parsed("color_style", { PaletteStyle.BALANCED }, PaletteStyle::parse, { it.key })

    /** Everything on the home screen that has a color. Each of them can follow the phone or the wallpaper. */
    val colors = listOf(
        accentColor,
        folderColor,
        hotseatBackgroundColor,
        sideDockColor,
        strokeColorStyle,
        notificationDotColor,
        notificationDotTextColor,
        appDrawerBackgroundColor,
        workProfileTabBackgroundColor,
        widgetColor,
        menuColor,
    )

    /** Only while a theme with one wallpaper for each mode is in use, see [app.ultimatelauncher.themes.ThemeWallpapers]. */
    val themeWallpapers = own.parsed<ArtPair?>("theme_wallpapers", { null }, ArtPair::parse, { it?.toText() })

    /** Until version 0.17.0, a theme was always light or always dark. See [app.ultimatelauncher.themes.ThemeUpdate]. */
    val hasThemesWithModes = own.flag("themes_have_modes", false)

    /** The dark theme is really black, which saves energy on the screens of most phones. */
    val pureBlack = own.flag("pure_black", false, LAUNCHER)

    /** The font of all texts, unless there are several. */
    val mainFont = own.font("main_font") { FlexFont() }

    // Before version 0.14.0, there was always one for each kind of text
    val hasSeveralFonts = own.flag("several_fonts", FONT_KEYS.values.any { shared[it] != null }, GRID, LAUNCHER) { if (it) keepFonts() }
    val fontWorkspace = ownFont(TextRole.ICON)
    val fontHeading = ownFont(TextRole.HEADING)
    val fontHeadingMedium = ownFont(TextRole.HEADING_MEDIUM)
    val fontBody = ownFont(TextRole.BODY)
    val fontBodyMedium = ownFont(TextRole.BODY_MEDIUM)

    val animationDuration = shared.decimal("pref_animationDuration", AnimationSpeed.DEFAULT_DURATION)
    val vibrationFeedbackLevel = shared.number("pref_vibrationFeedbackLevel", FeedbackLevel.DEFAULT.ordinal, onChange = ::applyVibration)
    /** After the user has applied one, see [app.ultimatelauncher.themes.effect.ThemeEffect]. */
    val themeEffect = own.flag("theme_effect", true)
    val openingEffect = own.choice("app_opening", OpeningEffect.ICON)
    /** For Android 14 and newer, see [app.ultimatelauncher.closing.OwnOpening]. */
    val ownOpening = own.flag("app_opening_own", false)
    val closingAppOverlay = own.parsed("closing_app_overlay", { ClosingEffect.NONE }, ClosingEffect::find, { it.id })
    val overrideWindowCornerRadius = shared.flag("pref_overrideWindowCornerRadius", false, LAUNCHER)
    val windowCornerRadius = shared.number("pref_windowCornerRadius", 80, LAUNCHER)

    // The setup guide, see [app.ultimatelauncher.presets.Welcome]

    val welcomeStep = device.number("welcome_step", Welcome.NOT_OPEN)
    val welcomeWasShown = device.flag("welcome_was_shown", false)

    /** Whether there's already a home screen of the user, whose icons should stay where they are. */
    val welcomeKeepsGrid = device.flag("welcome_keeps_grid", false)

    /** Whether the guide goes on after the launcher has started again. */
    val welcomeWaits = device.flag("welcome_waits", false)

    // The same look everywhere, see [app.ultimatelauncher.themes.SameLook]

    val sameLook = own.flag("same_look", false)

    val everywhereColor = own.color("everywhere_color", ColorSource.Automatic)
    val everywhereGlass = own.glass("everywhere_glass", default = GlassKind.FROSTED, color = everywhereColor)

    /** How everything looked before, for when the user turns it off. */
    val lookBefore = own.text("look_before", "")

    // Easier to see and use, see [app.ultimatelauncher.ease]

    val easeSize = own.choice("ease_size", EaseSize.NORMAL, GRID)
    val boldNames = own.flag("bold_names", false, GRID, LAUNCHER)
    val solidBackgrounds = own.flag("solid_backgrounds", false, GRID, LAUNCHER)
    val lessMotion = own.flag("less_motion", false)

    /** For the search, the app drawer and the dynamic panel. */
    val homeButtons = own.flag("home_buttons", false, GRID, LAUNCHER)

    // How fast the launcher is on this phone, see [app.ultimatelauncher.checkup]

    val startTimes = device.json("start_times", emptyList<StartTime>())
    val speedResults = device.json("speed_results", emptyList<SpeedResult>())

    /** The kinds of wallpapers of the last random themes. */
    val recentArt = device.text("recent_art", "")
    val recentSetups = device.text("recent_setups", "")

    /** Whether a theme with a wallpaper changes the one of the lock screen too. */
    val themeLockScreen = own.flag("theme_lock_screen", false)

    val dailyTheme = own.flag("daily_theme", false)
    val dailyThemeSource = own.choice("daily_theme_source", DailySource.RANDOM)
    val dailyThemeKept = own.json("daily_theme_kept", emptySet<ThemePart>())

    /** The last day with a new theme. */
    val dailyThemeDay = device.text("daily_theme_day", "")

    /** The ones that already had their turn. */
    val dailyThemesUsed = device.text("daily_themes_used", "")

    /**
     * What makes up a theme. A setting comes after the ones that change it, for example the shape of the icons after
     * the shape that the user made.
     */
    val look: List<Setting<*>> = buildList {
        addAll(listOf(themeWallpapers, launcherTheme, pureBlack, accentColor, colorStyle, dimWallpaper))
        addAll(listOf(customIconShape, iconShape, iconPackPackage, packSymbolSize, useIconPackFrame, themedIconPackPackage, themedIcons, drawerThemedIcons, forceIconMonochrome, prioritizeThemedIconSource))
        addAll(listOf(wrapAdaptiveIcons, transparentIconBackground, shadowBGIcons, coloredBackgroundLightness))
        addAll(listOf(homeIconSizeFactor, showIconLabelsOnHomeScreen, homeIconLabelSizeFactor, workspaceTextColor, homePageEffect, smartspacePosition, glanceStyle))
        addAll(widgetGlass.settings + widgetColor + replaceWidgetBackground + roundedWidgets + widgetCorners)
        addAll(listOf(hotseatBG, dockStyle, dockShadow, hotseatBackgroundColor, hotseatBackgroundCornerRadius, hotseatBGAlpha, enableLabelInDock) + dockGlass.settings)
        addAll(listOf(hotseatBGHorizontalInsetLeft, hotseatBGHorizontalInsetRight, hotseatBGVerticalInsetTop, hotseatBGVerticalInsetBottom))
        addAll(listOf(dockSearchStyle, matchHotseatQsbStyle, themedHotseatQsb, hotseatQsbCornerRadius, hotseatQsbAlpha, hotseatQsbStrokeWidth, strokeColorStyle) + dockSearchGlass.settings)
        addAll(listOf(sideDockShape, sideDockColor) + sideDockGlass.settings)
        addAll(listOf(customFolderShape, folderShape, folderIconStyle, openFolderStyle, folderColor, folderPreviewBackgroundOpacity, folderBackgroundOpacity) + folderGlass.settings)
        addAll(listOf(notificationDotColor, notificationDotTextColor, showNotificationCount))
        addAll(listOf(drawerOpacity, appDrawerBackgroundColor, workProfileTabBackgroundColor, workProfileTabContainerBackground, appDrawerSearchBarBackground) + drawerGlass.settings)
        addAll(listOf(iconMenuStyle, homeMenuStyle, menuColor) + menuGlass.settings)
        addAll(listOf(mainFont, hasSeveralFonts, fontWorkspace, fontHeading, fontHeadingMedium, fontBody, fontBodyMedium))
        addAll(listOf(sameLook, everywhereColor) + everywhereGlass.settings)
    }

    // Page to the left of the home screen

    val enableFeed = own.flag("enable_feed", false)
    val feedProvider = shared.text("pref_feedProvider", "")

    // Recent apps screen, only as the phone's own launcher

    val recentActionOrder = shared.text("pref_recentActionOrder", "0,1,2,3,4", LAUNCHER)
    val recentsActionScreenshot = shared.flag("pref_recentsActionScreenshot", !Phone.isOnePlus)
    val recentsActionShare = shared.flag("pref_recentsActionShare", Phone.isOnePlus)
    val recentsActionLens = shared.flag("pref_recentsActionLens", true)
    val recentsActionClearAll = shared.flag("pref_clearAllAsAction", false)
    val recentsActionLocked = shared.flag("pref_lockedAsAction", false)
    val recentsTranslucentBackground = shared.flag("pref_recentsTranslucentBackground", true, LAUNCHER)
    val recentsTranslucentBackgroundAlpha = shared.decimal("pref_recentTranslucentBackgroundAlpha", .5f, LAUNCHER)
    val enableTaskbarOnPhone = own.flag("enable_taskbar_on_phone", false, GRID, TASKBAR, LAUNCHER)
    val enableGnc = shared.flag("pref_enableGnc", Phone.asksWhereAppsClose, LAUNCHER)

    // Backup

    val scheduledBackupFrequency = shared.choice("pref_scheduledBackupFrequency", BackupFrequency.OFF)
    val scheduledBackupFolder = shared.text("pref_scheduledBackupFolder", "")
    val lastScheduledBackup = shared.text("pref_lastScheduledBackup", "")

    // The rest

    val deckLayout = own.flag("enable_lawn_deck", false)
    val hasOpenedSettings = shared.flag("pref_hasOpenedSettings", false)

    init {
        applyVibration(vibrationFeedbackLevel.value)
        if (own["hotseat_mode"] == "google_search") moveGoogleWidget()
        if (own["drawer_search_place"] == null) keepDrawerSearch()
        if (own["dock_search_look"] == null) updateDockSearch()
    }

    /**
     * Until version 0.14.1, the glass of the search bar didn't change with the glass of the dock. And the website of
     * Google looked the same in the settings as its app, so many chose it by mistake.
     */
    private fun updateDockSearch() {
        val style = SearchBarStyle.entries.firstOrNull { it.name == own["dock_search_style"] } ?: SearchBarStyle.DOCK
        dockSearchStyle.set(if (style.glass != null && dockGlassKind != null) SearchBarStyle.DOCK else style)
        if (!SearchApp.GOOGLE.hasApp(context)) return
        listOf(firstSearchTarget, secondSearchTarget)
            .filter { it.value == SearchTarget.Known(SearchApp.GOOGLE, onWebsite = true) }
            .forEach { it.set(SearchTarget.Known(SearchApp.GOOGLE)) }
    }

    /** Until version 0.11.1, the search of the drawer was at the top or hidden. */
    private fun keepDrawerSearch() {
        if (own["hide_app_drawer_search_bar"] == true) {
            drawerSearchPlace.set(DrawerSearchPlace.HIDDEN)
        } else if (autoShowKeyboardInDrawer.value) {
            // The keyboard needs the text field next to the apps
            drawerSearchPlace.set(DrawerSearchPlace.TOP)
        }
    }

    private fun moveGoogleWidget() {
        hasDockSearch.set(true)
        SearchTarget.getGoogleWidget(context)?.let(firstSearchTarget::set)
    }

    /** One setting used to say for all searches whether they open the website. */
    private fun parseSearchTarget(text: String) = SearchTarget.parse(text, opensWebsites = own["dock_search_bar_force_website"] == true)

    private fun applyVibration(level: Int) {
        MSDLPlayer.SYSTEM_FEEDBACK_LEVEL = FeedbackLevel.entries.getOrElse(level) { FeedbackLevel.DEFAULT }
    }

    // Kinds of settings that are only used here

    private fun SettingsFile.color(key: String, default: ColorSource, vararg reload: Reload) = parsed(key, { default }, ColorSource::parse, { it.toString() }, *reload)

    private fun SettingsFile.glassTint(key: String, vararg reload: Reload) = GlassTint(choice(key + "_tone", GlassTone.AUTO, *reload), number(key + "_transparency", GlassLook.DEFAULT_TRANSPARENCY))

    private fun SettingsFile.glass(key: String, vararg reload: Reload, default: GlassKind = GlassKind.NONE, color: Setting<ColorSource>? = null) = glassTint(key, *reload).let { GlassSettings(choice(key, default, *reload), it.tone, it.transparency, color) }

    private fun SettingsFile.action(key: String, default: Action): Setting<Action> = json(key, default)

    /** [app.ultimatelauncher.icons.IconThemeManager] shows a new one. With a reload here too, all icons would be drawn twice. */
    private fun SettingsFile.shape(key: String) = parsed(
        key,
        getDefault = { IconShape.ofPhone(context) },
        parse = { IconShape.parse(it, context) },
        format = { it.key },
    )

    /** The shape that the user made, also while another one is in use. */
    private fun SettingsFile.customShape(key: String, use: (IconShape) -> Unit) = parsed<Corners?>(
        key,
        getDefault = { null },
        parse = Corners::parse,
        format = { it?.toString() },
        onChange = { if (it != null) use(IconShape(it)) },
    )

    private fun SettingsFile.font(key: String, getDefault: () -> LauncherFont) = parsed(key, getDefault, LauncherFont::parse, { it.toJson().toString() }, GRID, LAUNCHER)

    private fun ownFont(role: TextRole) = shared.font(FONT_KEYS.getValue(role)) { role.of(FlexFont()) }

    /** Everything looks the same until the user changes one of the fonts. */
    private fun keepFonts() = FONT_KEYS.keys.forEach { role ->
        val setting = role.getOwnSetting(this)
        if (!setting.isSet) setting.set(role.of(mainFont.value))
    }

    companion object {
        /** The name of the file with the settings that only this launcher has. */
        const val FILE_NAME = "settings"

        private val FONT_KEYS = mapOf(
            TextRole.ICON to "pref_workspaceFont",
            TextRole.HEADING to "pref_fontHeading",
            TextRole.HEADING_MEDIUM to "pref_fontHeadingMedium",
            TextRole.BODY to "pref_fontBody",
            TextRole.BODY_MEDIUM to "pref_fontBodyMedium",
        )

        private const val SWIPE_UP = "swipe_up_gesture_handler"
        private const val NEVER_SUGGESTED = "never_suggested"
        private const val BOTTOM_EDGE_SWIPE = "bottom_edge_swipe_gesture_handler"
        private const val HOME_PRESS = "home_press_gesture_handler"

        private const val ICON_MENU = "icon_menu"

        private const val WEATHER_PLACE = "weather_place"
        private const val OWN_WEATHER = "enable_smartspace_add_on_weather"
        private const val WEATHER_IS_KEPT = "weather_is_kept"

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instance: UltimateSettings? = null

        @JvmStatic
        fun get(context: Context): UltimateSettings = instance ?: synchronized(this) {
            instance ?: UltimateSettings(context.findApp()).also { instance = it }
        }

        /**
         * Until version 0.10.0, a swipe up did the same everywhere on the home screen, which was to open the
         * search. With gesture navigation, the home press could change what it did at the bottom edge.
         */
        private fun splitSwipeUp(file: SharedPreferences) {
            if (file.contains(BOTTOM_EDGE_SWIPE)) return
            fun textOf(action: Action) = SettingsFile.JSON.encodeToString(action)
            val search = textOf(SimpleAction.SEARCH_APPS)
            val swipeUp = file.getString(SWIPE_UP, null)
            val homePress = file.getString(HOME_PRESS, null)
            file.edit {
                val atEdge = homePress.takeIf { it != textOf(SimpleAction.NOTHING) }
                    ?: swipeUp.takeIf { it != textOf(SimpleAction.APP_DRAWER) }
                putString(BOTTOM_EDGE_SWIPE, atEdge ?: search)
                if (swipeUp == search) remove(SWIPE_UP)
            }
        }

        /**
         * Until version 1.1.5, the weather was on for everyone who had chosen a place. Since then it's off at first, so
         * that Google's is shown. This only looks once, because a new place doesn't turn it on any more.
         */
        private fun keepWeather(file: SharedPreferences) {
            if (file.contains(WEATHER_IS_KEPT)) return
            file.edit {
                if (file.contains(WEATHER_PLACE) && !file.contains(OWN_WEATHER)) putBoolean(OWN_WEATHER, true)
                putBoolean(WEATHER_IS_KEPT, true)
            }
        }

        /** Until version 0.20.0, only two entries in the menu of icons could be turned off, each with its own switch. */
        private fun joinMenuSwitches(file: SharedPreferences) {
            val switches = mapOf("show_item_size_in_menu" to IconMenuEntry.SIZE, "show_app_pair_in_menu" to IconMenuEntry.PAIR).filterKeys(file::contains)
            if (switches.isEmpty()) return
            val menu = switches.filterKeys { !file.getBoolean(it, true) }.values.fold(IconMenu.contents.getInitial()) { menu, entry -> menu.with(entry, false) }
            file.edit {
                if (!file.contains(ICON_MENU)) putString(ICON_MENU, IconMenu.contents.format(menu))
                switches.keys.forEach(::remove)
            }
        }
    }
}

/** The number of columns and rows until the user sets them. */
private class GridSize(val columns: Int, val rows: Int, val dockColumns: Int = columns, val dockColumnsUnfolded: Int = dockColumns) {
    companion object {
        fun get(deviceType: Int) = when (deviceType) {
            InvariantDeviceProfile.TYPE_PHONE -> GridSize(4, 6)
            InvariantDeviceProfile.TYPE_MULTI_DISPLAY -> GridSize(4, 6, dockColumnsUnfolded = 6)
            InvariantDeviceProfile.TYPE_TABLET, InvariantDeviceProfile.TYPE_DESKTOP -> GridSize(6, 5)
            else -> GridSize(4, 7)
        }
    }
}
