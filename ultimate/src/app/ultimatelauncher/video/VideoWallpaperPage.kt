package app.ultimatelauncher.video

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ultimatelauncher.modes.LayoutModes
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.ChoiceRow
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lets the user choose a video and set it as the wallpaper. */
@Composable
fun VideoWallpaperPage() {
    val context = LocalContext.current
    val prefs = ultimateSettings()
    val scope = rememberCoroutineScope()
    val changes by VideoWallpaper.changes.collectAsState()
    var resumes by remember { mutableIntStateOf(0) }
    var isCopying by remember { mutableStateOf(false) }
    val hasVideo = remember(changes) { VideoWallpaper.exists(context) }
    val isInUse = remember(changes, resumes) { VideoWallpaper.isInUse(context) }
    val frame by produceState<ImageBitmap?>(null, changes) {
        value = withContext(Dispatchers.IO) { VideoWallpaper.loadFrame(context)?.asImageBitmap() }
    }
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose { }
    }

    fun setAsWallpaper() {
        try {
            context.startActivity(VideoWallpaper.createSetIntent(context))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.video_wallpaper_not_supported, Toast.LENGTH_LONG).show()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { video ->
        if (video == null) return@rememberLauncherForActivityResult
        isCopying = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { VideoWallpaper.save(context, video) }
            isCopying = false
            when (result) {
                VideoWallpaper.SaveResult.SAVED -> if (!VideoWallpaper.isInUse(context)) setAsWallpaper()
                VideoWallpaper.SaveResult.NOT_PLAYABLE -> Toast.makeText(context, R.string.video_wallpaper_not_playable, Toast.LENGTH_LONG).show()
                VideoWallpaper.SaveResult.NO_SPACE -> Toast.makeText(context, R.string.video_wallpaper_no_space, Toast.LENGTH_LONG).show()
            }
        }
    }

    PageFrame(title = stringResource(R.string.video_wallpaper_label)) {
        frame?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth()
                    .padding(bottom = 16.dp)
                    .height(280.dp)
                    .clip(MaterialTheme.shapes.extraLarge),
            )
        }
        CardGroup {
            SettingRow(
                title = { Text(text = stringResource(if (hasVideo) R.string.video_wallpaper_choose_other else R.string.video_wallpaper_choose)) },
                summary = if (isCopying) ({ Text(text = stringResource(R.string.video_wallpaper_copying)) }) else null,
                isEnabled = !isCopying,
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                end = if (isCopying) ({ CircularProgressIndicator() }) else null,
            )
            if (hasVideo) {
                SettingRow(
                    title = { Text(text = stringResource(R.string.video_wallpaper_set)) },
                    summary = if (isInUse) ({ Text(text = stringResource(R.string.video_wallpaper_in_use)) }) else null,
                    isEnabled = !isCopying,
                    onClick = ::setAsWallpaper,
                )
            }
        }
        if (hasVideo) {
            CardGroup {
                ChoiceRow(
                    setting = prefs.videoPlayMode,
                    options = VideoPlayMode.entries.map { Option(it) { stringResource(it.label) } },
                    title = stringResource(R.string.video_wallpaper_play),
                )
                SwitchRow(
                    setting = prefs.videoSavesPower,
                    title = stringResource(R.string.video_wallpaper_save_power),
                    summary = stringResource(R.string.video_wallpaper_save_power_description),
                )
            }
        }
        Hint(R.string.video_wallpaper_hint)
        val modes by LayoutModes.getInstance(context).state.collectAsState()
        if (modes.modes.any { it.hasWallpaper }) Hint(R.string.video_wallpaper_modes)
    }
}

@Composable
private fun Hint(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
    )
}
