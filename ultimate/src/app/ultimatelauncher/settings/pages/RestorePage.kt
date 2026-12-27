package app.ultimatelauncher.settings.pages

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.text.format.DateUtils
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.ultimatelauncher.backup.Backup
import app.ultimatelauncher.backup.BackupInfo
import app.ultimatelauncher.backup.BackupPart
import app.ultimatelauncher.backup.LayoutHistory
import app.ultimatelauncher.backup.LayoutSummary
import app.ultimatelauncher.backup.Restorer
import app.ultimatelauncher.copying.ScreenCopy
import app.ultimatelauncher.presets.Welcome
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.util.Restart
import app.ultimatelauncher.video.VideoWallpaper
import com.android.launcher3.R
import java.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val TAG = "RestorePage"

/** The names of more missing apps would fill the whole page. */
private const val SHOWN_NAMES = 30

/** The address of a file has characters that a route can't have. */
internal fun makeRestoreRoute(source: Uri) = Route.Restore(Base64.getUrlEncoder().encodeToString(source.toString().toByteArray()))

/** Returns what lets the user choose a backup and opens the page for it. */
@Composable
internal fun rememberBackupOpener(): () -> Unit {
    val context = LocalContext.current
    val navigation = LocalNavigation.current
    val chooseFile = rememberLauncherForActivityResult(OpenDocument()) { source ->
        if (source != null) navigation.navigate(makeRestoreRoute(source))
    }
    return {
        try {
            // Android doesn't know the type of a backup, and calls it something else in each app
            chooseFile.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            context.tell(R.string.backup_restore_error)
        }
    }
}

/** Shows what is in a backup and brings it back. */
@Composable
fun RestorePage(route: Route.Restore) {
    val context = LocalContext.current
    val navigation = LocalNavigation.current
    val source = remember(route) { String(Base64.getUrlDecoder().decode(route.source)).toUri() }
    val backup by produceState<Result<Backup>?>(null, source) {
        value = try {
            Result.success(Backup.open(context.applicationContext, source))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The app that has the file can throw everything
            Log.e(TAG, "Can't open the backup", e)
            Result.failure(e)
        }
    }
    backup?.onSuccess { Contents(it) }?.onFailure { error ->
        LaunchedEffect(Unit) {
            context.tell(if (error is BackupInfo.TooNewException) R.string.backup_too_new else R.string.backup_unreadable)
            navigation.popBackStack()
        }
    }
    if (backup == null) {
        PageFrame(text(R.string.restore_backup), isScrollable = false) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        }
    }
}

