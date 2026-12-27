package app.ultimatelauncher.settings.pages

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ultimatelauncher.appcare.AppJanitor
import app.ultimatelauncher.appcare.InstalledApp
import app.ultimatelauncher.apps.UsageAccess
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.GroupFooter
import app.ultimatelauncher.settings.ui.ListPageFrame
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.cardItems
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.rememberUsageAccess
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Speed bumps and the app janitor. */
internal fun appCarePage(s: UltimateSettings) = page(R.string.app_care_label) {
    group(R.string.speed_bumps_label, R.string.speed_bumps_description) {
        link(Route.SlowApps, R.string.speed_bumps_apps, R.string.speed_bumps_apps_description) {
            val count = s.slowApps.asState().value.size
            if (count == 0) text(R.string.speed_bumps_none) else pluralStringResource(R.plurals.speed_bumps_count, count, count)
        }
        val seconds = listOf(3, 5, 10, 20)
        choice(s.slowAppsPause, R.string.speed_bumps_pause, seconds.map { Option(it) { pluralStringResource(R.plurals.speed_bumps_seconds, it, it) } }, R.string.speed_bumps_pause_description)
    }
    group(R.string.app_janitor_label) {
        link(Route.UnusedApps, R.string.app_janitor_open, R.string.app_janitor_summary)
    }
}

/** Lists the apps that aren't used or take much space. */
@Composable
fun AppJanitorPage() {
    val context = LocalContext.current
    val hasAccess = rememberUsageAccess()
    var visits by remember { mutableIntStateOf(0) }
    var apps by remember { mutableStateOf<List<InstalledApp>?>(null) }
    var isBySize by rememberSaveable { mutableStateOf(false) }

    // An app could be uninstalled in between
    LifecycleResumeEffect(Unit) {
        visits++
        onPauseOrDispose { }
    }
    LaunchedEffect(hasAccess, visits) {
        if (hasAccess) apps = withContext(Dispatchers.IO) { AppJanitor.getApps(context) }
    }

    ListPageFrame(text(R.string.app_janitor_label)) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            val all = apps
            if (!hasAccess) {
                item {
                    CardGroup {
                        ActionRow(
                            title = text(R.string.app_janitor_access),
                            summary = text(R.string.app_janitor_access_description),
                            onClick = { context.startActivity(UsageAccess.requestIntent(context)) },
                        )
                    }
                }
            } else if (all == null) {
                item { Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) { CircularProgressIndicator() } }
            } else {
                item { JanitorHeader(all, isBySize) { isBySize = it } }
                cardItems(if (isBySize) all.sortedByDescending { it.sizeBytes } else all.sortedBy { it.unusedSince }, { it.packageName }) { InstalledAppRow(it) }
                item { Box(Modifier.size(24.dp)) }
            }
        }
    }
}

@Composable
private fun JanitorHeader(apps: List<InstalledApp>, isBySize: Boolean, onSort: (Boolean) -> Unit) = Column {
    val context = LocalContext.current
    val now = remember(apps) { System.currentTimeMillis() }
    val unused = apps.filter { it.isUnused(now) }
    GroupFooter(
        when {
            apps.isEmpty() -> text(R.string.app_janitor_none)

            unused.isEmpty() -> text(R.string.app_janitor_all_used, InstalledApp.UNUSED_DAYS)

            else -> {
                val size = Formatter.formatShortFileSize(context, unused.sumOf { it.sizeBytes })
                pluralStringResource(R.plurals.app_janitor_unused, unused.size, unused.size, InstalledApp.UNUSED_DAYS, size)
            }
        },
    )
    if (apps.isEmpty()) return@Column
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(16.dp)) {
        listOf(false to R.string.app_janitor_by_use, true to R.string.app_janitor_by_size).forEachIndexed { index, (value, label) ->
            SegmentedButton(isBySize == value, { onSort(value) }, SegmentedButtonDefaults.itemShape(index, 2)) { Text(text(label)) }
        }
    }
}

@Composable
private fun InstalledAppRow(app: InstalledApp) {
    val context = LocalContext.current
    val packageUri = Uri.fromParts("package", app.packageName, null)
    val lastUsed = if (app.lastUsed > 0) {
        text(R.string.app_janitor_last_used, DateUtils.getRelativeTimeSpanString(app.lastUsed, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS))
    } else {
        text(R.string.app_janitor_never_used)
    }
    SettingRow(
        title = app.label,
        summary = "${Formatter.formatShortFileSize(context, app.sizeBytes)} \u2022 $lastUsed",
        start = { Image(remember(app) { app.icon.asImageBitmap() }, null, Modifier.size(40.dp)) },
        end = {
            IconButton({ context.startActivity(Intent(Intent.ACTION_DELETE, packageUri)) }) {
                Icon(painterResource(R.drawable.ic_uninstall_no_shadow), text(R.string.command_uninstall, app.label))
            }
        },
        onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)) },
    )
}
