package app.ultimatelauncher.settings.pages

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.Edition
import app.ultimatelauncher.crash.CrashReports
import app.ultimatelauncher.online.Updates
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.LinkRow
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.openWebsite
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import kotlinx.coroutines.launch

@Composable
fun AboutPage() = PageFrame(text(R.string.about_label)) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Image(painterResource(R.drawable.ic_launcher_home_comp), null, Modifier.padding(bottom = 8.dp).size(72.dp).clip(CircleShape))
        Text(text(R.string.derived_app_name), style = MaterialTheme.typography.titleLarge)
        Text(BuildConfig.VERSION_DISPLAY_NAME, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    CheckForUpdates()
    // Most of the older news is about things that aren't in the version for Google Play
    if (!Edition.isPlay) News()
    LastCrash()
    CardGroup {
        val context = LocalContext.current
        // Google Play wants a link in the app
        if (Edition.isPlay) ActionRow(text(R.string.privacy_policy), { context.openWebsite(PRIVACY_POLICY) })
        LinkRow(text(R.string.open_source_licenses), Route.Licenses)
    }
}

/** The launcher also does this itself once a day. */
@Composable
private fun CheckForUpdates() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOnline by UltimateSettings.get(context).useInternet.asState()
    val isPossible = remember { Updates.isPossible(context) }
    var available by remember { mutableStateOf(Updates.getAvailable(context)) }
    var answer by remember { mutableStateOf<Int?>(null) }
    if (!isOnline || !isPossible) return
    CardGroup {
        val version = available
        if (version != null) {
            ActionRow(text(R.string.updates_ready, version), { context.openWebsite(Updates.PAGE) }, summary = text(R.string.updates_ready_description))
        } else {
            ActionRow(
                title = text(R.string.updates_check),
                summary = answer?.let { text(it) },
                onClick = {
                    answer = R.string.updates_checking
                    scope.launch {
                        val isDone = Updates.check(context)
                        available = Updates.getAvailable(context)
                        answer = if (isDone) R.string.updates_none else R.string.online_no_connection
                    }
                },
            )
        }
    }
}

/** What the last versions brought, and the ones before after a tap. */
@Composable
private fun News() = CardGroup(title = text(R.string.whats_new_label)) {
    var showsAll by rememberSaveable { mutableStateOf(false) }
    val news = stringArrayResource(R.array.whats_new)
    // The first line of each one is its title
    news.take(if (showsAll) news.size else RECENT_NEWS).forEach { SettingRow(it.substringBefore('\n'), summary = it.substringAfter('\n')) }
    if (!showsAll) ActionRow(text(R.string.whats_new_earlier), { showsAll = true })
}

private const val RECENT_NEWS = 12
private const val PRIVACY_POLICY = "https://github.com/Davedes83/ultimate-launcher/blob/main/docs/PRIVACY-PLAY.md"

/** Only there after a crash, so that the user can pass the report on. */
@Composable
private fun LastCrash() {
    val context = LocalContext.current
    var lastCrash by remember { mutableStateOf(CrashReports.getLastCrash(context)) }
    val time = lastCrash ?: return
    CardGroup(title = text(R.string.crash_heading), footer = text(R.string.crash_description)) {
        ActionRow(
            title = text(R.string.crash_report_share),
            summary = DateUtils.formatDateTime(context, time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME),
            onClick = { context.startActivity(CrashReports.createShareIntent(context)) },
        )
        ActionRow(
            title = text(R.string.crash_report_delete),
            onClick = {
                CrashReports.delete(context)
                lastCrash = null
            },
        )
    }
}
