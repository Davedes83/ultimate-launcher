package app.ultimatelauncher.settings.pages

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.UserManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import app.ultimatelauncher.gestures.ShowWidget
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.ui.GroupTitle
import app.ultimatelauncher.settings.ui.ListPageFrame
import app.ultimatelauncher.settings.ui.SearchField
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.cardItems
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ui.words
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.widget.LauncherAppWidgetProviderInfo
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import java.text.Collator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class WidgetItem(val info: AppWidgetProviderInfo, val label: String, val columns: Int, val rows: Int) {
    val words = words(label)
}

private class AppWidgets(val packageName: String, val appLabel: String, val widgets: List<WidgetItem>) {
    val words = words(appLabel)
}

/**
 * Lets the user choose a widget. Returns `null` if they went back.
 *
 * @param first the packages whose widgets are shown first.
 * @param isFolder whether these are the apps of a folder. Then they have a heading together.
 */
suspend fun pickWidget(activity: Activity, first: List<String> = emptyList(), isFolder: Boolean = false): ShowWidget? {
    val route = Route.PickWidget(first.joinToString(",").ifEmpty { null }, isFolder)
    return pickAction(activity, SettingsActivity.createIntent(activity, route)) as? ShowWidget
}

/** See [pickWidget]. */
@Composable
fun PickWidgetPage(first: Set<String>, isFolder: Boolean) {
    val context = LocalContext.current
    val activity = context as Activity
    val apps by produceState<List<AppWidgets>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { loadWidgets(context, first) }
    }
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(apps, query) { apps?.search(query) }

    ListPageFrame(text(R.string.pick_widget)) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item(key = "search") { SearchField(query, { query = it }, text(R.string.pick_widget_search)) }
            if (found == null) {
                item { Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) { CircularProgressIndicator() } }
            }
            val (inFolder, others) = found.orEmpty().partition { isFolder && it.packageName in first }
            if (inFolder.isNotEmpty()) {
                item { GroupTitle(text(R.string.pick_widget_from_folder)) }
                cardItems(inFolder.flatMap { app -> app.widgets.map { app.appLabel to it } }, { (_, item) -> item.key }) { (app, item) -> WidgetChoice(activity, item, app) }
            }
            others.forEach { app ->
                item { GroupTitle(app.appLabel) }
                cardItems(app.widgets, { it.key }) { WidgetChoice(activity, it) }
            }
            item { Box(Modifier.size(24.dp)) }
        }
    }
}

private val WidgetItem.key get() = "${info.provider.flattenToString()} ${info.profile.hashCode()}"

/** @param app its name, if it isn't above the widget. */
@Composable
private fun WidgetChoice(activity: Activity, item: WidgetItem, app: String? = null) = SettingRow(
    title = item.label,
    summary = listOfNotNull(app, text(R.string.widget_size_in_cells, item.columns, item.rows)).joinToString(),
    start = { WidgetPreview(item.info) },
    onClick = { activity.finishWith(ShowWidget(ComponentKey(item.info.provider, item.info.profile), item.label)) },
)

/** Each word has to be the start of one in the name of the app or of the widget. */
private fun List<AppWidgets>.search(query: String): List<AppWidgets> {
    val searched = words(query)
    if (searched.isEmpty()) return this
    return mapNotNull { app ->
        val found = app.widgets.filter { widget -> searched.all { word -> (app.words + widget.words).any { it.startsWith(word) } } }
        if (found.isEmpty()) null else AppWidgets(app.packageName, app.appLabel, found)
    }
}

/** The picture that an app provides of its widget. */
@Composable
fun WidgetPreview(info: AppWidgetProviderInfo, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val preview by produceState<Drawable?>(initialValue = null, info) {
        value = withContext(Dispatchers.IO) {
            runCatching { info.loadPreviewImage(context, 0) ?: info.loadIcon(context, 0) }.getOrNull()
        }
    }
    Box(modifier = modifier.size(72.dp), contentAlignment = Alignment.Center) {
        preview?.let {
            Image(
                painter = rememberDrawablePainter(it),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun loadWidgets(context: Context, first: Set<String>): List<AppWidgets> {
    val widgetManager = AppWidgetManager.getInstance(context)
    val launcherApps = context.getSystemService<LauncherApps>()
    val packageManager = context.packageManager
    val collator = Collator.getInstance()

    return context.getSystemService<UserManager>()?.userProfiles.orEmpty()
        .flatMap { user -> widgetManager.getInstalledProvidersForProfile(user) }
        .filter { it.isForHomeScreen() && it.provider.packageName != context.packageName }
        .groupBy { it.provider.packageName to it.profile }
        .map { (app, infos) ->
            val (packageName, user) = app
            val label = try {
                launcherApps?.getApplicationInfo(packageName, 0, user)?.loadLabel(packageManager)?.toString()
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
            val widgets = infos.map { info ->
                val spans = LauncherAppWidgetProviderInfo.fromProviderInfo(context, info)
                WidgetItem(info, info.loadLabel(packageManager).orEmpty(), spans.spanX, spans.spanY)
            }
            AppWidgets(packageName, label ?: packageName, widgets.sortedWith(compareBy(collator) { it.label }))
        }
        .sortedWith(
            compareByDescending<AppWidgets> { it.packageName in first }
                .then(compareBy(collator) { it.appLabel }),
        )
}

private fun AppWidgetProviderInfo.isForHomeScreen(): Boolean {
    val isHidden = Utilities.ATLEAST_P && widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER != 0
    return !isHidden && widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0
}
