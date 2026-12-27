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
import androidx.compose.runtime.produceState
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
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.cardItems
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.widget.LauncherAppWidgetProviderInfo
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import java.text.Collator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class WidgetItem(val info: AppWidgetProviderInfo, val label: String, val columns: Int, val rows: Int)

private class AppWidgets(val packageName: String, val appLabel: String, val widgets: List<WidgetItem>)

/** Lets the user choose a widget. Returns `null` if they went back. */
suspend fun pickWidget(activity: Activity, firstPackage: String? = null) = pickAction(activity, SettingsActivity.createIntent(activity, Route.PickWidget(firstPackage))) as? ShowWidget

/** @param firstPackage the app whose widgets are shown first. */
@Composable
fun PickWidgetPage(firstPackage: String?) {
    val context = LocalContext.current
    val activity = context as Activity
    val apps by produceState<List<AppWidgets>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { loadWidgets(context, firstPackage) }
    }

    ListPageFrame(text(R.string.pick_widget)) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            val loaded = apps
            if (loaded == null) {
                item { Box(Modifier.fillMaxWidth().padding(48.dp), Alignment.Center) { CircularProgressIndicator() } }
            }
            loaded?.forEach { app ->
                item { GroupTitle(app.appLabel) }
                cardItems(app.widgets, { "${it.info.provider.flattenToString()} ${it.info.profile.hashCode()}" }) { item ->
                    SettingRow(
                        title = item.label,
                        summary = text(R.string.widget_size_in_cells, item.columns, item.rows),
                        start = { WidgetPreview(item.info) },
                        onClick = { activity.finishWith(ShowWidget(ComponentKey(item.info.provider, item.info.profile), item.label)) },
                    )
                }
            }
            item { Box(Modifier.size(24.dp)) }
        }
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

private fun loadWidgets(context: Context, firstPackage: String?): List<AppWidgets> {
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
            compareByDescending<AppWidgets> { it.packageName == firstPackage }
                .then(compareBy(collator) { it.appLabel }),
        )
}

private fun AppWidgetProviderInfo.isForHomeScreen(): Boolean {
    val isHidden = Utilities.ATLEAST_P && widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER != 0
    return !isHidden && widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0
}
