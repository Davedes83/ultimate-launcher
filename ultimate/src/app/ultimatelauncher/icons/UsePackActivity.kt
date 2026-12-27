package app.ultimatelauncher.icons

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.pages.PackPicture
import app.ultimatelauncher.settings.ui.Sheet
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.theme.UltimateTheme
import com.android.launcher3.R

/** Opened by the "Apply" button in icon packs. */
class UsePackActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val packageName = intent.getStringExtra("packageName")
        val pack = IconPacks.INSTANCE.get(this).findInstalled().firstOrNull { it.packageName == packageName } ?: return finish()
        enableEdgeToEdge()
        setContent {
            UltimateTheme {
                Question(pack, onUse = { UltimateSettings.get(this).iconPackPackage.set(pack.packageName) }, onDismiss = ::finish)
            }
        }
    }
}

@Composable
private fun Question(pack: IconPacks.Installed, onUse: () -> Unit, onDismiss: () -> Unit) = Sheet(text(R.string.use_icon_pack), onDismiss) { close ->
    Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        PackPicture(pack)
        Text(pack.label)
    }
    Row(Modifier.fillMaxWidth().padding(24.dp), Arrangement.spacedBy(8.dp, Alignment.End)) {
        OutlinedButton(close) { Text(text(android.R.string.cancel)) }
        Button({
            onUse()
            close()
        }) { Text(text(R.string.action_apply)) }
    }
}
