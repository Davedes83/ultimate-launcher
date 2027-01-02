package app.ultimatelauncher.settings.pages

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import app.ultimatelauncher.icons.CustomIcons
import app.ultimatelauncher.icons.IconPack
import app.ultimatelauncher.icons.IconPacks
import app.ultimatelauncher.icons.OwnPictures
import app.ultimatelauncher.icons.PackIcon
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.GroupTitle
import app.ultimatelauncher.settings.ui.ListPageFrame
import app.ultimatelauncher.settings.ui.MoreMenu
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SearchField
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ui.words
import app.ultimatelauncher.sidedock.SideDockIcons
import com.android.launcher3.R
import com.android.launcher3.pm.UserCache
import com.android.launcher3.util.ComponentKey
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What gets another icon. The text of it is used in routes. */
sealed interface IconTarget {
    fun getLabel(context: Context): String
    fun getApp(context: Context): ComponentKey?
    fun hasOwnIcon(context: Context): Boolean
    suspend fun setIcon(context: Context, icon: PackIcon?)

    /** Everywhere. */
    class App(private val app: ComponentKey) : IconTarget {
        override fun getLabel(context: Context) = findLabel(context, app)
        override fun getApp(context: Context) = app
        override fun hasOwnIcon(context: Context) = CustomIcons.INSTANCE.get(context)[app] != null
        override suspend fun setIcon(context: Context, icon: PackIcon?) = CustomIcons.INSTANCE.get(context).set(app, icon)
        override fun toString() = app.toString()
    }

    /** Something in the dynamic panel, by [SideDockIcons.getKey]. */
    class PanelEntry(private val key: String) : IconTarget {
        override fun getLabel(context: Context) = SideDockIcons.find(context, key)?.getName(context) ?: context.getString(R.string.side_dock_label)
        override fun getApp(context: Context) = SideDockIcons.find(context, key)?.let(SideDockIcons::getApp)
        override fun hasOwnIcon(context: Context) = key in UltimateSettings.get(context).sideDockIcons.value
        override suspend fun setIcon(context: Context, icon: PackIcon?) = withContext(Dispatchers.IO) { SideDockIcons.set(context, key, icon) }
        override fun toString() = PANEL + key
    }

    companion object {
        private const val PANEL = "panel:"

        fun parse(text: String): IconTarget? = if (text.startsWith(PANEL)) PanelEntry(text.removePrefix(PANEL)) else ComponentKey.fromString(text)?.let(::App)
    }
}

