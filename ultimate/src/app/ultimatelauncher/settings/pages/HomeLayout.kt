package app.ultimatelauncher.settings.pages

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.drawer.AllOnHome
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.GroupBuilder
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import kotlinx.coroutines.launch

/** All apps on the home screen, and no app drawer. Changing it moves all icons, so nothing else can be done meanwhile. */
internal fun GroupBuilder.homeLayout(s: UltimateSettings) = custom(R.string.all_on_home_label, R.string.all_on_home_description) {
    val context = LocalContext.current
    val manager = remember { AllOnHome(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var isWorking by remember { mutableStateOf(false) }
    val isOn by s.deckLayout.asState()

    fun change(toAllOnHome: Boolean) {
        isWorking = true
        scope.launch {
            if (toAllOnHome) manager.turnOn() else manager.turnOff()
            isWorking = false
        }
    }

    SwitchRow(
        title = text(R.string.all_on_home_label),
        isOn = isOn,
        onChange = ::change,
        summary = text(R.string.all_on_home_description),
        isEnabled = !isWorking,
    )
    if (isWorking) {
        BackHandler { }
        AlertDialog(
            onDismissRequest = { },
            title = { Text(text(R.string.all_on_home_label)) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    CircularProgressIndicator()
                    Text(text(R.string.please_wait))
                }
            },
            confirmButton = { },
        )
    }
}
