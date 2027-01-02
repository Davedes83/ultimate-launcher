package app.ultimatelauncher.settings.pages

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ultimatelauncher.Edition
import app.ultimatelauncher.glass.GlassTone
import app.ultimatelauncher.settings.ThemeChoice
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.NoticeRow
import app.ultimatelauncher.settings.ui.QuestionDialog
import app.ultimatelauncher.settings.ui.Sheet
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.TextDialog
import app.ultimatelauncher.settings.ui.WarningRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import app.ultimatelauncher.themes.SavedThemes
import app.ultimatelauncher.themes.Theme
import app.ultimatelauncher.themes.ThemeChanger
import app.ultimatelauncher.themes.effect.ThemeEffect
import app.ultimatelauncher.themes.isDark
import app.ultimatelauncher.themes.withMode
import com.android.launcher3.R
import java.io.IOException
import kotlinx.coroutines.launch

private const val TAG = "ThemeSheet"

/** Android has no type for these files. With another one, some apps change the end of the name. */
private const val FILE_TYPE = "application/octet-stream"

/** What a theme looks like, with what the user can do with it. [isOwn] is true if it's one of the saved ones. */
@Composable
internal fun ThemeSheet(chosen: Theme, isOwn: Boolean, onDismiss: () -> Unit) = Sheet(chosen.name, onDismiss, isWholeAtOnce = true) { close ->
    val context = LocalContext.current
    val s = ultimateSettings()
    var mode by remember { mutableStateOf(chosen.look[s.launcherTheme]) }
    val theme = remember(chosen, mode) { if (mode == chosen.look[s.launcherTheme]) chosen else chosen.withMode(s, mode) }
    val scope = rememberCoroutineScope()
    val saved = SavedThemes.get(context)
    var withWallpaper by remember { mutableStateOf(true) }
    var isWorking by remember { mutableStateOf(false) }
    val view = LocalView.current
    DisposableEffect(view) {
        ThemeEffect.onSheet((view.parent as? DialogWindowProvider)?.window)
        onDispose { ThemeEffect.onSheet(null) }
    }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ModeChoice(theme, s, mode) { mode = it }
        if (isOwn) OwnThemeActions(chosen, close)
        val hasWallpaper = theme.wallpaper != null
        val needsPack = remember(theme) { ThemeChanger.needsIconPack(context, theme.look) }
        if (hasWallpaper || needsPack) {
            CardGroup {
                if (needsPack) WarningRow(text(R.string.theme_needs_icon_pack, theme.iconPack ?: text(R.string.icon_pack)))
                if (hasWallpaper) SwitchRow(text(R.string.theme_with_wallpaper), withWallpaper, { withWallpaper = it }, summary = text(R.string.theme_with_wallpaper_description))
                val withLockScreen by s.themeLockScreen.asState()
                if (hasWallpaper && withWallpaper) SwitchRow(text(R.string.theme_lock_screen), withLockScreen, s.themeLockScreen::set, summary = text(R.string.theme_lock_screen_description))
                val before by saved.before.collectAsStateWithLifecycle()
                // Looked up again when the user comes back from the settings of Android
                val access = rememberWallpaperAccess()
                if (hasWallpaper && withWallpaper && before?.wallpaper == null && (access != WallpaperAccess.ALLOWED || !saved.canKeepWallpaper())) {
                    if (access == WallpaperAccess.BLOCKED) {
                        WallpaperNotice(text(R.string.theme_wallpaper_lost), text(R.string.theme_wallpaper_blocked))
                    } else {
                        WarningRow(text(R.string.theme_wallpaper_live))
                    }
                } else if (hasWallpaper && withWallpaper && withLockScreen && !rememberCanKeepLockScreen() && before?.lockPicture == null) {
                    if (Edition.isPlay) {
                        WarningRow(text(R.string.theme_lock_screen_lost))
                    } else {
                        NoticeRow(text(R.string.theme_lock_screen_lost), text(R.string.theme_wallpaper_blocked), text(R.string.glass_access_allow)) { askForAccess(context) }
                    }
                }
            }
        }
        Button(
            onClick = {
                isWorking = true
                scope.launch {
                    if (ThemeEffect.isWanted(context)) ThemeEffect.apply(context, theme, withWallpaper, onDismiss).join() else context.tell(ThemeChanger.apply(context, theme, withWallpaper).text)
                    close()
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            enabled = !isWorking,
        ) {
            // Not something that turns: the phone is too busy for that, and the effect has only a picture of it
            Text(text(if (isWorking) R.string.theme_applying else R.string.theme_apply))
        }
    }
}

/** Both versions of the [theme], and whether it changes between them together with the phone. */
@Composable
private fun ModeChoice(theme: Theme, s: UltimateSettings, mode: String, onChoose: (String) -> Unit) {
    val context = LocalContext.current
    Row(Modifier.selectableGroup(), Arrangement.spacedBy(16.dp)) {
        listOf(ThemeChoice.LIGHT to R.string.theme_light, ThemeChoice.DARK to R.string.theme_dark).forEach { (version, label) ->
            val isDark = version == ThemeChoice.DARK
            val isUsed = mode == ThemeChoice.SYSTEM || mode == version
            Column(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.large)
                    .selectable(isUsed, role = Role.RadioButton) { onChoose(version) }
                    .alpha(if (isUsed) 1f else 0.4f)
                    .padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemePicture(remember(theme) { theme.withMode(s, version) }, 146.dp, corners = 20, isPhoneDark = isDark)
                Text(text(label), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    CardGroup {
        SwitchRow(
            title = text(R.string.theme_follows_phone),
            isOn = mode == ThemeChoice.SYSTEM,
            onChange = {
                onChoose(
                    if (it) {
                        ThemeChoice.SYSTEM
                    } else if (theme.isDark(s, GlassTone.isPhoneDark(context))) {
                        ThemeChoice.DARK
                    } else {
                        ThemeChoice.LIGHT
                    },
                )
            },
            summary = text(R.string.theme_follows_phone_description),
        )
    }
}

@Composable
private fun OwnThemeActions(theme: Theme, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved = SavedThemes.get(context)
    var isRenaming by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    val chooseFile = rememberLauncherForActivityResult(CreateDocument(FILE_TYPE)) { target ->
        if (target != null) scope.launch { if (context.writeTheme(theme, target)) context.tell(R.string.theme_saved_to_file) }
    }
    Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        SheetButton(Icons.Rounded.Share, R.string.theme_share) { scope.launch { context.shareTheme(theme) } }
        SheetButton(Icons.Rounded.SaveAlt, R.string.theme_save_file) {
            try {
                chooseFile.launch(theme.fileName)
            } catch (_: ActivityNotFoundException) {
                context.tell(R.string.theme_file_error)
            }
        }
        SheetButton(Icons.Rounded.DriveFileRenameOutline, R.string.theme_rename) { isRenaming = true }
        SheetButton(Icons.Rounded.Delete, R.string.delete_label) { isDeleting = true }
    }
    if (isRenaming) {
        NameDialog(text(R.string.theme_rename), theme.name, { isRenaming = false }) { name ->
            scope.launch {
                context.trySaving { saved.rename(theme, name) }
                close()
            }
        }
    }
    if (isDeleting) {
        QuestionDialog(
            title = text(R.string.theme_delete_question, theme.name),
            question = text(R.string.theme_delete_description),
            onDismiss = { isDeleting = false },
            onConfirm = {
                scope.launch {
                    saved.delete(theme)
                    close()
                }
            },
            confirmLabel = text(R.string.delete_label),
        )
    }
}

@Composable
private fun RowScope.SheetButton(icon: ImageVector, @StringRes label: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, Modifier.size(24.dp), colors.primary)
        Text(text(label), style = MaterialTheme.typography.labelMedium, color = colors.onSurface, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun NameDialog(title: String, name: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) = TextDialog(
    title = title,
    value = name,
    onDismiss = onDismiss,
    onConfirm = { onConfirm(SavedThemes.cleanName(it)) },
    isValid = { SavedThemes.cleanName(it).isNotEmpty() },
)

// Files

/** Not every phone can have all characters in the name of a file. */
private val Theme.fileName get() = "${name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { "Theme" }}.${SavedThemes.FILE_EXTENSION}"

internal suspend fun Context.shareTheme(theme: Theme) {
    val file = makeFileToShare(theme.fileName)
    if (writeTheme(theme, Uri.fromFile(file))) share(file, FILE_TYPE)
}

private suspend fun Context.writeTheme(theme: Theme, target: Uri): Boolean = try {
    val output = contentResolver.openOutputStream(target) ?: throw IOException("Can't write to $target")
    SavedThemes.get(this).export(theme, output)
    true
} catch (e: IOException) {
    Log.e(TAG, "Can't save the theme", e)
    tell(R.string.theme_file_error)
    false
} catch (e: SecurityException) {
    Log.e(TAG, "Can't save the theme", e)
    tell(R.string.theme_file_error)
    false
}
