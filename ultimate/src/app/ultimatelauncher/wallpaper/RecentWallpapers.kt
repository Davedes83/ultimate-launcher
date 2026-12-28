package app.ultimatelauncher.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.annotation.WorkerThread
import androidx.core.content.edit
import app.ultimatelauncher.popup.HomeMenuEntry
import app.ultimatelauncher.settings.UltimateSettings
import java.io.File
import java.io.IOException
import java.security.DigestOutputStream
import java.security.MessageDigest

/** The last wallpapers, so that the user can go back to one of them from the menu of the home screen. */
object RecentWallpapers {
    private const val TAG = "RecentWallpapers"
    private const val MOST = 4
    private const val ID = "recent_wallpaper_id"
    private const val NAME = "recent_wallpaper_name"

    private fun getFolder(context: Context) = File(context.filesDir, "wallpapers")

    private fun getPreferences(context: Context) = context.getSharedPreferences("wallpaper", Context.MODE_PRIVATE)

    private fun isWanted(context: Context) = UltimateSettings.get(context).homeMenu.value.any { it.entry == HomeMenuEntry.RECENT_WALLPAPERS && it.isOn }

    /** Whether the menu shows them. One alone is no choice. */
    @JvmStatic
    fun isInMenu(context: Context) = isWanted(context) && getFolder(context).list().orEmpty().count { !it.endsWith(NEW) } > 1

    /** The newest is the first. */
    @WorkerThread
    fun load(context: Context): List<File> = getFolder(context).listFiles().orEmpty()
        .filter { !it.name.endsWith(NEW) }
        .sortedByDescending { it.lastModified() }

    /** Returns null if the launcher doesn't know which one it is, for example because it can't read the wallpaper. */
    fun findCurrent(context: Context): String? {
        val file = getPreferences(context)
        return file.getString(NAME, null)?.takeIf { file.getInt(ID, 0) == readId(context) }
    }

    private fun readId(context: Context) = WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM)

    /** Call this when there may be a new wallpaper. */
    @WorkerThread
    @Synchronized
    fun update(context: Context) {
        if (!isWanted(context)) return
        val id = readId(context)
        if (id <= 0 || getPreferences(context).getInt(ID, 0) == id || !WallpaperPicture.canCopy(context)) return
        try {
            val name = save(context) ?: return
            remember(context, id, name)
            load(context).drop(MOST).forEach(File::delete)
        } catch (e: IOException) {
            Log.w(TAG, "Can't copy the wallpaper", e)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Can't copy the wallpaper", e)
        }
    }

    private fun remember(context: Context, id: Int, name: String) = getPreferences(context).edit {
        putInt(ID, id)
        putString(NAME, name)
    }

    /** The name comes from the content, so the same wallpaper isn't there twice. */
    private fun save(context: Context): String? {
        val folder = getFolder(context).apply { mkdirs() }
        val new = File(folder, "wallpaper$NEW")
        val digest = MessageDigest.getInstance("SHA-256")
        DigestOutputStream(new.outputStream(), digest).use { output ->
            val input = WallpaperPicture.open(context)
            if (input != null) {
                input.use { it.copyTo(output) }
            } else {
                // The one that came with the phone isn't a file
                val picture = WallpaperPicture.load(context, context.resources.displayMetrics.run { minOf(widthPixels, heightPixels) }) ?: return null
                picture.compress(Bitmap.CompressFormat.JPEG, 92, output)
            }
        }
        val name = digest.digest().joinToString("") { "%02x".format(it) }.take(32)
        val file = File(folder, name)
        if (!new.renameTo(file)) throw IOException("Can't rename the copy")
        file.setLastModified(System.currentTimeMillis())
        return name
    }

    /** Shows this wallpaper from [load] again. */
    @WorkerThread
    @Throws(IOException::class)
    fun use(context: Context, file: File) {
        OwnWallpaper.set(context) { output -> file.inputStream().use { it.copyTo(output) } }
        file.setLastModified(System.currentTimeMillis())
        remember(context, readId(context), file.name)
    }

    /** A picture of about this [width]. */
    @WorkerThread
    fun loadSmall(file: File, width: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        if (options.outWidth <= 0) return null
        options.inJustDecodeBounds = false
        options.inSampleSize = Integer.highestOneBit((options.outWidth / width.coerceAtLeast(1)).coerceAtLeast(1))
        return BitmapFactory.decodeFile(file.path, options)
    }

    private const val NEW = ".new"
}
