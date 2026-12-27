package app.ultimatelauncher.appcare

import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.UserHandle
import android.text.format.DateUtils
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.ultimatelauncher.apps.AppUsage
import app.ultimatelauncher.apps.UsageAccess
import app.ultimatelauncher.apps.describe
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.sheets.HomeSheet
import app.ultimatelauncher.sheets.SheetBody
import app.ultimatelauncher.sheets.SheetPicture
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The pause before an app opens. It counts down, and shows how much the app was used today. */
object SpeedBumpSheet {

    fun show(launcher: HomeActivity, packageName: String, user: UserHandle, onOpen: () -> Unit) {
        val packageManager = launcher.packageManager
        val app = try {
            launcher.getSystemService(LauncherApps::class.java).getApplicationInfo(packageName, 0, user)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
        if (app == null) {
            onOpen()
            return
        }
        val label = app.loadLabel(packageManager).toString()
        val icon = app.loadIcon(packageManager)
        val pauseSeconds = UltimateSettings.get(launcher).slowAppsPause.value

        HomeSheet.show(launcher) {
            var secondsLeft by remember { mutableIntStateOf(pauseSeconds) }
            LaunchedEffect(Unit) {
                while (secondsLeft > 0) {
                    delay(DateUtils.SECOND_IN_MILLIS)
                    secondsLeft--
                }
            }
            val usage by produceState<AppUsage?>(null) {
                value = withContext(Dispatchers.IO) {
                    if (UsageAccess.isGranted(launcher)) AppUsage.getToday(launcher)[packageName] ?: AppUsage(0, 0) else null
                }
            }
            SheetBody(
                title = text(R.string.speed_bump_title, label),
                text = usage?.describe() ?: text(R.string.speed_bump_text),
                picture = { SheetPicture(icon) },
                buttons = {
                    OutlinedButton(
                        onClick = {
                            close()
                            onOpen()
                        },
                        enabled = secondsLeft == 0,
                        // The countdown must stay readable
                        colors = ButtonDefaults.outlinedButtonColors(disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    ) { Text(if (secondsLeft == 0) text(R.string.speed_bump_open) else text(R.string.speed_bump_open_in, secondsLeft)) }
                    Button(::close) { Text(text(R.string.speed_bump_cancel)) }
                },
            )
        }
    }
}
