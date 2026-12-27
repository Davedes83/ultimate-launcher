package app.ultimatelauncher.settings.pages

import android.text.format.DateUtils
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.backup.LayoutHistory
import app.ultimatelauncher.presets.PresetPart
import app.ultimatelauncher.presets.Presets
import app.ultimatelauncher.presets.Welcome
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.Badge
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.Header
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import app.ultimatelauncher.themes.ThemeResult
import app.ultimatelauncher.util.Restart
import com.android.launcher3.R
import kotlinx.coroutines.launch

/** Sets up the whole launcher at once, with a way back. */
@Composable
fun QuickSetupPage() {
    val context = LocalContext.current
    val navigation = LocalNavigation.current
    val s = ultimateSettings()
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { Presets.all.size }
    // Somebody who chose a grid knows where everything is
    var parts by rememberSaveable { mutableStateOf(if (s.workspaceColumns.isSet) PresetPart.entries.toSet() - PresetPart.GRID else PresetPart.entries.toSet()) }
    var isWorking by remember { mutableStateOf(false) }
    val before by produceState<LayoutHistory.Version?>(null, isWorking) { value = Presets.findBefore(context) }

    fun use() {
        isWorking = true
        scope.launch {
            val result = Presets.use(context, Presets.all[pager.currentPage], parts)
            context.tell(if (result == ThemeResult.DONE) R.string.preset_done else result.text)
            isWorking = false
        }
    }

    fun goBack(version: LayoutHistory.Version) {
        isWorking = true
        scope.launch {
            if (Presets.goBack(context, version)) Restart.start(context)
            context.tell(R.string.backup_restore_error)
            isWorking = false
        }
    }

    PageFrame(
        header = Header(text(Sections.quickSetup.title), text(Sections.quickSetup.summary), { Badge(Sections.quickSetup.symbol) }),
        bottomBar = {
            Button(::use, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), enabled = !isWorking) {
                if (isWorking) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(text(R.string.preset_use))
            }
        },
    ) {
        before?.let { version ->
            CardGroup {
                ActionRow(
                    title = text(R.string.preset_undo),
                    onClick = { goBack(version) },
                    summary = text(R.string.preset_undo_description, DateUtils.formatDateTime(context, version.time, TIME_FORMAT)),
                    question = text(R.string.preset_undo_question),
                    isEnabled = !isWorking,
                )
            }
        }
        PresetChooser(pager, Modifier.padding(top = 4.dp))
        CardGroup(title = text(R.string.preset_parts), footer = text(R.string.preset_parts_footer)) {
            @Composable
            fun part(part: PresetPart, title: Int, summary: Int, isEnabled: Boolean = true) = SwitchRow(
                title = text(title),
                isOn = part in parts && isEnabled,
                onChange = { parts = if (it) parts + part else parts - part },
                summary = text(summary),
                isEnabled = isEnabled,
            )
            part(PresetPart.LOOK, R.string.preset_part_look, R.string.preset_part_look_description)
            part(PresetPart.WALLPAPER, R.string.preset_part_wallpaper, R.string.preset_part_wallpaper_description, isEnabled = PresetPart.LOOK in parts)
            if (Presets.canChangeGrid) part(PresetPart.GRID, R.string.preset_part_grid, R.string.preset_part_grid_description)
            part(PresetPart.GESTURES, R.string.preset_part_gestures, R.string.preset_part_gestures_description)
        }
        CardGroup {
            ActionRow(
                title = text(R.string.welcome_again),
                onClick = {
                    Welcome.begin(context, hasHomeScreen = true)
                    navigation.navigate(Route.Welcome)
                },
                summary = text(R.string.welcome_again_description),
            )
        }
    }
}

private const val TIME_FORMAT = DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL
