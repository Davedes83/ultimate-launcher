package app.ultimatelauncher.settings.pages

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ultimatelauncher.settings.ui.AppIcon
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.rememberApps
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.suggestions.Suggestions
import com.android.launcher3.R
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

private const val COUNT = 5

/** After this, there won't be any: the launcher itself may not be running. */
private val LONG_ENOUGH = 4.seconds

/** The best apps at this moment, and why they are. */
@Composable
internal fun SuggestedNow() {
    val context = LocalContext.current
    val suggestions = remember { Suggestions.get(context) }
    val best by suggestions.now.collectAsStateWithLifecycle()
    val apps = rememberApps()?.associateBy { it.key }
    val shown = if (apps == null) null else best?.filter { it.app in apps }?.take(COUNT)
    // The access to the usage data could be new
    LifecycleResumeEffect(Unit) {
        suggestions.refresh()
        onPauseOrDispose { }
    }
    val isLate by produceState(false) {
        delay(LONG_ENOUGH)
        value = true
    }
    if (if (shown == null) isLate else shown.isEmpty()) return
    CardGroup(title = text(R.string.suggestions_now)) {
        // Keeps the room free, so the rest of the page doesn't move a moment later
        if (apps == null || shown == null) {
            repeat(COUNT) { SettingRow(title = "", summary = " ", start = { Spacer(Modifier.size(40.dp)) }, end = { Spacer(Modifier.size(48.dp)) }) }
        }
        shown?.forEach { suggestion ->
            val app = apps?.get(suggestion.app) ?: return@forEach
            SettingRow(
                title = app.label,
                summary = suggestion.reason.describe(context) { key -> apps.values.firstOrNull { it.id == key }?.label },
                start = { AppIcon(app) },
                end = {
                    IconButton({ suggestions.setNever(suggestion.app, true) }) {
                        Icon(Icons.Rounded.VisibilityOff, text(R.string.suggestions_never, app.label))
                    }
                },
            )
        }
    }
}
