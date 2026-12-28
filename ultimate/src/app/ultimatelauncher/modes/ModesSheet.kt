package app.ultimatelauncher.modes

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.sheets.HomeSheet
import app.ultimatelauncher.sheets.SheetBody
import com.android.launcher3.R
import kotlinx.coroutines.launch

/** Lets the user choose a mode on the home screen. */
object ModesSheet {

    fun show(launcher: HomeActivity) {
        val modes = LayoutModes.getInstance(launcher)
        HomeSheet.show(launcher) {
            val state by modes.state.collectAsState()
            SheetBody(
                title = text(R.string.modes_label),
                buttons = {
                    OutlinedButton({
                        close()
                        launcher.startActivity(SettingsActivity.createIntent(launcher, Route.Modes))
                    }) { Text(text(R.string.modes_edit)) }
                },
            ) {
                CardGroup {
                    state.modes.forEach { mode ->
                        SettingRow(
                            title = mode.name,
                            end = if (mode.id == state.currentId) ({ Icon(Icons.Rounded.Check, text(R.string.mode_in_use), tint = MaterialTheme.colorScheme.primary) }) else null,
                            onClick = {
                                close()
                                ModesScope.launch { modes.switchTo(mode.id) }
                            },
                        )
                    }
                }
            }
        }
    }
}