@Composable
private fun Contents(backup: Backup) {
    val context = LocalContext.current
    val navigation = LocalNavigation.current
    val scope = rememberCoroutineScope()
    val hasWallpaper = backup.wallpaper != null || backup.hasVideo
    var wantsHome by rememberSaveable { mutableStateOf(backup.layout != null) }
    var wantsWallpaper by rememberSaveable { mutableStateOf(hasWallpaper) }
    var keepsMissingApps by rememberSaveable { mutableStateOf(true) }
    var isRestoring by remember { mutableStateOf(false) }

    fun finish() {
        if (wantsHome) {
            Welcome.onRestored(context)
            Restart.start(context)
        } else {
            context.tell(R.string.backup_restore_success)
            navigation.popBackStack()
        }
    }

    // Android asks the user before a video becomes the wallpaper
    val setVideo = rememberLauncherForActivityResult(StartActivityForResult()) { finish() }
    val parts = setOfNotNull(BackupPart.HOME.takeIf { wantsHome }, BackupPart.WALLPAPER.takeIf { wantsWallpaper })

    fun restore() {
        isRestoring = true
        scope.launch {
            try {
                if (wantsHome) LayoutHistory.getInstance(context).saveBefore(LayoutHistory.Reason.RESTORE)
                Restorer.prepare(context.applicationContext, backup, parts, keepsMissingApps)
                if (wantsWallpaper && backup.hasVideo && !VideoWallpaper.isInUse(context)) {
                    try {
                        setVideo.launch(VideoWallpaper.createSetIntent(context))
                    } catch (_: ActivityNotFoundException) {
                        finish()
                    }
                } else {
                    finish()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Can't restore the backup", e)
                context.tell(R.string.backup_restore_error)
                isRestoring = false
            }
        }
    }
    BackHandler(isRestoring) {}

    PageFrame(
        title = text(if (backup.isFromOther) R.string.other_launcher_restore else R.string.restore_backup),
        bottomBar = {
            Button(::restore, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), enabled = parts.isNotEmpty() && !isRestoring) {
                Text(text(if (isRestoring) R.string.backup_restoring else R.string.action_restore))
            }
        },
    ) {
        if (backup.picture != null || backup.wallpaper != null) {
            BackupPicture(backup.picture.takeIf { wantsHome }, backup.info.needsDarkText, isLoading = isRestoring) {
                val wallpaper = backup.wallpaper
                if (wallpaper != null && wantsWallpaper) Image(wallpaper.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        CardGroup {
            SettingRow(
                title = when {
                    !backup.isFromOther -> describeTime(context, backup.info.time)
                    backup.launcher != null -> text(R.string.backup_from, backup.launcher)
                    else -> text(R.string.backup_from_other)
                },
                summary = listOfNotNull(describeOrigin(backup.info), backup.layout?.let { describe(it) }).joinToString("\n").ifEmpty { null },
            )
        }
        CardGroup(title = text(R.string.what_to_restore), footer = if (wantsHome) text(R.string.backup_restore_undo) else null) {
            if (backup.isFromOther) {
                SwitchRow(text(R.string.backup_part_other), wantsHome, { wantsHome = it }, summary = text(R.string.backup_part_other_description))
            } else {
                SwitchRow(text(R.string.backup_part_home), wantsHome, { wantsHome = it }, summary = text(R.string.restore_part_home_description), isEnabled = backup.layout != null)
                SwitchRow(
                    title = text(R.string.backup_content_wallpaper),
                    isOn = wantsWallpaper,
                    onChange = { wantsWallpaper = it },
                    summary = if (hasWallpaper) null else text(R.string.backup_without_wallpaper),
                    isEnabled = hasWallpaper,
                )
            }
        }
        val missingApps = backup.layout?.missingApps.orEmpty()
        if (missingApps.isNotEmpty() && wantsHome) {
            CardGroup {
                SwitchRow(
                    title = pluralStringResource(R.plurals.backup_missing_apps, missingApps.size, missingApps.size),
                    isOn = keepsMissingApps,
                    onChange = { keepsMissingApps = it },
                    summary = missingApps.joinToString(limit = SHOWN_NAMES, truncated = "\u2026") + "\n" + text(R.string.backup_missing_apps_description),
                )
            }
        }
        if (ScreenCopy.isCopy(context, backup.source)) CopyReport()
    }
}

@Composable
private fun describeTime(context: Context, time: Long): String {
    if (time <= 0) return text(R.string.backup_unknown_time)
    return DateUtils.formatDateTime(context, time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_SHOW_TIME)
}

@Composable
private fun describeOrigin(info: BackupInfo): String? = when {
    info.phone.isEmpty() -> null
    info.app.isEmpty() -> info.phone
    else -> text(R.string.backup_origin, info.phone, info.app)
}

@Composable
private fun describe(layout: LayoutSummary) = listOf(
    R.plurals.backup_pages to layout.pages,
    R.plurals.backup_apps to layout.apps,
    R.plurals.backup_folders to layout.folders,
    R.plurals.backup_widgets to layout.widgets,
).filter { (_, count) -> count > 0 }.map { (text, count) -> pluralStringResource(text, count, count) }.joinToString(" • ")
