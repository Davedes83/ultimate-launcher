package app.ultimatelauncher.wallpaper

import android.Manifest
import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.display.DisplayManager
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.util.Log
import android.util.Size
import android.view.Display
import androidx.annotation.WorkerThread
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.scale
import app.ultimatelauncher.video.VideoWallpaper
import com.android.launcher3.Utilities
import java.io.IOException
import java.io.InputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The picture on the home screen. */
object WallpaperPicture {
    private const val TAG = "WallpaperPicture"

    /** How much wider than the screen a picture can be. A panorama would need a lot of memory. */
    private const val MAX_SCREENS = 3

    /** Android only shows the wallpaper to apps that can use all files, unless the launcher has set it itself. */
    fun canRead(context: Context) = hasAccess(context) || OwnWallpaper.find(context) != null

    /** Whether the launcher can see any wallpaper that is a picture. */
    fun hasAccess(context: Context) = if (Utilities.ATLEAST_R) {
        Environment.isExternalStorageManager()
    } else {
        context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    /** Whether [open] works. It can't for a live wallpaper. */
    fun canCopy(context: Context) = WallpaperManager.getInstance(context).wallpaperInfo == null && canRead(context)

    /** The file of the wallpaper, or null if it's the one that came with the phone. Only call this if [canCopy]. */
    @SuppressLint("MissingPermission") // It's checked
    fun open(context: Context): InputStream? {
        OwnWallpaper.find(context)?.let { return it.inputStream() }
        return WallpaperManager.getInstance(context).getWallpaperFile(WallpaperManager.FLAG_SYSTEM)?.let { ParcelFileDescriptor.AutoCloseInputStream(it) }
    }

    /**
     * Returns the wallpaper, or null if it's a live one of another app or if the launcher isn't allowed to
     * see it. The part of it that fits on the upright screen has this [width].
     */
    @WorkerThread
    fun load(context: Context, width: Int): Bitmap? = try {
        val picture = if (VideoWallpaper.isInUse(context)) VideoWallpaper.loadFrame(context) else read(context, width)
        picture?.let {
            val size = findSize(context, it.width, it.height, width)
            it.scale(size.width, size.height).copy(Bitmap.Config.ARGB_8888, true)
        }
    } catch (e: IOException) {
        Log.w(TAG, "Can't read the wallpaper", e)
        null
    } catch (e: RuntimeException) {
        Log.w(TAG, "Can't read the wallpaper", e)
        null
    }

    /** Android makes a wallpaper as large as it has to be to cover the screen, so some of it can be outside. */
    private fun findSize(context: Context, width: Int, height: Int, visibleWidth: Int): Size {
        val screen = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).mode
        val short = min(screen.physicalWidth, screen.physicalHeight)
        val long = max(screen.physicalWidth, screen.physicalHeight)
        val visible = min(width.toFloat(), height.toFloat() * short / long)
        val scale = min(visibleWidth / visible, MAX_SCREENS * visibleWidth / width.toFloat())
        return Size((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
    }

    @SuppressLint("MissingPermission") // It's checked
    private fun read(context: Context, width: Int): Bitmap? {
        val manager = WallpaperManager.getInstance(context)
        if (!canCopy(context)) return null
        val own = OwnWallpaper.find(context)?.let { ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY) }
        val file = own ?: manager.getWallpaperFile(WallpaperManager.FLAG_SYSTEM) ?: return drawFactoryWallpaper(context, manager, width)
        return file.use {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFileDescriptor(it.fileDescriptor, null, options)
            options.inJustDecodeBounds = false
            if (options.outWidth <= 0 || options.outHeight <= 0) return null
            val size = findSize(context, options.outWidth, options.outHeight, width)
            options.inSampleSize = Integer.highestOneBit((options.outWidth / size.width).coerceAtLeast(1))
            BitmapFactory.decodeFileDescriptor(it.fileDescriptor, null, options)
        }
    }

    /** There's no file as long as the phone has the wallpaper that it came with. */
    @SuppressLint("MissingPermission")
    private fun drawFactoryWallpaper(context: Context, manager: WallpaperManager, width: Int): Bitmap? {
        val drawable = manager.drawable ?: return null
        if (drawable.intrinsicWidth <= 0 || drawable.intrinsicHeight <= 0) return null
        val size = findSize(context, drawable.intrinsicWidth, drawable.intrinsicHeight, width)
        val picture = drawable.toBitmap(size.width, size.height)
        // Android would keep the large one in the memory
        manager.forgetLoadedWallpaper()
        return picture
    }
}
