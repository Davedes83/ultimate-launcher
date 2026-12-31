package app.ultimatelauncher.settings.pages

import android.app.Activity
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.gestures.Action
import app.ultimatelauncher.gestures.ActionGroup
import app.ultimatelauncher.gestures.ActionPictures
import app.ultimatelauncher.gestures.OpenApp
import app.ultimatelauncher.gestures.OpenFolder
import app.ultimatelauncher.gestures.OpenShortcut
import app.ultimatelauncher.gestures.OpenWebsite
import app.ultimatelauncher.gestures.ShowWidget
import app.ultimatelauncher.gestures.SimpleAction
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.GroupTitle
import app.ultimatelauncher.settings.ui.ListPageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.Sheet
import app.ultimatelauncher.settings.ui.TextDialog
import app.ultimatelauncher.settings.ui.cardItems
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R
import kotlinx.coroutines.launch

/** One row in the list of actions. */
private sealed class Choice(@param:StringRes val label: Int, @param:DrawableRes val icon: Int, val group: ActionGroup?) {
    abstract fun fits(action: Action): Boolean

    /** More about it, if the name isn't enough. */
    @get:StringRes
    open val description: Int? get() = null

    class Simple(val action: SimpleAction) : Choice(action.label, action.icon, action.group) {
        override fun fits(action: Action) = action == this.action
    }

    // These need something else to choose

    data object App : Choice(R.string.action_open_app, R.drawable.ic_open_app, ActionGroup.APPS) {
        override fun fits(action: Action) = action is OpenApp
    }

    data object Shortcut : Choice(R.string.action_shortcut, R.drawable.ic_open_app, ActionGroup.APPS) {
        override val description get() = R.string.action_shortcut_description
        override fun fits(action: Action) = action is OpenShortcut
    }

    data object Folder : Choice(R.string.action_folder, R.drawable.ic_folder, ActionGroup.APPS) {
        override fun fits(action: Action) = action is OpenFolder
    }

    data object Widget : Choice(R.string.action_widget, R.drawable.ic_widget, ActionGroup.APPS) {
        override fun fits(action: Action) = action is ShowWidget
    }

    data object Website : Choice(R.string.action_website, R.drawable.ic_website, ActionGroup.APPS) {
        override fun fits(action: Action) = action is OpenWebsite
    }

    companion object {
        val ALL = listOf(App, Shortcut, Folder, Widget, Website) + SimpleAction.entries.map(::Simple)
    }
}

/** All actions in groups. The one that does nothing has no group and comes first. */
@Composable
private fun rememberChoices(): List<Pair<ActionGroup?, List<Choice>>> {
    val hasNoDrawer by ultimateSettings().deckLayout.asState()
    val context = LocalContext.current
    return remember(hasNoDrawer) {
        Choice.ALL
            .filter { it !is Choice.Simple || it.action.isUseful(context) }
            .filterNot { hasNoDrawer && it.fits(SimpleAction.APP_DRAWER) }
            .groupBy { it.group }
            .toList()
            .sortedBy { (group, _) -> group?.ordinal ?: -1 }
    }
}

/** Finishes a choice, for example by asking which app to open. */
@Composable
private fun rememberPicker(firstPackage: String?, onPick: (Action) -> Unit): (Choice) -> Unit {
    val activity = LocalContext.current as Activity
    val scope = rememberCoroutineScope()
    var asksForWebsite by remember { mutableStateOf(false) }
    if (asksForWebsite) {
        TextDialog(
            title = text(R.string.action_website),
            value = "",
            onDismiss = { asksForWebsite = false },
            onConfirm = { address -> OpenWebsite.parse(address)?.let(onPick) },
            placeholder = "example.com",
            isValid = { OpenWebsite.parse(it) != null },
        )
    }
    return { choice ->
        when (choice) {
            is Choice.Simple -> onPick(choice.action)
            Choice.App -> scope.launch { pickApp(activity)?.let { onPick(it) } }
            Choice.Shortcut -> scope.launch { pickShortcut(activity)?.let { onPick(it) } }
            Choice.Folder -> scope.launch { pickFolder(activity)?.let { onPick(it) } }
            Choice.Widget -> scope.launch { pickWidget(activity, listOfNotNull(firstPackage))?.let { onPick(it) } }
            Choice.Website -> asksForWebsite = true
        }
    }
}

/** The list as a sheet over the settings. Without a [chosen] action it's for adding one. */
@Composable
fun ActionSheet(title: String, chosen: Action?, onChoose: (Action) -> Unit, isOpen: Boolean, onDismiss: () -> Unit) {
    // Also there while the sheet is closed, because it still waits for the app
    val pick = rememberPicker(null, onChoose)
    if (!isOpen) return
    val choices = rememberChoices()
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    Sheet(title, onDismiss) { close ->
        LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 16.dp)) {
            choices.filter { (group, _) -> group != null || chosen != null }.forEach { (group, rows) ->
                if (group != null) item { GroupTitle(text(group.label)) }
                items(rows) { choice ->
                    val isChosen = chosen != null && choice.fits(chosen)
                    val color = if (isChosen) colors.primary else colors.onSurfaceVariant
                    val summary = if (isChosen && choice !is Choice.Simple) chosen?.getName(context) else choice.description?.let { text(it) }
                    SettingRow(
                        title = { Text(text(choice.label), color = if (isChosen) color else Color.Unspecified) },
                        modifier = Modifier.semantics { selected = isChosen },
                        summary = summary?.let { { Text(it) } },
                        start = { Icon(painterResource(choice.icon), null, Modifier.size(24.dp), color) },
                        end = if (isChosen) ({ Icon(Icons.Rounded.Check, null, tint = color) }) else null,
                        color = Color.Transparent,
                        onClick = {
                            close()
                            pick(choice)
                        },
                    )
                }
            }
        }
    }
}

/** The list as a screen of its own. */
@Composable
fun ActionListPage(title: String, firstPackage: String?, hasNothing: Boolean, onChoose: (Action) -> Unit) {
    val pick = rememberPicker(firstPackage, onChoose)
    val choices = rememberChoices()
    ListPageFrame(title, hasBackButton = true) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            choices.filter { (group, _) -> group != null || hasNothing }.forEach { (group, rows) ->
                if (group != null) item { GroupTitle(text(group.label)) }
                cardItems(rows, { it.label }) { choice ->
                    SettingRow(
                        title = text(choice.label),
                        summary = choice.description?.let { text(it) },
                        start = { Icon(painterResource(choice.icon), null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary) },
                        onClick = { pick(choice) },
                    )
                }
            }
            item { Spacer(Modifier.size(24.dp)) }
        }
    }
}

/** The icon of the app that it opens, or a symbol. */
@Composable
fun ActionPicture(action: Action) {
    val context = LocalContext.current
    val picture by produceState<Bitmap?>(null, action) { value = ActionPictures.loadApp(context, action) }
    val loaded = picture
    if (loaded != null) {
        Image(loaded.asImageBitmap(), null, Modifier.size(32.dp))
    } else if (action != SimpleAction.NOTHING) {
        Icon(painterResource(action.icon), null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
    }
}
