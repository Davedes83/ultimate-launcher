package app.ultimatelauncher.settings.pages

import android.content.ActivityNotFoundException
import android.content.Context
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.ThemeChoice
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.Badge
import app.ultimatelauncher.settings.ui.ChoiceRow
import app.ultimatelauncher.settings.ui.LinkRow
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.WarningRow
import app.ultimatelauncher.settings.ui.card
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.themes.DailySource
import app.ultimatelauncher.themes.DailyTheme
import app.ultimatelauncher.themes.Look
import app.ultimatelauncher.themes.RandomTheme
import app.ultimatelauncher.themes.ReadyThemes
import app.ultimatelauncher.themes.Recipe
import app.ultimatelauncher.themes.SavedThemes
import app.ultimatelauncher.themes.Theme
import app.ultimatelauncher.themes.ThemeChanger
import app.ultimatelauncher.themes.ThemePart
import app.ultimatelauncher.themes.ThemeResult
import com.android.launcher3.R
import java.io.IOException
import kotlinx.coroutines.launch

private const val TAG = "ThemesPage"

/** Whole looks: the one now, ready-made and random ones, and the ones of the user. */
internal fun themesPage(s: UltimateSettings) = page(R.string.themes_label) {
    content { LookNow(s) }
    group(R.string.themes_wallpaper) { custom(R.string.themes_wallpaper, R.string.themes_wallpaper_description) { WallpaperThemesSection(s) } }
    group(R.string.themes_ready) { custom(R.string.themes_ready, R.string.themes_ready_description) { ReadyMade() } }
    group(R.string.themes_random) { custom(R.string.themes_random, R.string.themes_random_description) { RandomThemes(s) } }
    group(R.string.daily_theme) {
        custom(R.string.daily_theme, R.string.daily_theme_description) { DailyThemes(s) }
        switch(s.themeLockScreen, R.string.theme_lock_screen, R.string.daily_theme_lock_screen_description, obstacle = needs(R.string.daily_theme) { s.dailyTheme.asState().value })
    }
    group(R.string.themes_own) { custom(R.string.themes_own, R.string.themes_own_description) { OwnThemes() } }
    group(R.string.themes_colors, R.string.themes_colors_footer) {
        custom(R.string.themes_colors_from, R.string.themes_colors_footer) { ColorsEverywhere(s) }
        choice(s.launcherTheme, R.string.theme_label, ThemeChoice.options, R.string.theme_description)
    }
    group(R.string.theme_after) {
        switch(s.themeEffect, R.string.theme_effect, R.string.theme_effect_description, obstacle = needs(R.string.ease_motion, Route.Ease) { !s.lessMotion.asState().value })
    }
    sameLook(s)
}

/** On the first screen of the settings. */
@Composable
internal fun ThemesCard(current: Route?, onOpen: (Route) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val isSelected = current == Route.Themes
    val shown = remember { ReadyThemes.get(context).let { all -> listOf("lotus", "saturn", "neon").map { id -> all.first { it.id == id } } } }
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .card(colors.primary.copy(alpha = if (isSelected) 0.2f else 0.08f))
            .clickable(role = Role.Button) { onOpen(Route.Themes) }
            .semantics(mergeDescendants = true) { if (isSelected) selected = true }
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
            Badge(Sections.themes.symbol)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text(Sections.themes.title), style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Text(text(Sections.themes.summary), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        Box(Modifier.width(132.dp).padding(vertical = 6.dp), Alignment.Center) {
            ThemePicture(shown[0], 50.dp, Modifier.offset(x = (-36).dp, y = 5.dp).rotate(-10f), corners = 9)
            ThemePicture(shown[1], 50.dp, Modifier.offset(x = 36.dp, y = 5.dp).rotate(10f), corners = 9)
            ThemePicture(shown[2], 54.dp, corners = 10)
        }
    }
}

// The look now

@Composable
private fun LookNow(s: UltimateSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved = SavedThemes.get(context)
    LaunchedEffect(saved) { saved.load() }
    val before by saved.before.collectAsStateWithLifecycle()
    val isBusy by ThemeChanger.isBusy.collectAsStateWithLifecycle()
    // It has to be drawn again after each change
    val values = s.look.map { it.asState().value }
    val now = remember(values) { Theme("", context.getString(R.string.themes_now), Look.now(s)) }
    var isSaving by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().card().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThemePicture(now, 116.dp)
        Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
            Text(text(R.string.themes_now), style = MaterialTheme.typography.titleMedium)
            Text(text(R.string.themes_now_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton({ isSaving = true }, Modifier.fillMaxWidth()) { ButtonContent(Icons.Rounded.Bookmark, text(R.string.theme_save)) }
            OutlinedButton({ isSharing = true }, Modifier.fillMaxWidth()) { ButtonContent(Icons.Rounded.Share, text(R.string.theme_share)) }
            if (before != null) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val isDone = ThemeChanger.undo(context)
                            context.tell(if (isDone) R.string.theme_undone else R.string.theme_wallpaper_error)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isBusy,
                ) {
                    if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else ButtonContent(Icons.AutoMirrored.Rounded.Undo, text(R.string.theme_undo))
                }
            }
        }
    }
    if (isSaving || isSharing) {
        val count = saved.themes.collectAsStateWithLifecycle().value.orEmpty().size
        val dismiss = {
            isSaving = false
            isSharing = false
        }
        NameDialog(text(R.string.theme_name), text(R.string.theme_default_name, count + 1), dismiss) { name ->
            val wantsToShare = isSharing
            scope.launch {
                val id = context.trySaving { saved.saveNow(name) } ?: return@launch
                val theme = saved.themes.value?.firstOrNull { it.id == id }
                if (wantsToShare && theme != null) context.shareTheme(theme) else context.tell(R.string.theme_saved)
            }
        }
    }
}

