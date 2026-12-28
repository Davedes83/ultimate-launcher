package app.ultimatelauncher.online

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.os.BundleCompat
import app.ultimatelauncher.addon.AddOn
import app.ultimatelauncher.addon.AddOnContract
import app.ultimatelauncher.addon.AddOns
import app.ultimatelauncher.search.SearchProviderId
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.Toggle
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import com.android.launcher3.Utilities

/** What the launcher does on the internet, and the apps that add something to the search. */
internal fun onlinePage(s: UltimateSettings, context: Context) = page(R.string.online_label) {
    mainSwitch(s.useInternet, R.string.online_switch, R.string.online_description)
    group {
        link(Route.Weather(), R.string.weather_label, R.string.weather_description) { s.weatherPlace.asState().value?.name ?: text(R.string.weather_choose_place) }
        switch(s.showExchangeRates, R.string.online_exchange_rates, R.string.online_exchange_rates_description)
        switch(s.searchResultStartPageSuggestion, R.string.search_pref_result_web_title, R.string.online_suggestions_description)
        link(Route.SearchResult(SearchProviderId.WEB), R.string.online_search_engine, R.string.web_engine_description) { text(s.webSuggestionProvider.asState().value.label) }
    }
    group(isVisible = { Updates.isPossible(context) }) {
        switch(s.checkForUpdates, R.string.updates_label, R.string.updates_description)
    }
    always {
        val addOns = AddOns.getInstance(context)
        group(
            isVisible = {
                val changes by addOns.changes.collectAsState()
                remember(changes) { isInstalled(context, AddOns.OLD_ONLINE_PACKAGE) }
            },
        ) {
            action(R.string.online_old_add_on, R.string.online_old_add_on_description) {
                it.startActivity(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", AddOns.OLD_ONLINE_PACKAGE, null)))
            }
        }
        content { InstalledAddOns(s, addOns) }
    }
}

@Composable
private fun InstalledAddOns(s: UltimateSettings, addOns: AddOns) {
    val changes by addOns.changes.collectAsState()
    val installed = remember(changes) { addOns.getAll() }
    val enabled by s.enabledAddOns.asState()
    if (installed.isEmpty()) return
    CardGroup(title = text(R.string.add_ons_label), footer = text(R.string.add_ons_description)) {
        installed.forEach { addOn ->
            AddOnRow(addOn, addOns, addOn.packageName in enabled) {
                s.enabledAddOns.set(if (it) enabled + addOn.packageName else enabled - addOn.packageName)
            }
        }
    }
}

@Composable
private fun AddOnRow(addOn: AddOn, addOns: AddOns, isOn: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val info by produceState<Bundle?>(null, addOn) { value = addOns.describe(addOn) }
    val settings = info?.let { BundleCompat.getParcelable(it, AddOnContract.KEY_SETTINGS, PendingIntent::class.java) }
    SettingRow(
        title = addOn.label,
        start = { Image(remember(addOn) { addOn.icon.toBitmap(ICON_SIZE_PX, ICON_SIZE_PX).asImageBitmap() }, null, Modifier.size(40.dp)) },
        end = { Toggle(isOn, Modifier.toggleable(isOn, role = Role.Switch, onValueChange = onChange)) },
        onClick = settings?.let { { open(context, it) } },
    )
}

private fun isInstalled(context: Context, packageName: String) = try {
    context.packageManager.getPackageInfo(packageName, 0)
    true
} catch (_: PackageManager.NameNotFoundException) {
    false
}

private fun open(context: Context, settings: PendingIntent) {
    try {
        context.startIntentSender(settings.intentSender, null, 0, 0, 0, Utilities.allowBGLaunch(ActivityOptions.makeBasic()).toBundle())
    } catch (_: IntentSender.SendIntentException) {
        // It was updated just now
    }
}

private const val ICON_SIZE_PX = 128
