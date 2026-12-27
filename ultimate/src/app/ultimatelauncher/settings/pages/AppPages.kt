package app.ultimatelauncher.settings.pages

import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.gestures.OpenApp
import app.ultimatelauncher.lock.AppLock
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.AppChoicePage
import app.ultimatelauncher.settings.ui.AppEntry
import app.ultimatelauncher.settings.ui.AppIcon
import app.ultimatelauncher.settings.ui.AppListPage
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.rememberApps
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R

/** The apps that aren't shown in the app drawer. */
@Composable
fun HiddenAppsPage() {
    val setting = ultimateSettings().hiddenApps
    val hidden by setting.asState()
    val title = if (hidden.isEmpty()) text(R.string.hidden_apps_label) else text(R.string.hidden_apps_label_with_count, hidden.size)
    AppChoicePage(title, hidden, setting::set)
}

/** The apps that ask for the fingerprint or PIN. */
@Composable
fun LockedAppsPage() {
    val context = LocalContext.current
    val s = ultimateSettings()
    val locked by s.lockedApps.asState()
    val hasScreenLock = AppLock.isPossible(context)
    AppChoicePage(text(R.string.app_lock_label), locked, s.lockedApps::set, top = {
        item(key = "settings") {
            Column(Modifier.padding(bottom = 16.dp)) {
                Text(
                    text = text(R.string.app_lock_description),
                    modifier = Modifier.padding(horizontal = 36.dp).padding(bottom = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CardGroup {
                    if (!hasScreenLock) {
                        SettingRow(
                            title = text(R.string.app_lock_no_screen_lock),
                            summary = text(R.string.app_lock_no_screen_lock_description),
                            onClick = { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) },
                        )
                    }
                    SettingSwitch(s.lockHiddenApps, R.string.app_lock_hidden, R.string.app_lock_hidden_description)
                    SettingSwitch(s.lockAppsEveryTime, R.string.app_lock_every_time, R.string.app_lock_every_time_description)
                }
            }
        }
    })
}

@Composable
private fun SettingSwitch(setting: Setting<Boolean>, title: Int, summary: Int) {
    val isOn = setting.asState().value
    SwitchRow(text(title), isOn, setting::set, summary = text(summary))
}

/** The apps that open after a pause. */
@Composable
fun SlowAppsPage() {
    val setting = ultimateSettings().slowApps
    val slow by setting.asState()
    AppChoicePage(text(R.string.speed_bumps_apps), slow, setting::set, getId = AppEntry::packageName)
}

/** The apps that the launcher doesn't suggest. */
@Composable
fun NeverSuggestedPage() {
    val setting = ultimateSettings().neverSuggested
    val apps = setting.asState().value
    val title = if (apps.isEmpty()) text(R.string.dismissed_prediction_apps_label) else text(R.string.dismissed_prediction_apps_label_with_count, apps.size)
    AppChoicePage(title, apps, setting::set, getId = { it.id })
}

/** Lets the user choose one app. */
@Composable
fun PickAppPage(title: String, onPick: (AppEntry) -> Unit) = AppListPage(title, rememberApps()) { app ->
    SettingRow(app.label, start = { AppIcon(app) }, onClick = { onPick(app) })
}

/** Opens the [screen] where the user chooses an app. Null if they went back. */
suspend fun pickApp(activity: Activity, screen: Route = Route.PickApp) = pickAction(activity, SettingsActivity.createIntent(activity, screen)) as? OpenApp

/** Gives the chosen app to [pickApp]. */
@Composable
fun PickAppScreen(@StringRes title: Int) {
    val activity = LocalActivity.current
    PickAppPage(text(title)) { app -> activity?.finishWith(OpenApp(app.key, app.label)) }
}
