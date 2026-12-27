package app.ultimatelauncher.settings.pages

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.grid.HomeGrid
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.HomeScreenPreview
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.SliderRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.R

/** The number of columns and rows, with a preview. It's only changed with the button, because that can move icons. */
@Composable
fun GridPage() {
    val context = LocalContext.current
    val navigation = LocalNavigation.current
    val s = ultimateSettings()
    val isFoldable = InvariantDeviceProfile.deviceType == InvariantDeviceProfile.TYPE_MULTI_DISPLAY
    val sizes = 3..if (s.workspaceIncreaseMaxGridSize.value) 20 else 10
    var columns by rememberSaveable { mutableIntStateOf(s.workspaceColumns.value) }
    var rows by rememberSaveable { mutableIntStateOf(s.workspaceRows.value) }
    var dock by rememberSaveable { mutableIntStateOf(s.hotseatColumns.value) }
    var unfoldedDock by rememberSaveable { mutableIntStateOf(maxOf(s.hotseatColumnsUnfolded.value, s.hotseatColumns.value)) }
    val profile = remember(columns, rows, dock, unfoldedDock) {
        InvariantDeviceProfile(context, HomeGrid(rows, columns, dock), unfoldedDock.takeIf { isFoldable })
    }

    val isChanged = columns != s.workspaceColumns.value || rows != s.workspaceRows.value || dock != s.hotseatColumns.value ||
        (isFoldable && unfoldedDock != s.hotseatColumnsUnfolded.value)

    fun apply() {
        s.workspaceColumns.set(columns)
        s.workspaceRows.set(rows)
        s.hotseatColumns.set(dock)
        if (isFoldable) s.hotseatColumnsUnfolded.set(unfoldedDock)
        InvariantDeviceProfile.INSTANCE.get(context).onPreferencesChanged(context)
        navigation.popBackStack()
    }

    val preview = @Composable { modifier: Modifier ->
        Box(modifier.padding(16.dp), Alignment.Center) { HomeScreenPreview(profile) }
    }
    val sliders = @Composable { modifier: Modifier ->
        Column(modifier.verticalScroll(rememberScrollState())) {
            CardGroup(title = if (isFoldable) text(R.string.when_folded_label) else null) {
                SliderRow(text(R.string.columns), columns, sizes) { columns = it }
                SliderRow(text(R.string.rows), rows, sizes) { rows = it }
                SliderRow(text(R.string.dock_icons), dock, sizes) {
                    dock = it
                    unfoldedDock = maxOf(unfoldedDock, it)
                }
            }
            if (isFoldable) {
                CardGroup(title = text(R.string.when_unfolded_label), footer = text(R.string.unfolded_grid_description)) {
                    SettingRow(text(R.string.grid), summary = text(R.string.x_by_y, columns * 2, rows))
                    if (dock < sizes.last) SliderRow(text(R.string.dock_icons), unfoldedDock, dock..sizes.last) { unfoldedDock = it }
                }
            }
        }
    }
    PageFrame(
        title = text(R.string.home_screen_grid),
        bottomBar = {
            Button(::apply, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), enabled = isChanged) {
                Text(text(R.string.action_apply))
            }
        },
        isScrollable = false,
    ) {
        if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT) {
            preview(Modifier.weight(1f).fillMaxWidth())
            sliders(if (isFoldable) Modifier.weight(1f) else Modifier)
        } else {
            Row(Modifier.fillMaxSize()) {
                preview(Modifier.weight(1f))
                sliders(Modifier.weight(1f))
            }
        }
    }
}
