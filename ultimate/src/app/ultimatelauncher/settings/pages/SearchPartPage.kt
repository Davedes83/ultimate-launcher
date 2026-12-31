package app.ultimatelauncher.settings.pages

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.apps.AppShortcuts
import app.ultimatelauncher.dock.search.GoogleSearch
import app.ultimatelauncher.dock.search.SearchApp
import app.ultimatelauncher.dock.search.SearchBarLook
import app.ultimatelauncher.dock.search.SearchTarget
import app.ultimatelauncher.dock.search.SearchWidgetPart
import app.ultimatelauncher.dock.search.key
import app.ultimatelauncher.dock.search.packageName
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.AppEntry
import app.ultimatelauncher.settings.ui.AppIcon
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.GroupTitle
import app.ultimatelauncher.settings.ui.ListPageFrame
import app.ultimatelauncher.settings.ui.RadioRow
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.Sheet
import app.ultimatelauncher.settings.ui.cardItems
import app.ultimatelauncher.settings.ui.rememberApps
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import com.android.launcher3.widget.LauncherAppWidgetProviderInfo
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Apps that many people want to have next to a search, the first ones at the top. */
private val SUGGESTED = listOf(
    "com.openai.chatgpt",
    "com.google.android.apps.bard",
    "com.microsoft.copilot",
    "ai.perplexity.app.android",
    "ai.x.grok",
    "com.deepseek.chat",
    "com.microsoft.skydrive",
    "com.google.android.apps.docs",
    "com.dropbox.android",
    "com.google.android.apps.maps",
    "com.google.android.apps.photos",
    "com.sec.android.gallery3d",
    "com.google.android.gm",
    "com.microsoft.office.outlook",
    "com.samsung.android.app.notes",
    "com.google.android.keep",
    "notion.id",
    "com.spotify.music",
    "com.android.vending",
)

/** Lets the user choose what one part of the search bar in the dock opens. */
@Composable
fun SearchPartPage(isSecond: Boolean) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val s = ultimateSettings()
    val setting = if (isSecond) s.secondSearchTarget else s.firstSearchTarget
    val chosen by setting.asState()
    val isSplit by s.hasTwoSearchParts.asState()
    val apps = rememberApps()
    val searches by produceState(listOf(SearchApp.LAUNCHER)) {
        value = withContext(Dispatchers.IO) { SearchApp.entries.filter { it.hasApp(context) } }
    }
    val googleBars by produceState(emptyList<AppWidgetProviderInfo>()) {
        value = withContext(Dispatchers.IO) { GoogleSearch.findWidgets(context) }
    }
    var isPicking by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf<AppEntry?>(null) }

    fun choose(target: SearchTarget) {
        val old = chosen
        setting.set(target)
        if (old is SearchTarget.Widget && old.widgetId != null && old != target) SearchWidgetPart.getHost(context).deleteWidget(old.widgetId)
    }

    fun chooseWidget(info: AppWidgetProviderInfo, name: String = info.loadLabel(context.packageManager)) {
        if (activity == null) return
        scope.launch {
            // Android may ask the user first
            val widgetId = SearchWidgetPart.getHost(context).addWidget(activity, info) ?: return@launch
            choose(SearchTarget.Widget(ComponentKey(info.provider, info.profile).toString(), name, widgetId))
        }
    }

    asked?.let { app -> AppSheet(app, ::choose, { chooseWidget(it) }, onDismiss = { asked = null }) }
    if (isPicking) {
        BackHandler { isPicking = false }
        PickAppPage(text(R.string.search_part_other_app)) {
            isPicking = false
            asked = it
        }
        return
    }

    val title = when {
        !isSplit -> R.string.search_part_opens
        isSecond -> R.string.search_part_right
        else -> R.string.search_part_left
    }
    ListPageFrame(text(title)) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item(key = "preview") {
                Column {
                    GroupTitle(text(R.string.preview_label))
                    SearchBarPreview()
                }
            }
            val isGoogleBar = (chosen as? SearchTarget.Widget)?.key?.componentName in googleBars.map { it.provider }
            title(R.string.search_part_searches)
            if (googleBars.isNotEmpty()) {
                item(key = "google bar") {
                    CardGroup(Modifier.padding(bottom = 8.dp)) {
                        RadioRow(
                            title = text(R.string.search_part_google_bar),
                            isChosen = isGoogleBar,
                            onChoose = { if (!isGoogleBar) chooseWidget(googleBars.first(), context.getString(SearchApp.GOOGLE.label)) },
                            summary = text(R.string.search_part_google_bar_description),
                            end = { SearchLogo(SearchApp.GOOGLE) },
                        )
                    }
                }
            }
            cardItems(searches, { it.id }) { app ->
                RadioRow(
                    title = text(app.label),
                    isChosen = chosen == SearchTarget.Known(app),
                    onChoose = { choose(SearchTarget.Known(app)) },
                    summary = if (app == SearchApp.LAUNCHER) text(R.string.search_target_launcher_description) else null,
                    end = { SearchLogo(app) },
                )
            }
            val chosenPackage = chosen.takeIf { it !is SearchTarget.Known && !isGoogleBar }?.packageName
            val shown = apps.orEmpty()
                .filter { it.packageName in SUGGESTED || it.packageName == chosenPackage }
                .distinctBy { it.packageName }
                .sortedBy { SUGGESTED.indexOf(it.packageName) }
            title(R.string.search_part_apps)
            cardItems(shown, { it.id }) { app ->
                val isChosen = app.packageName == chosenPackage
                RadioRow(
                    title = app.label,
                    isChosen = isChosen,
                    onChoose = { asked = app },
                    summary = if (isChosen) describe(chosen) else null,
                    end = { AppIcon(app) },
                )
            }
            item(key = "others") {
                CardGroup(Modifier.padding(top = 8.dp)) {
                    SettingRow(text(R.string.search_part_other_app), onClick = { isPicking = true })
                    SettingRow(
                        title = text(R.string.search_part_widget),
                        summary = text(R.string.search_part_widget_description),
                        onClick = {
                            scope.launch {
                                val key = pickWidget(activity ?: return@launch)?.widget ?: return@launch
                                SearchWidgetPart.getHost(context).findProvider(key)?.let { chooseWidget(it) }
                            }
                        },
                    )
                }
            }
            title(R.string.search_part_websites)
            cardItems(SearchApp.entries.filter { it.website != null }, { "web ${it.id}" }) { app ->
                val target = SearchTarget.Known(app, onWebsite = true)
                RadioRow(text(app.label), chosen == target, { choose(target) }, summary = text(R.string.search_part_website_description), end = { SearchLogo(app) })
            }
        }
    }
}

