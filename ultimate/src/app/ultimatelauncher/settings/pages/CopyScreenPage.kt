package app.ultimatelauncher.settings.pages

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ultimatelauncher.Edition
import app.ultimatelauncher.copying.InstalledLauncher
import app.ultimatelauncher.copying.ScreenCopy
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.WarningRow
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The other launchers on this phone. */
@Composable
internal fun InstalledLaunchers() {
    if (Edition.isPlay) return
    val context = LocalContext.current
    val navigation = LocalNavigation.current
    val launchers by produceState(emptyList<InstalledLauncher>()) { value = withContext(Dispatchers.IO) { ScreenCopy.findLaunchers(context) } }
    if (launchers.isEmpty()) return
    CardGroup(title = text(R.string.copy_screen_from), footer = text(R.string.copy_screen_from_description)) {
        launchers.forEach { launcher ->
            ActionRow(launcher.name, { navigation.navigate(Route.CopyScreen(launcher.packageName)) }, start = { LauncherIcon(launcher) })
        }
    }
}

@Composable
private fun LauncherIcon(launcher: InstalledLauncher) {
    val picture = remember(launcher) { launcher.icon.toBitmap(ICON_SIZE, ICON_SIZE).asImageBitmap() }
    Image(picture, null, Modifier.size(40.dp))
}

private const val ICON_SIZE = 144

/** Tells what happens when the launcher copies a home screen, and starts it. */
@Composable
fun CopyScreenPage(route: Route.CopyScreen) {
    val context = LocalContext.current
    val launcher = remember(route) { ScreenCopy.findLaunchers(context).firstOrNull { it.packageName == route.launcher } }
    val name = launcher?.name ?: route.launcher
    val problem by ScreenCopy.problem.collectAsStateWithLifecycle()

    fun start() {
        ScreenCopy.request(route.launcher)
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    PageFrame(
        title = text(R.string.copy_screen_title, name),
        bottomBar = {
            Button(::start, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), enabled = launcher != null) { Text(text(R.string.copy_screen_start)) }
        },
    ) {
        problem?.takeIf { it.launcher == route.launcher }?.let {
            CardGroup {
                WarningRow(text(if (it.wasStopped) R.string.copy_screen_stopped else R.string.copy_screen_nothing, name))
            }
        }
        CardGroup(title = text(R.string.copy_screen_steps), footer = text(R.string.copy_screen_private)) {
            SettingRow(text(R.string.copy_screen_step_access), summary = text(R.string.copy_screen_step_access_description, text(R.string.copy_screen_label)))
            SettingRow(text(R.string.copy_screen_step_wait), summary = text(R.string.copy_screen_step_wait_description, name))
            SettingRow(text(R.string.copy_screen_step_check), summary = text(R.string.copy_screen_step_check_description))
        }
        CardGroup(title = text(R.string.usage_access_blocked)) {
            ActionRow(text(R.string.usage_access_step_app_info), { openAppInfo(context) }, summary = text(R.string.usage_access_step_app_info_description))
            ActionRow(text(R.string.usage_access_step_retry), ::start, summary = text(R.string.usage_access_step_retry_description))
        }
        CopyReport()
    }
}

/** Lets the user share why something wasn't copied. */
@Composable
internal fun CopyReport() {
    val context = LocalContext.current
    if (!remember { ScreenCopy.getReport(context).exists() }) return
    CardGroup(title = text(R.string.copy_screen_missing)) {
        ActionRow(
            title = text(R.string.copy_screen_report),
            onClick = { context.startActivity(ScreenCopy.createShareIntent(context)) },
            summary = text(R.string.copy_screen_report_description),
        )
    }
}
