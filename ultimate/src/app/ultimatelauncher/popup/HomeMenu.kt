package app.ultimatelauncher.popup

import android.app.WallpaperManager
import android.content.Intent
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.modes.LayoutModes
import app.ultimatelauncher.modes.ModesSheet
import app.ultimatelauncher.pages.PageManagerView
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.logging.StatsLogManager.LauncherEvent
import com.android.launcher3.popup.SystemShortcut
import com.android.launcher3.util.MSDLPlayerWrapper
import com.android.launcher3.views.OptionsPopupView.OptionItem
import com.google.android.msdl.data.model.MSDLToken

/**
 * What the menu of the home screen can contain.
 *
 * @property changesHome is not possible while the home screen is locked.
 */
enum class HomeMenuEntry(
    override val id: String,
    @param:StringRes override val label: Int,
    @param:StringRes override val summary: Int?,
    @param:DrawableRes override val symbol: Int,
    override val isInitial: Boolean = true,
    val changesHome: Boolean = false,
    private val onTap: (Launcher, View) -> Unit,
) : MenuEntry {
    /** This is no row, but a part above the others. */
    RECENT_WALLPAPERS("carousel", R.string.wallpaper_quick_picker, R.string.home_menu_carousel_description, R.drawable.ic_wallpaper, onTap = { _, _ -> }),
    LOCK("lock", R.string.home_screen_lock, R.string.home_menu_lock_description, R.drawable.ic_lock, isInitial = false, onTap = { launcher, _ -> launcher.toggleLock() }),
    ARRANGE("edit_mode", R.string.edit_home_screen, R.string.home_menu_arrange_description, R.drawable.enter_home_gardening_icon, isInitial = false, changesHome = true, onTap = { launcher, _ -> launcher.stateManager.goToState(LauncherState.EDIT_MODE) }),
    WALLPAPER("wallpaper", R.string.styles_wallpaper_button_text, R.string.home_menu_wallpaper_description, R.drawable.ic_palette, onTap = { launcher, row -> launcher.chooseWallpaper(row) }),
    THEMES("themes", R.string.themes_label, R.string.home_menu_themes_description, R.drawable.ic_themes, onTap = { launcher, _ -> launcher.startActivity(SettingsActivity.createIntent(launcher, Route.Themes)) }),
    WIDGETS("widgets", R.string.widget_button_text, R.string.home_menu_widgets_description, SystemShortcut.Widgets.getDrawableId(), changesHome = true, onTap = { launcher, _ -> launcher.openWidgetPicker() }),
    ALL_APPS("all_apps", R.string.all_apps_button_label, R.string.home_menu_apps_description, R.drawable.ic_apps, onTap = { launcher, _ -> launcher.openAllApps() }),
    SETTINGS("home_settings", R.string.settings_button_text, R.string.home_menu_settings_description, R.drawable.ic_home_screen, onTap = { launcher, row -> launcher.openLauncherSettings(row) }),
    MODES("modes", R.string.action_switch_mode, R.string.home_menu_modes_description, R.drawable.ic_modes, onTap = { launcher, _ -> (launcher as? HomeActivity)?.let(ModesSheet::show) }),
    PAGES("pages", R.string.pages_open, R.string.home_menu_pages_description, R.drawable.ic_pages, changesHome = true, onTap = { launcher, _ -> PageManagerView.show(launcher) }),
    PHONE_SETTINGS("sys_settings", R.string.system_settings, R.string.home_menu_phone_settings_description, R.drawable.ic_setting, isInitial = false, onTap = { launcher, row -> launcher.startActivitySafely(row, Intent(Settings.ACTION_SETTINGS), null) }),
    MAIN_PAGE("default_page", R.string.set_default_home_page, R.string.home_menu_main_page_description, R.drawable.ic_home_pin, isInitial = false, onTap = { launcher, _ -> launcher.makeMainPage() }),
    ;

    private fun isPossible(launcher: Launcher) = when (this) {
        RECENT_WALLPAPERS -> false
        MODES -> LayoutModes.getInstance(launcher).state.value.modes.size > 1
        PAGES -> PageManagerView.isAvailable(launcher)
        MAIN_PAGE -> !launcher.workspace.isCurrentPageDefault
        else -> true
    } && !(changesHome && UltimateSettings.get(launcher).lockHomeScreen.value)

    /** Returns null if it makes no sense now. */
    fun createRow(launcher: Launcher): OptionItem? {
        if (!isPossible(launcher)) return null
        val isHomeLocked = UltimateSettings.get(launcher).lockHomeScreen.value
        val (title, picture) = when {
            this == LOCK && isHomeLocked -> R.string.home_screen_unlock to R.drawable.ic_lock_open
            this == WALLPAPER && !Utilities.existsStyleWallpapers(launcher) -> R.string.wallpapers to R.drawable.ic_wallpaper
            else -> label to symbol
        }
        return OptionItem(launcher, title, picture, LauncherEvent.IGNORE) { row ->
            onTap(launcher, row)
            true
        }
    }
}

/** The menu that opens when the user holds an empty place on the home screen. */
object HomeMenu {
    val contents = MenuContents(HomeMenuEntry.entries)

    @JvmStatic
    fun getRows(launcher: Launcher): List<OptionItem> = UltimateSettings.get(launcher).homeMenu.value.filter { it.isOn }.mapNotNull { it.entry.createRow(launcher) }
}

private fun Launcher.toggleLock() {
    val lock = UltimateSettings.get(this).lockHomeScreen
    MSDLPlayerWrapper.INSTANCE.get(this).playToken(if (lock.value) MSDLToken.UNLOCK else MSDLToken.LOCK)
    lock.set(!lock.value)
}

/** Opened like this, it also works for those who can't swipe. */
private fun Launcher.openAllApps() {
    statsLogManager.keyboardStateManager().setLaunchedFromA11y(true)
    stateManager.goToState(LauncherState.ALL_APPS)
}

private fun Launcher.openLauncherSettings(row: View) {
    val intent = Intent(Intent.ACTION_APPLICATION_PREFERENCES).setPackage(packageName)
    startActivitySafely(row, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK), null)
}

private fun Launcher.chooseWallpaper(row: View) {
    if (!WallpaperManager.getInstance(this).isSetWallpaperAllowed) {
        Toast.makeText(this, stringCache?.disabledByAdminMessage ?: getString(R.string.msg_disabled_by_admin), Toast.LENGTH_SHORT).show()
        return
    }
    // The app for wallpapers of Android uses these to show the same part of the picture as the home screen
    val intent = Intent(Intent.ACTION_SET_WALLPAPER)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        .putExtra("com.android.launcher3.WALLPAPER_OFFSET", workspace.wallpaperOffsetForCenterPage)
        .putExtra("com.android.wallpaper.LAUNCH_SOURCE", "app_launched_launcher")
        .putExtra("com.android.launcher3.WALLPAPER_FLAVOR", if (Utilities.showStyleWallpapers(this)) "focus_wallpaper" else "wallpaper_only")
    startActivitySafely(row, intent, null)
}

private fun Launcher.makeMainPage() {
    workspace.setDefaultPage(workspace.nextPage)
    Toast.makeText(this, R.string.default_home_page_set, Toast.LENGTH_SHORT).show()
}
