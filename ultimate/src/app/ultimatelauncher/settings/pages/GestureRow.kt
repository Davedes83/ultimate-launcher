package app.ultimatelauncher.settings.pages

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.ultimatelauncher.gestures.Action
import app.ultimatelauncher.gestures.Direction
import app.ultimatelauncher.gestures.PickActionActivity
import app.ultimatelauncher.gestures.SimpleAction
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.ValueRow
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R
import kotlinx.coroutines.launch

/** Lets the user choose what a gesture does. */
@Composable
fun GestureRow(title: String, setting: Action, summary: String? = null, onChoose: (Action) -> Unit) {
    val hasNoDrawer by ultimateSettings().deckLayout.asState()
    val action = if (hasNoDrawer && setting == SimpleAction.APP_DRAWER) SimpleAction.SEARCH_APPS else setting
    var isOpen by remember { mutableStateOf(false) }
    ActionRow(title, action, summary) { isOpen = true }
    ActionSheet(title, action, onChoose, isOpen) { isOpen = false }
}

@Composable
private fun ActionRow(title: String, action: Action, summary: String? = null, value: String = action.getLabel(LocalContext.current), onClick: () -> Unit) = ValueRow(
    title = title,
    value = value,
    summary = summary,
    start = { ActionPicture(action) },
    onClick = onClick,
)

/**
 * What swipes on one icon do, shown on the home screen.
 *
 * @param item the name of the icon in the settings, see [app.ultimatelauncher.gestures.IconSwipe].
 * @param packageName the app whose widgets come first.
 * @param opensFolder if a swipe up opens the folder unless it has another action.
 */
@Composable
fun IconSwipeRows(item: String, packageName: String? = null, opensFolder: Boolean = false) = CardGroup(title = stringResource(R.string.icon_swipes)) {
    val activity = LocalContext.current as Activity
    val scope = rememberCoroutineScope()
    val settings = ultimateSettings()
    Direction.entries.forEach { direction ->
        val setting = settings.getIconAction(item, direction)
        val action by setting.asState()
        val isDefault = opensFolder && direction == Direction.SWIPE_UP && action == SimpleAction.NOTHING
        val title = stringResource(direction.label)
        ActionRow(title, action, value = if (isDefault) stringResource(R.string.folder_swipe_opens) else action.getLabel(activity)) {
            scope.launch { PickActionActivity.pick(activity, title, packageName)?.let(setting::set) }
        }
    }
}
