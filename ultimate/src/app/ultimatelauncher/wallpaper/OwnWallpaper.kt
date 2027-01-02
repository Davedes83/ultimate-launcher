package app.ultimatelauncher.wallpaper

import android.app.WallpaperManager
import android.content.Context
import androidx.annotation.WorkerThread
import androidx.core.content.edit
import java.io.File
import java.io.IOException
import java.io.OutputStream

/**
 * A wallpaper that the launcher itself has set, for example with a theme. It keeps a copy, so that glass can show it
 * on phones where the launcher isn't allowed to read the wallpaper.
 */
object OwnWallpaper {
    private const val ID = "own_wallpaper_id"
    private const val NAME = "own_wallpaper_name"
    private const val LOCK_ID = "own_lock_wallpaper_id"

    private fun getFile(context: Context) = File(context.filesDir, "own_wallpaper")

    private fun getPreferences(context: Context) = context.getSharedPreferences("wallpaper", Context.MODE_PRIVATE)

    /** Returns null if there's another wallpaper now. */
    fun find(context: Context): File? {
        val id = getPreferences(context).getInt(ID, 0)
        if (id == 0 || WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM) != id) return null
        return getFile(context).takeIf { it.exists() }
    }

    /** The name from [set], or null if there's another wallpaper now. */
    fun findName(context: Context): String? = if (find(context) == null) null else getPreferences(context).getString(NAME, null)

    /** Whether it's on the lock screen too. Each new wallpaper gets a higher number, so a newer one there isn't this one. */
    fun isOnLockScreen(context: Context): Boolean {
        val last = getPreferences(context).getInt(LOCK_ID, 0)
        return last != 0 && find(context) != null && WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_LOCK) <= last
    }

    /** For a wallpaper from a time before there were names. */
    fun setName(context: Context, name: String) = getPreferences(context).edit { putString(NAME, name) }

    /**
     * Shows the picture that [write] puts into a file. Some work policies don't allow another wallpaper.
     *
     * @param name says later which wallpaper this is.
     * @param withLockScreen false leaves what is there now.
     */
    @WorkerThread
    @Synchronized
    @Throws(IOException::class)
    fun set(context: Context, name: String? = null, withLockScreen: Boolean = false, write: (OutputStream) -> Unit) {
        val file = getFile(context)
        val new = File(file.path + ".new")
        new.outputStream().use(write)
        getPreferences(context).edit {
            remove(ID)
            remove(NAME)
            remove(LOCK_ID)
        }
        if (!new.renameTo(file)) throw IOException("Can't replace the old wallpaper")
        val manager = WallpaperManager.getInstance(context)
        val screens = if (withLockScreen) WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK else WallpaperManager.FLAG_SYSTEM
        val id = file.inputStream().use { manager.setStream(it, null, true, screens) }
        if (id == 0) throw IOException("Android didn't take the wallpaper")
        getPreferences(context).edit {
            putInt(ID, id)
            putString(NAME, name)
            if (withLockScreen) putInt(LOCK_ID, maxOf(id, manager.getWallpaperId(WallpaperManager.FLAG_LOCK)))
        }
        // Android may have told about it before the launcher could read the new picture
        WallpaperLook.get(context).onPictureReady()
    }
}
