package app.ultimatelauncher.settings.pages

import android.annotation.SuppressLint
import android.app.Activity
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ultimatelauncher.Edition
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.GroupBuilder
import app.ultimatelauncher.settings.ui.NoticeRow
import app.ultimatelauncher.settings.ui.QuestionDialog
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.util.ResultActivity
import app.ultimatelauncher.video.VideoWallpaper
import app.ultimatelauncher.wallpaper.LockScreenWallpaper
import app.ultimatelauncher.wallpaper.OwnWallpaper
import app.ultimatelauncher.wallpaper.WallpaperPicture
import com.android.launcher3.R
import com.android.launcher3.Utilities
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Whether the launcher can see the wallpaper, which glass has to blur and bend. */
internal enum class WallpaperAccess {
    ALLOWED,

    /** The user can allow it. */
    BLOCKED,

    /** The wallpaper is a live one of another app, which nobody else can see. */
    IMPOSSIBLE,
}

@Composable
internal fun rememberWallpaperAccess(): WallpaperAccess {
    val context = LocalContext.current
    val picks by WallpaperPick.count.collectAsStateWithLifecycle()
    var access by remember(picks) { mutableStateOf(findAccess(context)) }
    // The user may come back from the settings of Android
    LifecycleResumeEffect(Unit) {
        access = findAccess(context)
        onPauseOrDispose { }
    }
    return access
}

private fun findAccess(context: Context) = when {
    VideoWallpaper.isInUse(context) -> WallpaperAccess.ALLOWED
    WallpaperManager.getInstance(context).wallpaperInfo != null -> WallpaperAccess.IMPOSSIBLE
    WallpaperPicture.canRead(context) -> WallpaperAccess.ALLOWED
    else -> WallpaperAccess.BLOCKED
}

/** Whether there's a way back to the wallpaper of the lock screen after a theme with another one. */
@Composable
internal fun rememberCanKeepLockScreen(): Boolean {
    val context = LocalContext.current
    var canKeep by remember { mutableStateOf(LockScreenWallpaper.canKeep(context)) }
    LifecycleResumeEffect(Unit) {
        canKeep = LockScreenWallpaper.canKeep(context)
        onPauseOrDispose { }
    }
    return canKeep
}

/** Explains why glass that [isInUse] doesn't look as it should, with a button that changes it if there's a way. */
internal fun GroupBuilder.wallpaperAccess(isInUse: Condition) = wallpaperAccess(R.string.glass_access, R.string.glass_access_description, R.string.glass_live_wallpaper, isInUse)

/** The same for anything else. The text [ifLive] is for a wallpaper that nobody can allow the launcher to see. */
internal fun GroupBuilder.wallpaperAccess(@StringRes title: Int, @StringRes summary: Int, @StringRes ifLive: Int, isInUse: Condition) {
    custom(title, summary, { isInUse() && rememberWallpaperAccess() == WallpaperAccess.BLOCKED }) {
        WallpaperNotice(text(title), text(summary))
    }
    warning(ifLive) { isInUse() && rememberWallpaperAccess() == WallpaperAccess.IMPOSSIBLE }
}

/** Returns what to call after the user chose a kind of glass. It asks for the access if that is missing. */
@Composable
internal fun rememberAccessQuestion(): (GlassKind?) -> Unit {
    val context = LocalContext.current
    val access = rememberWallpaperAccess()
    var isAsking by rememberSaveable { mutableStateOf(false) }
    if (isAsking) {
        QuestionDialog(
            title = text(R.string.glass_access_question),
            question = if (Edition.isPlay) text(R.string.wallpaper_pick_description) else text(R.string.glass_access_steps, text(R.string.derived_app_name)),
            onDismiss = { isAsking = false },
            onConfirm = { askForAccess(context) },
            confirmLabel = text(if (Edition.isPlay) R.string.themes_wallpaper_pick else R.string.open_permission_settings),
        )
    }
    return { kind -> if (kind?.needsWallpaper == true && access == WallpaperAccess.BLOCKED) isAsking = true }
}

/** Says that the launcher can't see the wallpaper, with a button that changes it. */
@Composable
internal fun WallpaperNotice(title: String, summary: String) {
    val context = LocalContext.current
    if (Edition.isPlay) {
        NoticeRow(title, text(R.string.wallpaper_pick_description), text(R.string.themes_wallpaper_pick)) { askForAccess(context) }
    } else {
        NoticeRow(title, summary, text(R.string.glass_access_allow)) { askForAccess(context) }
    }
}

/** Android only shows the wallpaper to apps that may use all files, or that have set it themselves. */
@SuppressLint("InlinedApi") // It's checked
internal fun askForAccess(context: Context) {
    if (Edition.isPlay) return WallpaperPick.start(context)
    val app = "package:${context.packageName}".toUri()
    val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)
    if (!Utilities.ATLEAST_R) return context.startActivity(details)
    try {
        context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, app))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(details)
    }
}

/** The user chooses a picture, and the launcher makes it the wallpaper. Then it knows what the wallpaper looks like. */
private object WallpaperPick {
    private val scope = MainScope()

    /** Goes up with each new wallpaper. */
    val count = MutableStateFlow(0)

    fun start(context: Context) {
        val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.firstNotNullOfOrNull { it as? Activity } ?: return
        val app = context.applicationContext
        val picker = PickVisualMedia().createIntent(app, PickVisualMediaRequest(PickVisualMedia.ImageOnly))
        scope.launch {
            val picture = ResultActivity.open(activity, picker).data?.data ?: return@launch
            try {
                withContext(Dispatchers.IO) {
                    val input = app.contentResolver.openInputStream(picture) ?: throw IOException("No picture")
                    input.use { OwnWallpaper.set(app) { output -> it.copyTo(output) } }
                }
                count.value++
            } catch (e: Exception) {
                Log.w("WallpaperPick", "Can't use the picture", e)
                Toast.makeText(app, R.string.themes_wallpaper_error, Toast.LENGTH_LONG).show()
            }
        }
    }
}
