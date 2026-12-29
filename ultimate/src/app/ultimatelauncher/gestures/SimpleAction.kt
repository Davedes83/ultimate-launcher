package app.ultimatelauncher.gestures

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.ultimatelauncher.Edition
import app.ultimatelauncher.apps.WorkApps
import app.ultimatelauncher.dock.search.open
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.infopage.InfoPageActivity
import app.ultimatelauncher.modes.ModesSheet
import app.ultimatelauncher.pages.PageManagerView
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R

/** The parts of the list that the user chooses from. */
enum class ActionGroup(@param:StringRes val label: Int) {
    LAUNCHER(R.string.derived_app_name),
    APPS(R.string.action_group_apps),
    PHONE(R.string.action_group_phone),
    SOUND(R.string.action_group_sound),
}

/** Actions that need no other choice. They are saved with their [id], and listed in this order. */
enum class SimpleAction(
    val id: String,
    @param:StringRes val label: Int,
    @param:DrawableRes override val icon: Int,
    val group: ActionGroup?,
    private val block: suspend (HomeActivity) -> Unit,
) : Action {
    NOTHING("noOp", R.string.action_nothing, R.drawable.ic_block_no_shadow, null, {}),

    SEARCH_APPS("openAppSearch", R.string.action_app_search, R.drawable.ic_search, ActionGroup.LAUNCHER, { it.openSearch() }),
    APP_DRAWER("openAppDrawer", R.string.action_app_drawer, R.drawable.ic_apps, ActionGroup.LAUNCHER, { it.openAppDrawer() }),
    DOCK_SEARCH("openSearch", R.string.action_dock_search, R.drawable.ic_search, ActionGroup.LAUNCHER, { UltimateSettings.get(it).firstSearchTarget.value.open(it, null) }),
    LEFT_PAGE("openLeftPage", R.string.action_left_page, R.drawable.ic_new_releases, ActionGroup.LAUNCHER, { it.openLeftPage() }),
    INFO_PAGE("openInfoPage", R.string.action_info_page, R.drawable.ic_info_no_shadow, ActionGroup.LAUNCHER, { it.startActivity(Intent(it, InfoPageActivity::class.java)) }),
    WALLPAPER("showWallpaper", R.string.action_wallpaper, R.drawable.ic_wallpaper, ActionGroup.LAUNCHER, { it.wallpaperView.show() }),
    REACH_MODE("reachMode", R.string.action_reach_mode, R.drawable.ic_gestures, ActionGroup.LAUNCHER, { it.reachMode.toggle() }),
    SIDE_DOCK("openSideDock", R.string.action_side_dock, R.drawable.ic_dock, ActionGroup.LAUNCHER, { it.sideDock.open() }),
    SWITCH_MODE("switchMode", R.string.action_switch_mode, R.drawable.ic_modes, ActionGroup.LAUNCHER, { ModesSheet.show(it) }),
    PAGE_MANAGER("openPageManager", R.string.pages_open, R.drawable.ic_pages, ActionGroup.LAUNCHER, { PageManagerView.show(it) }),
    HOME_MENU("openHomeOptions", R.string.action_home_menu, R.drawable.ic_home_screen, ActionGroup.LAUNCHER, { it.showDefaultOptions(-1f, -1f) }),
    SETTINGS("openLauncherSettings", R.string.action_launcher_settings, R.drawable.ic_setting, ActionGroup.LAUNCHER, { it.openSettings() }),

    PREVIOUS_APP("previousApp", R.string.action_previous_app, R.drawable.ic_recent, ActionGroup.APPS, { it.openPreviousApp() }),
    RECENT_APPS("recents", R.string.action_recents, R.drawable.ic_quickstep, ActionGroup.APPS, { AccessibilityActions.run(it, AccessibilityService.GLOBAL_ACTION_RECENTS, R.string.recents_screen_a11y_hint) }),
    WORK_APPS("toggleWorkApps", R.string.action_work_apps, R.drawable.ic_corp, ActionGroup.APPS, { WorkApps.getInstance(it).toggle() }),
    ASSISTANT("openAssistant", R.string.action_assistant, R.drawable.ic_mic_flat, ActionGroup.APPS, { it.openAssistant() }),

    SLEEP("sleep", R.string.action_sleep, R.drawable.ic_sleep, ActionGroup.PHONE, { Sleep.start(it) }),
    NOTIFICATIONS("openNotificationdata", R.string.action_notifications, R.drawable.ic_sysbar_notifications, ActionGroup.PHONE, { StatusBarPanel.NOTIFICATIONS.open(it) }),
    QUICK_SETTINGS("openQuickSettings", R.string.action_quick_settings, R.drawable.ic_setting, ActionGroup.PHONE, { StatusBarPanel.QUICK_SETTINGS.open(it) }),
    SCREENSHOT("takeScreenshot", R.string.action_screenshot, R.drawable.ic_screenshot, ActionGroup.PHONE, { it.takeScreenshot() }),
    INTERNET("internet", R.string.action_internet, R.drawable.ic_wifi, ActionGroup.PHONE, { it.openInternetPanel() }),
    BRIGHTNESS("brightness", R.string.action_brightness, R.drawable.ic_brightness, ActionGroup.PHONE, { BrightnessSheet.show(it) }),
    FLASHLIGHT("flashlight", R.string.action_flashlight, R.drawable.ic_flashlight, ActionGroup.PHONE, { Flashlight.toggle(it) }),
    POWER_MENU("powerMenu", R.string.action_power_menu, R.drawable.ic_power_menu, ActionGroup.PHONE, { AccessibilityActions.run(it, AccessibilityService.GLOBAL_ACTION_POWER_DIALOG, R.string.action_power_menu_hint) }),

    VOLUME("volumePanel", R.string.action_volume, R.drawable.ic_volume, ActionGroup.SOUND, { SoundActions.showVolume(it) }),
    VIBRATE("vibrate", R.string.action_vibrate, R.drawable.ic_vibration, ActionGroup.SOUND, { SoundActions.toggleVibrate(it) }),
    PLAY_PAUSE("playPause", R.string.action_play_pause, R.drawable.ic_play_pause, ActionGroup.SOUND, { SoundActions.playOrPause(it) }),
    NEXT_TRACK("nextTrack", R.string.action_next_track, R.drawable.ic_next_track, ActionGroup.SOUND, { SoundActions.playNext(it) }),
    PREVIOUS_TRACK("previousTrack", R.string.action_previous_track, R.drawable.ic_previous_track, ActionGroup.SOUND, { SoundActions.playPrevious(it) }),
    ;

    /** Whether it can't be done while another app is in front. */
    val needsHomeScreen get() = group == ActionGroup.LAUNCHER && this != SETTINGS || this == BRIGHTNESS

    fun isUseful(context: Context) = when (this) {
        // Most phones have none
        WORK_APPS -> WorkApps.getInstance(context).exist
        RECENT_APPS, SCREENSHOT, POWER_MENU -> !Edition.isPlay
        else -> true
    }

    override fun getLabel(context: Context) = context.getString(label)
    override suspend fun run(launcher: HomeActivity, source: View?) = block(launcher)
}
