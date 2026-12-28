package app.ultimatelauncher.settings.pages

import android.app.Activity
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.apps.AppShortcuts
import app.ultimatelauncher.gestures.Action
import app.ultimatelauncher.gestures.OpenShortcut
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.SettingsFile
import app.ultimatelauncher.settings.ui.AppEntry
import app.ultimatelauncher.settings.ui.AppIcon
import app.ultimatelauncher.settings.ui.AppListPage
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.Sheet
import app.ultimatelauncher.settings.ui.rememberApps
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.util.ResultActivity
import com.android.launcher3.R
import com.android.launcher3.util.ComponentKey
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val RESULT = "action"

/** Gives the [action] to the screen that asked for it. */
internal fun Activity.finishWith(action: Action) {
    setResult(Activity.RESULT_OK, Intent().putExtra(RESULT, SettingsFile.JSON.encodeToString(action)))
    finish()
}

/** Opens a screen where the user chooses an action. Null if they went back. */
internal suspend fun pickAction(activity: Activity, screen: Intent): Action? {
    val result = ResultActivity.open(activity, screen)
    return result.data?.getStringExtra(RESULT)?.let { SettingsFile.JSON.decodeFromString<Action>(it) }
}

/** Lets the user choose something from the menu of an app. */
suspend fun pickShortcut(activity: Activity) = pickAction(activity, SettingsActivity.createIntent(activity, Route.PickShortcut)) as? OpenShortcut

@Composable
fun PickShortcutPage() {
    val context = LocalContext.current
    val activity = context as Activity
    val apps = rememberApps()
    val shown by produceState<List<AppEntry>?>(null, apps) {
        val found = apps?.let { withContext(Dispatchers.IO) { AppShortcuts.findApps(context) } }
        value = found?.let { keys -> apps.filter { it.key in keys } }
    }
    var chosen by remember { mutableStateOf<AppEntry?>(null) }
    AppListPage(text(R.string.action_shortcut), shown) { app ->
        SettingRow(app.label, start = { AppIcon(app) }, onClick = { chosen = app })
    }
    chosen?.let { app -> ShortcutSheet(app, { chosen = null }) { activity.finishWith(it) } }
}

@Composable
private fun ShortcutSheet(app: AppEntry, onDismiss: () -> Unit, onPick: (OpenShortcut) -> Unit) {
    val context = LocalContext.current
    val shortcuts by produceState(emptyList<ShortcutInfo>()) {
        value = withContext(Dispatchers.IO) { AppShortcuts.findAll(context, app.key) }
    }
    if (shortcuts.isEmpty()) return
    Sheet(app.label, onDismiss) { close ->
        LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(shortcuts) { shortcut ->
                SettingRow(
                    title = { Text(shortcut.name) },
                    start = { ShortcutPicture(shortcut) },
                    color = Color.Transparent,
                    onClick = {
                        close()
                        onPick(OpenShortcut(app.key, app.label, shortcut.id, shortcut.name))
                    },
                )
            }
        }
    }
}

val ShortcutInfo.name get() = (shortLabel?.takeIf { it.isNotBlank() } ?: longLabel ?: id).toString()

@Composable
private fun ShortcutPicture(shortcut: ShortcutInfo) {
    val context = LocalContext.current
    val picture by produceState<Drawable?>(null, shortcut) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.getSystemService(LauncherApps::class.java).getShortcutIconDrawable(shortcut, 0) }.getOrNull()
        }
    }
    Image(rememberDrawablePainter(picture), null, Modifier.size(32.dp))
}
