package app.ultimatelauncher.dock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import app.ultimatelauncher.colors.averageColor
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.util.decodePicture
import java.io.File
import java.io.IOException

/** The user's own picture for the dock, as a copy in the storage of the app. */
object DockPicture {
    private const val TAG = "DockPicture"
    private const val MAX_WIDTH = 1600

    private fun getFile(context: Context) = File(context.filesDir, "dock_picture")

    fun exists(context: Context) = getFile(context).exists()

    /** Of the picture that was loaded last. */
    @Volatile
    var averageColor: Int? = null
        private set

    fun load(context: Context): Bitmap? = getFile(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        .also { picture -> averageColor = picture?.averageColor }

    /** Keeps a copy for a theme if there's a picture. */
    fun copyTo(context: Context, copy: File) {
        getFile(context).takeIf { it.exists() }?.copyTo(copy, overwrite = true)
    }

    /** Takes the picture of a theme. */
    fun replace(context: Context, copy: File) {
        copy.copyTo(getFile(context), overwrite = true)
        UltimateSettings.get(context).dockPictureVersion.run { set(value + 1) }
    }

    /** @return false if the picture can't be read. */
    fun save(context: Context, picture: Uri): Boolean = try {
        val bitmap = decodePicture(context, picture, MAX_WIDTH, 1)
        val isSaved = bitmap != null && getFile(context).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (isSaved) UltimateSettings.get(context).dockPictureVersion.run { set(value + 1) }
        isSaved
    } catch (e: IOException) {
        Log.w(TAG, "Can't copy the picture", e)
        false
    }
}