private fun LazyListScope.title(@StringRes text: Int) = item(key = text) { GroupTitle(text(text)) }

@Composable
private fun describe(target: SearchTarget) = when (target) {
    is SearchTarget.Shortcut -> target.name
    is SearchTarget.Widget -> text(R.string.search_part_widget_name, target.name)
    else -> text(R.string.search_part_open_app)
}

@Composable
private fun SearchLogo(app: SearchApp) {
    val context = LocalContext.current
    val logo by produceState<Drawable?>(null, app) {
        value = app.logo?.let { SearchBarLook.loadIcon(context, it, isTinted = app == SearchApp.LAUNCHER) }
            ?: withContext(MODEL_EXECUTOR.asCoroutineDispatcher()) { SearchBarLook.loadAppIcon(context, SearchTarget.Known(app)) }
    }
    Image(rememberDrawablePainter(logo), null, Modifier.size(28.dp))
}

/** What an app can be used for in the search bar. */
private class AppUses(val shortcuts: List<ShortcutInfo>, val widgets: List<AppWidgetProviderInfo>)

/** Asks what of the app should open. Without a choice, the app is taken right away. */
@Composable
private fun AppSheet(app: AppEntry, onChoose: (SearchTarget) -> Unit, onChooseWidget: (AppWidgetProviderInfo) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val uses by produceState<AppUses?>(null, app) {
        value = withContext(Dispatchers.IO) { AppUses(AppShortcuts.findAll(context, app.key), findWidgets(context, app.key)) }
    }
    val found = uses ?: return
    val itself = SearchTarget.App(app.id, app.label)
    if (found.shortcuts.isEmpty() && found.widgets.isEmpty()) {
        val choose by rememberUpdatedState(onChoose)
        val dismiss by rememberUpdatedState(onDismiss)
        LaunchedEffect(app) {
            choose(itself)
            dismiss()
        }
        return
    }
    Sheet(app.label, onDismiss) { close ->
        @Composable
        fun Row(title: String, start: (@Composable () -> Unit)? = null, onClick: () -> Unit) = SettingRow(
            title = { Text(title) },
            start = start,
            color = Color.Transparent,
            onClick = {
                close()
                onClick()
            },
        )
        LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item { Row(text(R.string.search_part_open_app), { AppIcon(app) }) { onChoose(itself) } }
            items(found.shortcuts) { shortcut ->
                val name = shortcut.name
                Row(name, { AppIcon(app) }) { onChoose(SearchTarget.Shortcut(app.id, shortcut.id, name)) }
            }
            items(found.widgets) { info ->
                val name = remember(info) { info.loadLabel(context.packageManager).orEmpty() }
                Row(text(R.string.search_part_widget_name, name), { WidgetPreview(info) }) { onChooseWidget(info) }
            }
        }
    }
}

/** The bar is only one row high, so tall widgets don't fit. */
private fun findWidgets(context: Context, app: ComponentKey) = AppWidgetManager.getInstance(context)
    .getInstalledProvidersForPackage(app.componentName.packageName, app.user)
    .filter { LauncherAppWidgetProviderInfo.fromProviderInfo(context, it).minSpanY <= 1 }