/** Tells the user if there's no space left, for example. Then it returns null. */
internal suspend fun <T : Any> Context.trySaving(save: suspend () -> T): T? = try {
    save()
} catch (e: IOException) {
    Log.e(TAG, "Can't save the theme", e)
    tell(R.string.theme_file_error)
    null
}

@Composable
internal fun ButtonContent(icon: ImageVector, label: String) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, null, Modifier.size(18.dp))
    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

// Lists of themes

@Composable
private fun ReadyMade() = Column {
    val context = LocalContext.current
    val all = remember { ReadyThemes.get(context) }
    var showsAll by rememberSaveable { mutableStateOf(false) }
    ThemeGrid(if (showsAll) all else all.take(FIRST_READY), areOwn = false)
    if (!showsAll) ActionRow(text(R.string.search_show_all, all.size - FIRST_READY), { showsAll = true })
}

/** How many of them there are before the user asks for more. It fills the rows with three and with four of them. */
private const val FIRST_READY = 12

@Composable
private fun OwnThemes() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved = SavedThemes.get(context)
    val themes = saved.themes.collectAsStateWithLifecycle().value.orEmpty()
    var opened by remember { mutableStateOf<Theme?>(null) }
    val open = rememberLauncherForActivityResult(OpenDocument()) { file ->
        if (file == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val input = context.contentResolver.openInputStream(file) ?: throw IOException("Can't read $file")
                opened = input.use { saved.import(it) }
            } catch (e: IOException) {
                Log.e(TAG, "Can't open the theme", e)
                context.tell(R.string.theme_open_error)
            } catch (e: SecurityException) {
                Log.e(TAG, "Can't open the theme", e)
                context.tell(R.string.theme_open_error)
            }
        }
    }
    Column {
        if (themes.isEmpty()) {
            Text(
                text = text(R.string.themes_own_empty),
                modifier = Modifier.fillMaxWidth().themeBackground().padding(horizontal = 20.dp, vertical = 18.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            ThemeGrid(themes, areOwn = true)
        }
        ActionRow(
            title = text(R.string.theme_open),
            summary = text(R.string.theme_open_description),
            onClick = {
                try {
                    open.launch(arrayOf("*/*"))
                } catch (_: ActivityNotFoundException) {
                    context.tell(R.string.theme_open_error)
                }
            },
        )
    }
    opened?.let { theme -> ThemeSheet(theme, isOwn = true) { opened = null } }
}

/** @param isOneRow leaves out the themes that don't fit next to the first ones. */
@Composable
internal fun ThemeGrid(themes: List<Theme>, areOwn: Boolean, isOneRow: Boolean = false) = BoxWithConstraints(Modifier.fillMaxWidth().themeBackground().padding(16.dp)) {
    var chosen by remember { mutableStateOf<Theme?>(null) }
    val columns = if (maxWidth >= 480.dp) 4 else 3
    val width = (maxWidth - GRID_SPACE * (columns - 1)) / columns
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        themes.chunked(columns).take(if (isOneRow) 1 else Int.MAX_VALUE).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(GRID_SPACE)) {
                row.forEach { theme -> ThemeTile(theme, width) { chosen = theme } }
            }
        }
    }
    chosen?.let { theme -> ThemeSheet(theme, areOwn) { chosen = null } }
}

@Composable
private fun ThemeTile(theme: Theme, width: Dp, onClick: () -> Unit) = Column(
    modifier = Modifier.width(width).clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClick = onClick).padding(bottom = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    ThemePicture(theme, width, corners = 16)
    Text(theme.name, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
}

private val GRID_SPACE = 12.dp

@Composable
internal fun Modifier.themeBackground() = background(MaterialTheme.colorScheme.surfaceContainer)

// Random themes

/** It's still there after the user has looked at the home screen. */
private object LastRandom {
    var recipe by mutableStateOf<Recipe?>(null)
    var kept by mutableStateOf(emptySet<ThemePart>())
}

@Composable
private fun RandomThemes(s: UltimateSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recipe = LastRandom.recipe ?: remember { RandomTheme.create(s).also { LastRandom.recipe = it } }
    val name = text(R.string.themes_random)
    val theme = remember(recipe, name) { recipe.toTheme("random", name, s) }
    var isOpen by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().themeBackground().padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ThemePicture(theme, 132.dp, Modifier.clickable(role = Role.Button) { isOpen = true })
            Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                Button({ LastRandom.recipe = RandomTheme.change(s, recipe, LastRandom.kept) }, Modifier.fillMaxWidth()) { ButtonContent(Icons.Rounded.Shuffle, text(R.string.theme_shuffle)) }
                FilledTonalButton({ isOpen = true }, Modifier.fillMaxWidth()) { Text(text(R.string.theme_apply)) }
                OutlinedButton({ isSaving = true }, Modifier.fillMaxWidth()) { Text(text(R.string.theme_save)) }
                Text(text(R.string.theme_keep), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                KeptParts(LastRandom.kept) { LastRandom.kept = it }
            }
        }
        Contents(recipe)
    }
    if (isOpen) ThemeSheet(theme, isOwn = false) { isOpen = false }
    if (isSaving) {
        val saved = SavedThemes.get(context)
        val count = saved.themes.collectAsStateWithLifecycle().value.orEmpty().size
        NameDialog(text(R.string.theme_name), text(R.string.theme_default_name, count + 1), { isSaving = false }) { chosen ->
            scope.launch {
                context.trySaving { saved.add(theme, chosen) } ?: return@launch
                context.tell(R.string.theme_saved)
            }
        }
    }
}

