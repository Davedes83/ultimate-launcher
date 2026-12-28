package app.ultimatelauncher.wallpaper

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.annotation.WorkerThread
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** The picture on the lock screen. It's the one of the home screen until somebody chooses another for it. */
object LockScreenWallpaper {
    private fun getManager(context: Context) = WallpaperManager.getInstance(context)

    /** Whether the lock screen shows what the home screen does. */
    fun isLikeHome(context: Context) = getManager(context).getWallpaperId(WallpaperManager.FLAG_LOCK) <= 0 || OwnWallpaper.isOnLockScreen(context)

    /** Whether there's a way back to it after another one. Only apps that can use all files can see it. */
    fun canKeep(context: Context) = isLikeHome(context) || WallpaperPicture.hasAccess(context)

    /** The file is empty for the one that came with the phone. Only call this if [canKeep]. */
    @SuppressLint("MissingPermission") // It's checked
    @WorkerThread
    fun copyTo(context: Context, file: File) = file.outputStream().use { output ->
        getManager(context).getWallpaperFile(WallpaperManager.FLAG_LOCK)?.let { picture -> ParcelFileDescriptor.AutoCloseInputStream(picture).use { it.copyTo(output) } }
    }

    /** @param picture from [copyTo]. */
    @WorkerThread
    @Throws(IOException::class)
    fun set(context: Context, picture: File) {
        if (!picture.exists()) throw FileNotFoundException(picture.path)
        if (picture.length() == 0L) return getManager(context).clear(WallpaperManager.FLAG_LOCK)
        val id = picture.inputStream().use { getManager(context).setStream(it, null, true, WallpaperManager.FLAG_LOCK) }
        if (id == 0) throw IOException("Android didn't take the wallpaper for the lock screen")
    }
}
