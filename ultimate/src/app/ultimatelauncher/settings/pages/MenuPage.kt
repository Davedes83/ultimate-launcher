package app.ultimatelauncher.settings.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.popup.HomeMenuEntry
import app.ultimatelauncher.popup.IconMenuEntry
import app.ultimatelauncher.popup.MenuEntry
import app.ultimatelauncher.popup.MenuPart
import app.ultimatelauncher.popup.MenuStyle
import app.ultimatelauncher.popup.SymbolsLayout
import app.ultimatelauncher.popup.with
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.MoreMenu
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.ReorderGroup
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.growWithText
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R

/** The menu that opens when the user holds an empty place on the home screen: what is in it, and in which order. */
@Composable
fun HomeMenuPage() {
    val s = ultimateSettings()
    val style by s.homeMenuStyle.asState()
    val isLocked by s.lockHomeScreen.asState()
    MenuPage(
        title = text(R.string.menu_of_home),
        setting = s.homeMenu,
        style = style,
        // Without it there would be no way to the settings
        isNeeded = { it == HomeMenuEntry.SETTINGS },
        isBlocked = { isLocked && it.changesHome },
        isRow = { it != HomeMenuEntry.RECENT_WALLPAPERS },
    )
}

/** The same for the menu of an icon. */
@Composable
fun IconMenuPage() {
    val s = ultimateSettings()
    val style by s.iconMenuStyle.asState()
    val isSymbols by s.iconMenuSymbols.asState()
    MenuPage<IconMenuEntry>(text(R.string.menu_of_apps), s.iconMenu, style, footer = text(R.string.menu_of_apps_footer), isSymbols = isSymbols)
}

/**
 * @param isNeeded can't be turned off.
 * @param isBlocked can't be turned on now, because the home screen is locked.
 * @param isRow is false for a part that is always at the top.
 * @param isSymbols the menu has no texts.
 */
@Composable
private fun <T : MenuEntry> MenuPage(
    title: String,
    setting: Setting<List<MenuPart<T>>>,
    style: MenuStyle,
    footer: String? = null,
    isNeeded: (T) -> Boolean = { false },
    isBlocked: (T) -> Boolean = { false },
    isRow: (T) -> Boolean = { true },
    isSymbols: Boolean = false,
) {
    val parts by setting.asState()
    PageFrame(title, actions = { MoreMenu(R.string.action_reset to { setting.reset() }) }) {
        Preview(parts.filterNot { isBlocked(it.entry) }, style, isRow, isSymbols)
        ReorderGroup(parts, { it.entry.id }, setting::set, text(R.string.menu_entries), footer, canMove = { isRow(it.entry) }) { part, handle ->
            val entry = part.entry
            SwitchRow(
                title = text(entry.label),
                isOn = part.isOn && !isBlocked(entry),
                onChange = { setting.set(parts.with(entry, it)) },
                summary = if (isBlocked(entry)) text(R.string.home_screen_locked) else entry.summary?.let { text(it) },
                isEnabled = !isBlocked(entry) && !isNeeded(entry),
                start = handle,
            )
        }
    }
}

private const val TILES_IN_ROW = 3

/** Looks like the menu, in the arrangement that the user has chosen. */
@Composable
private fun <T : MenuEntry> Preview(parts: List<MenuPart<T>>, style: MenuStyle, isRow: (T) -> Boolean, isSymbols: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(colors.secondaryContainer).padding(24.dp),
        Alignment.Center,
    ) {
        val (rows, others) = parts.partition { isRow(it.entry) }
        val isTiles = style == MenuStyle.TILES
        Column(
            modifier = Modifier.width((if (isTiles) 260.dp else 230.dp).growWithText(most = 1.4f)).clip(MaterialTheme.shapes.extraLarge).background(if (style == MenuStyle.CARDS && !isSymbols) colors.secondaryContainer else colors.surfaceBright),
            verticalArrangement = Arrangement.spacedBy(if (style == MenuStyle.CARDS) 2.dp else 0.dp),
        ) {
            if (others.any { it.isOn }) Pictures()
            if (isSymbols) {
                val symbols = rows.filter { it.isOn }
                symbols.chunked(SymbolsLayout.countColumns(symbols.size, isTiles)).forEach { line ->
                    Row(Modifier.padding(4.dp).align(Alignment.CenterHorizontally), Arrangement.spacedBy(8.dp)) { line.forEach { Symbol(it.entry, isTiles) } }
                }
            } else if (isTiles) {
                rows.filter { it.isOn }.chunked(TILES_IN_ROW).forEach { line ->
                    Row(Modifier.padding(4.dp).align(Alignment.CenterHorizontally), Arrangement.spacedBy(8.dp)) { line.forEach { Tile(it.entry) } }
                }
            } else {
                rows.forEach { part -> AnimatedVisibility(part.isOn) { PreviewRow(part.entry, isSymbolLast = style == MenuStyle.COMPACT) } }
            }
        }
    }
}

@Composable
private fun Pictures() = Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceBright).padding(12.dp), Arrangement.spacedBy(8.dp)) {
    repeat(3) { index ->
        Box(Modifier.weight(if (index == 0) 2f else 1f).height(64.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceDim))
    }
}

@Composable
private fun PreviewRow(entry: MenuEntry, isSymbolLast: Boolean) {
    val color = MaterialTheme.colorScheme.onSurface
    val symbol = @Composable { Icon(painterResource(entry.symbol), null, Modifier.size(18.dp), color) }
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceBright).padding(16.dp, 10.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        if (!isSymbolLast) symbol()
        Text(text(entry.label), Modifier.weight(1f), color, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (isSymbolLast) symbol()
    }
}

@Composable
private fun Symbol(entry: MenuEntry, isTile: Boolean) {
    val color = MaterialTheme.colorScheme.onSurface
    Box(Modifier.size(38.dp).clip(MaterialTheme.shapes.medium).background(color.copy(alpha = if (isTile) 0.07f else 0f)), Alignment.Center) {
        Icon(painterResource(entry.symbol), text(entry.label), Modifier.size(18.dp), color)
    }
}

@Composable
private fun Tile(entry: MenuEntry) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.widthIn(max = 72.dp).fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.onSurface.copy(alpha = 0.07f)).height(68.dp).padding(horizontal = 4.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(entry.symbol), null, Modifier.size(18.dp), colors.onSurface)
        Text(text(entry.label), color = colors.onSurface, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
