package app.ultimatelauncher.search.sources

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.ultimatelauncher.home.RecentsProvider
import app.ultimatelauncher.search.Place
import app.ultimatelauncher.search.ResultAction
import app.ultimatelauncher.search.ResultIcon
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.SearchRequest
import app.ultimatelauncher.search.SearchSource
import app.ultimatelauncher.search.Section
import app.ultimatelauncher.search.TextMatcher
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.pages.Pages
import app.ultimatelauncher.settings.pages.SettingsSearch
import com.android.launcher3.R

/** Finds the settings of the phone, and those of the launcher. */
class SettingsSource(private val context: Context) : SearchSource {

    private class PhoneSetting(val title: String, val words: List<TextMatcher.Name>, @DrawableRes val icon: Int, val intent: Intent) {
        val name = TextMatcher.Name(title)
    }

    private val phoneSettings by lazy {
        listOf(
            create(R.string.phone_setting_wifi, R.string.phone_setting_wifi_words, R.drawable.ic_wifi, Settings.ACTION_WIFI_SETTINGS),
            create(R.string.phone_setting_bluetooth, R.string.phone_setting_bluetooth_words, R.drawable.ic_bluetooth, Settings.ACTION_BLUETOOTH_SETTINGS),
            create(R.string.phone_setting_mobile_network, R.string.phone_setting_mobile_network_words, R.drawable.ic_signal, Settings.ACTION_NETWORK_OPERATOR_SETTINGS),
            create(R.string.phone_setting_data_usage, R.string.phone_setting_data_usage_words, R.drawable.ic_signal, Settings.ACTION_DATA_USAGE_SETTINGS),
            create(R.string.phone_setting_hotspot, R.string.phone_setting_hotspot_words, R.drawable.ic_wifi, "android.settings.TETHER_SETTINGS"),
            create(R.string.phone_setting_airplane_mode, R.string.phone_setting_airplane_mode_words, R.drawable.ic_airplane, Settings.ACTION_AIRPLANE_MODE_SETTINGS),
            create(R.string.phone_setting_nfc, R.string.phone_setting_nfc_words, R.drawable.ic_setting, Settings.ACTION_NFC_SETTINGS),
            create(R.string.phone_setting_vpn, R.string.phone_setting_vpn_words, R.drawable.ic_vpn, Settings.ACTION_VPN_SETTINGS),
            create(R.string.phone_setting_cast, R.string.phone_setting_cast_words, R.drawable.ic_setting, Settings.ACTION_CAST_SETTINGS),
            create(R.string.phone_setting_display, R.string.phone_setting_display_words, R.drawable.ic_brightness, Settings.ACTION_DISPLAY_SETTINGS),
            create(R.string.phone_setting_dark_theme, R.string.phone_setting_dark_theme_words, R.drawable.ic_brightness, "android.settings.DARK_THEME_SETTINGS"),
            create(R.string.phone_setting_night_light, R.string.phone_setting_night_light_words, R.drawable.ic_brightness, Settings.ACTION_NIGHT_DISPLAY_SETTINGS),
            create(R.string.phone_setting_sound, R.string.phone_setting_sound_words, R.drawable.ic_volume, Settings.ACTION_SOUND_SETTINGS),
            create(R.string.phone_setting_do_not_disturb, R.string.phone_setting_do_not_disturb_words, R.drawable.ic_sleep, "android.settings.ZEN_MODE_SETTINGS"),
            create(R.string.phone_setting_notifications, R.string.phone_setting_notifications_words, R.drawable.ic_notifications, "android.settings.NOTIFICATION_SETTINGS"),
            create(R.string.phone_setting_battery, R.string.phone_setting_battery_words, R.drawable.ic_battery, Intent.ACTION_POWER_USAGE_SUMMARY),
            create(R.string.phone_setting_battery_saver, R.string.phone_setting_battery_saver_words, R.drawable.ic_battery, Settings.ACTION_BATTERY_SAVER_SETTINGS),
            create(R.string.phone_setting_storage, R.string.phone_setting_storage_words, R.drawable.ic_storage, Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
            create(R.string.phone_setting_apps, R.string.phone_setting_apps_words, R.drawable.ic_apps, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS),
            create(R.string.phone_setting_default_apps, R.string.phone_setting_default_apps_words, R.drawable.ic_apps, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            create(R.string.phone_setting_home_app, R.string.phone_setting_home_app_words, R.drawable.ic_home_screen, Settings.ACTION_HOME_SETTINGS),
            create(R.string.phone_setting_location, R.string.phone_setting_location_words, R.drawable.ic_location, Settings.ACTION_LOCATION_SOURCE_SETTINGS),
            create(R.string.phone_setting_security, R.string.phone_setting_security_words, R.drawable.ic_lock, Settings.ACTION_SECURITY_SETTINGS),
            create(R.string.phone_setting_privacy, R.string.phone_setting_privacy_words, R.drawable.ic_visibility_off, Settings.ACTION_PRIVACY_SETTINGS),
            create(R.string.phone_setting_accounts, R.string.phone_setting_accounts_words, R.drawable.ic_person, Settings.ACTION_SYNC_SETTINGS),
            create(R.string.phone_setting_accessibility, R.string.phone_setting_accessibility_words, R.drawable.ic_accessibility, Settings.ACTION_ACCESSIBILITY_SETTINGS),
            create(R.string.phone_setting_language, R.string.phone_setting_language_words, R.drawable.ic_translate, Settings.ACTION_LOCALE_SETTINGS),
            create(R.string.phone_setting_keyboard, R.string.phone_setting_keyboard_words, R.drawable.ic_keyboard, Settings.ACTION_INPUT_METHOD_SETTINGS),
            create(R.string.phone_setting_date, R.string.phone_setting_date_words, R.drawable.ic_schedule, Settings.ACTION_DATE_SETTINGS),
            create(R.string.phone_setting_print, R.string.phone_setting_print_words, R.drawable.ic_setting, Settings.ACTION_PRINT_SETTINGS),
            create(R.string.phone_setting_update, R.string.phone_setting_update_words, R.drawable.ic_download, "android.settings.SYSTEM_UPDATE_SETTINGS"),
            create(R.string.phone_setting_about, R.string.phone_setting_about_words, R.drawable.ic_info_no_shadow, Settings.ACTION_DEVICE_INFO_SETTINGS),
            create(R.string.phone_setting_developer, R.string.phone_setting_developer_words, R.drawable.ic_code, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            // Not every phone has all of them
        ).filter { it.intent.resolveActivity(context.packageManager) != null }
    }

    private val launcherSettings by lazy { SettingsSearch(context, Pages(context)) }

    override fun isOn(settings: UltimateSettings) = settings.searchResultSettingsEntry.value

    override suspend fun find(request: SearchRequest): List<Section> {
        if (request.query.length < 2) return emptyList()
        val matcher = TextMatcher(request.query)
        val rows = findPhoneSettings(request, matcher) + findLauncherSettings(request, matcher)
        return listOf(
            Section(Place.SETTINGS, rows.sortedBy { it.first }.map { it.second }, R.string.search_settings_title, request.settings.maxSettingsEntryResultCount.value),
        )
    }

    private fun findPhoneSettings(request: SearchRequest, matcher: TextMatcher) = phoneSettings.mapNotNull { setting ->
        val rating = matcher.rate(setting.name)
            ?: setting.words.takeIf { request.query.length >= MIN_WORD_LENGTH }.orEmpty().mapNotNull(matcher::rate).filter { it <= TextMatcher.WORDS }.minOrNull()?.plus(OTHER_WORDS)
            ?: return@mapNotNull null
        rating to RowResult(
            key = "phone:${setting.intent.action}",
            title = setting.title,
            subtitle = request.getString(R.string.search_phone_setting),
            icon = ResultIcon.Symbol(setting.icon),
            action = ResultAction.Open(setting.intent),
        )
    }

    /** There are hundreds of them, so only those with the words in their name. */
    private fun findLauncherSettings(request: SearchRequest, matcher: TextMatcher): List<Pair<Int, RowResult>> {
        if (request.query.length < MIN_LAUNCHER_LENGTH) return emptyList()
        return launcherSettings.find(request.query).mapNotNull { setting ->
            val rating = matcher.rate(setting.title)?.takeIf { it < TextMatcher.MIDDLE } ?: return@mapNotNull null
            if (isHidden(request, setting)) return@mapNotNull null
            rating to RowResult(
                key = "setting:${setting.route}:${setting.setting}",
                title = setting.title,
                subtitle = request.getString(R.string.search_launcher_setting, setting.place ?: setting.title),
                icon = ResultIcon.Symbol(R.drawable.ic_home_screen),
                action = ResultAction.Open(SettingsActivity.createIntent(context, setting.route, setting.setting)),
            )
        }.take(MAX_LAUNCHER_RESULTS)
    }

    /** Screens that the settings don't show at the moment either. */
    private fun isHidden(request: SearchRequest, setting: SettingsSearch.Result) = when (setting.route) {
        Route.Recents -> !RecentsProvider.isActive
        Route.Drawer -> request.settings.deckLayout.value
        else -> false
    }

    private fun create(@StringRes title: Int, @StringRes words: Int, @DrawableRes icon: Int, action: String) = PhoneSetting(
        context.getString(title),
        context.getString(words).split(',').map { TextMatcher.Name(it.trim()) },
        icon,
        Intent(action),
    )

    private companion object {
        const val MIN_LAUNCHER_LENGTH = 3

        /** Two letters start too many of the other words. */
        const val MIN_WORD_LENGTH = 3
        const val MAX_LAUNCHER_RESULTS = 20

        /** The title is a better match than one of the other words. */
        const val OTHER_WORDS = 3
    }
}