/** The picture can't show menus, open folders and movements. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Contents(recipe: Recipe) = FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val setup = recipe.setup
    listOfNotNull(
        setup?.let { R.string.setup_label to it.idea.label },
        setup?.let { R.string.page_effect_label to it.pages.labelResId },
        (setup?.glanceStyle ?: recipe.glance)?.let { R.string.smartspace_widget to it.label },
        R.string.folders_label to recipe.folder.label,
        R.string.open_folder_style to recipe.openFolder.label,
        R.string.menus_label to recipe.menu.label,
    ).forEach { (what, how) ->
        Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(12.dp)).padding(10.dp, 6.dp)) {
            Text(text(what), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text(how), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeptParts(kept: Set<ThemePart>, onChange: (Set<ThemePart>) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    ThemePart.entries.forEach { part ->
        val isKept = part in kept
        FilterChip(
            selected = isKept,
            onClick = { onChange(if (isKept) kept - part else kept + part) },
            label = { Text(text(part.label)) },
            leadingIcon = if (isKept) ({ Icon(Icons.Rounded.Lock, null, Modifier.size(16.dp)) }) else null,
        )
    }
}

@Composable
private fun DailyThemes(s: UltimateSettings) = Column {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOn by s.dailyTheme.asState()
    var isWorking by remember { mutableStateOf(false) }
    val turn = { isWanted: Boolean ->
        scope.launch {
            isWorking = true
            if (isWanted) {
                // The way back
                if (context.trySaving { DailyTheme.keepLook(context) } == null) {
                    isWorking = false
                    return@launch
                }
                // The first one comes today
                s.dailyThemeDay.reset()
                context.tell(R.string.daily_theme_look_saved)
            }
            s.dailyTheme.set(isWanted)
            DailyTheme.update(context)
            isWorking = false
        }
        Unit
    }
    SwitchRow(text(R.string.daily_theme), isOn, turn, summary = text(R.string.daily_theme_description), isEnabled = !isWorking)
    if (!isOn) return@Column
    val source by s.dailyThemeSource.asState()
    ChoiceRow(s.dailyThemeSource, text(R.string.daily_theme_source), remember { DailySource.entries.map { Option(it) { text(it.label) } } }, summary = text(R.string.daily_theme_source_description))
    if (source == DailySource.OWN) {
        val own by SavedThemes.get(context).themes.collectAsStateWithLifecycle()
        if (own?.isEmpty() == true) WarningRow(text(R.string.daily_theme_no_own))
    } else {
        Column(Modifier.fillMaxWidth().themeBackground().padding(horizontal = 20.dp, vertical = 14.dp), Arrangement.spacedBy(4.dp)) {
            Text(text(R.string.daily_theme_keep), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            KeptParts(s.dailyThemeKept.asState().value, s.dailyThemeKept::set)
        }
    }
    ActionRow(
        title = text(R.string.daily_theme_now),
        summary = text(R.string.daily_theme_now_description),
        isEnabled = !isWorking,
        onClick = {
            scope.launch {
                isWorking = true
                val result = DailyTheme.changeNow(context)
                if (result != ThemeResult.DONE) context.tell(result.text)
                isWorking = false
            }
        },
    )
}

// Colors

@Composable
private fun ColorsEverywhere(s: UltimateSettings) = Column {
    val chosen by s.accentColor.asState()
    FollowingColors(chosen, canBeAutomatic = false, isPalette = true, onChoose = s::useColorsEverywhere, title = text(R.string.themes_colors_from))
    LinkRow(text(R.string.colors_own), Route.Color(s.accentColor.key), summary = text(R.string.themes_colors_own_description), value = chosen.label.takeIf { chosen is ColorSource.Own })
}

/** Everything that has a color of its own follows this one again. */
private fun UltimateSettings.useColorsEverywhere(source: ColorSource) {
    accentColor.set(source)
    everywhereColor.reset()
    (colors - accentColor).forEach { it.set(if (it.defaultValue == ColorSource.Automatic) ColorSource.Automatic else source) }
}
