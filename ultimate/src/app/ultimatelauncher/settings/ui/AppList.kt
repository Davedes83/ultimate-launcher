package app.ultimatelauncher.settings.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.android.launcher3.R
import com.google.android.msdl.data.model.MSDLToken

/** A long list whose items look like a [CardGroup]. */
fun <T> LazyListScope.cardItems(items: List<T>, key: (T) -> Any, content: @Composable LazyItemScope.(T) -> Unit) = items(items.size, { key(items[it]) }) { index ->
    val round = MaterialTheme.shapes.extraLarge
    val none = CornerSize(0.dp)
    val isFirst = index == 0
    val isLast = index == items.lastIndex
    val shape = round.copy(
        topStart = if (isFirst) round.topStart else none,
        topEnd = if (isFirst) round.topEnd else none,
        bottomStart = if (isLast) round.bottomStart else none,
        bottomEnd = if (isLast) round.bottomEnd else none,
    )
    Box(Modifier.padding(horizontal = 16.dp).padding(bottom = if (isLast) 0.dp else 1.dp).clip(shape)) { content(items[index]) }
}

/** A screen with all apps, which can be searched. [top] is above the apps while nothing is searched. */
@Composable
fun AppListPage(
    title: String,
    apps: List<AppEntry>?,
    actions: @Composable () -> Unit = {},
    top: (LazyListScope.() -> Unit)? = null,
    row: @Composable (AppEntry) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    ListPageFrame(title, actions = { actions() }) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item(key = "search") { SearchField(query, { query = it }, text(R.string.settings_search_apps)) }
            if (query.isBlank()) top?.invoke(this)
            if (apps == null) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) { CircularProgressIndicator() }
                }
            } else {
                val searched = words(query)
                val found = apps.filter { app -> searched.all { word -> app.words.any { it.startsWith(word) } } }
                cardItems(found, { it.id }) { row(it) }
            }
            item(key = "end") { Box(Modifier.size(24.dp)) }
        }
    }
}

@Composable
fun AppIcon(app: AppEntry) {
    val picture = remember(app) { app.icon.asImageBitmap() }
    Image(picture, if (app.isWork) text(R.string.work_apps) else null, Modifier.size(40.dp))
}

/** An app that is chosen or not. */
@Composable
fun AppCheckRow(app: AppEntry, isChosen: Boolean, onChange: (Boolean) -> Unit) {
    val vibrate = rememberVibration()
    SettingRow(
        title = app.label,
        modifier = Modifier.toggleable(isChosen, role = Role.Checkbox) {
            vibrate(MSDLToken.TAP_LOW_EMPHASIS)
            onChange(it)
        },
        start = { AppIcon(app) },
        end = { Checkbox(isChosen, onCheckedChange = null) },
    )
}

/**
 * A screen to choose some apps. The [chosen] ones are at the top when it opens, but don't jump while tapping.
 * [getId] is what is saved, for example the package.
 */
@Composable
fun AppChoicePage(
    title: String,
    chosen: Set<String>,
    onChange: (Set<String>) -> Unit,
    getId: (AppEntry) -> String = AppEntry::id,
    top: (LazyListScope.() -> Unit)? = null,
) {
    val all = rememberApps()
    val chosenBefore = remember { chosen }
    val apps = remember(all) { all?.distinctBy(getId)?.sortedBy { getId(it) !in chosenBefore } }
    AppListPage(
        title = title,
        apps = apps,
        actions = {
            // Those that aren't installed any more are dropped here
            if (apps != null) ChoiceMenu({ onChange(apps.mapTo(mutableSetOf(), getId)) }, { onChange(emptySet()) }, { onChange(apps.map(getId).toSet() - chosen) })
        },
        top = top,
    ) { app ->
        val id = getId(app)
        AppCheckRow(app, id in chosen) { onChange(if (it) chosen + id else chosen - id) }
    }
}

@Composable
private fun ChoiceMenu(onAll: () -> Unit, onNone: () -> Unit, onOthers: () -> Unit) = MoreMenu(
    R.string.choose_all to onAll,
    R.string.choose_none to onNone,
    R.string.choose_others to onOthers,
)

/** The button with three dots at the top of a screen. */
@Composable
fun MoreMenu(vararg actions: Pair<Int, () -> Unit>) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconButton({ isOpen = true }) { Icon(Icons.Rounded.MoreVert, text(R.string.settings_more)) }
        DropdownMenu(isOpen, { isOpen = false }, shape = MaterialTheme.shapes.large) {
            actions.forEach { (title, onClick) ->
                DropdownMenuItem(
                    text = { Text(text(title), style = MaterialTheme.typography.bodyLarge) },
                    onClick = {
                        isOpen = false
                        onClick()
                    },
                )
            }
        }
    }
}
