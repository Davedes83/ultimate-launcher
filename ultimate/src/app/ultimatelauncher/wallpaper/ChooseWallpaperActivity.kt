package app.ultimatelauncher.wallpaper

import android.content.ActivityNotFoundException
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult

/**
 * The launcher in the list of apps that Android shows for a new wallpaper. Every app can open it, so it does nothing
 * before the user has chosen a picture. It shows nothing itself.
 */
class ChooseWallpaperActivity : ComponentActivity() {
    private val picker = registerForActivityResult(StartActivityForResult()) { result ->
        // It has to stay until the picture is read, because the access to it can end together with this screen
        result.data?.data?.takeIf { result.resultCode == RESULT_OK }?.let { WallpaperPick.use(this, it, ::finish) } ?: finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // After a rotation, the other screen is still open
        if (savedInstanceState != null) return
        try {
            picker.launch(WallpaperPick.createPicker(this))
        } catch (_: ActivityNotFoundException) {
            finish()
        }
    }
}
