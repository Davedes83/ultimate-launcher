package app.ultimatelauncher.settings.pages

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ultimatelauncher.search.FileAccess
import app.ultimatelauncher.search.FileAccess.Pictures
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.LinkSwitchRow
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.rememberPermission
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

internal fun filesPage(s: UltimateSettings, context: Context) = page(R.string.search_pref_result_files_title) {
    val files = FileAccess.of(context)
    val hasAccess: Condition = { files.collectAsStateWithLifecycle().value.isAny }
    // With access to all files the other permissions aren't needed
    val findsAll: Condition = {
        s.searchResultAllFiles.asState().value && files.collectAsStateWithLifecycle().value.everything
    }
    group {
        custom(R.string.search_pref_result_files_title) {
            SwitchRow(text(R.string.search_pref_result_files_title), s.searchResultFilesToggle.asState().value, { setFindsFiles(s, context, it) }, summary = text(R.string.search_pref_result_files_description), isEnabled = hasAccess())
        }
        slider(s.maxFileResultCount, R.string.max_file_result_count_title, 3..10, summary = R.string.max_results_description, isVisible = { hasAccess() && s.searchResultFilesToggle.asState().value })
    }
    group(R.string.search_pref_files_search_on) {
        custom(R.string.search_pref_result_all_files_title, isVisible = { FileAccess.canAskForEverything }) {
            LifecycleResumeEffect(Unit) {
                FileAccess.check(context)
                onPauseOrDispose { }
            }
            val app = LocalContext.current
            val permission = rememberPermission(Manifest.permission.READ_EXTERNAL_STORAGE) { FileAccess.check(context) }
            FileSwitch(R.string.search_pref_result_all_files_title, R.string.search_all_files_description, s.searchResultAllFiles, files.collectAsStateWithLifecycle().value.everything) {
                s.searchResultFilesToggle.set(true)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) app.askForAllFiles() else permission.ask()
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            custom(R.string.search_pref_result_visual_media_title) {
                val permission = rememberPermission(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO) { FileAccess.check(context) }
                val pictures = files.collectAsStateWithLifecycle().value.pictures
                FileSwitch(R.string.search_pref_result_visual_media_title, R.string.search_photos_description, s.searchResultVisualMedia, pictures != Pictures.NONE, findsAll(), hasOnlyChosen = pictures == Pictures.CHOSEN) {
                    s.searchResultFilesToggle.set(true)
                    permission.ask()
                }
            }
            custom(R.string.search_pref_result_audio_media_title) {
                val permission = rememberPermission(Manifest.permission.READ_MEDIA_AUDIO) { FileAccess.check(context) }
                FileSwitch(R.string.search_pref_result_audio_media_title, R.string.search_music_description, s.searchResultAudio, files.collectAsStateWithLifecycle().value.sound, findsAll()) {
                    s.searchResultFilesToggle.set(true)
                    permission.ask()
                }
            }
        }
    }
}

/** If no kind of files is chosen yet, it chooses those that the launcher may read, because otherwise nothing would be found. */
internal fun setFindsFiles(s: UltimateSettings, context: Context, isOn: Boolean) {
    s.searchResultFilesToggle.set(isOn)
    if (!isOn || s.searchResultAllFiles.value || s.searchResultVisualMedia.value || s.searchResultAudio.value) return
    val access = FileAccess.of(context).value
    if (access.everything) {
        s.searchResultAllFiles.set(true)
    } else {
        s.searchResultVisualMedia.set(access.pictures != Pictures.NONE)
        s.searchResultAudio.set(access.sound)
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun Context.askForAllFiles() = startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", packageName, null)))

/** A kind of files that the search finds. It's always on while [isIncluded] in all files. */
@Composable
private fun FileSwitch(@StringRes title: Int, @StringRes summary: Int, setting: Setting<Boolean>, isAllowed: Boolean, isIncluded: Boolean = false, hasOnlyChosen: Boolean = false, ask: () -> Unit) {
    val isOn = setting.asState().value
    when {
        isIncluded -> SwitchRow(text(title), true, {}, summary = text(R.string.search_in_all_files), isEnabled = false)

        // The user only allowed some photos, and can choose others
        hasOnlyChosen -> LinkSwitchRow(text(title), isOn, setting::set, ask, summary = text(R.string.permissions_photos_videos_manage_selected))

        isAllowed -> SwitchRow(text(title), isOn, setting::set, summary = text(summary))

        else -> SwitchRow(
            title = text(title),
            isOn = false,
            onChange = {
                setting.set(true)
                ask()
            },
            summary = text(R.string.permissions_needed),
        )
    }
}
