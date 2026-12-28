package app.ultimatelauncher.gestures

import android.content.Intent
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.sheets.HomeSheet
import app.ultimatelauncher.sheets.SheetBody
import com.android.launcher3.R

/** Explains on the home screen what an action needs, with a button to the settings of the phone. */
object PermissionSheet {
    fun show(launcher: HomeActivity, title: String, texts: List<String>, settings: Intent) = HomeSheet.show(launcher) {
        SheetBody(
            title = title,
            text = texts.joinToString("\n\n"),
            buttons = {
                TextButton(::close) { Text(text(android.R.string.cancel)) }
                Button({
                    launcher.startActivity(settings)
                    close()
                }) { Text(text(R.string.open_permission_settings)) }
            },
        )
    }
}
