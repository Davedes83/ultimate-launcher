package app.ultimatelauncher.settings.pages

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ultimatelauncher.Edition
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.online.Updates
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Badge
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.GroupTitle
import app.ultimatelauncher.settings.ui.Header
import app.ultimatelauncher.settings.ui.MoreMenu
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SearchField
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.Symbol
import app.ultimatelauncher.settings.ui.WarningRow
import app.ultimatelauncher.settings.ui.card
import app.ultimatelauncher.settings.ui.hasLargeText
import app.ultimatelauncher.settings.ui.openWebsite
import app.ultimatelauncher.settings.ui.rememberPermission
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.util.Phone
import app.ultimatelauncher.util.Restart
import com.android.launcher3.BuildConfig
import com.android.launcher3.R

/** The first screen of the settings. [current] is the screen next to it on a tablet. */
@Composable
fun Dashboard(current: Route?, onOpen: (Route) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val header = Header(text(R.string.settings), subtitle = versionText())
    PageFrame(header, hasBackButton = false, actions = { Actions(onOpen) }) {
        SearchField(query, { query = it }, text(R.string.settings_search))
        if (query.isBlank()) {
            Tips()
            ThemesCard(current, onOpen)
            CardGroup {
                SectionRow(Sections.quickSetup, current == Route.QuickSetup, onOpen)
                SectionRow(Sections.guide, current == Route.Guide, onOpen)
            }
            PhoneMap(onOpen)
            Sections.tiles.forEach { group ->
                Column {
                    GroupTitle(text(group.title))
                    Tiles(group.sections.filter { it.isVisible?.invoke() ?: true }, current, onOpen)
                }
            }
            CardGroup(title = text(Sections.launcher.title)) {
                Sections.launcher.sections.forEach { section -> SectionRow(section, section.route == current, onOpen) }
            }
            if (!Edition.isPlay) CardGroup(title = text(R.string.support_title), footer = text(R.string.support_description)) {
                SupportRow(R.string.support_label, Icons.Rounded.Favorite, KO_FI)
                SupportRow(R.string.support_paypal, Icons.Rounded.Payments, PAYPAL)
            }
        } else {
            Results(query, onOpen)
        }
    }
}

@Composable
private fun Tiles(sections: List<Section>, current: Route?, onOpen: (Route) -> Unit) = BoxWithConstraints(Modifier.padding(horizontal = 16.dp)) {
    val columns = (if (maxWidth >= WIDE) 3 else 2) - (if (hasLargeText()) 1 else 0)
    Column(verticalArrangement = Arrangement.spacedBy(TILE_SPACE)) {
        sections.chunked(columns).forEach { row ->
            // All tiles in a row are as high as the highest one
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(TILE_SPACE)) {
                row.forEach { Tile(it, it.route == current, Modifier.weight(1f).fillMaxHeight(), onOpen) }
                // A tile on its own gets the whole row
                if (row.size > 1) repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Tile(section: Section, isSelected: Boolean, modifier: Modifier = Modifier, onOpen: (Route) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tint = if (isSelected) colors.primary.copy(alpha = 0.2f) else section.symbol.colors().first.copy(alpha = 0.06f)
    Column(
        modifier = modifier
            .card(tint)
            .clickable(role = Role.Button) { onOpen(section.route) }
            .semantics(mergeDescendants = true) { if (isSelected) selected = true }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Badge(section.symbol)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text(section.title), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Text(text(section.summary), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

private val TILE_SPACE = 10.dp
private val WIDE = 520.dp

@Composable
private fun Results(query: String, onOpen: (Route) -> Unit) {
    val context = LocalContext.current
    val pages = LocalPages.current
    val search = remember { SettingsSearch(context, pages) }
    val found = remember(query) { search.find(query) }.filter { result ->
        // The conditions can only be called while the screen is composed
        key(result) { result.conditions.all { it() } }
    }
    if (found.isEmpty()) {
        Text(
            text = text(R.string.settings_search_nothing),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    CardGroup {
        found.take(MAX_RESULTS).forEach { result ->
            SettingRow(
                title = result.title,
                summary = result.place,
                onClick = {
                    result.setting?.let { pages.lightUp(it) }
                    onOpen(result.route)
                },
            )
        }
    }
}

private const val MAX_RESULTS = 30

@Composable
private fun SectionRow(section: Section, isSelected: Boolean, onOpen: (Route) -> Unit) {
    SettingRow(
        title = { Text(text(section.title)) },
        modifier = Modifier.semantics { if (isSelected) selected = true },
        summary = { Text(text(section.summary)) },
        start = { Badge(section.symbol) },
        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Unspecified,
        onClick = { onOpen(section.route) },
    )
}

/** For people who want to donate to the project. */
@Composable
private fun SupportRow(@StringRes title: Int, icon: ImageVector, website: String) {
    val context = LocalContext.current
    SettingRow(
        title = { Text(text(title)) },
        start = { Badge(Symbol(icon, 5f)) },
        onClick = { context.openWebsite(website) },
    )
}

private const val KO_FI = "https://ko-fi.com/O3N726LJT4"
private const val PAYPAL = "https://paypal.me/DavidDesousa13"

@Composable
private fun versionText() = "${text(R.string.derived_app_name)} ${BuildConfig.VERSION_DISPLAY_NAME.substringBefore(' ')}"

/** Things that the user should do for the launcher to work well. */
@Composable
private fun Tips() {
    val context = LocalContext.current
    if (BuildConfig.DEBUG) CardGroup { WarningRow("This is a test build") }

    val newest by UltimateSettings.get(context).newestVersion.asState()
    remember(newest) { Updates.getAvailable(context) }?.let { version ->
        Tip(text(R.string.updates_ready, version), text(R.string.updates_ready_description)) { context.openWebsite(Updates.PAGE) }
    }

    var isDefault by remember { mutableStateOf(Phone.usesThisLauncher(context)) }
    LifecycleResumeEffect(Unit) {
        isDefault = Phone.usesThisLauncher(context)
        onPauseOrDispose { }
    }
    if (!isDefault) {
        Tip(R.string.ultimate_default_launcher_tip) {
            context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    // The launcher shows a notification after a crash
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val permission = rememberPermission(Manifest.permission.POST_NOTIFICATIONS)
        if (!permission.isGranted) Tip(if (Edition.isPlay) R.string.crash_notifications_tip_store else R.string.crash_notifications_tip, permission.ask)
    }
}

@Composable
private fun Tip(@StringRes text: Int, onClick: () -> Unit) = Tip(text(text), null, onClick)

@Composable
private fun Tip(title: String, summary: String?, onClick: () -> Unit) = CardGroup {
    SettingRow(
        title = { Text(title, style = MaterialTheme.typography.bodyMedium) },
        summary = summary?.let { { Text(it) } },
        start = { Icon(Icons.Rounded.TipsAndUpdates, null, tint = MaterialTheme.colorScheme.tertiary) },
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        onClick = onClick,
    )
}

@Composable
private fun Actions(onOpen: (Route) -> Unit) {
    val context = LocalContext.current
    MoreMenu(
        R.string.app_info_drop_target_label to { openAppInfo(context) },
        R.string.debug_restart_launcher to { Restart.start(context) },
        R.string.experimental_features_label to { onOpen(Route.Experiments) },
    )
}

fun openAppInfo(context: Context) {
    val home = ComponentName(context, HomeActivity::class.java)
    context.getSystemService(LauncherApps::class.java).startAppDetailsActivity(home, Process.myUserHandle(), null, null)
}
