package app.ultimatelauncher.settings.pages

import android.app.WallpaperManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.ui.NoticeRow
import app.ultimatelauncher.settings.ui.WarningRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.themes.Recipe
import app.ultimatelauncher.themes.ThemeWallpaper
import app.ultimatelauncher.themes.WallpaperThemes
import app.ultimatelauncher.themes.WallpaperTraits
import app.ultimatelauncher.wallpaper.WallpaperLook
import com.android.launcher3.R
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** They're still there after the user has looked at the home screen. */
private object LastIdeas {
    /** As many as there can be next to each other. */
    private const val COUNT = 4

    /** Null for the wallpaper of the phone. */
    var picture by mutableStateOf<File?>(null)
        private set
    var traits by mutableStateOf<WallpaperTraits?>(null)
        private set
    var recipes by mutableStateOf(emptyList<Recipe>())
        private set
    private var seen = 0

    /** What the ideas are made for. */
    private var source: Any? = null

    suspend fun update(context: Context, s: UltimateSettings, access: WallpaperAccess) {
        // The picture that the user has chosen stays when it's the wallpaper
        if (picture != null) return
        val new = listOf(WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM), WallpaperLook.get(context).colors, access)
        if (new == source) return
        val found = withContext(Dispatchers.Default) { WallpaperTraits.ofCurrent(context) }
        source = new
        start(s, found)
    }

    /** @return false if the picture can't be read. */
    suspend fun use(context: Context, s: UltimateSettings, chosen: Uri): Boolean {
        val (file, found) = withContext(Dispatchers.IO) { WallpaperThemes.prepare(context, chosen)?.let { it to WallpaperThemes.getTraits(it) } } ?: return false
        if (found == null) return false
        picture = file
        start(s, found)
        return true
    }

    suspend fun useCurrent(context: Context, s: UltimateSettings, access: WallpaperAccess) {
        picture = null
        source = null
        update(context, s, access)
    }

    private fun start(s: UltimateSettings, traits: WallpaperTraits) {
        this.traits = traits
        seen = 0
        showMore(s)
    }

    fun showMore(s: UltimateSettings) {
        recipes = WallpaperThemes.create(s, traits ?: return, COUNT, seen).let { all -> if (picture == null) all else all.map { it.copy(art = null) } }
        // Only three of them are visible on most phones
        seen += COUNT - 1
    }
}

/** Themes that go with the wallpaper of the user, or with a picture that could be the next one. */
@Composable
internal fun WallpaperThemesSection(s: UltimateSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val access = rememberWallpaperAccess()
    val changes = rememberWallpaperChanges()
    LaunchedEffect(changes, access) { LastIdeas.update(context, s, access) }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { chosen ->
        if (chosen != null) scope.launch { if (!LastIdeas.use(context, s, chosen)) context.tell(R.string.themes_wallpaper_error) }
    }
    val picture = LastIdeas.picture
    val names = LastIdeas.recipes.map { recipe -> recipe.setup?.let { text(it.idea.label) }.orEmpty() }
    val themes = remember(LastIdeas.recipes, names, picture) {
        LastIdeas.recipes.mapIndexed { index, recipe ->
            val theme = recipe.toTheme("wallpaper$index", names[index], s)
            // The wallpaper that's there stays, even if the launcher has drawn it
            theme.copy(wallpaper = picture?.let(ThemeWallpaper::Picture))
        }
    }
    Column(Modifier.fillMaxWidth().themeBackground()) {
        LastIdeas.traits?.let { Findings(it, isPicked = picture != null) }
        ThemeGrid(themes, areOwn = false, isOneRow = true)
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), Arrangement.spacedBy(8.dp)) {
            Button({ LastIdeas.showMore(s) }, Modifier.fillMaxWidth()) { ButtonContent(Icons.Rounded.Shuffle, text(R.string.themes_wallpaper_more)) }
            OutlinedButton({ picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth()) { ButtonContent(Icons.Rounded.Photo, text(R.string.themes_wallpaper_pick)) }
            if (picture != null) {
                OutlinedButton({ scope.launch { LastIdeas.useCurrent(context, s, access) } }, Modifier.fillMaxWidth()) { ButtonContent(Icons.Rounded.Wallpaper, text(R.string.themes_wallpaper_current)) }
            }
        }
        if (picture == null && access == WallpaperAccess.BLOCKED) {
            NoticeRow(text(R.string.themes_wallpaper_hidden), text(R.string.themes_wallpaper_hidden_description), text(R.string.glass_access_allow)) { askForAccess(context) }
        } else if (picture == null && access == WallpaperAccess.IMPOSSIBLE) {
            WarningRow(text(R.string.themes_wallpaper_live))
        }
    }
}

/** What the launcher saw in the picture. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Findings(traits: WallpaperTraits, isPicked: Boolean) = Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp), Arrangement.spacedBy(8.dp)) {
    val colors = MaterialTheme.colorScheme
    Text(text(if (isPicked) R.string.themes_wallpaper_in_picture else R.string.themes_wallpaper_in_current), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (traits.colors.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                traits.colors.forEach { Box(Modifier.size(22.dp).background(Color(it), CircleShape).border(1.dp, colors.onSurface.copy(alpha = 0.2f), CircleShape)) }
            }
        }
        val words = listOfNotNull(R.string.wallpaper_gray.takeIf { traits.colors.isEmpty() }, traits.detail?.label).map { text(it) }
        Text(words.joinToString(" · "), style = MaterialTheme.typography.labelLarge)
    }
}

/** Another number after each change of the wallpaper. */
@Composable
private fun rememberWallpaperChanges(): Int {
    val context = LocalContext.current
    var changes by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val listener = WallpaperLook.Listener { changes++ }
        WallpaperLook.get(context).addListener(listener)
        onDispose { WallpaperLook.get(context).removeListener(listener) }
    }
    return changes
}
