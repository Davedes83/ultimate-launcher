package app.ultimatelauncher.wallpaper

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import app.ultimatelauncher.util.ResultActivity
import com.android.launcher3.R
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The user chooses a picture, and the launcher makes it the wallpaper. Then it knows what the wallpaper looks like. */
internal object WallpaperPick {
    private val scope = MainScope()

    /** Goes up with each new wallpaper. */
    val count = MutableStateFlow(0)

    fun createPicker(context: Context): Intent = PickVisualMedia().createIntent(context, PickVisualMediaRequest(PickVisualMedia.ImageOnly))

    fun start(activity: Activity) {
        val app = activity.applicationContext
        scope.launch {
            use(app, ResultActivity.open(activity, createPicker(app)).data?.data ?: return@launch)
        }
    }

    /** Says so if it doesn't work. */
    fun use(activity: Activity, picture: Uri, onDone: () -> Unit) {
        val app = activity.applicationContext
        scope.launch {
            use(app, picture)
            onDone()
        }
    }

    private suspend fun use(app: Context, picture: Uri) = try {
        withContext(Dispatchers.IO) {
            val input = app.contentResolver.openInputStream(picture) ?: throw IOException("No picture")
            input.use { OwnWallpaper.set(app) { output -> it.copyTo(output) } }
        }
        count.update { it + 1 }
    } catch (e: Exception) {
        Log.w("WallpaperPick", "Can't use the picture", e)
        Toast.makeText(app, R.string.themes_wallpaper_error, Toast.LENGTH_LONG).show()
    }
}
