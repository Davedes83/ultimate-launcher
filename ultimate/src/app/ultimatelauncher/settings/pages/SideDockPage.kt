package app.ultimatelauncher.settings.pages

import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.ultimatelauncher.Edition
import app.ultimatelauncher.gestures.AccessibilityActions
import app.ultimatelauncher.gestures.Action
import app.ultimatelauncher.gestures.OpenApp
import app.ultimatelauncher.gestures.PanelFolder
import app.ultimatelauncher.gestures.SimpleAction
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.icons.PackIcon
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.AppChoicePage
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.NoticeRow
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.ReorderGroup
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.SliderUnit
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.rememberApps
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import app.ultimatelauncher.sidedock.SideDockEdge
import app.ultimatelauncher.sidedock.SideDockHandle
import app.ultimatelauncher.sidedock.SideDockIcons
import app.ultimatelauncher.sidedock.SideDockShape
import app.ultimatelauncher.sidedock.SideDockTrial
import com.android.launcher3.R
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The dock that slides in from the side of the screen. */
internal fun sideDockPage(s: UltimateSettings) = page(R.string.side_dock_label) {
    mainSwitch(s.sideDock, R.string.side_dock_switch, R.string.side_dock_description)
    content { SideDockContents(s) }
    group(R.string.side_dock_place) {
        choice(s.sideDockEdge, R.string.side_dock_edge, SideDockEdge.entries.map { Option(it) { text(it.label) } }, R.string.side_dock_edge_description)
        slider(s.sideDockPlace, R.string.side_dock_height, SideDockHandle.PLACES, 0.01f, summary = R.string.side_dock_height_description)
        switch(s.sideDockHandle, R.string.side_dock_handle, R.string.side_dock_handle_description)
        val hasHandle = needs(R.string.side_dock_handle) { s.sideDockHandle.asState().value }
        slider(s.sideDockHandleLength, R.string.side_dock_handle_length, 24..160, 4, SliderUnit.DP, R.string.side_dock_handle_length_description, obstacle = hasHandle)
        slider(s.sideDockHandleTransparency, R.string.side_dock_handle_transparency, 0..95, 5, SliderUnit.PERCENT, R.string.side_dock_handle_transparency_description, obstacle = hasHandle)
        if (!Edition.isPlay) switch(s.sideDockEverywhere, R.string.side_dock_everywhere, R.string.side_dock_everywhere_description)
        custom(isVisible = { !Edition.isPlay && s.sideDockEverywhere.asState().value && !rememberAccessibility() }) {
            val context = LocalContext.current
            NoticeRow(
                title = text(R.string.d2ts_recents_a11y_hint_title),
                text = text(R.string.generic_a11y_hint, text(R.string.side_dock_everywhere_purpose)) + "\n\n" + text(R.string.generic_a11y_disclaimer),
                button = text(R.string.open_permission_settings),
                onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            )
        }
    }
    group(R.string.style) {
        choice(s.sideDockShape, R.string.side_dock_shape, SideDockShape.entries.map { Option(it) { text(it.label) } }, R.string.side_dock_shape_description)
        glass(s, s.sideDockGlass) { isFloating(s) }
        color(s.sideDockColor, R.string.side_dock_color, R.string.side_dock_color_description, isVisible = { isFloating(s) && !s.sameLook.asState().value && s.sideDockGlass.kind.asState().value == GlassKind.NONE })
        slider(s.sideDockIconSize, R.string.side_dock_icon_size, 32..72, 4, SliderUnit.DP, R.string.side_dock_icon_size_description)
        slider(s.sideDockColumns, R.string.side_dock_columns, 1..3, summary = R.string.side_dock_columns_description)
        switch(s.sideDockNames, R.string.show_labels, R.string.side_dock_names_description)
        wallpaperAccess { isFloating(s) && s.sideDockGlass.kind.asState().value.needsWallpaper }
    }
}

@Composable
private fun isFloating(s: UltimateSettings) = s.sideDockShape.asState().value == SideDockShape.FLOATING

