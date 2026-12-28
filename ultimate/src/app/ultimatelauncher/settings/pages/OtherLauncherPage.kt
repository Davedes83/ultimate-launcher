package app.ultimatelauncher.settings.pages

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

/** Tells how to bring the home screen of another launcher along. */
@Composable
fun OtherLauncherPage() {
    val chooseBackup = rememberBackupOpener()
    PageFrame(
        title = text(R.string.other_launcher_restore),
        bottomBar = {
            Button(chooseBackup, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) { Text(text(R.string.other_launcher_choose)) }
        },
    ) {
        InstalledLaunchers()
        CardGroup(title = text(R.string.other_launcher_from_backup), footer = text(R.string.other_launcher_what)) {
            SettingRow(text(R.string.other_launcher_create), summary = text(R.string.other_launcher_create_description))
            SettingRow(text(R.string.other_launcher_choose), summary = text(R.string.other_launcher_choose_description))
        }
        CardGroup(title = text(R.string.other_launcher_works_with)) {
            SettingRow("Nova Launcher", summary = text(R.string.other_launcher_nova))
            SettingRow(text(R.string.other_launcher_others), summary = text(R.string.other_launcher_others_description))
        }
    }
}
