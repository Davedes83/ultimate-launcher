package app.ultimatelauncher.settings.pages

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.apps.UsageAccess
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.GroupBuilder
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.rememberUsageAccess
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

/** Leads to the setting for usage access until the launcher has it. The [summary] tells what it's for. */
internal fun GroupBuilder.usageAccess(@StringRes summary: Int, isVisible: Condition) = action(
    title = R.string.usage_access_label,
    summary = summary,
    isVisible = { isVisible() && !rememberUsageAccess() },
    onClick = { it.startActivity(UsageAccess.requestIntent(it)) },
)

/**
 * Leads through turning on usage access. Android blocks that switch for apps that were installed from
 * a file, until the user allows it on the app's info page.
 */
@Composable
fun UsageAccessPage() {
    val context = LocalContext.current
    val isGranted = rememberUsageAccess()
    PageFrame(text(R.string.usage_access_label)) {
        Text(
            text = text(if (isGranted) R.string.usage_access_on else R.string.usage_access_reason),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
        )
        if (!isGranted) Steps(context)
    }
}

@Composable
private fun Steps(context: Context) {
    val openSetting = { context.startActivity(UsageAccess.settingsIntent(context)) }
    CardGroup {
        ActionRow(text(R.string.usage_access_step_switch), openSetting, summary = text(R.string.usage_access_step_switch_description))
    }
    CardGroup(title = text(R.string.usage_access_blocked)) {
        ActionRow(text(R.string.usage_access_step_app_info), { openAppInfo(context) }, summary = text(R.string.usage_access_step_app_info_description))
        ActionRow(text(R.string.usage_access_step_retry), openSetting, summary = text(R.string.usage_access_step_retry_description))
    }
}