/** The strip is also here, unless the user wants it in all apps. */
@Composable
private fun SideDockHere(s: UltimateSettings) {
    val activity = LocalContext.current as ComponentActivity
    if (s.sideDockEverywhere.asState().value && rememberAccessibility()) return
    DisposableEffect(activity) {
        val trial = SideDockTrial(activity)
        onDispose { trial.close() }
    }
}

@Composable
private fun SideDockContents(s: UltimateSettings) {
    SideDockHere(s)
    val navigation = LocalNavigation.current
    val context = LocalContext.current
    val items by s.sideDockItems.asState()
    val icons by s.sideDockIcons.asState()
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    if (items.isNotEmpty()) {
        ReorderGroup(
            items = items,
            key = SideDockIcons::getKey,
            onReorder = s.sideDockItems::set,
            title = text(R.string.side_dock_contents),
        ) { action, handle ->
            val name = remember(action) { action.getName(context) }
            SettingRow(
                title = name,
                start = { PanelPicture(action, icons[SideDockIcons.getKey(action)]) },
                end = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ s.sideDockItems.set(items - action) }) { Icon(painterResource(R.drawable.ic_close), text(R.string.widget_stack_remove, name)) }
                        handle()
                    }
                },
                onClick = {
                    if (action is PanelFolder) {
                        navigation.navigate(Route.PanelFolder(action.id))
                    } else {
                        context.startActivity(SettingsActivity.createIntent(context, Route.ChooseIcon(IconTarget.PanelEntry(SideDockIcons.getKey(action)).toString())))
                    }
                },
            )
        }
    }
    CardGroup(footer = text(R.string.side_dock_contents_description)) {
        ActionRow(title = text(R.string.side_dock_choose_apps), onClick = { navigation.navigate(Route.DynamicPanelApps) })
        ActionRow(
            title = text(R.string.side_dock_add_folder),
            summary = text(R.string.side_dock_add_folder_description),
            onClick = { navigation.navigate(Route.PanelFolder((items.filterIsInstance<PanelFolder>().maxOfOrNull { it.id } ?: 0) + 1)) },
        )
        ActionRow(title = text(R.string.side_dock_add_action), summary = text(R.string.side_dock_add_action_description), onClick = { isChoosing = true })
    }
    ActionSheet(
        title = text(R.string.side_dock_add_action),
        chosen = null,
        onChoose = { if (it !in s.sideDockItems.value) s.sideDockItems.set(s.sideDockItems.value + it) },
        isOpen = isChoosing,
        onDismiss = { isChoosing = false },
    )
}

/** The own icon, or the usual one. */
@Composable
private fun PanelPicture(action: Action, icon: PackIcon?) {
    val context = LocalContext.current
    val picture by produceState<Bitmap?>(null, action, icon) {
        value = if (icon == null) null else withContext(MODEL_EXECUTOR.asCoroutineDispatcher()) { SideDockIcons.load(context, action)?.icon }
    }
    val loaded = picture
    if (loaded != null) Image(loaded.asImageBitmap(), null, Modifier.size(32.dp)) else ActionPicture(action)
}

/** The apps in the dynamic panel. New ones come after the others. */
@Composable
fun SideDockAppsPage() {
    val setting = ultimateSettings().sideDockItems
    val items by setting.asState()
    val apps = rememberApps()
    AppChoicePage(
        title = text(R.string.side_dock_choose_apps),
        chosen = items.filterIsInstance<OpenApp>().mapTo(mutableSetOf()) { it.app.toString() },
        onChange = { chosen ->
            val before = items.filterIsInstance<OpenApp>()
            val after = before.change(chosen, apps.orEmpty().associate { it.id to it.label })
            setting.set(items.filter { it !is OpenApp || it in after } + (after - before.toSet()))
        },
    )
}

/** Whether the service for accessibility runs. Android starts it a moment after the user has turned it on. */
@Composable
private fun rememberAccessibility(): Boolean {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var isOn by remember { mutableStateOf(AccessibilityActions.isAllowed) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                isOn = AccessibilityActions.isAllowed
                delay(500)
            }
        }
    }
    return isOn
}