/** Another icon for one app, or for something in the dynamic panel. */
@Composable
fun ChooseIconPage(target: IconTarget) {
    val context = LocalContext.current
    val navigation = LocalNavigation.current
    val scope = rememberCoroutineScope()
    val label = remember(target) { target.getLabel(context) }
    val packs = rememberIconPacks { findInstalled() }
    val suggestions by produceState<List<PackIcon>>(emptyList(), packs) {
        value = withContext(Dispatchers.IO) { packs.orEmpty().flatMap { suggest(context, it.packageName, target.getApp(context), label) }.sortedByDescending { it.isMadeForApp }.map { it.icon } }
    }
    val choose = rememberChoice(target)
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { picture ->
        if (picture == null) return@rememberLauncherForActivityResult
        scope.launch {
            val icon = withContext(Dispatchers.IO) { OwnPictures.add(context, picture) }
            if (icon != null) choose(icon) else Toast.makeText(context, R.string.own_icon_error, Toast.LENGTH_SHORT).show()
        }
    }

    PageFrame(label) {
        if (target.hasOwnIcon(context)) {
            CardGroup { ActionRow(text(R.string.icon_picker_reset_to_default), onClick = { choose(null) }) }
        }
        if (suggestions.isNotEmpty()) {
            CardGroup(title = text(R.string.suggested_icons)) {
                SettingRow(title = {
                    Column {
                        suggestions.take(MAX_SUGGESTIONS).chunked(SUGGESTION_COLUMNS).forEach { row ->
                            Row {
                                row.forEach { IconTile(it, Modifier.weight(1f)) { choose(it) } }
                                repeat(SUGGESTION_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                })
            }
        }
        CardGroup(title = text(R.string.pick_icon_from_label)) {
            ActionRow(
                title = text(R.string.own_icon),
                summary = text(R.string.own_icon_description),
                onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
            )
            SettingRow(text(R.string.icons_of_other_apps), onClick = { navigation.navigate(Route.PackIcons(target.toString())) })
            packs.orEmpty().forEach { pack ->
                SettingRow(pack.label, end = { PackPicture(pack) }, onClick = { navigation.navigate(Route.PackIcons(target.toString(), pack.packageName)) })
            }
        }
    }
}

private const val MAX_SUGGESTIONS = 15
private const val SUGGESTION_COLUMNS = 5

/** Saves the icon, or removes it, and goes back to the app. */
@Composable
private fun rememberChoice(target: IconTarget): (PackIcon?) -> Unit {
    val activity = LocalContext.current as Activity
    val scope = rememberCoroutineScope()
    return { icon ->
        scope.launch {
            target.setIcon(activity, icon)
            activity.setResult(Activity.RESULT_OK)
            activity.finish()
        }
    }
}

private fun findLabel(context: Context, app: ComponentKey): String {
    val activities = try {
        context.getSystemService(LauncherApps::class.java).getActivityList(app.componentName.packageName, app.user)
    } catch (_: RuntimeException) {
        emptyList()
    }
    return (activities.firstOrNull { it.componentName == app.componentName } ?: activities.firstOrNull())?.label?.toString() ?: app.componentName.packageName
}

private class Suggestion(val icon: PackIcon, val isMadeForApp: Boolean)

/** The icon that a pack has for this app, and others with the name of the app. */
private fun suggest(context: Context, packageName: String, app: ComponentKey?, label: String): List<Suggestion> {
    val pack = IconPacks.INSTANCE.get(context)[packageName] ?: return emptyList()
    val made = app?.let { pack.findIcon(it.componentName) }
    val name = words(label).joinToString("")
    val similar = if (name.length < 3) emptyList() else pack.getSections().flatMap { it.icons }.filter { words(it.name).joinToString("").contains(name) }
    return listOfNotNull(made?.let { Suggestion(it, isMadeForApp = true) }) +
        similar.distinctBy { it.name }.filter { it.name != made?.name }.sortedBy { it.name.length }.take(4).map { Suggestion(it, isMadeForApp = false) }
}

/** All icons in a pack, or the ones of all apps if [packageName] is empty. */
@Composable
fun PackIconsPage(target: IconTarget, packageName: String) {
    val context = LocalContext.current
    val choose = rememberChoice(target)
    val pack = remember { IconPacks.INSTANCE.get(context)[packageName] }
    val sections by produceState<List<IconPack.Section>?>(null) {
        value = withContext(Dispatchers.IO) { pack?.getSections() ?: listOf(IconPack.Section(null, getAppIcons(context))) }
    }
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(sections, query) {
        val wanted = words(query).joinToString("")
        if (wanted.isEmpty()) sections else sections?.map { section -> IconPack.Section(section.title, section.icons.filter { words(it.label).joinToString("").contains(wanted) }) }
    }
    ListPageFrame(pack?.label ?: text(R.string.icons_of_other_apps), actions = { PackMenu(pack, packageName, choose) }) { padding ->
        LazyVerticalGrid(
            GridCells.Adaptive(68.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 16.dp),
        ) {
            val wide: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
            item(span = wide) { SearchField(query, { query = it }, text(R.string.icon_search)) }
            if (found == null) item(span = wide) { Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { CircularProgressIndicator() } }
            found?.filter { it.icons.isNotEmpty() }?.forEach { section ->
                section.title?.let { title -> item(span = wide) { GroupTitle(title) } }
                items(section.icons) { icon -> IconTile(icon) { choose(icon) } }
            }
            if (found != null && found.all { it.icons.isEmpty() }) {
                item(span = wide) {
                    Text(
                        text = text(R.string.icon_search_nothing),
                        modifier = Modifier.padding(24.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun getAppIcons(context: Context): List<PackIcon> {
    val launcherApps = context.getSystemService(LauncherApps::class.java)
    return UserCache.INSTANCE.get(context).userProfiles
        .flatMap { user ->
            try {
                launcherApps.getActivityList(null, user)
            } catch (_: RuntimeException) {
                emptyList()
            }
        }
        .map { PackIcon(PackIcon.APPS, ComponentKey(it.componentName, it.user).toString(), it.label.toString()) }
        .sortedBy { it.label.lowercase() }
}

/** Some packs have a screen of their own to choose an icon. */
@Composable
private fun PackMenu(pack: IconPack?, packageName: String, onChoose: (PackIcon) -> Unit) {
    if (pack == null) return
    val context = LocalContext.current
    val request = remember { Intent("com.novalauncher.THEME").addCategory("com.novalauncher.category.CUSTOM_ICON_PICKER").setPackage(packageName) }
    val hasScreen = remember { context.packageManager.queryIntentActivities(request, 0).isNotEmpty() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult

        @Suppress("DEPRECATION") // Icon packs still use it
        val icon = IntentCompat.getParcelableExtra(data, Intent.EXTRA_SHORTCUT_ICON_RESOURCE, Intent.ShortcutIconResource::class.java)
        icon?.let { pack.findIcon(it.resourceName) }?.let(onChoose)
    }
    if (hasScreen) MoreMenu(R.string.icon_pack_external_picker to { launcher.launch(request) })
}

@Composable
private fun IconTile(icon: PackIcon, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    val picture by produceState<Drawable?>(null, icon) {
        value = withContext(Dispatchers.IO) { IconPacks.INSTANCE.get(context).load(icon, context.resources.displayMetrics.densityDpi) }
    }
    Image(
        painter = rememberDrawablePainter(picture),
        contentDescription = icon.label,
        modifier = modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(8.dp).aspectRatio(1f),
    )
}
